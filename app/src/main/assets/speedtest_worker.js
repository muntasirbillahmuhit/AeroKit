/*
 * LibreSpeed HTML5 Speedtest Worker (LGPL-3.0)
 * Based on https://github.com/librespeed/speedtest
 * Adapted for AeroKit offline-bundled WebView execution without proprietary SDKs.
 */
'use strict';

let testState = -1; // -1=idle, 0=starting, 1=download, 2=ping+jitter, 3=upload, 4=done, 5=aborted/error
let dlStatus = '';
let ulStatus = '';
let pingStatus = '';
let jitterStatus = '';
let stabilityStatus = '';
let clientIp = '';
let dlProgress = 0;
let ulProgress = 0;
let pingProgress = 0;
let errorMessage = '';

let dlSamples = [];
let ulSamples = [];
let pingSamples = [];

let settings = {
  test_order: 'P_D_U',
  time_dl_max: 8,
  time_ul_max: 8,
  time_auto: true,
  time_dlGraceTime: 1.2,
  time_ulGraceTime: 1.2,
  count_ping: 10,
  url_dl: 'garbage.php',
  url_ul: 'empty.php',
  url_ping: 'empty.php',
  url_getIp: '',
  xhr_dlMultistream: 4,
  xhr_ulMultistream: 3,
  xhr_multistreamDelay: 220,
  xhr_dlUseBlob: false,
  garbagePhp_chunkSize: 16,
  overheadCompensationFactor: 1.06,
  useMebibits: false
};

let activeXhr = [];
let activeTimers = [];

function nowMs() {
  return (typeof performance !== 'undefined' && performance.now) ? performance.now() : Date.now();
}

function addCacheBuster(url, extraParams) {
  let out = url;
  if (extraParams) {
    out += (out.indexOf('?') >= 0 ? '&' : '?') + extraParams;
  }
  out += (out.indexOf('?') >= 0 ? '&' : '?') + 'r=' + Math.random().toString(36).slice(2);
  return out;
}

function clearRequests() {
  for (let i = 0; i < activeXhr.length; i++) {
    try {
      const x = activeXhr[i];
      if (x) {
        x.onprogress = null;
        x.onload = null;
        x.onerror = null;
        x.ontimeout = null;
        if (x.upload) {
          x.upload.onprogress = null;
          x.upload.onload = null;
          x.upload.onerror = null;
        }
        x.abort();
      }
    } catch (_) {}
  }
  activeXhr = [];
}

function clearAllTimers() {
  for (let i = 0; i < activeTimers.length; i++) {
    clearTimeout(activeTimers[i]);
    clearInterval(activeTimers[i]);
  }
  activeTimers = [];
}

function scheduleTimeout(fn, delay) {
  const id = setTimeout(fn, delay);
  activeTimers.push(id);
  return id;
}

function scheduleInterval(fn, interval) {
  const id = setInterval(fn, interval);
  activeTimers.push(id);
  return id;
}

function formatSpeed(bytesPerSec) {
  let bits = bytesPerSec * 8 * settings.overheadCompensationFactor;
  if (settings.useMebibits) {
    bits = bits / 1048576;
  } else {
    bits = bits / 1000000;
  }
  if (!isFinite(bits) || bits < 0) return '0.00';
  if (bits < 10) return bits.toFixed(2);
  if (bits < 100) return bits.toFixed(1);
  return bits.toFixed(1);
}

function computeStabilityPercent() {
  const speedSeries = dlSamples.length >= 3 ? dlSamples : ulSamples;
  let speedScore = 92;
  if (speedSeries.length >= 3) {
    let sum = 0;
    for (let i = 0; i < speedSeries.length; i++) sum += speedSeries[i];
    const mean = sum / speedSeries.length;
    if (mean > 0) {
      let sq = 0;
      for (let i = 0; i < speedSeries.length; i++) {
        const d = speedSeries[i] - mean;
        sq += d * d;
      }
      const stdDev = Math.sqrt(sq / speedSeries.length);
      const cv = stdDev / mean; // coefficient of variation
      speedScore = Math.max(40, Math.min(100, 100 - cv * 85));
    }
  }

  let jitterPenalty = 0;
  const jitterVal = parseFloat(jitterStatus);
  if (!isNaN(jitterVal)) {
    jitterPenalty = Math.min(35, jitterVal * 0.7);
  }

  const combined = Math.round(Math.max(15, Math.min(99.9, speedScore - jitterPenalty * 0.45)));
  return combined.toString();
}

