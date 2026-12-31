/**
 * dB Meter – Sound Level (Web Edition)
 * Local-only Web Audio API acoustic analysis engine.
 * All audio frames stay strictly in volatile browser RAM — nothing is recorded or uploaded.
 */

export const NOISE_CATEGORIES = [
  {
    max: 35,
    short: 'VERY QUIET',
    title: 'Very Quiet',
    range: '0 – 35 dB',
    color: '#00d9ec',
    desc: 'Comparable to a quiet library, whisper, or calm bedroom at night.',
    advice: 'Ideal environment for deep focus, rest, and sleep.'
  },
  {
    max: 50,
    short: 'QUIET',
    title: 'Quiet',
    range: '35 – 50 dB',
    color: '#14b8ad',
    desc: 'Comparable to light rainfall, a soft hum, or a peaceful residential room.',
    advice: 'Comfortable acoustic level for extended periods.'
  },
  {
    max: 65,
    short: 'MODERATE',
    title: 'Moderate',
    range: '50 – 65 dB',
    color: '#2ed573',
    desc: 'Comparable to normal indoor conversation or light background office noise.',
    advice: 'Safe for everyday listening and work.'
  },
  {
    max: 75,
    short: 'NORMAL',
    title: 'Normal Busy',
    range: '65 – 75 dB',
    color: '#eab308',
    desc: 'Comparable to a busy café, television, or distant city street traffic.',
    advice: 'Generally safe, though long exposure may cause mild fatigue.'
  },
  {
    max: 85,
    short: 'LOUD',
    title: 'Loud',
    range: '75 – 85 dB',
    color: '#f97316',
    desc: 'Comparable to heavy urban traffic, a blender, or a noisy transit station.',
    advice: 'Consider quiet breaks if exposed for several continuous hours.'
  },
  {
    max: 100,
    short: 'VERY LOUD',
    title: 'Very Loud',
    range: '85 – 100 dB',
    color: '#ff5a5f',
    desc: 'Comparable to a subway train, power tools, or a loud live event.',
    advice: 'Prolonged exposure risks hearing strain; use hearing protection if needed.'
  },
  {
    max: Infinity,
    short: 'DANGEROUS',
    title: 'Dangerous',
    range: '100+ dB',
    color: '#ff2e4c',
    desc: 'Comparable to a siren, chainsaw, or front-row concert speakers.',
    advice: 'Reduce exposure immediately or wear rated hearing protection.'
  }
];

export function categorizeDb(db) {
  if (!Number.isFinite(db)) return null;
  for (const cat of NOISE_CATEGORIES) {
    if (db < cat.max) return cat;
  }
  return NOISE_CATEGORIES[NOISE_CATEGORIES.length - 1];
}

/**
 * Neutralize spreadsheet formula injection when exporting CSV cells.
 */
export function csvSafeCell(value) {
  const s = String(value ?? '');
  const trimmed = s.replace(/\r?\n/g, ' ');
  const neutralized = /^[=+\-@\t\r]/.test(trimmed) ? `'${trimmed}` : trimmed;
  return `"${neutralized.replace(/"/g, '""')}"`;
}

export function buildSessionsCsv(sessions) {
  const header = ['Timestamp', 'Duration (s)', 'Weighting', 'Speed', 'Calibration (dB)', 'Min (dB)', 'Avg (dB)', 'Max (dB)', 'LAeq (dB)'];
  const rows = [header.map(csvSafeCell).join(',')];
  for (const s of sessions) {
    rows.push([
      s.timestamp,
      s.durationSec.toFixed(1),
      s.weighting,
      s.speed,
      s.calibrationOffset.toFixed(1),
      s.minDb.toFixed(1),
      s.avgDb.toFixed(1),
      s.maxDb.toFixed(1),
      s.leqDb.toFixed(1)
    ].map(csvSafeCell).join(','));
  }
  return rows.join('\r\n');
}

/**
 * IEC 61672-1 A-weighting magnitude offset (in dB) at frequency f (Hz).
 */
export function aWeightingDb(freqHz) {
  if (freqHz <= 0) return -120;
  const f2 = freqHz * freqHz;
  const c1 = 12194 * 12194;
  const c2 = 20.6 * 20.6;
  const c3 = 107.7 * 107.7;
  const c4 = 737.9 * 737.9;
  const num = c1 * f2 * f2;
  const den = (f2 + c2) * Math.sqrt((f2 + c3) * (f2 + c4)) * (f2 + c1);
  if (den <= 0) return -120;
  const ra = num / den;
  return 20 * Math.log10(Math.max(ra, 1e-12)) + 2.0;
}

const REFERENCE_SPL_OFFSET = 94.0;
const TRACE_LIMIT = 140;

