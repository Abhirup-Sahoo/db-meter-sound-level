/**
 * dB Meter – Sound Level (Web Edition)
 * Main UI controller: accessible tabs, theme switcher, Live SPL Gauge + Trace,
 * Live FFT Spectrum Analyzer, World Noise Map (OpenFreeMap + read-only Noise-Planet ODbL),
 * and local Settings / Session persistence.
 */

import {
  AudioEngine,
  buildSessionsCsv,
  categorizeDb
} from './audio-engine.js';
import {
  CITY_COORDS,
  NOISE_PLANET_DATA_PAGE,
  NoisePlanetClient,
  buildReport
} from './noise-planet.js';
import {
  LiquidGlassLens,
  attachLiquidGlass,
  supportsSvgBackdropFilter
} from './liquid-glass.js';

const STORAGE_THEME = 'dbmeter-color-scheme';
const STORAGE_PREFS = 'dbmeter-web-prefs-v1';
const STORAGE_SESSIONS = 'dbmeter-web-sessions-v1';

const reducedMotionQuery = window.matchMedia('(prefers-reduced-motion: reduce)');
const engine = new AudioEngine();
const noiseClient = new NoisePlanetClient();

const state = {
  prefs: loadPrefs(),
  sessions: loadSessions(),
  activeTab: 'tab-meter',
  rafId: null,
  lastTracePushMs: 0,
  lastUiReadoutMs: 0,
  smoothGaugeDb: null,
  fftFrozen: false,
  frozenSpectrum: null,
  frozenPeakHz: null,
  frozenPeakDb: null,
  frozenBands: { bass: null, mid: null, treble: null },
  map: null,
  mapReady: false,
  mapKind: 'areas',
  mapCity: 'Kolkata',
  mapData: null,
  locationOn: false,
  locationMarker: null,
  geoWatchId: null,
  activeAbort: null,
  lgHandles: [],
  lgLens: null
};

// DOM References
const $ = (id) => document.getElementById(id);

const els = {
  metaScheme: document.querySelector('meta[name="color-scheme"]'),
  globalStatus: $('global-status-chip'),
  tablist: $('main-tablist'),
  tabIndicator: $('tab-pill-indicator'),
  tabs: Array.from(document.querySelectorAll('[role="tab"]')),
  panels: Array.from(document.querySelectorAll('[role="tabpanel"]')),

  // Meter
  stripSpeed: $('strip-speed'),
  stripWeight: $('strip-weight'),
  stripCal: $('strip-cal'),
  gaugeCanvas: $('gauge-canvas'),
  traceCanvas: $('trace-canvas'),
  dbReadout: $('db-readout'),
  dbUnit: $('db-unit'),
  dbCategoryPill: $('db-category-pill'),
  dbCategoryDot: $('db-category-dot'),
  dbCategoryText: $('db-category-text'),
  bandDot: $('band-dot'),
  bandTitle: $('band-title'),
  bandRange: $('band-range'),
  bandDesc: $('band-desc'),
  bandAdvice: $('band-advice'),
  btnStart: $('btn-start'),
  btnStop: $('btn-stop'),
  btnReset: $('btn-reset'),
  btnSave: $('btn-save'),
  meterBanner: $('meter-banner'),
  elapsedLabel: $('elapsed-label'),
  statMin: $('stat-min'),
  statAvg: $('stat-avg'),
  statMax: $('stat-max'),
  statLeq: $('stat-leq'),
  sessionsList: $('sessions-list'),
  btnExportCsv: $('btn-export-csv'),
  btnClearSessions: $('btn-clear-sessions'),

  // FFT
  fftCanvas: $('fft-canvas'),
  fftPeakHz: $('fft-peak-hz'),
  fftPeakDb: $('fft-peak-db'),
  fftMeta: $('fft-meta'),
  bandBass: $('band-bass'),
  bandMid: $('band-mid'),
  bandTreble: $('band-treble'),
  btnFftToggle: $('btn-fft-toggle'),
  btnFftFreeze: $('btn-fft-freeze'),
  fftSizeButtons: Array.from(document.querySelectorAll('[data-fft]')),

  // Map
  mapContainer: $('world-map'),
  mapStatus: $('map-status'),
  btnMapLocation: $('btn-map-location'),
  btnMapAreas: $('btn-map-areas'),
  btnMapTracks: $('btn-map-tracks'),
  btnMapRefresh: $('btn-map-refresh'),
  cityChips: Array.from(document.querySelectorAll('[data-city]')),
  reportTitle: $('report-title'),
  reportBadge: $('report-badge'),
  reportLaeq: $('report-laeq'),
  reportLa50Label: $('report-la50-label'),
  reportLa50: $('report-la50'),
  reportCount: $('report-count'),
  reportDates: $('report-dates'),
  reportDatasetDate: $('report-dataset-date'),
  reportConfidence: $('report-confidence'),

  // Settings
  themeButtons: Array.from(document.querySelectorAll('[data-theme]')),
  speedButtons: Array.from(document.querySelectorAll('[data-speed]')),
  weightButtons: Array.from(document.querySelectorAll('[data-weight]')),
  calSlider: $('cal-slider'),
  calValue: $('cal-value'),
  alertSlider: $('alert-slider'),
  alertValue: $('alert-value'),
  btnLgToggle: $('btn-lg-toggle'),
  btnLgLens: $('btn-lg-lens'),
  lgStatus: $('lg-status')
};

// ---------------- Persistence ----------------

function loadPrefs() {
  const defaults = {
    speed: 'fast',
    weight: 'Z',
    calOffset: 0,
    alertThreshold: 85,
    fftSize: 2048,
    liquidGlass: true
  };
  try {
    const raw = localStorage.getItem(STORAGE_PREFS);
    if (!raw) return defaults;
    const parsed = JSON.parse(raw);
    return {
      speed: parsed.speed === 'slow' ? 'slow' : 'fast',
      weight: parsed.weight === 'A' ? 'A' : 'Z',
      calOffset: Number.isFinite(Number(parsed.calOffset)) ? Math.max(-30, Math.min(30, Number(parsed.calOffset))) : 0,
      alertThreshold: Number.isFinite(Number(parsed.alertThreshold)) ? Math.max(40, Math.min(120, Number(parsed.alertThreshold))) : 85,
      fftSize: [1024, 2048, 4096].includes(Number(parsed.fftSize)) ? Number(parsed.fftSize) : 2048,
      liquidGlass: parsed.liquidGlass !== false
    };
  } catch (_) {
    return defaults;
  }
}

function savePrefs() {
  try {
    localStorage.setItem(STORAGE_PREFS, JSON.stringify(state.prefs));
  } catch (_) {}
}

function loadSessions() {
  try {
    const raw = localStorage.getItem(STORAGE_SESSIONS);
    const parsed = raw ? JSON.parse(raw) : [];
    return Array.isArray(parsed) ? parsed.slice(0, 50) : [];
  } catch (_) {
    return [];
  }
}