function buildStatusPayload() {
  return {
    testState: testState,
    dlStatus: dlStatus,
    ulStatus: ulStatus,
    pingStatus: pingStatus,
    jitterStatus: jitterStatus,
    stabilityStatus: stabilityStatus,
    clientIp: clientIp,
    dlProgress: dlProgress,
    ulProgress: ulProgress,
    pingProgress: pingProgress,
    error: errorMessage
  };
}

function finishWithError(msg) {
  clearRequests();
  clearAllTimers();
  errorMessage = msg || 'Network test failed';
  testState = 5;
  self.postMessage(buildStatusPayload());
}

function runPingTest(done) {
  if (testState === 5) return;
  testState = 2;
  pingSamples = [];
  let completed = 0;
  let failed = 0;
  const total = Math.max(4, Math.min(15, Number(settings.count_ping) || 10));
  let prevPing = -1;
  let jitter = 0;
  let minPing = Infinity;

  function nextPing() {
    if (testState !== 2) return;
    if (completed >= total) {
      if (pingSamples.length === 0) {
        finishWithError('Ping failed: test server did not respond.');
        return;
      }
      pingProgress = 1;
      stabilityStatus = computeStabilityPercent();
      done();
      return;
    }

    const xhr = new XMLHttpRequest();
    activeXhr.push(xhr);
    const startT = nowMs();
    xhr.timeout = 4500;

    xhr.onload = function () {
      const idx = activeXhr.indexOf(xhr);
      if (idx >= 0) activeXhr.splice(idx, 1);

      if (xhr.status >= 200 && xhr.status < 400) {
        const rtt = Math.max(0.5, nowMs() - startT);
        pingSamples.push(rtt);
        if (rtt < minPing) minPing = rtt;
        if (prevPing >= 0) {
          const delta = Math.abs(rtt - prevPing);
          jitter = pingSamples.length <= 2 ? delta : (jitter * 0.35 + delta * 0.65);
        }
        prevPing = rtt;
        pingStatus = minPing.toFixed(1);
        jitterStatus = jitter.toFixed(1);
      } else {
        failed++;
      }

      completed++;
      pingProgress = completed / total;
      if (failed >= 4 && pingSamples.length === 0) {
        finishWithError('Server unreachable while measuring ping.');
        return;
      }
      scheduleTimeout(nextPing, 60);
    };

    xhr.onerror = xhr.ontimeout = function () {
      const idx = activeXhr.indexOf(xhr);
      if (idx >= 0) activeXhr.splice(idx, 1);
      failed++;
      completed++;
      pingProgress = completed / total;
      if (failed >= 4 && pingSamples.length === 0) {
        finishWithError('Network timeout while measuring latency.');
        return;
      }
      scheduleTimeout(nextPing, 80);
    };

    try {
      xhr.open('GET', addCacheBuster(settings.url_ping), true);
      xhr.send();
    } catch (e) {
      finishWithError('Unable to open latency request.');
    }
  }

  nextPing();
}

