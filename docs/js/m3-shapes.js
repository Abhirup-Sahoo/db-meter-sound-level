/**
 * Original Material 3 Expressive geometric shape & harmonic morph engine
 * for dB Meter – Sound Level (Web Edition).
 *
 * Uses polar harmonic equations and superellipses generated procedurally in JS.
 * Respects prefers-reduced-motion.
 */

const SVG_NS = 'http://www.w3.org/2000/svg';
const POINTS = 64;

const SHAPES = {
  squircle: { type: 'super', n: 3.6 },
  clover4: { type: 'harm', lobes: 4, amp: 0.145, phase: Math.PI / 4 },
  pebble5: { type: 'harm', lobes: 5, amp: 0.08, phase: -Math.PI / 2 },
  blossom6: { type: 'harm', lobes: 6, amp: 0.125, phase: 0 },
  gem7: { type: 'harm', lobes: 7, amp: 0.09, phase: Math.PI / 2 },
  scallop8: { type: 'harm', lobes: 8, amp: 0.085, phase: 0 },
  burst10: { type: 'harm', lobes: 10, amp: 0.075, phase: 0 },
  softTri3: { type: 'harm', lobes: 3, amp: 0.12, phase: -Math.PI / 2 }
};

export const SHAPE_NAMES = Object.keys(SHAPES);

const RAD_CACHE = new Map();

function radiiFor(name) {
  if (RAD_CACHE.has(name)) return RAD_CACHE.get(name);
  const spec = SHAPES[name] || SHAPES.scallop8;
  const arr = new Float32Array(POINTS);
  for (let i = 0; i < POINTS; i++) {
    const theta = (2 * Math.PI * i) / POINTS;
    if (spec.type === 'super') {
      const c = Math.abs(Math.cos(theta));
      const s = Math.abs(Math.sin(theta));
      arr[i] = (1 / Math.pow(Math.pow(c, spec.n) + Math.pow(s, spec.n), 1 / spec.n)) * 0.94;
    } else {
      const wave = Math.cos(spec.lobes * (theta + spec.phase));
      arr[i] = ((1 + spec.amp * wave) / (1 + spec.amp)) * 0.94;
    }
  }
  RAD_CACHE.set(name, arr);
  return arr;
}

function buildClosedPath(radii) {
  const pts = new Array(POINTS);
  for (let i = 0; i < POINTS; i++) {
    const theta = (2 * Math.PI * i) / POINTS;
    pts[i] = [radii[i] * Math.cos(theta), radii[i] * Math.sin(theta)];
  }
  let d = `M${pts[0][0].toFixed(3)},${pts[0][1].toFixed(3)}`;
  for (let i = 0; i < POINTS; i++) {
    const p0 = pts[(i + POINTS - 1) % POINTS];
    const p1 = pts[i];
    const p2 = pts[(i + 1) % POINTS];
    const p3 = pts[(i + 2) % POINTS];
    const cp1x = p1[0] + (p2[0] - p0[0]) / 6;
    const cp1y = p1[1] + (p2[1] - p0[1]) / 6;
    const cp2x = p2[0] - (p3[0] - p1[0]) / 6;
    const cp2y = p2[1] - (p3[1] - p1[1]) / 6;
    d += `C${cp1x.toFixed(3)},${cp1y.toFixed(3)} ${cp2x.toFixed(3)},${cp2y.toFixed(3)} ${p2[0].toFixed(3)},${p2[1].toFixed(3)}`;
  }
  return d + 'Z';
}

export function createShapeSvg(name, className = 'm3-blob') {
  const svg = document.createElementNS(SVG_NS, 'svg');
  svg.setAttribute('viewBox', '-1 -1 2 2');
  svg.setAttribute('aria-hidden', 'true');
  svg.setAttribute('focusable', 'false');
  svg.classList.add(className);
  const path = document.createElementNS(SVG_NS, 'path');
  path.setAttribute('d', buildClosedPath(radiiFor(name)));
  svg.appendChild(path);
  return { svg, path };
}

class ShapeMorpher {
  constructor(pathEl, initialName) {
    this.pathEl = pathEl;
    this.current = new Float32Array(radiiFor(initialName));
    this.raf = 0;
  }