function saveSessions() {
  try {
    localStorage.setItem(STORAGE_SESSIONS, JSON.stringify(state.sessions.slice(0, 50)));
  } catch (_) {}
}

// ---------------- Theme Switching ----------------

function getStoredTheme() {
  try {
    const val = localStorage.getItem(STORAGE_THEME);
    if (val === 'light' || val === 'dark') return val;
  } catch (_) {}
  return 'system';
}

function applyTheme(mode, persist = true) {
  const safeMode = (mode === 'light' || mode === 'dark') ? mode : 'system';
  if (els.metaScheme) {
    els.metaScheme.content = safeMode === 'system' ? 'light dark' : safeMode;
  }
  if (persist) {
    try {
      if (safeMode === 'system') localStorage.removeItem(STORAGE_THEME);
      else localStorage.setItem(STORAGE_THEME, safeMode);
    } catch (_) {}
  }
  for (const btn of els.themeButtons) {
    const active = btn.dataset.theme === safeMode;
    btn.classList.toggle('active', active);
    btn.setAttribute('aria-pressed', String(active));
  }
  // Redraw canvases immediately for updated light/dark contrast tokens.
  drawGauge(state.smoothGaugeDb);
  drawTrace();
  drawFft(state.fftFrozen ? state.frozenSpectrum : engine.lastSpectrum);
}

window.addEventListener('storage', (e) => {
  if (e.key === STORAGE_THEME) {
    applyTheme(getStoredTheme(), false);
  }
});

// ---------------- Accessible Tabs (focusgroup + fallback) ----------------

const supportsFocusgroup = 'focusgroup' in HTMLElement.prototype;

function positionTabIndicator(tab, instant = false) {
  const ind = els.tabIndicator;
  if (!ind || !tab) return;
  const x = tab.offsetLeft - 5;
  const w = tab.offsetWidth;
  if (instant || reducedMotionQuery.matches) {
    ind.style.transition = 'none';
  }
  ind.style.width = `${w}px`;
  ind.style.transform = `translateX(${x}px)`;
  if (instant || reducedMotionQuery.matches) {
    void ind.offsetWidth;
    ind.style.transition = '';
  }
}

function activateTab(tab, moveFocus = false) {
  const targetPanelId = tab.id.replace(/^tab-/, 'panel-');
  state.activeTab = tab.id;

  for (const t of els.tabs) {
    const selected = t === tab;
    t.setAttribute('aria-selected', String(selected));
    if (selected) {
      t.setAttribute('focusgroupstart', '');
      t.tabIndex = 0;
    } else {
      t.removeAttribute('focusgroupstart');
      if (!supportsFocusgroup) t.tabIndex = -1;
    }
  }

  positionTabIndicator(tab, false);

  for (const panel of els.panels) {
    if (panel.id === targetPanelId) {
      panel.removeAttribute('hidden');
    } else {
      panel.setAttribute('hidden', 'until-found');
    }
  }

  if (moveFocus) tab.focus();

  if (tab.id === 'tab-map') {
    ensureWorldMapInitialized();
    requestAnimationFrame(() => {
      if (state.map) state.map.resize();
    });
  } else if (tab.id === 'tab-fft') {
    drawFft(state.fftFrozen ? state.frozenSpectrum : engine.lastSpectrum);
  } else if (tab.id === 'tab-meter') {
    drawGauge(state.smoothGaugeDb);
    drawTrace();
  }

  // Re-scope lightweight SVG Liquid Glass strictly to the newly visible tab + persistent chrome.
  requestAnimationFrame(() => applyLiquidGlassSurfaces());
}

for (const tab of els.tabs) {
  tab.addEventListener('click', () => activateTab(tab, false));
  tab.addEventListener('keydown', (e) => {
    if (supportsFocusgroup) return;
    const idx = els.tabs.indexOf(tab);
    if (idx === -1) return;
    let nextIdx = -1;
    if (e.key === 'ArrowRight') nextIdx = (idx + 1) % els.tabs.length;
    else if (e.key === 'ArrowLeft') nextIdx = (idx - 1 + els.tabs.length) % els.tabs.length;
    else if (e.key === 'Home') nextIdx = 0;
    else if (e.key === 'End') nextIdx = els.tabs.length - 1;
    if (nextIdx >= 0) {
      e.preventDefault();
      activateTab(els.tabs[nextIdx], true);
    }
  });
}

for (const panel of els.panels) {
  panel.addEventListener('beforematch', () => {
    const tabId = panel.id.replace(/^panel-/, 'tab-');
    const tab = $(tabId);
    if (tab) activateTab(tab, false);
  });
}

// ---------------- Formatting Helpers ----------------

function formatSigned(val) {
  const n = Number(val);
  if (!Number.isFinite(n)) return '+0.0';
  return `${n >= 0 ? '+' : ''}${n.toFixed(1)}`;
}