export class AudioEngine {
  constructor() {
    this.ctx = null;
    this.stream = null;
    this.source = null;
    this.analyser = null;
    this.running = false;

    this.fftSize = 2048;
    this.timeWeighting = 'fast'; // 'fast' (125 ms) | 'slow' (1000 ms)
    this.frequencyWeighting = 'Z'; // 'Z' (flat) | 'A' (IEC A-weighted)
    this.calibrationOffset = 0;

    this.timeBuf = new Float32Array(this.fftSize);
    this.freqBuf = new Float32Array(this.fftSize / 2);
    this.aWeightTable = new Float32Array(this.fftSize / 2);

    this.resetStats();
  }

  setFftSize(size) {
    const valid = [1024, 2048, 4096].includes(size) ? size : 2048;
    this.fftSize = valid;
    if (this.analyser) {
      this.analyser.fftSize = valid;
      this.timeBuf = new Float32Array(this.analyser.fftSize);
      this.freqBuf = new Float32Array(this.analyser.frequencyBinCount);
      this.#rebuildAWeightTable();
    }
  }

  setTimeWeighting(mode) {
    this.timeWeighting = mode === 'slow' ? 'slow' : 'fast';
  }

  setFrequencyWeighting(mode) {
    this.frequencyWeighting = mode === 'A' ? 'A' : 'Z';
  }

  setCalibrationOffset(offsetDb) {
    const n = Number(offsetDb);
    this.calibrationOffset = Number.isFinite(n) ? Math.max(-30, Math.min(30, n)) : 0;
  }

