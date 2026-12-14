/*
 * LibreSpeed Client Controller (LGPL-3.0)
 * Based on https://github.com/librespeed/speedtest
 */
(function (global) {
  'use strict';

  function normalizeBaseUrl(serverUrl) {
    let base = String(serverUrl || '').trim();
    if (!base) return '';
    if (base.indexOf('//') === 0) {
      base = 'https:' + base;
    }
    if (base.charAt(base.length - 1) !== '/') {
      base += '/';
    }
    return base;
  }

  function resolveEndpoint(serverBase, relPath) {
    const p = String(relPath || '').trim();
    if (!p) return '';
    if (p.indexOf('http://') === 0 || p.indexOf('https://') === 0) return p;
    if (p.indexOf('//') === 0) return 'https:' + p;
    const cleanRel = p.charAt(0) === '/' ? p.slice(1) : p;
    return normalizeBaseUrl(serverBase) + cleanRel;
  }

  function Speedtest() {
    this._serverList = [];
    this._selectedServer = null;
    this._settings = {};
    this._state = 0; // 0=init, 1=addServers, 2=serverSelected, 3=running, 4=done
    this._worker = null;
    this._pollTimer = null;
    this._lastPayload = null;
    this._abortFlag = false;
    this.onupdate = null;
    this.onend = null;
  }

  Speedtest.prototype.getState = function () {
    return this._state;
  };

  Speedtest.prototype.setParameter = function (parameter, value) {
    if (this._state === 3) {
      throw new Error('Cannot change parameters while speed test is running.');
    }
    this._settings[parameter] = value;
  };

  Speedtest.prototype.addTestPoint = function (server) {
    if (!server || !server.server) return;
    this._serverList.push(server);
    if (this._state === 0) this._state = 1;
  };

  Speedtest.prototype.addTestPoints = function (list) {
    if (!Array.isArray(list)) return;
    for (let i = 0; i < list.length; i++) {
      this.addTestPoint(list[i]);
    }
  };

  Speedtest.prototype.setSelectedServer = function (server) {
    if (!server || !server.server) {
      throw new Error('Invalid LibreSpeed server object.');
    }
    this._selectedServer = server;
    this._state = 2;
  };

  Speedtest.prototype.getSelectedServer = function () {
    return this._selectedServer;
  };

  Speedtest.prototype._probeServer = function (server, timeoutMs) {
    const pingUrl = resolveEndpoint(server.server, server.pingURL || 'empty.php');
    return new Promise(function (resolve) {
      const xhr = new XMLHttpRequest();
      const start = performance.now();
      let settled = false;

      function done(ok, rtt) {
        if (settled) return;
        settled = true;
        resolve(ok ? { server: server, ping: rtt } : null);
      }

      xhr.timeout = timeoutMs || 3200;
      xhr.onload = function () {
        const rtt = Math.max(1, performance.now() - start);
        done(xhr.status >= 200 && xhr.status < 400, rtt);
      };
      xhr.onerror = function () { done(false, Infinity); };
      xhr.ontimeout = function () { done(false, Infinity); };

      try {
        const sep = pingUrl.indexOf('?') >= 0 ? '&' : '?';
        xhr.open('GET', pingUrl + sep + 'r=' + Math.random().toString(36).slice(2), true);
        xhr.send();
      } catch (_) {
        done(false, Infinity);
      }
    });
  };

  Speedtest.prototype.selectServer = function (callback) {
    const self = this;
    self._abortFlag = false;

    if (!self._serverList.length) {
      if (callback) callback(null);
      return;
    }

    // Probe candidate LibreSpeed servers in bounded parallel batches to pick the lowest-latency reachable server.
    const candidates = self._serverList.slice(0, 12);
    Promise.all(candidates.map(function (srv) {
      return self._probeServer(srv, 3200);
    })).then(function (results) {
      if (self._abortFlag) return;
      let best = null;
      for (let i = 0; i < results.length; i++) {
        const item = results[i];
        if (item && (!best || item.ping < best.ping)) {
          best = item;
        }
      }
      if (best) {
        self._selectedServer = Object.assign({}, best.server, {
          measuredPingMs: Math.round(best.ping)
        });
        self._state = 2;
        if (callback) callback(self._selectedServer);
      } else {
        if (callback) callback(null);
      }
    });
  };

  Speedtest.prototype._cleanupWorker = function () {
    if (this._pollTimer) {
      clearInterval(this._pollTimer);
      this._pollTimer = null;
    }
    if (this._worker) {
      try {
        this._worker.terminate();
      } catch (_) {}
      this._worker = null;
    }
  };

  Speedtest.prototype.start = function () {
    const self = this;
    if (self._state === 3) {
      throw new Error('Speedtest is already running.');
    }
    if (!self._selectedServer) {
      throw new Error('No test server selected.');
    }

    self._abortFlag = false;
    self._cleanupWorker();
    self._state = 3;

    const srv = self._selectedServer;
    const workerSettings = Object.assign({}, self._settings, {
      url_dl: resolveEndpoint(srv.server, srv.dlURL || 'garbage.php'),
      url_ul: resolveEndpoint(srv.server, srv.ulURL || 'empty.php'),
      url_ping: resolveEndpoint(srv.server, srv.pingURL || 'empty.php'),
      url_getIp: srv.getIpURL ? resolveEndpoint(srv.server, srv.getIpURL) : ''
    });

    const worker = new Worker('speedtest_worker.js');
    self._worker = worker;

    worker.onmessage = function (e) {
      const data = e.data;
      if (!data) return;
      self._lastPayload = data;
      if (self.onupdate) {
        self.onupdate(data);
      }
      if (data.testState === 4 || data.testState === 5) {
        const aborted = data.testState === 5;
        self._cleanupWorker();
        self._state = 4;
        if (self.onend) {
          self.onend(aborted, data.error || '');
        }
      }
    };

    worker.onerror = function (err) {
      self._cleanupWorker();
      self._state = 4;
      if (self.onend) {
        self.onend(true, (err && err.message) ? err.message : 'Speed test worker error');
      }
    };

    worker.postMessage('start ' + JSON.stringify(workerSettings));

    self._pollTimer = setInterval(function () {
      if (self._worker && self._state === 3) {
        self._worker.postMessage('status');
      }
    }, 180);
  };

  Speedtest.prototype.abort = function () {
    this._abortFlag = true;
    if (this._worker) {
      try {
        this._worker.postMessage('abort');
      } catch (_) {}
    }
    this._cleanupWorker();
    this._state = 2;
    if (this.onend) {
      this.onend(true, '');
    }
  };

  global.Speedtest = Speedtest;
})(window);
