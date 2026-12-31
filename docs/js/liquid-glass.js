/**
 * Lightweight Apple-Style Liquid Glass optical engine for dB Meter – Sound Level
 *
 * Adapted from https://github.com/shuding/liquid-glass (MIT License, © 2025 Shu Ding)
 * Optimized for site-wide 60–120 fps performance:
 * - Cached displacement-map PNG pool (reuses identical aspect buckets with zero recomputation)
 * - Fast single-pass SVG displacement for content cards + subtle RGB prism dispersion for hero chrome
 * - Automatic active-tab scoping & ResizeObserver reuse so hidden panels cost zero GPU work
 *
 * MIT License
 * Copyright (c) 2025 Shu Ding
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

const SVG_NS = 'http://www.w3.org/2000/svg';
const XLINK_NS = 'http://www.w3.org/1999/xlink';

// Shared in-memory displacement map cache keyed by bucketed dimensions + curve parameters.
const MAP_CACHE = new Map();
const MAX_CACHE_ENTRIES = 28;

export function smoothStep(a, b, t) {
  const clamped = Math.max(0, Math.min(1, (t - a) / (b - a)));
  return clamped * clamped * (3 - 2 * clamped);
}

export function length(x, y) {
  return Math.sqrt(x * x + y * y);
}

export function roundedRectSDF(x, y, width, height, radius) {
  const qx = Math.abs(x) - width + radius;
  const qy = Math.abs(y) - height + radius;
  return Math.min(Math.max(qx, qy), 0) + length(Math.max(qx, 0), Math.max(qy, 0)) - radius;
}

export function texture(x, y) {
  return { type: 't', x, y };
}

function generateId() {
  return 'lg-' + Math.random().toString(36).slice(2, 10);
}

/**
 * Chromium-based engines evaluate `backdrop-filter: url(#svgFilter)`.
 * Firefox/Safari gracefully keep the Apple-style CSS frosted blur + specular rim.
 */