  morphTo(targetName, durationMs = 620) {
    if (this.raf) cancelAnimationFrame(this.raf);
    const target = radiiFor(targetName);
    if (durationMs <= 0) {
      this.current.set(target);
      this.pathEl.setAttribute('d', buildClosedPath(this.current));
      return;
    }
    const start = new Float32Array(this.current);
    const t0 = performance.now();
    const step = (now) => {
      const u = Math.min(1, (now - t0) / durationMs);
      const q = u - 1;
      const e = 1 + 2.1 * q * q * q + 1.1 * q * q;
      for (let i = 0; i < POINTS; i++) {
        this.current[i] = start[i] + (target[i] - start[i]) * e;
      }
      this.pathEl.setAttribute('d', buildClosedPath(this.current));
      if (u < 1) this.raf = requestAnimationFrame(step);
      else this.raf = 0;
    };
    this.raf = requestAnimationFrame(step);
  }
}

export function initM3ExpressiveShapes(reducedMotion = false) {
  const iconHolders = document.querySelectorAll('.feature-icon, .m3-badge');
  const morphState = new WeakMap();

  iconHolders.forEach((holder, idx) => {
    if (holder.querySelector('.m3-blob')) return;
    const baseShape = holder.dataset.shape || SHAPE_NAMES[idx % SHAPE_NAMES.length];
    const altShape = SHAPE_NAMES[(SHAPE_NAMES.indexOf(baseShape) + 3) % SHAPE_NAMES.length];
    const { svg, path } = createShapeSvg(baseShape, 'm3-blob');
    holder.insertBefore(svg, holder.firstChild);
    holder.classList.add('m3-shaped');
    morphState.set(holder, {
      morph: new ShapeMorpher(path, baseShape),
      svg,
      baseShape,
      altShape,
      angle: 0
    });
  });

  const triggerHost = (el, active) => {
    const holder = el.classList.contains('m3-shaped') ? el : el.querySelector('.m3-shaped');
    if (!holder) return;
    const st = morphState.get(holder);
    if (!st) return;
    st.morph.morphTo(active ? st.altShape : st.baseShape, reducedMotion ? 0 : 620);
    st.angle += active ? 28 : -28;
    if (!reducedMotion) {
      st.svg.style.transform = `rotate(${st.angle}deg) scale(${active ? 1.1 : 1})`;
    }
    holder.classList.toggle('is-hot', active);
  };

  document.addEventListener('pointerover', (e) => {
    const card = e.target.closest?.('.feature-card, .spec-card, .faq-help-card, .dl-card, .stat-pill, .hero-chips li');
    if (!card || card._m3Hot) return;
    card._m3Hot = true;
    triggerHost(card, true);
    if (e.pointerType !== 'mouse') {
      setTimeout(() => {
        triggerHost(card, false);
        card._m3Hot = false;
      }, 950);
    }
  });

  document.addEventListener('pointerout', (e) => {
    const card = e.target.closest?.('.feature-card, .spec-card, .faq-help-card, .dl-card, .stat-pill, .hero-chips li');
    if (!card || !card._m3Hot || e.pointerType !== 'mouse') return;
    if (e.relatedTarget && card.contains(e.relatedTarget)) return;
    triggerHost(card, false);
    card._m3Hot = false;
  });

  // Populate static / morphing decorative shapes (hero art, carousel stage, ambient scroll shapes)
  const decoHosts = document.querySelectorAll('[data-m3-deco]');
  const decoMap = new Map();
  decoHosts.forEach((el) => {
    if (el.querySelector('svg')) return;
    const shapeName = el.dataset.m3Deco || 'blossom6';
    const { svg, path } = createShapeSvg(shapeName, 'm3-deco-svg');
    el.appendChild(svg);
    decoMap.set(el, { svg, morph: new ShapeMorpher(path, shapeName), name: shapeName });
  });

  // Gentle scroll-linked rotation on ambient shapes (GPU transform only)
  const ambItems = Array.from(document.querySelectorAll('[data-scroll-rot]'));
  if (ambItems.length && !reducedMotion) {
    let ticking = false;
    const onScroll = () => {
      if (ticking) return;
      ticking = true;
      requestAnimationFrame(() => {
        const y = window.scrollY || 0;
        for (const item of ambItems) {
          const speed = Number(item.dataset.scrollRot) || 0.04;
          const shift = Number(item.dataset.scrollShift) || 0;
          item.style.transform = `translate3d(0, ${(y * shift).toFixed(1)}px, 0) rotate(${(y * speed).toFixed(2)}deg)`;
        }
        ticking = false;
      });
    };
    window.addEventListener('scroll', onScroll, { passive: true });
    onScroll();
  }

  return {
    morphDeco(el, targetShape, durationMs = 760) {
      const rec = decoMap.get(el);
      if (!rec) return;
      rec.morph.morphTo(targetShape, reducedMotion ? 0 : durationMs);
    }
  };
}