function runDownloadTest(done) {
  if (testState === 5) return;
  testState = 1;
  dlSamples = [];
  let totLoaded = 0;
  let startT = nowMs();
  let graceEnded = false;
  let bonusT = 0;
  let failedStreams = 0;
  let stopped = false;

  const streamCount = Math.max(1, Math.min(6, Number(settings.xhr_dlMultistream) || 4));
  const maxSeconds = Math.max(4, Math.min(15, Number(settings.time_dl_max) || 8));
  const graceSeconds = Number(settings.time_dlGraceTime) || 1.2;
  const streamLoaded = new Array(streamCount).fill(0);

  function spawnStream(i) {
    if (stopped || testState !== 1) return;
    const xhr = new XMLHttpRequest();
    activeXhr[i] = xhr;
    xhr.responseType = 'arraybuffer';
    xhr.timeout = (maxSeconds + 3) * 1000;
    streamLoaded[i] = 0;

    xhr.onprogress = function (evt) {
      if (stopped || testState !== 1) return;
      const loaded = evt.loaded || 0;
      const diff = loaded - streamLoaded[i];
      if (diff > 0) {
        totLoaded += diff;
        streamLoaded[i] = loaded;
      }
    };

    xhr.onload = function () {
      if (stopped || testState !== 1) return;
      if (xhr.status >= 200 && xhr.status < 400) {
        const len = xhr.response ? xhr.response.byteLength : streamLoaded[i];
        if (len > streamLoaded[i]) {
          totLoaded += (len - streamLoaded[i]);
        }
        streamLoaded[i] = 0;
        spawnStream(i);
      } else {
        failedStreams++;
        if (failedStreams >= streamCount * 2 && totLoaded === 0) {
          stopped = true;
          finishWithError('Download test failed: server returned HTTP ' + xhr.status);
        }
      }
    };

    xhr.onerror = xhr.ontimeout = function () {
      if (stopped || testState !== 1) return;
      failedStreams++;
      if (failedStreams >= streamCount * 2 && totLoaded === 0) {
        stopped = true;
        finishWithError('Download stream failed. Check your connection.');
      }
    };

    try {
      const ck = settings.url_dl.indexOf('garbage') >= 0 ? ('ckSize=' + settings.garbagePhp_chunkSize) : '';
      xhr.open('GET', addCacheBuster(settings.url_dl, ck), true);
      xhr.send();
    } catch (_) {
      failedStreams++;
    }
  }

  for (let i = 0; i < streamCount; i++) {
    scheduleTimeout(function () {
      spawnStream(i);
    }, i * (settings.xhr_multistreamDelay || 200));
  }

  const timer = scheduleInterval(function () {
    if (stopped || testState !== 1) {
      clearInterval(timer);
      return;
    }
    const t = nowMs() - startT;
    if (!graceEnded) {
      if (t >= graceSeconds * 1000) {
        graceEnded = true;
        totLoaded = 0;
        for (let k = 0; k < streamCount; k++) streamLoaded[k] = 0;
        startT = nowMs();
      }
      return;
    }

    const elapsedSec = Math.max(0.05, t / 1000);
    const speedBps = totLoaded / elapsedSec;
    dlSamples.push(speedBps);
    dlStatus = formatSpeed(speedBps);
    dlProgress = Math.min(1, (t + bonusT) / (maxSeconds * 1000));
    stabilityStatus = computeStabilityPercent();

    if (settings.time_auto && elapsedSec > 2.5 && bonusT === 0) {
      const mbps = (speedBps * 8) / 1000000;
      if (mbps > 50) bonusT = 1500;
    }

    if ((t + bonusT) >= maxSeconds * 1000) {
      stopped = true;
      clearInterval(timer);
      clearRequests();
      dlProgress = 1;
      if (totLoaded <= 0) {
        finishWithError('No data received during download test.');
        return;
      }
      done();
    }
  }, 180);
}

function createRandomChunk(byteSize) {
  const buf = new Uint8Array(byteSize);
  const block = 65536;
  for (let offset = 0; offset < byteSize; offset += block) {
    const len = Math.min(block, byteSize - offset);
    if (typeof crypto !== 'undefined' && crypto.getRandomValues) {
      crypto.getRandomValues(buf.subarray(offset, offset + len));
    } else {
      for (let j = 0; j < len; j++) {
        buf[offset + j] = (Math.random() * 256) | 0;
      }
    }
  }
  return new Blob([buf]);
}