export function supportsSvgBackdropFilter() {
  if (typeof CSS === 'undefined' || typeof CSS.supports !== 'function') return false;
  const hasBackdrop = CSS.supports('backdrop-filter', 'url(#lg-test)') ||
    CSS.supports('-webkit-backdrop-filter', 'url(#lg-test)');
  const isChromium = typeof navigator !== 'undefined' &&
    (/Chrome\/|Edg\/|Chromium\//.test(navigator.userAgent)) &&
    !/Firefox\//.test(navigator.userAgent);
  return hasBackdrop && isChromium;
}

function makeEl(tag, attrs = {}) {
  const el = document.createElementNS(SVG_NS, tag);
  for (const [k, v] of Object.entries(attrs)) {
    el.setAttribute(k, String(v));
  }
  return el;
}

/**
 * Single shared SVG defs container keeps the DOM ultra-lightweight even with
 * Liquid Glass active on every visible surface on the page.
 */
let sharedSvgRoot = null;
let sharedDefs = null;

function ensureSharedDefs() {
  if (sharedSvgRoot && sharedDefs && sharedSvgRoot.isConnected) {
    return sharedDefs;
  }
  sharedSvgRoot = makeEl('svg', {
    xmlns: SVG_NS,
    width: 0,
    height: 0,
    'aria-hidden': 'true'
  });
  sharedSvgRoot.classList.add('lg-svg-defs');
  sharedDefs = makeEl('defs');
  sharedSvgRoot.appendChild(sharedDefs);
  document.body.appendChild(sharedSvgRoot);
  return sharedDefs;
}

function createFilterNode(id, width, height, chromatic = false) {
  const filter = makeEl('filter', {
    id: `${id}_filter`,
    filterUnits: 'userSpaceOnUse',
    colorInterpolationFilters: 'sRGB',
    x: 0,
    y: 0,
    width,
    height
  });

  const feImage = makeEl('feImage', {
    id: `${id}_map`,
    x: 0,
    y: 0,
    width,
    height,
    preserveAspectRatio: 'none',
    result: 'map'
  });

  const dispNodes = [];

  if (chromatic) {
    const channels = [
      { key: 'r', matrix: '1 0 0 0 0  0 0 0 0 0  0 0 0 0 0  0 0 0 1 0', mul: 1.18 },
      { key: 'g', matrix: '0 0 0 0 0  0 1 0 0 0  0 0 0 0 0  0 0 0 1 0', mul: 1.00 },
      { key: 'b', matrix: '0 0 0 0 0  0 0 0 0 0  0 0 1 0 0  0 0 0 1 0', mul: 0.84 }
    ];
    filter.appendChild(feImage);
    for (const ch of channels) {
      const disp = makeEl('feDisplacementMap', {
        in: 'SourceGraphic',
        in2: 'map',
        xChannelSelector: 'R',
        yChannelSelector: 'G',
        scale: '0',
        result: `disp_${ch.key}`
      });
      dispNodes.push({ node: disp, mul: ch.mul });
      filter.append(
        disp,
        makeEl('feColorMatrix', {
          in: `disp_${ch.key}`,
          type: 'matrix',
          values: ch.matrix,
          result: `ch_${ch.key}`
        })
      );
    }
    filter.append(
      makeEl('feBlend', { in: 'ch_r', in2: 'ch_g', mode: 'screen', result: 'rg' }),
      makeEl('feBlend', { in: 'rg', in2: 'ch_b', mode: 'screen', result: 'out' })
    );
  } else {
    const disp = makeEl('feDisplacementMap', {
      in: 'SourceGraphic',
      in2: 'map',
      xChannelSelector: 'R',
      yChannelSelector: 'G',
      scale: '0'
    });
    dispNodes.push({ node: disp, mul: 1.0 });
    filter.append(feImage, disp);
  }

  ensureSharedDefs().appendChild(filter);
  return { filter, feImage, dispNodes };
}

function setMapData(bundle, dataUrl, baseScale) {
  bundle.feImage.setAttribute('href', dataUrl);
  bundle.feImage.setAttributeNS(XLINK_NS, 'href', dataUrl);
  for (const item of bundle.dispNodes) {
    item.node.setAttribute('scale', (baseScale * item.mul).toFixed(2));
  }
}

function getOrRenderDisplacementMap({ width, height, fragment, scaleFactor = 1.0, maxDim = 180, cacheKey }) {
  if (cacheKey && MAP_CACHE.has(cacheKey)) {
    const cached = MAP_CACHE.get(cacheKey);
    return {
      dataUrl: cached.dataUrl,
      scale: cached.normScale * Math.max(width, height) * scaleFactor
    };
  }

  const longest = Math.max(width, height, 1);
  const ratio = longest > maxDim ? maxDim / longest : 1;
  const w = Math.max(20, Math.round(width * ratio));
  const h = Math.max(20, Math.round(height * ratio));

  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d');
  if (!ctx) return null;

  const data = new Uint8ClampedArray(w * h * 4);
  const rawValues = new Float32Array(w * h * 2);
  let maxNormDisp = 0;

  let rIdx = 0;
  for (let y = 0; y < h; y++) {
    const v = y / h;
    for (let x = 0; x < w; x++) {
      const u = x / w;
      const pos = fragment({ x: u, y: v });
      // Resolution-independent normalized displacement so cached maps scale accurately.
      const ndx = (pos.x * w - x) / Math.max(w, h);
      const ndy = (pos.y * h - y) / Math.max(w, h);
      const absDx = Math.abs(ndx);
      const absDy = Math.abs(ndy);
      if (absDx > maxNormDisp) maxNormDisp = absDx;
      if (absDy > maxNormDisp) maxNormDisp = absDy;
      rawValues[rIdx++] = ndx;
      rawValues[rIdx++] = ndy;
    }
  }

  const denom = maxNormDisp || 1;
  let p = 0;
  for (let i = 0; i < data.length; i += 4) {
    const r = Math.max(0, Math.min(1, rawValues[p++] / denom + 0.5));
    const g = Math.max(0, Math.min(1, rawValues[p++] / denom + 0.5));
    data[i] = Math.round(r * 255);
    data[i + 1] = Math.round(g * 255);
    data[i + 2] = 0;
    data[i + 3] = 255;
  }

  ctx.putImageData(new ImageData(data, w, h), 0, 0);
  const dataUrl = canvas.toDataURL('image/png');
  const normScale = Math.max(0.0001, maxNormDisp * 0.5);

  if (cacheKey) {
    if (MAP_CACHE.size >= MAX_CACHE_ENTRIES) {
      const oldest = MAP_CACHE.keys().next().value;
      MAP_CACHE.delete(oldest);
    }
    MAP_CACHE.set(cacheKey, { dataUrl, normScale });
  }

  return {
    dataUrl,
    scale: normScale * Math.max(width, height) * scaleFactor
  };
}

/**
 * Apple Liquid Glass convex bezel curve:
 * crystal-clear across the center for crisp text & charts, smooth optical refraction at the rim.
 */
function appleBezelFragment(strength = 0.14, radius = 0.42, rimStart = -0.22) {
  return (uv) => {
    const ix = uv.x - 0.5;
    const iy = uv.y - 0.5;
    const d = roundedRectSDF(ix, iy, 0.43, 0.37, radius);
    const rim = smoothStep(rimStart, 0.05, d);
    const curve = rim * rim;
    const warp = 1 - curve * strength;
    return texture(ix * warp + 0.5, iy * warp + 0.5);
  };
}

/**
 * Smooth convex magnifying droplet curve for the draggable Liquid Glass lens.
 */
function appleLensFragment() {
  return (uv) => {
    const ix = uv.x - 0.5;
    const iy = uv.y - 0.5;
    const d = roundedRectSDF(ix, iy, 0.32, 0.24, 0.48);
    const bevel = smoothStep(0.35, -0.05, d);
    const center = smoothStep(0.55, 0.0, length(ix, iy));
    const zoom = 0.90 + 0.10 * (1 - center) - (1 - bevel) * 0.22;
    return texture(ix * zoom + 0.5, iy * zoom + 0.5);
  };
}

/**
 * Attach lightweight Apple-style Liquid Glass refraction to any visible surface.
 */
export function attachLiquidGlass(element, options = {}) {
  if (!element || !supportsSvgBackdropFilter()) {
    return { supported: false, update() {}, destroy() {} };
  }

  const id = generateId();
  const strength = Number.isFinite(options.strength) ? options.strength : 0.12;
  const blurPx = Number.isFinite(options.blurPx) ? options.blurPx : 18;
  const saturate = Number.isFinite(options.saturate) ? options.saturate : 1.8;
  const contrast = Number.isFinite(options.contrast) ? options.contrast : 1.03;
  const brightness = Number.isFinite(options.brightness) ? options.brightness : 1.06;
  const radius = Number.isFinite(options.radius) ? options.radius : 0.40;
  const scaleFactor = Number.isFinite(options.scaleFactor) ? options.scaleFactor : 1.0;
  const chromatic = Boolean(options.chromatic);
  const rimStart = Number.isFinite(options.rimStart) ? options.rimStart : -0.20;
  const maxDim = Number.isFinite(options.maxDim) ? options.maxDim : (chromatic ? 240 : 160);
  const fragment = options.fragment || appleBezelFragment(strength, radius, rimStart);

  const bundle = createFilterNode(id, 100, 100, chromatic);

  let lastW = 0;
  let lastH = 0;
  let resizeTimer = null;
  let destroyed = false;

  const update = (force = false) => {
    if (destroyed) return;
    const rect = element.getBoundingClientRect();
    const width = Math.round(rect.width);
    const height = Math.round(rect.height);
    if (width < 32 || height < 24) return;
    if (!force && Math.abs(width - lastW) < 8 && Math.abs(height - lastH) < 8) return;
    lastW = width;
    lastH = height;

    bundle.filter.setAttribute('width', String(width));
    bundle.filter.setAttribute('height', String(height));
    bundle.feImage.setAttribute('width', String(width));
    bundle.feImage.setAttribute('height', String(height));

    // Bucket aspect ratio to maximize PNG displacement-map cache hits across cards.
    const aspectBucket = Math.round((width / height) * 4) / 4;
    const cacheKey = options.fragment
      ? null
      : `b_${aspectBucket}_${strength}_${radius}_${rimStart}_${maxDim}`;

    const map = getOrRenderDisplacementMap({
      width,
      height,
      fragment,
      scaleFactor,
      maxDim,
      cacheKey
    });
    if (!map) return;

    setMapData(bundle, map.dataUrl, map.scale);

    const filterCss = `url(#${id}_filter) blur(${blurPx}px) saturate(${saturate}) brightness(${brightness}) contrast(${contrast})`;
    element.style.backdropFilter = filterCss;
    element.style.webkitBackdropFilter = filterCss;
    element.classList.add('lg-active');
  };

  let ro = null;
  if (typeof ResizeObserver === 'function') {
    ro = new ResizeObserver(() => {
      if (resizeTimer) clearTimeout(resizeTimer);
      resizeTimer = setTimeout(() => update(false), 160);
    });
    ro.observe(element);
  }

  requestAnimationFrame(() => update(true));

  const destroy = () => {
    if (destroyed) return;
    destroyed = true;
    if (resizeTimer) clearTimeout(resizeTimer);
    if (ro) ro.disconnect();
    element.style.backdropFilter = '';
    element.style.webkitBackdropFilter = '';
    element.classList.remove('lg-active');
    bundle.filter.remove();
  };

  return { supported: true, id, update, destroy };
}

/**
 * Draggable Apple-style Liquid Glass convex lens with subtle RGB chromatic edge dispersion.
 */
export class LiquidGlassLens {
  constructor(options = {}) {
    this.width = options.width || 240;
    this.height = options.height || 136;
    this.offset = 10;
    this.id = generateId();
    this.fragment = options.fragment || appleLensFragment();
    this.destroyed = false;

    this.container = document.createElement('div');
    this.container.className = 'lg-lens';
    this.container.setAttribute('role', 'region');
    this.container.setAttribute('aria-label', 'Draggable Apple-style Liquid Glass lens');
    this.container.style.width = `${this.width}px`;
    this.container.style.height = `${this.height}px`;

    const badge = document.createElement('span');
    badge.className = 'lg-lens-label';
    badge.textContent = 'Drag Liquid Glass';
    this.container.appendChild(badge);

    this.bundle = createFilterNode(this.id, this.width, this.height, true);
    const map = getOrRenderDisplacementMap({
      width: this.width,
      height: this.height,
      fragment: this.fragment,
      scaleFactor: 1.15,
      maxDim: 220,
      cacheKey: `lens_${this.width}_${this.height}`
    });
    if (map) {
      setMapData(this.bundle, map.dataUrl, map.scale);
    }

    const filterCss = `url(#${this.id}_filter) blur(0.6px) saturate(1.5) brightness(1.10) contrast(1.03)`;
    this.container.style.backdropFilter = filterCss;
    this.container.style.webkitBackdropFilter = filterCss;

    this._bindEvents();
  }

  _constrain(x, y) {
    const minX = this.offset;
    const maxX = Math.max(minX, window.innerWidth - this.width - this.offset);
    const minY = this.offset;
    const maxY = Math.max(minY, window.innerHeight - this.height - this.offset);
    return {
      x: Math.max(minX, Math.min(maxX, x)),
      y: Math.max(minY, Math.min(maxY, y))
    };
  }

  _bindEvents() {
    let dragging = false;
    let startX = 0;
    let startY = 0;
    let initialX = 0;
    let initialY = 0;

    this._onPointerDown = (e) => {
      if (e.button !== undefined && e.button !== 0) return;
      dragging = true;
      this.container.classList.add('dragging');
      startX = e.clientX;
      startY = e.clientY;
      const rect = this.container.getBoundingClientRect();
      initialX = rect.left;
      initialY = rect.top;
      if (this.container.setPointerCapture && e.pointerId !== undefined) {
        try { this.container.setPointerCapture(e.pointerId); } catch (_) {}
      }
      e.preventDefault();
    };

    this._onPointerMove = (e) => {
      if (!dragging) return;
      const pos = this._constrain(initialX + (e.clientX - startX), initialY + (e.clientY - startY));
      this.container.style.left = `${pos.x}px`;
      this.container.style.top = `${pos.y}px`;
      this.container.style.transform = 'none';
    };

    this._onPointerUp = () => {
      dragging = false;
      this.container.classList.remove('dragging');
    };

    this._onResize = () => {
      const rect = this.container.getBoundingClientRect();
      const pos = this._constrain(rect.left, rect.top);
      if (Math.abs(rect.left - pos.x) > 1 || Math.abs(rect.top - pos.y) > 1) {
        this.container.style.left = `${pos.x}px`;
        this.container.style.top = `${pos.y}px`;
        this.container.style.transform = 'none';
      }
    };

    this.container.addEventListener('pointerdown', this._onPointerDown);
    document.addEventListener('pointermove', this._onPointerMove);
    document.addEventListener('pointerup', this._onPointerUp);
    document.addEventListener('pointercancel', this._onPointerUp);
    window.addEventListener('resize', this._onResize);
  }

  appendTo(parent = document.body) {
    parent.appendChild(this.container);
    return this;
  }

  destroy() {
    if (this.destroyed) return;
    this.destroyed = true;
    this.container.removeEventListener('pointerdown', this._onPointerDown);
    document.removeEventListener('pointermove', this._onPointerMove);
    document.removeEventListener('pointerup', this._onPointerUp);
    document.removeEventListener('pointercancel', this._onPointerUp);
    window.removeEventListener('resize', this._onResize);
    this.bundle.filter.remove();
    this.container.remove();
  }
}