  #rebuildAWeightTable() {
    if (!this.ctx || !this.analyser) return;
    const binCount = this.analyser.frequencyBinCount;
    const nyquist = this.ctx.sampleRate / 2;
    this.aWeightTable = new Float32Array(binCount);
    for (let i = 0; i < binCount; i++) {
      const freq = (i / Math.max(1, binCount - 1)) * nyquist;
      this.aWeightTable[i] = i === 0 ? -120 : aWeightingDb(freq);
    }
  }

  resetStats() {
    this.weightedDb = null;
    this.lastInstantDb = null;
    this.minDb = Infinity;
    this.maxDb = -Infinity;
    this.sumDb = 0;
    this.energySum = 0;
    this.sampleCount = 0;
    this.elapsedSec = 0;
    this.lastTickMs = 0;
    this.trace = [];
    this.lastSpectrum = null;
    this.lastPeakHz = null;
    this.lastPeakDb = null;
    this.lastBands = { bass: null, mid: null, treble: null };
  }

  async start() {
    if (this.running) return;
    if (!navigator.mediaDevices || typeof navigator.mediaDevices.getUserMedia !== 'function') {
      throw new Error('Microphone API is unavailable in this browser. Open via HTTPS or localhost.');
    }

    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    if (!AudioCtx) {
      throw new Error('Web Audio API is not supported by this browser.');
    }

    const stream = await navigator.mediaDevices.getUserMedia({
      audio: {
        echoCancellation: false,
        noiseSuppression: false,
        autoGainControl: false
      }
    });

    const ctx = new AudioCtx();
    if (ctx.state === 'suspended') {
      await ctx.resume();
    }

    const source = ctx.createMediaStreamSource(stream);
    const analyser = ctx.createAnalyser();
    analyser.fftSize = this.fftSize;
    analyser.smoothingTimeConstant = 0.0; // We apply explicit IEC 61672-1 time weighting ourselves.
    analyser.minDecibels = -110;
    analyser.maxDecibels = 0;

    source.connect(analyser);

    this.ctx = ctx;
    this.stream = stream;
    this.source = source;
    this.analyser = analyser;
    this.timeBuf = new Float32Array(analyser.fftSize);
    this.freqBuf = new Float32Array(analyser.frequencyBinCount);
    this.#rebuildAWeightTable();

    this.running = true;
    this.lastTickMs = performance.now();
  }

  stop() {
    this.running = false;
    if (this.source) {
      try { this.source.disconnect(); } catch (_) {}
      this.source = null;
    }
    if (this.stream) {
      for (const track of this.stream.getTracks()) {
        try { track.stop(); } catch (_) {}
      }
      this.stream = null;
    }
    if (this.ctx) {
      try { this.ctx.close(); } catch (_) {}
      this.ctx = null;
    }
    this.analyser = null;
    this.lastTickMs = 0;
  }

  get sampleRate() {
    return this.ctx ? this.ctx.sampleRate : 0;
  }

  /**
   * Sample microphone frame and update acoustic metrics.
   * Returns null if not running or no valid signal frame is ready yet.
   */
  sample(nowMs = performance.now()) {
    if (!this.running || !this.analyser || !this.ctx) return null;

    const dtSec = this.lastTickMs > 0
      ? Math.max(0.005, Math.min(0.25, (nowMs - this.lastTickMs) / 1000))
      : 0.016;
    this.lastTickMs = nowMs;

    this.analyser.getFloatTimeDomainData(this.timeBuf);
    this.analyser.getFloatFrequencyData(this.freqBuf);

    // 1. Broadband Z-weighted RMS power
    let sumSq = 0;
    for (let i = 0; i < this.timeBuf.length; i++) {
      const s = this.timeBuf[i];
      sumSq += s * s;
    }
    const rms = Math.sqrt(sumSq / this.timeBuf.length);
    const zDbfs = rms > 1e-9 ? 20 * Math.log10(rms) : -110;

    // 2. FFT spectrum metrics (relative dBFS) & optional IEC A-weighting power sum
    const binCount = this.freqBuf.length;
    const nyquist = this.ctx.sampleRate / 2;
    const binHz = nyquist / Math.max(1, binCount - 1);

    let peakIdx = 1;
    let peakVal = -Infinity;
    let aPowerSum = 0;

    let bassEnergy = 0, bassN = 0;
    let midEnergy = 0, midN = 0;
    let trebleEnergy = 0, trebleN = 0;

    // Parseval normalization factor approximated against Hann window FFT bins
    for (let i = 1; i < binCount; i++) {
      const rawDb = this.freqBuf[i];
      if (!Number.isFinite(rawDb)) continue;
      const clampedDb = Math.max(-120, Math.min(0, rawDb));
      if (clampedDb > peakVal) {
        peakVal = clampedDb;
        peakIdx = i;
      }

      const freq = i * binHz;
      const power = Math.pow(10, clampedDb / 10);
      aPowerSum += power * Math.pow(10, this.aWeightTable[i] / 10);

      if (freq >= 20 && freq < 250) {
        bassEnergy += power;
        bassN++;
      } else if (freq >= 250 && freq <= 4000) {
        midEnergy += power;
        midN++;
      } else if (freq > 4000) {
        trebleEnergy += power;
        trebleN++;
      }
    }

    // Approximate A-weighted relative delta from broadband Z power so overall scale aligns with RMS
    let zPowerSum = 0;
    for (let i = 1; i < binCount; i++) {
      const rawDb = this.freqBuf[i];
      if (Number.isFinite(rawDb)) {
        zPowerSum += Math.pow(10, Math.max(-120, Math.min(0, rawDb)) / 10);
      }
    }
    const aDelta = (zPowerSum > 1e-12 && aPowerSum > 1e-12)
      ? Math.max(-45, Math.min(8, 10 * Math.log10(aPowerSum / zPowerSum)))
      : 0;

    const effectiveDbfs = this.frequencyWeighting === 'A' ? zDbfs + aDelta : zDbfs;
    const instantDb = Math.max(0, Math.min(130, effectiveDbfs + REFERENCE_SPL_OFFSET + this.calibrationOffset));

    if (!Number.isFinite(instantDb)) return null;

    // 3. IEC 61672-1 exponential time weighting
    const tau = this.timeWeighting === 'slow' ? 1.0 : 0.125;
    const alpha = 1 - Math.exp(-dtSec / tau);
    if (this.weightedDb === null) {
      this.weightedDb = instantDb;
    } else {
      this.weightedDb += alpha * (instantDb - this.weightedDb);
    }

    const displayDb = this.weightedDb;
    this.lastInstantDb = instantDb;
    this.elapsedSec += dtSec;

    if (displayDb < this.minDb) this.minDb = displayDb;
    if (displayDb > this.maxDb) this.maxDb = displayDb;
    this.sumDb += displayDb;
    this.energySum += Math.pow(10, displayDb / 10);
    this.sampleCount += 1;

    this.lastSpectrum = this.freqBuf;
    this.lastPeakHz = peakIdx * binHz;
    this.lastPeakDb = Number.isFinite(peakVal) ? peakVal : null;
    this.lastBands = {
      bass: bassN > 0 && bassEnergy > 1e-12 ? 10 * Math.log10(bassEnergy / bassN) : null,
      mid: midN > 0 && midEnergy > 1e-12 ? 10 * Math.log10(midEnergy / midN) : null,
      treble: trebleN > 0 && trebleEnergy > 1e-12 ? 10 * Math.log10(trebleEnergy / trebleN) : null
    };

    return this.getSnapshot();
  }

  pushTracePoint(db) {
    if (!Number.isFinite(db)) return;
    this.trace.push(db);
    if (this.trace.length > TRACE_LIMIT) {
      this.trace.shift();
    }
  }

  getSnapshot() {
    const hasStats = this.sampleCount > 0;
    const avgDb = hasStats ? this.sumDb / this.sampleCount : null;
    const leqDb = hasStats ? Math.max(0, Math.min(130, 10 * Math.log10(Math.max(this.energySum / this.sampleCount, 1e-12)))) : null;
    return {
      running: this.running,
      db: this.weightedDb,
      instantDb: this.lastInstantDb,
      minDb: hasStats ? this.minDb : null,
      avgDb,
      maxDb: hasStats ? this.maxDb : null,
      leqDb,
      elapsedSec: this.elapsedSec,
      sampleRate: this.sampleRate,
      spectrum: this.lastSpectrum,
      peakHz: this.lastPeakHz,
      peakDb: this.lastPeakDb,
      bands: this.lastBands
    };
  }
}