function runUploadTest(done) {
  if (testState === 5) return;
  testState = 3;
  ulSamples = [];
  let totLoaded = 0;
  let startT = nowMs();
  let graceEnded = false;
  let failedStreams = 0;
  let stopped = false;

  const estimatedDl = parseFloat(dlStatus) || 10;
  const payloadBytes = estimatedDl < 8 ? 262144 : (estimatedDl < 40 ? 524288 : 1048576);
  const uploadBlob = createRandomChunk(payloadBytes);

  const streamCount = Math.max(1, Math.min(4, Number(settings.xhr_ulMultistream) || 3));
  const maxSeconds = Math.max(4, Math.min(15, Number(settings.time_ul_max) || 8));
  const graceSeconds = Number(settings.time_ulGraceTime) || 1.2;
  const streamLoaded = new Array(streamCount).fill(0);

  function spawnStream(i) {
    if (stopped || testState !== 3) return;
    const xhr = new XMLHttpRequest();
    activeXhr[i] = xhr;
    xhr.timeout = (maxSeconds + 3) * 1000;
    streamLoaded[i] = 0;

    if (xhr.upload) {
      xhr.upload.onprogress = function (evt) {
        if (stopped || testState !== 3) return;
        const loaded = evt.loaded || 0;
        const diff = loaded - streamLoaded[i];
        if (diff > 0) {
          totLoaded += diff;
          streamLoaded[i] = loaded;
        }
      };
    }

    xhr.onload = function () {
      if (stopped || testState !== 3) return;
      if (xhr.status >= 200 && xhr.status < 400) {
        if (payloadBytes > streamLoaded[i]) {
          totLoaded += (payloadBytes - streamLoaded[i]);
        }
        streamLoaded[i] = 0;
        spawnStream(i);
      } else {
        failedStreams++;
        if (failedStreams >= streamCount * 2 && totLoaded === 0) {
          stopped = true;
          finishWithError('Upload test rejected by server (HTTP ' + xhr.status + ')');
        }
      }
    };

    xhr.onerror = xhr.ontimeout = function () {
      if (stopped || testState !== 3) return;
      failedStreams++;
      if (failedStreams >= streamCount * 2 && totLoaded === 0) {
        stopped = true;
        finishWithError('Upload stream failed. Check your connection.');
      }
    };

    try {
      xhr.open('POST', addCacheBuster(settings.url_ul), true);
      xhr.send(uploadBlob);
    } catch (_) {
      failedStreams++;
    }
  }

  for (let i = 0; i < streamCount; i++) {
    scheduleTimeout(function () {
      spawnStream(i);
    }, i * (settings.xhr_multistreamDelay || 220));
  }

  const timer = scheduleInterval(function () {
    if (stopped || testState !== 3) {
      clearInterval(timer);
      return;
    }
    const t = nowMs() - startT;
    if (!graceEnded) {
      if (t >= graceSeconds * 1000) {
        graceEnded = true;
        totLoaded = 0;
        for (let k = 0; k < streamCount; k++) streamLoaded[k] = 0;
        startT = nowMs();
      }
      return;
    }

    const elapsedSec = Math.max(0.05, t / 1000);
    const speedBps = totLoaded / elapsedSec;
    ulSamples.push(speedBps);
    ulStatus = formatSpeed(speedBps);
    ulProgress = Math.min(1, t / (maxSeconds * 1000));
    stabilityStatus = computeStabilityPercent();

    if (t >= maxSeconds * 1000) {
      stopped = true;
      clearInterval(timer);
      clearRequests();
      ulProgress = 1;
      if (totLoaded <= 0) {
        finishWithError('No upload data acknowledged by server.');
        return;
      }
      done();
    }
  }, 180);
}

function startSequence() {
  testState = 0;
  dlStatus = '';
  ulStatus = '';
  pingStatus = '';
  jitterStatus = '';
  stabilityStatus = '';
  dlProgress = 0;
  ulProgress = 0;
  pingProgress = 0;
  errorMessage = '';

  const order = (settings.test_order || 'P_D_U').split('_');
  let stepIdx = 0;

  function runNext() {
    if (testState === 5) return;
    if (stepIdx >= order.length) {
      clearRequests();
      clearAllTimers();
      stabilityStatus = computeStabilityPercent();
      testState = 4;
      self.postMessage(buildStatusPayload());
      return;
    }

    const step = order[stepIdx++];
    if (step === 'P') {
      runPingTest(runNext);
    } else if (step === 'D') {
      runDownloadTest(runNext);
    } else if (step === 'U') {
      runUploadTest(runNext);
    } else {
      runNext();
    }
  }

  runNext();
}

self.addEventListener('message', function (e) {
  const msg = String(e.data || '');
  const parts = msg.split(' ');
  const cmd = parts[0];

  if (cmd === 'status') {
    self.postMessage(buildStatusPayload());
    return;
  }

  if (cmd === 'abort') {
    clearRequests();
    clearAllTimers();
    testState = 5;
    errorMessage = '';
    self.postMessage(buildStatusPayload());
    return;
  }

  if (cmd === 'start') {
    clearRequests();
    clearAllTimers();
    if (parts.length > 1) {
      try {
        const custom = JSON.parse(msg.slice(6));
        for (const k in custom) {
          if (Object.prototype.hasOwnProperty.call(custom, k)) {
            settings[k] = custom[k];
          }
        }
      } catch (_) {}
    }
    startSequence();
  }
});
