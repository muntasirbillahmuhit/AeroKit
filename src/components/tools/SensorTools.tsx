import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  Camera,
  Compass as CompassIcon,
  Flashlight as FlashlightIcon,
  Lock,
  Mic,
  MicOff,
  Mountain,
  Play,
  RotateCcw,
  Square,
  Sun,
  Unlock,
  Vibrate,
  AlertCircle,
} from 'lucide-react';
import { toolById } from '../../data/toolRegistry';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCard, AeroChip, AeroSectionHeader, ToolScreenHeader } from '../AeroUI';

interface OrientationPermissionEvent {
  requestPermission?: () => Promise<'granted' | 'denied'>;
}

interface GenericSensorInstance {
  x?: number | null;
  y?: number | null;
  z?: number | null;
  illuminance?: number | null;
  start: () => void;
  stop: () => void;
  addEventListener: (event: string, listener: EventListener) => void;
  removeEventListener: (event: string, listener: EventListener) => void;
}

type GenericSensorCtor = new (opts?: { frequency?: number }) => GenericSensorInstance;

function cardinalDirection(deg: number): string {
  const dirs = ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW'];
  const norm = ((deg % 360) + 360) % 360;
  return dirs[Math.round(norm / 45) % 8];
}

function getOrientationPermissionFn(): (() => Promise<'granted' | 'denied'>) | null {
  if (typeof window === 'undefined' || typeof DeviceOrientationEvent === 'undefined') return null;
  const ctor = DeviceOrientationEvent as unknown as OrientationPermissionEvent;
  return typeof ctor.requestPermission === 'function' ? () => ctor.requestPermission!() : null;
}

// ---------------------------------------------------------------------------
// Compass
// ---------------------------------------------------------------------------
export function CompassTool() {
  const tool = toolById('compass');
  const [heading, setHeading] = useState<number | null>(null);
  const [targetBearing, setTargetBearing] = useState<number | null>(null);
  const [active, setActive] = useState(false);
  const [status, setStatus] = useState<'idle' | 'listening' | 'denied' | 'unsupported'>('idle');
  const [manualAngle, setManualAngle] = useState(0);

  useEffect(() => {
    if (!active) return;
    const onOrientation = (e: DeviceOrientationEvent) => {
      const webkitHeading = (e as unknown as { webkitCompassHeading?: number }).webkitCompassHeading;
      if (typeof webkitHeading === 'number' && !Number.isNaN(webkitHeading)) {
        setHeading(((webkitHeading % 360) + 360) % 360);
      } else if (typeof e.alpha === 'number' && !Number.isNaN(e.alpha)) {
        setHeading(((360 - e.alpha) % 360 + 360) % 360);
      }
    };
    window.addEventListener('deviceorientationabsolute', onOrientation as EventListener, true);
    window.addEventListener('deviceorientation', onOrientation, true);
    const timeout = window.setTimeout(() => {
      setHeading((prev) => {
        if (prev === null) setStatus('unsupported');
        return prev;
      });
    }, 1800);
    return () => {
      window.clearTimeout(timeout);
      window.removeEventListener('deviceorientationabsolute', onOrientation as EventListener, true);
      window.removeEventListener('deviceorientation', onOrientation, true);
    };
  }, [active]);

  const startCompass = async () => {
    if (typeof DeviceOrientationEvent === 'undefined') {
      setStatus('unsupported');
      return;
    }
    const req = getOrientationPermissionFn();
    if (req) {
      try {
        const res = await req();
        if (res !== 'granted') {
          setStatus('denied');
          return;
        }
      } catch {
        setStatus('denied');
        return;
      }
    }
    setStatus('listening');
    setActive(true);
  };

  const displayHeading = heading ?? manualAngle;
  const bearingDelta =
    targetBearing === null ? null : ((((targetBearing - displayHeading) % 360) + 540) % 360) - 180;

  return (
    <div className="space-y-4">
      <ToolScreenHeader tool={tool} />

      <AeroCard className="flex flex-col items-center py-6">
        <div className="relative h-64 w-64">
          <svg
            viewBox="0 0 240 240"
            className="h-full w-full transition-transform duration-100"
            style={{ transform: `rotate(${-displayHeading}deg)` }}
          >
            <circle cx="120" cy="120" r="108" fill="none" stroke="var(--aero-divider)" strokeWidth="1.5" />
            <circle cx="120" cy="120" r="96" fill="none" stroke="var(--aero-divider)" strokeWidth="1" strokeDasharray="2 4" />
            {Array.from({ length: 72 }).map((_, i) => {
              const deg = i * 5;
              const isMajor = deg % 30 === 0;
              const isMid = deg % 15 === 0;
              const rad = ((deg - 90) * Math.PI) / 180;
              const r1 = isMajor ? 88 : isMid ? 94 : 99;
              const r2 = 106;
              return (
                <line
                  key={deg}
                  x1={120 + r1 * Math.cos(rad)}
                  y1={120 + r1 * Math.sin(rad)}
                  x2={120 + r2 * Math.cos(rad)}
                  y2={120 + r2 * Math.sin(rad)}
                  stroke={deg === 0 ? 'var(--aero-accent)' : 'var(--aero-muted)'}
                  strokeWidth={isMajor ? 2 : 1}
                />
              );
            })}
            {[
              { label: 'N', deg: 0, accent: true },
              { label: 'E', deg: 90, accent: false },
              { label: 'S', deg: 180, accent: false },
              { label: 'W', deg: 270, accent: false },
            ].map((d) => {
              const rad = ((d.deg - 90) * Math.PI) / 180;
              return (
                <text
                  key={d.label}
                  x={120 + 70 * Math.cos(rad)}
                  y={120 + 70 * Math.sin(rad) + 5}
                  textAnchor="middle"
                  fill={d.accent ? 'var(--aero-accent)' : 'var(--aero-ink)'}
                  className="font-mono text-sm font-bold"
                >
                  {d.label}
                </text>
              );
            })}
            {targetBearing !== null && (
              <g transform={`rotate(${targetBearing} 120 120)`}>
                <polygon points="120,16 113,30 127,30" fill="var(--aero-ok)" />
              </g>
            )}
          </svg>
          {/* Fixed top pointer */}
          <div className="pointer-events-none absolute top-0 left-1/2 -translate-x-1/2">
            <div className="h-5 w-0.5 bg-aero-accent" />
          </div>
          <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
            <div className="font-dot text-4xl font-bold tabular-nums text-aero-ink">
              {Math.round(displayHeading)}°
            </div>
            <div className="font-mono text-xs font-semibold tracking-widest text-aero-accent">
              {cardinalDirection(displayHeading)}
            </div>
          </div>
        </div>

        <div className="mt-5 flex flex-wrap justify-center gap-2">
          {!active ? (
            <AeroButton variant="accent" onClick={startCompass}>
              <CompassIcon className="h-4 w-4" />
              Enable Compass Sensor
            </AeroButton>
          ) : (
            <AeroButton variant="secondary" onClick={() => setActive(false)}>
              <Square className="h-3.5 w-3.5" />
              Stop Sensor
            </AeroButton>
          )}
          <AeroButton
            variant="secondary"
            onClick={() =>
              setTargetBearing((prev) => (prev === null ? Math.round(displayHeading) : null))
            }
          >
            {targetBearing === null ? <Lock className="h-3.5 w-3.5" /> : <Unlock className="h-3.5 w-3.5" />}
            {targetBearing === null ? 'Lock Bearing' : `Unlock (${targetBearing}°)`}
          </AeroButton>
        </div>

        {bearingDelta !== null && (
          <div className="mt-3 font-mono text-xs text-aero-muted tabular-nums">
            Target delta: {bearingDelta > 0 ? `+${Math.round(bearingDelta)}° R` : `${Math.round(bearingDelta)}° L`}
          </div>
        )}
      </AeroCard>

      {(status === 'unsupported' || status === 'denied' || heading === null) && (
        <AeroCard className="space-y-3">
          <div className="flex items-start gap-2.5 text-xs text-aero-muted">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-aero-warn" />
            <p>
              {status === 'denied'
                ? 'Motion & orientation permission was denied. Enable it in browser settings to read live heading.'
                : status === 'unsupported'
                  ? 'No live compass sensor data detected on this device or browser. Desktop browsers usually lack a magnetometer.'
                  : 'Tap "Enable Compass Sensor" on a mobile device with a magnetometer to read live magnetic heading.'}
            </p>
          </div>
          <div className="space-y-1.5 border-t border-aero-divider pt-3">
            <div className="flex items-center justify-between font-mono text-[11px] uppercase tracking-wider text-aero-muted">
              <span>Manual Protractor Preview</span>
              <span className="tabular-nums text-aero-ink">{manualAngle}° {cardinalDirection(manualAngle)}</span>
            </div>
            <input
              type="range"
              min={0}
              max={359}
              value={manualAngle}
              onChange={(e) => setManualAngle(Number(e.target.value))}
              className="w-full accent-aero-accent"
            />
          </div>
        </AeroCard>
      )}
    </div>
  );
}