function formatDuration(sec) {
  const total = Math.max(0, Math.floor(sec));
  const m = Math.floor(total / 60);
  const s = total % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

function formatIsoDate(iso) {
  if (!iso) return '--';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return String(iso).slice(0, 10);
  return d.toISOString().slice(0, 10);
}

function cssVar(name, fallback) {
  return getComputedStyle(document.documentElement).getPropertyValue(name).trim() || fallback;
}

function isDarkMode() {
  const content = els.metaScheme?.content || 'light dark';
  if (content === 'dark') return true;
  if (content === 'light') return false;
  return window.matchMedia('(prefers-color-scheme: dark)').matches;
}

function showBanner(text, isAlert = false) {
  if (!text) {
    els.meterBanner.hidden = true;
    els.meterBanner.textContent = '';
    els.meterBanner.classList.remove('alert');
    return;
  }
  els.meterBanner.textContent = text;
  els.meterBanner.classList.toggle('alert', isAlert);
  els.meterBanner.hidden = false;
}

// ---------------- Settings Synchronization ----------------

function syncPrefsUi() {
  engine.setTimeWeighting(state.prefs.speed);
  engine.setFrequencyWeighting(state.prefs.weight);
  engine.setCalibrationOffset(state.prefs.calOffset);
  engine.setFftSize(state.prefs.fftSize);

  els.stripSpeed.textContent = state.prefs.speed === 'slow' ? 'Slow (1000 ms)' : 'Fast (125 ms)';
  els.stripWeight.textContent = state.prefs.weight === 'A' ? 'A-Weighting (dBA)' : 'Z-Weighting';
  els.stripCal.textContent = `Cal ${formatSigned(state.prefs.calOffset)} dB`;

  els.calSlider.value = String(state.prefs.calOffset);
  els.calValue.textContent = `${formatSigned(state.prefs.calOffset)} dB`;
  els.alertSlider.value = String(state.prefs.alertThreshold);
  els.alertValue.textContent = `${state.prefs.alertThreshold} dB`;

  for (const btn of els.speedButtons) {
    const active = btn.dataset.speed === state.prefs.speed;
    btn.classList.toggle('active', active);
    btn.setAttribute('aria-pressed', String(active));
  }
  for (const btn of els.weightButtons) {
    const active = btn.dataset.weight === state.prefs.weight;
    btn.classList.toggle('active', active);
    btn.setAttribute('aria-pressed', String(active));
  }
  for (const btn of els.fftSizeButtons) {
    const active = Number(btn.dataset.fft) === state.prefs.fftSize;
    btn.classList.toggle('active', active);
    btn.setAttribute('aria-pressed', String(active));
  }
}

for (const btn of els.themeButtons) {
  btn.addEventListener('click', () => applyTheme(btn.dataset.theme, true));
}
for (const btn of els.speedButtons) {
  btn.addEventListener('click', () => {
    state.prefs.speed = btn.dataset.speed === 'slow' ? 'slow' : 'fast';
    savePrefs();
    syncPrefsUi();
  });
}
for (const btn of els.weightButtons) {
  btn.addEventListener('click', () => {
    state.prefs.weight = btn.dataset.weight === 'A' ? 'A' : 'Z';
    savePrefs();
    syncPrefsUi();
  });
}
els.calSlider.addEventListener('input', () => {
  state.prefs.calOffset = Number(els.calSlider.value);
  savePrefs();
  syncPrefsUi();
});
els.alertSlider.addEventListener('input', () => {
  state.prefs.alertThreshold = Number(els.alertSlider.value);
  savePrefs();
  syncPrefsUi();
});
for (const btn of els.fftSizeButtons) {
  btn.addEventListener('click', () => {
    state.prefs.fftSize = Number(btn.dataset.fft);
    savePrefs();
    syncPrefsUi();
    updateFftMeta();
  });
}

// ---------------- Canvas Rendering ----------------

function drawGauge(db) {
  const canvas = els.gaugeCanvas;
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  const w = canvas.width;
  const h = canvas.height;
  const cx = w / 2;
  const cy = h / 2;
  const radius = w * 0.41;
  const startAngle = Math.PI * 0.75; // 135°
  const totalSweep = Math.PI * 1.5; // 270°
  const dark = isDarkMode();

  ctx.clearRect(0, 0, w, h);

  // Outer subtle glass ring + delicate frosted inner lens rim
  ctx.beginPath();
  ctx.arc(cx, cy, radius + 16, 0, Math.PI * 2);
  ctx.strokeStyle = dark ? 'rgba(220, 240, 255, 0.16)' : 'rgba(255, 255, 255, 0.72)';
  ctx.lineWidth = 2;
  ctx.stroke();

  const lensGrad = ctx.createRadialGradient(cx - radius * 0.25, cy - radius * 0.35, radius * 0.08, cx, cy, radius - 14);
  if (dark) {
    lensGrad.addColorStop(0, 'rgba(255, 255, 255, 0.08)');
    lensGrad.addColorStop(0.55, 'rgba(56, 228, 255, 0.03)');
    lensGrad.addColorStop(1, 'rgba(0, 0, 0, 0.14)');
  } else {
    lensGrad.addColorStop(0, 'rgba(255, 255, 255, 0.65)');
    lensGrad.addColorStop(0.6, 'rgba(220, 240, 255, 0.22)');
    lensGrad.addColorStop(1, 'rgba(16, 48, 92, 0.05)');
  }
  ctx.beginPath();
  ctx.arc(cx, cy, radius - 18, 0, Math.PI * 2);
  ctx.fillStyle = lensGrad;
  ctx.fill();
  ctx.strokeStyle = dark ? 'rgba(255, 255, 255, 0.12)' : 'rgba(255, 255, 255, 0.85)';
  ctx.lineWidth = 1;
  ctx.stroke();

  // Inactive background track
  ctx.beginPath();
  ctx.arc(cx, cy, radius, startAngle, startAngle + totalSweep);
  ctx.strokeStyle = dark ? 'rgba(255, 255, 255, 0.11)' : 'rgba(16, 42, 72, 0.12)';
  ctx.lineWidth = 24;
  ctx.lineCap = 'round';
  ctx.stroke();

  // Tick marks (0..120 every 10 dB)
  for (let val = 0; val <= 120; val += 10) {
    const frac = val / 120;
    const ang = startAngle + frac * totalSweep;
    const major = val % 20 === 0;
    const rIn = radius - (major ? 26 : 21);
    const rOut = radius - 15;
    ctx.beginPath();
    ctx.moveTo(cx + Math.cos(ang) * rIn, cy + Math.sin(ang) * rIn);
    ctx.lineTo(cx + Math.cos(ang) * rOut, cy + Math.sin(ang) * rOut);
    ctx.strokeStyle = dark ? 'rgba(220, 240, 255, 0.4)' : 'rgba(16, 42, 72, 0.35)';
    ctx.lineWidth = major ? 2.5 : 1.5;
    ctx.stroke();
  }

  // Active sweep arc
  if (Number.isFinite(db)) {
    const norm = Math.max(0, Math.min(1, db / 120));
    const endAngle = startAngle + norm * totalSweep;
    const cat = categorizeDb(db);
    const grad = ctx.createLinearGradient(0, h, w, 0);
    grad.addColorStop(0, '#00d9ec');
    grad.addColorStop(0.55, '#2ed573');
    grad.addColorStop(0.8, '#f97316');
    grad.addColorStop(1, '#ff5a5f');

    ctx.beginPath();
    ctx.arc(cx, cy, radius, startAngle, endAngle);
    ctx.strokeStyle = grad;
    ctx.lineWidth = 24;
    ctx.lineCap = 'round';
    ctx.stroke();

    // Specular head indicator
    const hx = cx + Math.cos(endAngle) * radius;
    const hy = cy + Math.sin(endAngle) * radius;
    ctx.beginPath();
    ctx.arc(hx, hy, 7, 0, Math.PI * 2);
    ctx.fillStyle = cat ? cat.color : '#00d9ec';
    ctx.fill();
    ctx.lineWidth = 3;
    ctx.strokeStyle = dark ? '#ffffff' : '#0b1626';
    ctx.stroke();
  }
}

function drawTrace() {
  const canvas = els.traceCanvas;
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  const w = canvas.width;
  const h = canvas.height;
  const padL = 42, padR = 12, padT = 16, padB = 22;
  const plotW = w - padL - padR;
  const plotH = h - padT - padB;
  const minY = 30, maxY = 110;
  const dark = isDarkMode();

  ctx.clearRect(0, 0, w, h);

  // Horizontal grid lines
  ctx.font = '600 11px system-ui, sans-serif';
  ctx.textAlign = 'right';
  ctx.textBaseline = 'middle';
  for (let db = 30; db <= 110; db += 20) {
    const y = padT + (1 - (db - minY) / (maxY - minY)) * plotH;
    ctx.beginPath();
    ctx.moveTo(padL, y);
    ctx.lineTo(w - padR, y);
    ctx.strokeStyle = dark ? 'rgba(200, 230, 255, 0.12)' : 'rgba(16, 42, 72, 0.12)';
    ctx.lineWidth = 1;
    ctx.stroke();
    ctx.fillStyle = dark ? 'rgba(180, 200, 225, 0.72)' : 'rgba(40, 62, 88, 0.78)';
    ctx.fillText(`${db}`, padL - 8, y);
  }

  // Alert threshold line
  const thr = state.prefs.alertThreshold;
  if (thr >= minY && thr <= maxY) {
    const ty = padT + (1 - (thr - minY) / (maxY - minY)) * plotH;
    ctx.save();
    ctx.setLineDash([6, 6]);
    ctx.beginPath();
    ctx.moveTo(padL, ty);
    ctx.lineTo(w - padR, ty);
    ctx.strokeStyle = 'rgba(249, 115, 22, 0.65)';
    ctx.lineWidth = 1.5;
    ctx.stroke();
    ctx.restore();
  }

  const pts = engine.trace;
  if (pts.length < 2) {
    ctx.fillStyle = dark ? 'rgba(168, 184, 207, 0.65)' : 'rgba(62, 82, 107, 0.7)';
    ctx.textAlign = 'center';
    ctx.font = '600 13px system-ui, sans-serif';
    ctx.fillText('Live decibel trace appears while measuring', padL + plotW / 2, padT + plotH / 2);
    return;
  }

  const accent = cssVar('--accent', '#00d9ec');
  ctx.beginPath();
  for (let i = 0; i < pts.length; i++) {
    const x = padL + (i / (pts.length - 1)) * plotW;
    const clamped = Math.max(minY, Math.min(maxY, pts[i]));
    const y = padT + (1 - (clamped - minY) / (maxY - minY)) * plotH;
    if (i === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  }
  ctx.strokeStyle = accent;
  ctx.lineWidth = 2.5;
  ctx.lineJoin = 'round';
  ctx.stroke();

  // Area fill
  ctx.lineTo(padL + plotW, padT + plotH);
  ctx.lineTo(padL, padT + plotH);
  ctx.closePath();
  const fill = ctx.createLinearGradient(0, padT, 0, padT + plotH);
  fill.addColorStop(0, dark ? 'rgba(0, 217, 236, 0.28)' : 'rgba(0, 117, 135, 0.22)');
  fill.addColorStop(1, 'rgba(0, 217, 236, 0.0)');
  ctx.fillStyle = fill;
  ctx.fill();
}

function drawFft(spectrum) {
  const canvas = els.fftCanvas;
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  const w = canvas.width;
  const h = canvas.height;
  const padL = 46, padR = 14, padT = 18, padB = 28;
  const plotW = w - padL - padR;
  const plotH = h - padT - padB;
  const minDb = -100, maxDb = 0;
  const minLog = Math.log10(20);
  const maxLog = Math.log10(20000);
  const dark = isDarkMode();

  ctx.clearRect(0, 0, w, h);

  // Horizontal dBFS grid
  ctx.font = '600 11px system-ui, sans-serif';
  ctx.textAlign = 'right';
  ctx.textBaseline = 'middle';
  for (let db = -100; db <= 0; db += 20) {
    const y = padT + (1 - (db - minDb) / (maxDb - minDb)) * plotH;
    ctx.beginPath();
    ctx.moveTo(padL, y);
    ctx.lineTo(w - padR, y);
    ctx.strokeStyle = dark ? 'rgba(200, 230, 255, 0.11)' : 'rgba(16, 42, 72, 0.12)';
    ctx.lineWidth = 1;
    ctx.stroke();
    ctx.fillStyle = dark ? 'rgba(180, 200, 225, 0.72)' : 'rgba(40, 62, 88, 0.78)';
    ctx.fillText(`${db}`, padL - 8, y);
  }

  // Logarithmic frequency grid
  const ticks = [20, 50, 100, 250, 500, 1000, 2000, 4000, 10000, 20000];
  ctx.textAlign = 'center';
  ctx.textBaseline = 'top';
  for (const hz of ticks) {
    const x = padL + ((Math.log10(hz) - minLog) / (maxLog - minLog)) * plotW;
    ctx.beginPath();
    ctx.moveTo(x, padT);
    ctx.lineTo(x, padT + plotH);
    ctx.strokeStyle = dark ? 'rgba(200, 230, 255, 0.08)' : 'rgba(16, 42, 72, 0.09)';
    ctx.lineWidth = 1;
    ctx.stroke();
    ctx.fillStyle = dark ? 'rgba(180, 200, 225, 0.72)' : 'rgba(40, 62, 88, 0.78)';
    ctx.fillText(hz >= 1000 ? `${hz / 1000}k` : `${hz}`, x, padT + plotH + 7);
  }

  if (!spectrum || spectrum.length < 4) {
    ctx.fillStyle = dark ? 'rgba(168, 184, 207, 0.65)' : 'rgba(62, 82, 107, 0.7)';
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.font = '600 14px system-ui, sans-serif';
    ctx.fillText('Click Start Mic to inspect live frequency spectrum', padL + plotW / 2, padT + plotH / 2);
    return;
  }

  const sr = engine.sampleRate || 48000;
  const nyquist = sr / 2;
  const barGrad = ctx.createLinearGradient(0, padT, 0, padT + plotH);
  barGrad.addColorStop(0, '#ff5a5f');
  barGrad.addColorStop(0.35, '#eab308');
  barGrad.addColorStop(0.7, '#00d9ec');
  barGrad.addColorStop(1, '#14b8ad');

  ctx.beginPath();
  let started = false;
  for (let i = 1; i < spectrum.length; i++) {
    const hz = (i / (spectrum.length - 1)) * nyquist;
    if (hz < 20 || hz > 20000) continue;
    const x = padL + ((Math.log10(hz) - minLog) / (maxLog - minLog)) * plotW;
    const db = Math.max(minDb, Math.min(maxDb, spectrum[i]));
    const y = padT + (1 - (db - minDb) / (maxDb - minDb)) * plotH;
    if (!started) {
      ctx.moveTo(x, y);
      started = true;
    } else {
      ctx.lineTo(x, y);
    }
  }
  ctx.strokeStyle = barGrad;
  ctx.lineWidth = 2.2;
  ctx.stroke();

  if (started) {
    ctx.lineTo(padL + plotW, padT + plotH);
    ctx.lineTo(padL, padT + plotH);
    ctx.closePath();
    const fill = ctx.createLinearGradient(0, padT, 0, padT + plotH);
    fill.addColorStop(0, dark ? 'rgba(0, 217, 236, 0.30)' : 'rgba(0, 117, 135, 0.24)');
    fill.addColorStop(1, 'rgba(0, 217, 236, 0.02)');
    ctx.fillStyle = fill;
    ctx.fill();
  }
}

// ---------------- Meter & FFT Lifecycle ----------------

function updateFftMeta() {
  const srText = engine.sampleRate > 0 ? `${engine.sampleRate} Hz` : '--';
  els.fftMeta.textContent = `Sample rate: ${srText} · FFT ${state.prefs.fftSize} · Log scale 20 Hz – 20 kHz`;
}

function setIdleUi() {
  els.globalStatus.textContent = 'STANDBY';
  els.globalStatus.classList.remove('live');
  els.btnStart.disabled = false;
  els.btnStart.textContent = 'Start';
  els.btnStop.disabled = true;
  els.btnFftToggle.textContent = 'Start Mic';
  els.btnFftFreeze.disabled = true;

  if (engine.sampleCount === 0) {
    state.smoothGaugeDb = null;
    els.dbReadout.textContent = '--';
    els.dbUnit.textContent = '-- dB • READY';
    els.dbCategoryText.textContent = 'STANDBY';
    els.dbCategoryDot.style.background = cssVar('--accent', '#00d9ec');
    els.bandTitle.textContent = 'Ready to Measure';
    els.bandRange.textContent = 'STANDBY';
    els.bandDot.style.background = cssVar('--accent', '#00d9ec');
    els.bandDesc.textContent = 'Click Start to begin live acoustic sampling from your microphone.';
    els.bandAdvice.textContent = 'No artificial initial reading is shown while idle or initializing.';
    els.statMin.textContent = '--';
    els.statAvg.textContent = '--';
    els.statMax.textContent = '--';
    els.statLeq.textContent = '--';
    els.elapsedLabel.textContent = '00:00';
    els.btnSave.disabled = true;
  } else {
    els.dbUnit.textContent = `dB(${state.prefs.weight}) • PAUSED`;
    els.btnSave.disabled = false;
  }
  updateFftMeta();
  drawGauge(state.smoothGaugeDb);
  drawTrace();
}

function tick(nowMs) {
  if (!engine.running) {
    state.rafId = null;
    return;
  }
  const snap = engine.sample(nowMs);
  if (snap && Number.isFinite(snap.db)) {
    if (state.smoothGaugeDb === null || reducedMotionQuery.matches) {
      state.smoothGaugeDb = snap.db;
    } else {
      state.smoothGaugeDb += 0.25 * (snap.db - state.smoothGaugeDb);
    }

    if (nowMs - state.lastTracePushMs >= 100) {
      engine.pushTracePoint(snap.db);
      state.lastTracePushMs = nowMs;
    }

    if (state.activeTab === 'tab-meter') {
      drawGauge(state.smoothGaugeDb);
      drawTrace();
    } else if (state.activeTab === 'tab-fft') {
      if (state.fftFrozen) {
        drawFft(state.frozenSpectrum);
      } else {
        drawFft(snap.spectrum);
      }
    }

    if (nowMs - state.lastUiReadoutMs >= 100) {
      state.lastUiReadoutMs = nowMs;
      const cat = categorizeDb(snap.db);
      els.dbReadout.textContent = snap.db.toFixed(1);
      els.dbUnit.textContent = `dB(${state.prefs.weight}) • ${state.prefs.speed.toUpperCase()}`;
      if (cat) {
        els.dbCategoryText.textContent = cat.short;
        els.dbCategoryDot.style.background = cat.color;
        els.bandDot.style.background = cat.color;
        els.bandTitle.textContent = cat.title;
        els.bandRange.textContent = cat.range;
        els.bandDesc.textContent = cat.desc;
        els.bandAdvice.textContent = cat.advice;
      }

      els.statMin.textContent = snap.minDb !== null ? snap.minDb.toFixed(1) : '--';
      els.statAvg.textContent = snap.avgDb !== null ? snap.avgDb.toFixed(1) : '--';
      els.statMax.textContent = snap.maxDb !== null ? snap.maxDb.toFixed(1) : '--';
      els.statLeq.textContent = snap.leqDb !== null ? snap.leqDb.toFixed(1) : '--';
      els.elapsedLabel.textContent = formatDuration(snap.elapsedSec);
      els.btnSave.disabled = false;

      if (snap.db >= state.prefs.alertThreshold) {
        showBanner(`Sound alert: ${snap.db.toFixed(1)} dB reached your ${state.prefs.alertThreshold} dB threshold.`, true);
      } else if (els.meterBanner.classList.contains('alert')) {
        showBanner('');
      }

      if (!state.fftFrozen) {
        els.fftPeakHz.textContent = snap.peakHz !== null ? `${Math.round(snap.peakHz)} Hz` : '-- Hz';
        els.fftPeakDb.textContent = snap.peakDb !== null ? `${snap.peakDb.toFixed(1)} dBFS` : '-- dBFS';
        els.bandBass.textContent = snap.bands.bass !== null ? `${snap.bands.bass.toFixed(1)} dBFS` : '-- dBFS';
        els.bandMid.textContent = snap.bands.mid !== null ? `${snap.bands.mid.toFixed(1)} dBFS` : '-- dBFS';
        els.bandTreble.textContent = snap.bands.treble !== null ? `${snap.bands.treble.toFixed(1)} dBFS` : '-- dBFS';
      }
    }
  }

  state.rafId = requestAnimationFrame(tick);
}

async function startMic() {
  if (engine.running) return;
  showBanner('');
  els.dbUnit.textContent = 'INITIALIZING...';
  try {
    await engine.start();
    state.lastTracePushMs = 0;
    state.lastUiReadoutMs = 0;
    els.globalStatus.textContent = 'LIVE MIC';
    els.globalStatus.classList.add('live');
    els.btnStart.disabled = true;
    els.btnStart.textContent = 'Measuring...';
    els.btnStop.disabled = false;
    els.btnFftToggle.textContent = 'Stop Mic';
    els.btnFftFreeze.disabled = false;
    updateFftMeta();
    state.rafId = requestAnimationFrame(tick);
  } catch (err) {
    setIdleUi();
    showBanner(err?.message || 'Microphone permission denied or unavailable.');
  }
}

function stopMic() {
  if (state.rafId !== null) {
    cancelAnimationFrame(state.rafId);
    state.rafId = null;
  }
  engine.stop();
  setIdleUi();
}

function resetMeasurement() {
  engine.resetStats();
  state.smoothGaugeDb = null;
  state.fftFrozen = false;
  state.frozenSpectrum = null;
  els.btnFftFreeze.textContent = 'Freeze';
  els.fftPeakHz.textContent = '-- Hz';
  els.fftPeakDb.textContent = '-- dBFS';
  els.bandBass.textContent = '-- dBFS';
  els.bandMid.textContent = '-- dBFS';
  els.bandTreble.textContent = '-- dBFS';
  showBanner('');
  if (engine.running) {
    els.btnSave.disabled = true;
    drawGauge(null);
    drawTrace();
  } else {
    setIdleUi();
  }
}

// ---------------- Saved Sessions (zero innerHTML) ----------------

function renderSessions() {
  const list = els.sessionsList;
  list.replaceChildren();
  els.btnExportCsv.disabled = state.sessions.length === 0;

  if (state.sessions.length === 0) {
    const empty = document.createElement('li');
    empty.className = 'empty-row';
    empty.textContent = 'No saved sessions yet. Measure sound and click Save.';
    list.appendChild(empty);
    return;
  }

  for (const s of state.sessions) {
    const li = document.createElement('li');
    li.className = 'session-item';

    const left = document.createElement('div');
    const title = document.createElement('strong');
    title.textContent = `${s.leqDb.toFixed(1)} dB LAeq`;
    const meta = document.createElement('div');
    meta.style.fontSize = '0.75rem';
    meta.style.color = 'var(--text-muted)';
    meta.textContent = `${s.timestamp} · ${formatDuration(s.durationSec)} · dB(${s.weighting})`;
    left.append(title, meta);

    const right = document.createElement('span');
    right.style.fontVariantNumeric = 'tabular-nums';
    right.style.color = 'var(--text-muted)';
    right.textContent = `Min ${s.minDb.toFixed(1)} / Max ${s.maxDb.toFixed(1)}`;

    li.append(left, right);
    list.appendChild(li);
  }
}

els.btnStart.addEventListener('click', startMic);
els.btnStop.addEventListener('click', stopMic);
els.btnReset.addEventListener('click', resetMeasurement);

els.btnSave.addEventListener('click', () => {
  const snap = engine.getSnapshot();
  if (snap.leqDb === null || engine.sampleCount === 0) return;
  const entry = {
    timestamp: new Date().toLocaleString(),
    durationSec: snap.elapsedSec,
    weighting: state.prefs.weight,
    speed: state.prefs.speed,
    calibrationOffset: state.prefs.calOffset,
    minDb: snap.minDb,
    avgDb: snap.avgDb,
    maxDb: snap.maxDb,
    leqDb: snap.leqDb
  };
  state.sessions.unshift(entry);
  saveSessions();
  renderSessions();
  showBanner(`Saved session (${entry.leqDb.toFixed(1)} dB LAeq) locally in browser storage.`);
});

els.btnExportCsv.addEventListener('click', () => {
  if (state.sessions.length === 0) return;
  const csv = buildSessionsCsv(state.sessions);
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `dbmeter-sessions-${new Date().toISOString().slice(0, 10)}.csv`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
});

els.btnClearSessions.addEventListener('click', () => {
  if (state.sessions.length === 0) return;
  state.sessions = [];
  saveSessions();
  renderSessions();
});

els.btnFftToggle.addEventListener('click', () => {
  if (engine.running) stopMic();
  else startMic();
});

els.btnFftFreeze.addEventListener('click', () => {
  state.fftFrozen = !state.fftFrozen;
  if (state.fftFrozen && engine.lastSpectrum) {
    state.frozenSpectrum = new Float32Array(engine.lastSpectrum);
    state.frozenPeakHz = engine.lastPeakHz;
    state.frozenPeakDb = engine.lastPeakDb;
    state.frozenBands = { ...engine.lastBands };
    els.btnFftFreeze.textContent = 'Resume';
  } else {
    state.frozenSpectrum = null;
    els.btnFftFreeze.textContent = 'Freeze';
  }
});

// ---------------- World Noise Map (OpenFreeMap + Read-Only Noise-Planet) ----------------

function renderReport(report) {
  els.reportTitle.textContent = report.title || 'No area selected';
  els.reportBadge.textContent = 'Historical';
  els.reportLaeq.textContent = report.avgLaeqDb !== null ? `${report.avgLaeqDb.toFixed(1)} dB(A)` : '--';
  els.reportLa50Label.textContent = report.la50IsExact ? 'LA50 (exact)' : 'LA50 (weighted avg)';
  els.reportLa50.textContent = report.la50Db !== null ? `${report.la50Db.toFixed(1)} dB(A)` : '--';
  els.reportCount.textContent = report.featureCount > 0
    ? `${report.featureCount} ${state.mapKind === 'areas' ? 'hexagons' : 'tracks'} · ${report.totalSeconds} s`
    : '--';
  els.reportDates.textContent = (report.earliestIso || report.latestIso)
    ? `${formatIsoDate(report.earliestIso)} → ${formatIsoDate(report.latestIso)}`
    : '--';
  els.reportDatasetDate.textContent = report.datasetUpdateDate || '--';
  els.reportConfidence.textContent = `${report.confidenceLabel}: ${report.confidenceDetail}`;
}

function setMapSourceData(collection) {
  if (!state.map || !state.mapReady) return;
  const src = state.map.getSource('noise-planet');
  if (src) src.setData(collection);
}

function highlightActiveCityChip() {
  for (const chip of els.cityChips) {
    const active = chip.dataset.city === state.mapCity;
    chip.classList.toggle('active', active);
    chip.setAttribute('aria-pressed', String(active));
  }
}

function ensureWorldMapInitialized() {
  if (state.map) return;
  if (typeof window.maplibregl === 'undefined') {
    els.mapStatus.textContent = 'MapLibre GL JS failed to load. Check network or Content-Security-Policy.';
    return;
  }

  const map = new window.maplibregl.Map({
    container: els.mapContainer,
    style: 'https://tiles.openfreemap.org/styles/liberty',
    center: CITY_COORDS.Kolkata,
    zoom: 11,
    attributionControl: true
  });

  map.addControl(new window.maplibregl.NavigationControl(), 'top-right');

  map.on('load', () => {
    state.mapReady = true;
    map.addSource('noise-planet', {
      type: 'geojson',
      data: { type: 'FeatureCollection', features: [] }
    });

    map.addLayer({
      id: 'np-areas-fill',
      type: 'fill',
      source: 'noise-planet',
      filter: ['==', ['geometry-type'], 'Polygon'],
      paint: {
        'fill-color': ['get', 'color'],
        'fill-opacity': 0.62
      }
    });

    map.addLayer({
      id: 'np-areas-line',
      type: 'line',
      source: 'noise-planet',
      filter: ['==', ['geometry-type'], 'Polygon'],
      paint: {
        'line-color': ['get', 'color'],
        'line-width': 1.2,
        'line-opacity': 0.9
      }
    });

    // Centroid halo markers keep genuine 15 m hexagons discoverable at city zoom levels
    // and smoothly fade out as the true polygon footprints become readable up close.
    map.addLayer({
      id: 'np-areas-centroid',
      type: 'circle',
      source: 'noise-planet',
      filter: ['==', ['geometry-type'], 'Polygon'],
      paint: {
        'circle-color': ['get', 'color'],
        'circle-radius': ['interpolate', ['linear'], ['zoom'], 9, 5, 13, 8, 16, 4],
        'circle-opacity': ['interpolate', ['linear'], ['zoom'], 13, 0.85, 15.5, 0.0],
        'circle-stroke-width': 1.5,
        'circle-stroke-color': '#ffffff',
        'circle-stroke-opacity': ['interpolate', ['linear'], ['zoom'], 13, 0.9, 15.5, 0.0]
      }
    });

    map.addLayer({
      id: 'np-tracks-circle',
      type: 'circle',
      source: 'noise-planet',
      filter: ['==', ['geometry-type'], 'Point'],
      paint: {
        'circle-color': ['get', 'color'],
        'circle-radius': 8,
        'circle-stroke-width': 2,
        'circle-stroke-color': '#ffffff',
        'circle-opacity': 0.88
      }
    });

    const onFeatureClick = (e) => {
      const f = e.features?.[0];
      if (!f || !state.mapData) return;
      const propId = f.properties?.id;
      const match = state.mapData.features.find((item) => item.properties.id === propId);
      if (match) {
        renderReport(buildReport(`${match.properties.regionName} (selected)`, [match], state.mapData.datasetDate));
      }
    };

    map.on('click', 'np-areas-fill', onFeatureClick);
    map.on('click', 'np-areas-centroid', onFeatureClick);
    map.on('click', 'np-tracks-circle', onFeatureClick);
    map.on('mouseenter', 'np-areas-fill', () => { map.getCanvas().style.cursor = 'pointer'; });
    map.on('mouseleave', 'np-areas-fill', () => { map.getCanvas().style.cursor = ''; });
    map.on('mouseenter', 'np-areas-centroid', () => { map.getCanvas().style.cursor = 'pointer'; });
    map.on('mouseleave', 'np-areas-centroid', () => { map.getCanvas().style.cursor = ''; });
    map.on('mouseenter', 'np-tracks-circle', () => { map.getCanvas().style.cursor = 'pointer'; });
    map.on('mouseleave', 'np-tracks-circle', () => { map.getCanvas().style.cursor = ''; });

    loadCityOnMap(state.mapCity, false);
  });

  map.on('error', (e) => {
    if (e?.error?.message && !state.mapReady) {
      els.mapStatus.textContent = `Map tiles unavailable: ${e.error.message}`;
    }
  });

  state.map = map;
}

async function loadCityOnMap(city, forceRefresh = false) {
  state.mapCity = city;
  highlightActiveCityChip();

  if (state.activeAbort) {
    state.activeAbort.abort();
  }
  const controller = new AbortController();
  state.activeAbort = controller;

  const coords = CITY_COORDS[city];
  if (coords && state.map) {
    state.map.flyTo({ center: coords, zoom: 11, duration: reducedMotionQuery.matches ? 0 : 750 });
  }

  els.mapStatus.textContent = `Loading Noise-Planet ${state.mapKind} for ${city}...`;

  try {
    const result = await noiseClient.loadCity(city, state.mapKind, forceRefresh, controller.signal);
    if (controller.signal.aborted) return;

    state.mapData = result;
    setMapSourceData(result.collection);
    renderReport(result.report);

    if (result.features.length === 0) {
      els.mapStatus.textContent = `No historical ${state.mapKind} measurements found for ${city}.`;
      return;
    }

    els.mapStatus.textContent = `${result.entry.regionDisplayName}: ${result.features.length} measured ${state.mapKind} loaded (ODbL, historical).`;

    // Fit map cleanly around actual returned geometries
    if (state.map && window.maplibregl) {
      const bounds = new window.maplibregl.LngLatBounds();
      for (const f of result.features) {
        bounds.extend([f.properties.centerLon, f.properties.centerLat]);
      }
      if (!bounds.isEmpty()) {
        state.map.fitBounds(bounds, { padding: 50, maxZoom: 14, duration: reducedMotionQuery.matches ? 0 : 700 });
      }
    }
  } catch (err) {
    if (controller.signal.aborted) return;
    setMapSourceData({ type: 'FeatureCollection', features: [] });
    const msg = err?.message || 'Unable to load remote Noise-Planet archive.';
    els.mapStatus.textContent = `Live browser fetch unavailable (${msg}). Use the Android APK or download India.zip directly.`;
    renderReport({
      title: `${city} (unavailable in browser)`,
      avgLaeqDb: null,
      la50Db: null,
      la50IsExact: false,
      featureCount: 0,
      totalSeconds: 0,
      earliestIso: null,
      latestIso: null,
      datasetUpdateDate: 'See noise-planet.org',
      confidenceLabel: 'Unavailable',
      confidenceDetail: `Direct browser Range fetch was blocked or failed (${NOISE_PLANET_DATA_PAGE}). Zero readings are fabricated.`
    });
  }
}

for (const chip of els.cityChips) {
  chip.addEventListener('click', () => loadCityOnMap(chip.dataset.city, false));
}

els.btnMapAreas.addEventListener('click', () => {
  if (state.mapKind === 'areas') return;
  state.mapKind = 'areas';
  els.btnMapAreas.classList.add('active');
  els.btnMapTracks.classList.remove('active');
  loadCityOnMap(state.mapCity, false);
});

els.btnMapTracks.addEventListener('click', () => {
  if (state.mapKind === 'tracks') return;
  state.mapKind = 'tracks';
  els.btnMapTracks.classList.add('active');
  els.btnMapAreas.classList.remove('active');
  loadCityOnMap(state.mapCity, false);
});

els.btnMapRefresh.addEventListener('click', () => loadCityOnMap(state.mapCity, true));

function stopGeolocation() {
  if (state.geoWatchId !== null && navigator.geolocation) {
    navigator.geolocation.clearWatch(state.geoWatchId);
    state.geoWatchId = null;
  }
  if (state.locationMarker) {
    state.locationMarker.remove();
    state.locationMarker = null;
  }
  state.locationOn = false;
  els.btnMapLocation.setAttribute('aria-pressed', 'false');
  els.btnMapLocation.textContent = 'Location: OFF';
}

els.btnMapLocation.addEventListener('click', () => {
  if (state.locationOn) {
    stopGeolocation();
    return;
  }
  if (!navigator.geolocation) {
    els.mapStatus.textContent = 'Geolocation is unavailable in this browser.';
    return;
  }
  state.locationOn = true;
  els.btnMapLocation.setAttribute('aria-pressed', 'true');
  els.btnMapLocation.textContent = 'Location: ON';

  state.geoWatchId = navigator.geolocation.watchPosition(
    (pos) => {
      // Snap locally to coarse ~0.05° grid (~5 km) — never uploaded anywhere.
      const coarseLat = Math.round(pos.coords.latitude / 0.05) * 0.05;
      const coarseLon = Math.round(pos.coords.longitude / 0.05) * 0.05;
      if (state.map && window.maplibregl) {
        if (!state.locationMarker) {
          state.locationMarker = new window.maplibregl.Marker({ color: '#00d9ec' })
            .setLngLat([coarseLon, coarseLat])
            .addTo(state.map);
          state.map.flyTo({ center: [coarseLon, coarseLat], zoom: 11, duration: 700 });
        } else {
          state.locationMarker.setLngLat([coarseLon, coarseLat]);
        }
      }
    },
    (err) => {
      stopGeolocation();
      els.mapStatus.textContent = `Location denied or unavailable (${err.message}). Navigate manually.`;
    },
    { enableHighAccuracy: false, maximumAge: 60000, timeout: 10000 }
  );
});

// Cleanup on page hide/unload
window.addEventListener('pagehide', () => {
  stopMic();
  stopGeolocation();
  destroyLiquidGlassSurfaces();
  if (state.lgLens) {
    state.lgLens.destroy();
    state.lgLens = null;
  }
});

// ---------------- shuding/liquid-glass Optical Surfaces ----------------

function destroyLiquidGlassSurfaces() {
  for (const h of state.lgHandles) {
    h.destroy();
  }
  state.lgHandles = [];
}

function applyLiquidGlassSurfaces() {
  destroyLiquidGlassSurfaces();
  const enabled = state.prefs.liquidGlass && !reducedMotionQuery.matches;
  const supported = supportsSvgBackdropFilter();

  if (els.btnLgToggle) {
    els.btnLgToggle.classList.toggle('active', enabled);
    els.btnLgToggle.setAttribute('aria-pressed', String(enabled));
    els.btnLgToggle.textContent = enabled ? 'Refraction: ON' : 'Refraction: OFF';
  }

  if (!enabled) {
    if (els.lgStatus) {
      els.lgStatus.textContent = reducedMotionQuery.matches
        ? 'Refraction paused (prefers-reduced-motion enabled); standard CSS frosted blur active.'
        : 'Standard CSS frosted glass active.';
    }
    return;
  }

  if (!supported) {
    if (els.lgStatus) {
      els.lgStatus.textContent = 'Browser uses CSS frosted blur fallback (SVG backdrop-filter runs in Chromium).';
    }
    return;
  }

  // Site-wide Apple Liquid Glass:
  // Hero chrome uses subtle RGB chromatic prism dispersion; content cards share a
  // lightweight cached single-pass displacement map — active tab only for 60–120 fps.
  const topbar = document.querySelector('.glass-topbar');
  const tabbar = document.querySelector('.glass-tabbar');
  if (topbar) {
    state.lgHandles.push(attachLiquidGlass(topbar, {
      strength: 0.15,
      blurPx: 22,
      saturate: 1.85,
      contrast: 1.03,
      brightness: 1.07,
      radius: 0.36,
      scaleFactor: 1.15,
      chromatic: true,
      rimStart: -0.22,
      maxDim: 240
    }));
  }
  if (tabbar) {
    state.lgHandles.push(attachLiquidGlass(tabbar, {
      strength: 0.17,
      blurPx: 22,
      saturate: 1.9,
      contrast: 1.04,
      brightness: 1.08,
      radius: 0.48,
      scaleFactor: 1.25,
      chromatic: true,
      rimStart: -0.24,
      maxDim: 240
    }));
  }

  const activePanelId = state.activeTab.replace(/^tab-/, 'panel-');
  const activePanel = $(activePanelId);
  if (activePanel) {
    const cards = activePanel.querySelectorAll('.glass-card');
    for (const card of cards) {
      // Keep MapLibre WebGL canvas container crisp with CSS glass chrome only on outer card edges.
      if (card.classList.contains('map-card')) continue;
      const isHero = card.classList.contains('gauge-card');
      state.lgHandles.push(attachLiquidGlass(card, {
        strength: isHero ? 0.14 : 0.10,
        blurPx: isHero ? 24 : 20,
        saturate: 1.8,
        contrast: 1.02,
        brightness: 1.06,
        radius: card.classList.contains('status-strip-card') ? 0.46 : 0.34,
        scaleFactor: isHero ? 1.05 : 0.85,
        chromatic: isHero,
        rimStart: isHero ? -0.20 : -0.18,
        maxDim: isHero ? 200 : 140
      }));
    }
  }

  if (els.lgStatus) {
    els.lgStatus.textContent = `Apple Liquid Glass active on ${state.lgHandles.length} visible surfaces (cached lightweight GPU shader).`;
  }
}

function setupSpecularGlint() {
  if (reducedMotionQuery.matches || !window.matchMedia('(pointer: fine)').matches) return;
  const cards = document.querySelectorAll('.glass-card');
  for (const card of cards) {
    card.addEventListener('pointermove', (e) => {
      const rect = card.getBoundingClientRect();
      card.style.setProperty('--mx', `${e.clientX - rect.left}px`);
      card.style.setProperty('--my', `${e.clientY - rect.top}px`);
      card.style.setProperty('--glint-opacity', '1');
    });
    card.addEventListener('pointerleave', () => {
      card.style.setProperty('--glint-opacity', '0');
    });
  }
}

if (typeof ResizeObserver === 'function' && els.tablist) {
  const tabRo = new ResizeObserver(() => {
    const active = $(state.activeTab);
    if (active) positionTabIndicator(active, true);
  });
  tabRo.observe(els.tablist);
}

window.addEventListener('resize', () => {
  const active = $(state.activeTab);
  if (active) positionTabIndicator(active, true);
});

function setLiquidGlassLens(visible) {
  if (visible) {
    if (!state.lgLens) {
      state.lgLens = new LiquidGlassLens({ width: 240, height: 140 }).appendTo(document.body);
      window.liquidGlass = state.lgLens;
    }
  } else if (state.lgLens) {
    state.lgLens.destroy();
    state.lgLens = null;
    if (window.liquidGlass) delete window.liquidGlass;
  }
  if (els.btnLgLens) {
    els.btnLgLens.classList.toggle('active', Boolean(state.lgLens));
    els.btnLgLens.setAttribute('aria-pressed', String(Boolean(state.lgLens)));
    els.btnLgLens.textContent = state.lgLens ? 'Hide Glass Lens' : 'Show Glass Lens';
  }
}

if (els.btnLgToggle) {
  els.btnLgToggle.addEventListener('click', () => {
    state.prefs.liquidGlass = !state.prefs.liquidGlass;
    savePrefs();
    applyLiquidGlassSurfaces();
  });
}

if (els.btnLgLens) {
  els.btnLgLens.addEventListener('click', () => {
    setLiquidGlassLens(!state.lgLens);
  });
}

// ---------------- Boot ----------------

syncPrefsUi();
applyTheme(getStoredTheme(), false);
renderSessions();
setIdleUi();
highlightActiveCityChip();
applyLiquidGlassSurfaces();
setupSpecularGlint();
requestAnimationFrame(() => positionTabIndicator($(state.activeTab), true));