// ---------------------------------------------------------------------------
// Bubble Level
// ---------------------------------------------------------------------------
export function BubbleLevelTool() {
  const tool = toolById('bubble_level');
  const [rawPitch, setRawPitch] = useState(0);
  const [rawRoll, setRawRoll] = useState(0);
  const [zeroPitch, setZeroPitch] = useState(0);
  const [zeroRoll, setZeroRoll] = useState(0);
  const [hasData, setHasData] = useState(false);
  const [active, setActive] = useState(false);
  const [status, setStatus] = useState<'idle' | 'listening' | 'denied' | 'unsupported'>('idle');

  useEffect(() => {
    if (!active) return;
    const onOrientation = (e: DeviceOrientationEvent) => {
      if (typeof e.beta === 'number' && typeof e.gamma === 'number') {
        setRawPitch(Math.max(-90, Math.min(90, e.beta)));
        setRawRoll(Math.max(-90, Math.min(90, e.gamma)));
        setHasData(true);
        setStatus('listening');
      }
    };
    window.addEventListener('deviceorientation', onOrientation, true);
    const t = window.setTimeout(() => {
      setHasData((prev) => {
        if (!prev) setStatus('unsupported');
        return prev;
      });
    }, 1800);
    return () => {
      window.clearTimeout(t);
      window.removeEventListener('deviceorientation', onOrientation, true);
    };
  }, [active]);

  const startLevel = async () => {
    if (typeof DeviceOrientationEvent === 'undefined') {
      setStatus('unsupported');
      return;
    }
    const req = getOrientationPermissionFn();
    if (req) {
      try {
        const res = await req();
        if (res !== 'granted') {
          setStatus('denied');
          return;
        }
      } catch {
        setStatus('denied');
        return;
      }
    }
    setStatus('listening');
    setActive(true);
  };

  const pitch = rawPitch - zeroPitch;
  const roll = rawRoll - zeroRoll;
  const isLevel = Math.abs(pitch) < 1.0 && Math.abs(roll) < 1.0;

  // Map [-45, 45] deg into bubble displacement percentage
  const bubbleX = Math.max(-42, Math.min(42, (roll / 45) * 42));
  const bubbleY = Math.max(-42, Math.min(42, (pitch / 45) * 42));

  return (
    <div className="space-y-4">
      <ToolScreenHeader tool={tool} />

      <AeroCard className="flex flex-col items-center py-6">
        <div
          className={`relative h-56 w-56 rounded-full border-2 transition-colors ${
            isLevel && hasData ? 'border-aero-ok' : 'border-aero-divider'
          } bg-aero-surface-2`}
        >
          <div className="absolute inset-8 rounded-full border border-dashed border-aero-divider" />
          <div className="absolute inset-16 rounded-full border border-aero-muted/50" />
          <div className="absolute top-1/2 left-0 h-px w-full -translate-y-1/2 bg-aero-divider" />
          <div className="absolute top-0 left-1/2 h-full w-px -translate-x-1/2 bg-aero-divider" />
          <div
            className={`absolute h-10 w-10 -translate-x-1/2 -translate-y-1/2 rounded-full border-2 transition-colors ${
              isLevel && hasData
                ? 'border-aero-ok bg-aero-ok/30'
                : 'border-aero-accent bg-aero-accent/25'
            }`}
            style={{ left: `${50 + bubbleX}%`, top: `${50 + bubbleY}%` }}
          />
        </div>

        <div className="mt-5 grid w-full max-w-xs grid-cols-2 gap-3 text-center">
          <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
            <div className="font-mono text-[10px] uppercase tracking-wider text-aero-muted">Pitch (X)</div>
            <div className="mt-0.5 font-dot text-2xl font-bold tabular-nums text-aero-ink">
              {pitch.toFixed(1)}°
            </div>
          </div>
          <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
            <div className="font-mono text-[10px] uppercase tracking-wider text-aero-muted">Roll (Y)</div>
            <div className="mt-0.5 font-dot text-2xl font-bold tabular-nums text-aero-ink">
              {roll.toFixed(1)}°
            </div>
          </div>
        </div>

        <div className="mt-4 flex flex-wrap justify-center gap-2">
          {!active ? (
            <AeroButton variant="accent" onClick={startLevel}>
              <Play className="h-3.5 w-3.5" />
              Enable Tilt Sensor
            </AeroButton>
          ) : (
            <AeroButton variant="secondary" onClick={() => setActive(false)}>
              <Square className="h-3.5 w-3.5" />
              Pause
            </AeroButton>
          )}
          <AeroButton
            variant="secondary"
            onClick={() => {
              setZeroPitch(rawPitch);
              setZeroRoll(rawRoll);
            }}
          >
            Calibrate Zero
          </AeroButton>
          <AeroButton
            variant="ghost"
            onClick={() => {
              setZeroPitch(0);
              setZeroRoll(0);
            }}
          >
            <RotateCcw className="h-3.5 w-3.5" />
            Reset
          </AeroButton>
        </div>

        {(status === 'unsupported' || status === 'denied') && (
          <p className="mt-4 flex items-center gap-2 text-center text-xs text-aero-muted">
            <AlertCircle className="h-4 w-4 shrink-0 text-aero-warn" />
            {status === 'denied'
              ? 'Orientation permission denied by browser.'
              : 'Tilt sensor readings are unavailable on this device/browser.'}
          </p>
        )}
      </AeroCard>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Sound Meter
// ---------------------------------------------------------------------------
export function SoundMeterTool() {
  const tool = toolById('sound_meter');
  const [running, setRunning] = useState(false);
  const [db, setDb] = useState(0);
  const [peakDb, setPeakDb] = useState(0);
  const [avgDb, setAvgDb] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const audioCtxRef = useRef<AudioContext | null>(null);
  const rafRef = useRef<number | null>(null);
  const samplesRef = useRef<number[]>([]);

  const stop = useCallback(() => {
    if (rafRef.current) cancelAnimationFrame(rafRef.current);
    rafRef.current = null;
    streamRef.current?.getTracks().forEach((t) => t.stop());
    streamRef.current = null;
    audioCtxRef.current?.close().catch(() => {});
    audioCtxRef.current = null;
    setRunning(false);
  }, []);

  useEffect(() => stop, [stop]);

  const start = async () => {
    setError(null);
    if (!navigator.mediaDevices?.getUserMedia) {
      setError('Microphone access is unavailable in this browser.');
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const ctx = new AudioContext();
      const source = ctx.createMediaStreamSource(stream);
      const analyser = ctx.createAnalyser();
      analyser.fftSize = 256;
      source.connect(analyser);

      streamRef.current = stream;
      audioCtxRef.current = ctx;
      samplesRef.current = [];
      setRunning(true);

      const timeData = new Uint8Array(analyser.fftSize);
      const freqData = new Uint8Array(analyser.frequencyBinCount);

      const tick = () => {
        analyser.getByteTimeDomainData(timeData);
        let sumSq = 0;
        for (let i = 0; i < timeData.length; i++) {
          const norm = (timeData[i] - 128) / 128;
          sumSq += norm * norm;
        }
        const rms = Math.sqrt(sumSq / timeData.length);
        // Approximate SPL mapping (relative estimate; uncalibrated browser mic)
        const approxDb = rms > 0.0001 ? Math.max(0, Math.min(120, Math.round(20 * Math.log10(rms) + 94))) : 0;

        setDb(approxDb);
        setPeakDb((prev) => Math.max(prev, approxDb));
        samplesRef.current.push(approxDb);
        if (samplesRef.current.length > 60) samplesRef.current.shift();
        const avg = samplesRef.current.reduce((a, b) => a + b, 0) / samplesRef.current.length;
        setAvgDb(Math.round(avg));

        const canvas = canvasRef.current;
        if (canvas) {
          const c = canvas.getContext('2d');
          if (c) {
            analyser.getByteFrequencyData(freqData);
            c.clearRect(0, 0, canvas.width, canvas.height);
            const bars = 36;
            const barW = canvas.width / bars;
            const isDark = document.documentElement.classList.contains('dark');
            for (let i = 0; i < bars; i++) {
              const v = freqData[Math.floor((i * freqData.length) / bars)] / 255;
              const h = Math.max(3, v * canvas.height);
              c.fillStyle = v > 0.72 ? '#D71920' : isDark ? '#929292' : '#111111';
              c.fillRect(i * barW + 1, canvas.height - h, barW - 2, h);
            }
          }
        }
        rafRef.current = requestAnimationFrame(tick);
      };
      rafRef.current = requestAnimationFrame(tick);
    } catch {
      setError('Microphone permission was denied or no microphone was found.');
    }
  };

  const levelLabel =
    db < 35 ? 'Quiet room' : db < 55 ? 'Moderate' : db < 75 ? 'Loud' : db < 90 ? 'Very loud' : 'Extreme';

  return (
    <div className="space-y-4">
      <ToolScreenHeader tool={tool} />

      <AeroCard className="space-y-4">
        <div className="flex flex-col items-center py-2">
          <div className="font-dot text-6xl font-bold tabular-nums text-aero-ink">
            {db}
            <span className="ml-1 font-mono text-lg text-aero-muted">dB</span>
          </div>
          <div className="mt-1 font-mono text-xs uppercase tracking-widest text-aero-muted">
            {running ? levelLabel : 'Ready to measure'}
          </div>
        </div>

        <canvas
          ref={canvasRef}
          width={520}
          height={100}
          className="h-24 w-full rounded-xl border border-aero-divider bg-aero-surface-2"
        />

        <div className="grid grid-cols-3 gap-3 text-center">
          <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-2.5">
            <div className="font-mono text-[10px] uppercase text-aero-muted">Current</div>
            <div className="font-mono text-lg font-bold tabular-nums text-aero-ink">{db} dB</div>
          </div>
          <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-2.5">
            <div className="font-mono text-[10px] uppercase text-aero-muted">Average</div>
            <div className="font-mono text-lg font-bold tabular-nums text-aero-ink">{avgDb} dB</div>
          </div>
          <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-2.5">
            <div className="font-mono text-[10px] uppercase text-aero-muted">Peak</div>
            <div className="font-mono text-lg font-bold tabular-nums text-aero-accent">{peakDb} dB</div>
          </div>
        </div>

        <div className="flex flex-wrap justify-center gap-2">
          {!running ? (
            <AeroButton variant="accent" onClick={start}>
              <Mic className="h-4 w-4" />
              Start Sound Meter
            </AeroButton>
          ) : (
            <AeroButton variant="secondary" onClick={stop}>
              <MicOff className="h-4 w-4" />
              Stop
            </AeroButton>
          )}
          <AeroButton
            variant="ghost"
            onClick={() => {
              setPeakDb(0);
              setAvgDb(0);
              samplesRef.current = [];
            }}
          >
            <RotateCcw className="h-3.5 w-3.5" />
            Reset Peak
          </AeroButton>
        </div>

        {error && (
          <p className="flex items-center gap-2 text-xs text-aero-accent">
            <AlertCircle className="h-4 w-4 shrink-0" />
            {error}
          </p>
        )}
        <p className="text-center text-[11px] text-aero-muted">
          Readings are uncalibrated relative estimates derived from your browser microphone stream.
        </p>
      </AeroCard>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Light Meter
// ---------------------------------------------------------------------------
export function LightMeterTool() {
  const tool = toolById('light_meter');
  const [lux, setLux] = useState<number | null>(null);
  const [peakLux, setPeakLux] = useState(0);
  const [mode, setMode] = useState<'idle' | 'sensor' | 'camera' | 'unsupported'>('idle');
  const [error, setError] = useState<string | null>(null);
  const sensorRef = useRef<GenericSensorInstance | null>(null);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const timerRef = useRef<number | null>(null);

  const stopAll = useCallback(() => {
    try {
      sensorRef.current?.stop();
    } catch {
      // ignore
    }
    sensorRef.current = null;
    if (timerRef.current) window.clearInterval(timerRef.current);
    timerRef.current = null;
    streamRef.current?.getTracks().forEach((t) => t.stop());
    streamRef.current = null;
    setMode('idle');
  }, []);

  useEffect(() => stopAll, [stopAll]);

  const startSensor = () => {
    setError(null);
    const Ctor = (window as unknown as { AmbientLightSensor?: GenericSensorCtor }).AmbientLightSensor;
    if (!Ctor) {
      setMode('unsupported');
      setError('AmbientLightSensor API is not supported in this browser. Try camera luminance estimate below.');
      return;
    }
    try {
      const sensor = new Ctor({ frequency: 4 });
      sensor.addEventListener('reading', () => {
        if (typeof sensor.illuminance === 'number') {
          const v = Math.round(sensor.illuminance);
          setLux(v);
          setPeakLux((p) => Math.max(p, v));
        }
      });
      sensor.addEventListener('error', () => {
        setError('Ambient light sensor permission denied or unavailable on this hardware.');
        setMode('unsupported');
      });
      sensor.start();
      sensorRef.current = sensor;
      setMode('sensor');
    } catch {
      setMode('unsupported');
      setError('Could not initialize AmbientLightSensor on this device.');
    }
  };

  const startCameraEstimate = async () => {
    setError(null);
    if (!navigator.mediaDevices?.getUserMedia) {
      setError('Camera API is unavailable in this browser.');
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
      streamRef.current = stream;
      if (videoRef.current) {
        videoRef.current.srcObject = stream;
        await videoRef.current.play();
      }
      setMode('camera');
      const canvas = document.createElement('canvas');
      canvas.width = 64;
      canvas.height = 48;
      const ctx = canvas.getContext('2d');
      timerRef.current = window.setInterval(() => {
        if (!videoRef.current || !ctx) return;
        ctx.drawImage(videoRef.current, 0, 0, 64, 48);
        const data = ctx.getImageData(0, 0, 64, 48).data;
        let sum = 0;
        for (let i = 0; i < data.length; i += 4) {
          sum += 0.2126 * data[i] + 0.7152 * data[i + 1] + 0.0722 * data[i + 2];
        }
        const avgLuma = sum / (64 * 48);
        // Rough visual estimate (0-1000+ relative scale)
        const est = Math.round(Math.pow(avgLuma / 255, 2) * 1200);
        setLux(est);
        setPeakLux((p) => Math.max(p, est));
      }, 250);
    } catch {
      setError('Camera permission denied or no camera available.');
    }
  };

  const label =
    lux === null
      ? 'Inactive'
      : lux < 15
        ? 'Dark'
        : lux < 100
          ? 'Dim indoor'
          : lux < 500
            ? 'Indoor lighting'
            : 'Bright / Daylight';

  return (
    <div className="space-y-4">
      <ToolScreenHeader tool={tool} />

      <AeroCard className="space-y-4 text-center">
        <div className="py-4">
          <Sun className="mx-auto mb-2 h-7 w-7 text-aero-accent" strokeWidth={1.6} />
          <div className="font-dot text-5xl font-bold tabular-nums text-aero-ink">
            {lux ?? '—'}
            <span className="ml-1.5 font-mono text-base text-aero-muted">
              {mode === 'camera' ? 'est lx' : 'lx'}
            </span>
          </div>
          <div className="mt-1 font-mono text-xs uppercase tracking-widest text-aero-muted">{label}</div>
          {peakLux > 0 && (
            <div className="mt-2 font-mono text-xs text-aero-muted tabular-nums">
              Peak: {peakLux} {mode === 'camera' ? 'est lx' : 'lx'}
            </div>
          )}
        </div>

        <video ref={videoRef} playsInline muted className={mode === 'camera' ? 'mx-auto h-36 rounded-xl border border-aero-divider object-cover' : 'hidden'} />

        <div className="flex flex-wrap justify-center gap-2">
          {mode === 'sensor' || mode === 'camera' ? (
            <AeroButton variant="secondary" onClick={stopAll}>
              <Square className="h-3.5 w-3.5" />
              Stop Meter
            </AeroButton>
          ) : (
            <>
              <AeroButton variant="accent" onClick={startSensor}>
                <Sun className="h-4 w-4" />
                Use Light Sensor
              </AeroButton>
              <AeroButton variant="secondary" onClick={startCameraEstimate}>
                <Camera className="h-4 w-4" />
                Camera Estimate
              </AeroButton>
            </>
          )}
        </div>

        {error && (
          <p className="flex items-start justify-center gap-2 text-xs text-aero-muted">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-aero-warn" />
            <span>{error}</span>
          </p>
        )}
      </AeroCard>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Magnetometer
// ---------------------------------------------------------------------------
export function MagnetometerTool() {
  const tool = toolById('magnetometer');
  const [vec, setVec] = useState<{ x: number; y: number; z: number } | null>(null);
  const [peak, setPeak] = useState(0);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const sensorRef = useRef<GenericSensorInstance | null>(null);

  const stop = useCallback(() => {
    try {
      sensorRef.current?.stop();
    } catch {
      // ignore
    }
    sensorRef.current = null;
    setRunning(false);
  }, []);

  useEffect(() => stop, [stop]);

  const start = () => {
    setError(null);
    const Ctor = (window as unknown as { Magnetometer?: GenericSensorCtor }).Magnetometer;
    if (!Ctor) {
      setError(
        'The Generic Sensor Magnetometer API is not supported by this browser (most desktop browsers and iOS Safari block raw magnetic field access).',
      );
      return;
    }
    try {
      const sensor = new Ctor({ frequency: 10 });
      sensor.addEventListener('reading', () => {
        const x = Number(sensor.x ?? 0);
        const y = Number(sensor.y ?? 0);
        const z = Number(sensor.z ?? 0);
        const mag = Math.sqrt(x * x + y * y + z * z);
        setVec({ x, y, z });
        setPeak((p) => Math.max(p, mag));
      });
      sensor.addEventListener('error', () => {
        setError('Magnetometer access denied or no magnetic sensor present on this device.');
        stop();
      });
      sensor.start();
      sensorRef.current = sensor;
      setRunning(true);
    } catch {
      setError('Unable to start magnetometer sensor in this browser context.');
    }
  };

  const magnitude = vec ? Math.sqrt(vec.x ** 2 + vec.y ** 2 + vec.z ** 2) : null;

  return (
    <div className="space-y-4">
      <ToolScreenHeader tool={tool} />

      <AeroCard className="space-y-4 text-center">
        <div className="py-3">
          <div className="font-dot text-5xl font-bold tabular-nums text-aero-ink">
            {magnitude !== null ? magnitude.toFixed(1) : '—'}
            <span className="ml-1.5 font-mono text-base text-aero-muted">µT</span>
          </div>
          <div className="mt-1 font-mono text-xs uppercase tracking-widest text-aero-muted">
            {running ? 'Total Field Magnitude' : 'Magnetometer Standby'}
          </div>
          {peak > 0 && (
            <div className="mt-1.5 font-mono text-xs text-aero-accent tabular-nums">
              Peak: {peak.toFixed(1)} µT
            </div>
          )}
        </div>

        <div className="grid grid-cols-3 gap-3">
          {(['x', 'y', 'z'] as const).map((axis) => (
            <div key={axis} className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
              <div className="font-mono text-[10px] uppercase text-aero-muted">{axis}-axis</div>
              <div className="mt-0.5 font-mono text-base font-bold tabular-nums text-aero-ink">
                {vec ? `${vec[axis].toFixed(1)}` : '—'}
              </div>
            </div>
          ))}
        </div>

        <div className="flex justify-center gap-2">
          {!running ? (
            <AeroButton variant="accent" onClick={start}>
              <Play className="h-3.5 w-3.5" />
              Start Magnetometer
            </AeroButton>
          ) : (
            <AeroButton variant="secondary" onClick={stop}>
              <Square className="h-3.5 w-3.5" />
              Stop
            </AeroButton>
          )}
        </div>

        {error && (
          <div className="flex items-start gap-2 rounded-xl border border-aero-divider bg-aero-surface-2 p-3 text-left text-xs text-aero-muted">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-aero-warn" />
            <span>{error}</span>
          </div>
        )}
      </AeroCard>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Altimeter
// ---------------------------------------------------------------------------
export function AltimeterTool() {
  const tool = toolById('altimeter');
  const [unit, setUnit] = useState<'m' | 'ft'>('m');
  const [altitudeM, setAltitudeM] = useState<number | null>(null);
  const [accuracyM, setAccuracyM] = useState<number | null>(null);
  const [coords, setCoords] = useState<{ lat: number; lon: number } | null>(null);
  const [tracking, setTracking] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const watchRef = useRef<number | null>(null);

  const stop = useCallback(() => {
    if (watchRef.current !== null) {
      navigator.geolocation.clearWatch(watchRef.current);
      watchRef.current = null;
    }
    setTracking(false);
  }, []);

  useEffect(() => stop, [stop]);

  const start = () => {
    setError(null);
    if (!navigator.geolocation) {
      setError('Geolocation is not supported in this browser.');
      return;
    }
    setTracking(true);
    watchRef.current = navigator.geolocation.watchPosition(
      (pos) => {
        setCoords({ lat: pos.coords.latitude, lon: pos.coords.longitude });
        setAccuracyM(pos.coords.altitudeAccuracy ?? pos.coords.accuracy ?? null);
        if (typeof pos.coords.altitude === 'number') {
          setAltitudeM(pos.coords.altitude);
        } else {
          setAltitudeM(null);
          setError('GPS position acquired, but your device/browser did not return altitude data.');
        }
      },
      (err) => {
        setError(err.message || 'Unable to acquire location.');
        stop();
      },
      { enableHighAccuracy: true, timeout: 12000, maximumAge: 0 },
    );
  };

  const displayAlt =
    altitudeM === null ? '—' : unit === 'm' ? altitudeM.toFixed(1) : (altitudeM * 3.28084).toFixed(0);
  const pressureHpa =
    altitudeM === null ? null : 1013.25 * Math.pow(1 - 2.25577e-5 * altitudeM, 5.25588);

  return (
    <div className="space-y-4">
      <ToolScreenHeader
        tool={tool}
        extra={
          <div className="flex gap-1">
            <AeroChip label="m" selected={unit === 'm'} onClick={() => setUnit('m')} />
            <AeroChip label="ft" selected={unit === 'ft'} onClick={() => setUnit('ft')} />
          </div>
        }
      />

      <AeroCard className="space-y-4 text-center">
        <div className="py-3">
          <Mountain className="mx-auto mb-2 h-7 w-7 text-aero-accent" strokeWidth={1.6} />
          <div className="font-dot text-5xl font-bold tabular-nums text-aero-ink">
            {displayAlt}
            <span className="ml-1.5 font-mono text-base text-aero-muted">{unit}</span>
          </div>
          <div className="mt-1 font-mono text-xs uppercase tracking-widest text-aero-muted">
            {tracking ? 'GPS Elevation Tracking' : 'Altimeter Ready'}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
          <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
            <div className="font-mono text-[10px] uppercase text-aero-muted">Est. Pressure</div>
            <div className="mt-0.5 font-mono text-base font-bold tabular-nums text-aero-ink">
              {pressureHpa ? `${pressureHpa.toFixed(1)} hPa` : '—'}
            </div>
          </div>
          <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
            <div className="font-mono text-[10px] uppercase text-aero-muted">Accuracy</div>
            <div className="mt-0.5 font-mono text-base font-bold tabular-nums text-aero-ink">
              {accuracyM !== null ? `±${Math.round(accuracyM)} m` : '—'}
            </div>
          </div>
          <div className="col-span-2 rounded-xl border border-aero-divider bg-aero-surface-2 p-3 sm:col-span-1">
            <div className="font-mono text-[10px] uppercase text-aero-muted">Coordinates</div>
            <div className="mt-0.5 font-mono text-xs font-semibold tabular-nums text-aero-ink">
              {coords ? `${coords.lat.toFixed(4)}, ${coords.lon.toFixed(4)}` : '—'}
            </div>
          </div>
        </div>

        <div className="flex justify-center gap-2">
          {!tracking ? (
            <AeroButton variant="accent" onClick={start}>
              <Play className="h-3.5 w-3.5" />
              Read GPS Elevation
            </AeroButton>
          ) : (
            <AeroButton variant="secondary" onClick={stop}>
              <Square className="h-3.5 w-3.5" />
              Stop Tracking
            </AeroButton>
          )}
        </div>

        {error && (
          <p className="flex items-start justify-center gap-2 text-xs text-aero-muted">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-aero-warn" />
            <span>{error}</span>
          </p>
        )}
        <p className="text-[11px] text-aero-muted">
          Browsers do not expose raw barometer hardware; atmospheric pressure is estimated from GPS altitude using the standard atmosphere formula.
        </p>
      </AeroCard>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Flashlight
// ---------------------------------------------------------------------------
export function FlashlightTool() {
  const tool = toolById('flashlight');
  const { haptic } = useAero();
  const [on, setOn] = useState(false);
  const [mode, setMode] = useState<'solid' | 'strobe' | 'sos'>('solid');
  const [color, setColor] = useState<'white' | 'red'>('white');
  const [strobeHz, setStrobeHz] = useState(4);
  const [fullscreenOpen, setFullscreenOpen] = useState(false);
  const [lit, setLit] = useState(false);
  const [torchSupported, setTorchSupported] = useState<boolean | null>(null);
  const streamRef = useRef<MediaStream | null>(null);

  const releaseTorch = useCallback(() => {
    streamRef.current?.getTracks().forEach((t) => t.stop());
    streamRef.current = null;
  }, []);

  const applyHardwareTorch = useCallback(async (enabled: boolean) => {
    if (!navigator.mediaDevices?.getUserMedia) {
      setTorchSupported(false);
      return;
    }
    try {
      if (!enabled) {
        if (streamRef.current) {
          const track = streamRef.current.getVideoTracks()[0];
          await track.applyConstraints({ advanced: [{ torch: false } as MediaTrackConstraintSet] });
        }
        releaseTorch();
        return;
      }
      if (!streamRef.current) {
        const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
        const track = stream.getVideoTracks()[0];
        const caps = (track.getCapabilities?.() ?? {}) as { torch?: boolean };
        if (!caps.torch) {
          stream.getTracks().forEach((t) => t.stop());
          setTorchSupported(false);
          return;
        }
        streamRef.current = stream;
        setTorchSupported(true);
      }
      const track = streamRef.current.getVideoTracks()[0];
      await track.applyConstraints({ advanced: [{ torch: true } as MediaTrackConstraintSet] });
    } catch {
      setTorchSupported(false);
    }
  }, [releaseTorch]);

  useEffect(() => {
    if (!on) {
      setLit(false);
      applyHardwareTorch(false).catch(() => {});
      return;
    }
    haptic(20);
    if (mode === 'solid') {
      setLit(true);
      applyHardwareTorch(true).catch(() => {});
      return;
    }
    if (mode === 'strobe') {
      let state = true;
      setLit(true);
      const id = window.setInterval(() => {
        state = !state;
        setLit(state);
      }, Math.max(60, Math.round(500 / strobeHz)));
      return () => window.clearInterval(id);
    }
    // SOS pattern: ... --- ...
    const sequence = [
      { on: true, ms: 200 }, { on: false, ms: 160 },
      { on: true, ms: 200 }, { on: false, ms: 160 },
      { on: true, ms: 200 }, { on: false, ms: 360 },
      { on: true, ms: 550 }, { on: false, ms: 160 },
      { on: true, ms: 550 }, { on: false, ms: 160 },
      { on: true, ms: 550 }, { on: false, ms: 360 },
      { on: true, ms: 200 }, { on: false, ms: 160 },
      { on: true, ms: 200 }, { on: false, ms: 160 },
      { on: true, ms: 200 }, { on: false, ms: 900 },
    ];
    let idx = 0;
    let timer = 0;
    const step = () => {
      const s = sequence[idx];
      setLit(s.on);
      idx = (idx + 1) % sequence.length;
      timer = window.setTimeout(step, s.ms);
    };
    step();
    return () => window.clearTimeout(timer);
  }, [on, mode, strobeHz, applyHardwareTorch, haptic]);

  useEffect(() => releaseTorch, [releaseTorch]);

  return (
    <div className="space-y-4">
      <ToolScreenHeader tool={tool} />

      <AeroCard className="flex flex-col items-center space-y-5 py-7">
        <button
          type="button"
          onClick={() => setOn((v) => !v)}
          className={`flex h-36 w-36 flex-col items-center justify-center rounded-full border-2 transition-colors ${
            on
              ? 'border-aero-accent bg-aero-accent text-white'
              : 'border-aero-divider bg-aero-surface-2 text-aero-ink hover:border-aero-accent/60'
          }`}
        >
          <FlashlightIcon className="h-10 w-10" strokeWidth={1.6} />
          <span className="mt-2 font-mono text-xs font-semibold uppercase tracking-widest">
            {on ? 'ON' : 'OFF'}
          </span>
        </button>

        <div className="flex flex-wrap justify-center gap-2">
          <AeroChip label="Solid" selected={mode === 'solid'} onClick={() => setMode('solid')} />
          <AeroChip label="Strobe" selected={mode === 'strobe'} onClick={() => setMode('strobe')} />
          <AeroChip label="SOS" selected={mode === 'sos'} onClick={() => setMode('sos')} />
        </div>

        <div className="flex flex-wrap justify-center gap-2">
          <AeroChip label="White Screen" selected={color === 'white'} onClick={() => setColor('white')} />
          <AeroChip label="Red Night" selected={color === 'red'} onClick={() => setColor('red')} />
        </div>

        {mode === 'strobe' && (
          <div className="w-full max-w-xs space-y-1">
            <div className="flex justify-between font-mono text-[11px] uppercase text-aero-muted">
              <span>Strobe Rate</span>
              <span className="tabular-nums text-aero-ink">{strobeHz} Hz</span>
            </div>
            <input
              type="range"
              min={1}
              max={10}
              value={strobeHz}
              onChange={(e) => setStrobeHz(Number(e.target.value))}
              className="w-full accent-aero-accent"
            />
          </div>
        )}

        <AeroButton
          variant="secondary"
          onClick={() => {
            setOn(true);
            setFullscreenOpen(true);
          }}
        >
          Open Screen Light Panel
        </AeroButton>

        {torchSupported === false && (
          <p className="max-w-sm text-center text-xs text-aero-muted">
            Hardware camera torch is unavailable on this browser/device. Use the Screen Light Panel above for full-brightness illumination.
          </p>
        )}
      </AeroCard>

      {fullscreenOpen && (
        <button
          type="button"
          onClick={() => setFullscreenOpen(false)}
          className={`fixed inset-0 z-50 flex flex-col items-center justify-end pb-12 transition-colors ${
            lit
              ? color === 'red'
                ? 'bg-[#D71920]'
                : 'bg-white'
              : 'bg-black'
          }`}
        >
          <span
            className={`rounded-xl border px-4 py-2 font-mono text-xs uppercase tracking-widest ${
              lit && color === 'white'
                ? 'border-black/20 bg-black/10 text-black'
                : 'border-white/30 bg-black/40 text-white'
            }`}
          >
            Tap anywhere to close
          </span>
        </button>
      )}
    </div>
  );
}

// ---------------------------------------------------------------------------
// Vibration Meter / Haptic Tester
// ---------------------------------------------------------------------------
export function VibrationMeterTool() {
  const tool = toolById('haptic_tester');
  const { showToast } = useAero();
  const [running, setRunning] = useState(false);
  const [mag, setMag] = useState(0);
  const [peak, setPeak] = useState(0);
  const [history, setHistory] = useState<number[]>([]);
  const [motionStatus, setMotionStatus] = useState<'idle' | 'active' | 'unsupported'>('idle');
  const canVibrate = typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function';

  useEffect(() => {
    if (!running) return;
    let received = false;
    const onMotion = (e: DeviceMotionEvent) => {
      const a = e.acceleration ?? e.accelerationIncludingGravity;
      if (!a) return;
      received = true;
      setMotionStatus('active');
      const x = a.x ?? 0;
      const y = a.y ?? 0;
      const z = a.z ?? 0;
      const raw = Math.sqrt(x * x + y * y + z * z);
      const val = e.acceleration ? raw : Math.abs(raw - 9.81);
      setMag(val);
      setPeak((p) => Math.max(p, val));
      setHistory((prev) => [...prev.slice(-39), val]);
    };
    window.addEventListener('devicemotion', onMotion, true);
    const t = window.setTimeout(() => {
      if (!received) setMotionStatus('unsupported');
    }, 1800);
    return () => {
      window.clearTimeout(t);
      window.removeEventListener('devicemotion', onMotion, true);
    };
  }, [running]);

  const fire = (label: string, pattern: number | number[]) => {
    if (!canVibrate) {
      showToast('Vibration API is not supported on this device/browser', 'error');
      return;
    }
    navigator.vibrate(pattern);
    showToast(`Triggered: ${label}`, 'ok');
  };

  const maxH = Math.max(1, peak, ...history);

  return (
    <div className="space-y-4">
      <ToolScreenHeader tool={tool} />

      <AeroCard className="space-y-4">
        <AeroSectionHeader title="Haptic Pattern Tester" />
        <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
          {[
            { label: 'Click', pattern: 15 },
            { label: 'Double', pattern: [20, 60, 20] },
            { label: 'Pulse', pattern: [80, 40, 80, 40, 80] },
            { label: 'SOS', pattern: [80, 60, 80, 60, 80, 140, 220, 60, 220, 60, 220] },
          ].map((p) => (
            <AeroButton key={p.label} variant="secondary" onClick={() => fire(p.label, p.pattern)}>
              <Vibrate className="h-3.5 w-3.5" />
              {p.label}
            </AeroButton>
          ))}
        </div>
        {!canVibrate && (
          <p className="text-xs text-aero-muted">
            Web Vibration API is not exposed by this browser (common on desktop browsers and iOS Safari).
          </p>
        )}
      </AeroCard>

      <AeroCard className="space-y-4">
        <AeroSectionHeader title="Vibration Meter (Accelerometer)" />
        <div className="grid grid-cols-2 gap-3 text-center">
          <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
            <div className="font-mono text-[10px] uppercase text-aero-muted">Magnitude</div>
            <div className="font-dot text-3xl font-bold tabular-nums text-aero-ink">
              {mag.toFixed(2)} <span className="font-mono text-xs text-aero-muted">m/s²</span>
            </div>
          </div>
          <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
            <div className="font-mono text-[10px] uppercase text-aero-muted">Peak</div>
            <div className="font-dot text-3xl font-bold tabular-nums text-aero-accent">
              {peak.toFixed(2)} <span className="font-mono text-xs text-aero-muted">m/s²</span>
            </div>
          </div>
        </div>

        <div className="flex h-24 items-end gap-1 rounded-xl border border-aero-divider bg-aero-surface-2 p-2">
          {Array.from({ length: 40 }).map((_, i) => {
            const v = history[i] ?? 0;
            const pct = Math.min(100, (v / maxH) * 100);
            return (
              <div
                key={i}
                className="flex-1 rounded-sm bg-aero-accent/80 transition-all"
                style={{ height: `${Math.max(3, pct)}%` }}
              />
            );
          })}
        </div>

        <div className="flex flex-wrap gap-2">
          {!running ? (
            <AeroButton variant="accent" onClick={() => setRunning(true)}>
              <Play className="h-3.5 w-3.5" />
              Start Motion Sensor
            </AeroButton>
          ) : (
            <AeroButton variant="secondary" onClick={() => setRunning(false)}>
              <Square className="h-3.5 w-3.5" />
              Pause
            </AeroButton>
          )}
          <AeroButton
            variant="ghost"
            onClick={() => {
              setPeak(0);
              setHistory([]);
              setMag(0);
            }}
          >
            <RotateCcw className="h-3.5 w-3.5" />
            Reset
          </AeroButton>
        </div>

        {motionStatus === 'unsupported' && (
          <p className="text-xs text-aero-muted">
            No accelerometer events received. Try this meter on a mobile device that supports DeviceMotion.
          </p>
        )}
      </AeroCard>
    </div>
  );
}
