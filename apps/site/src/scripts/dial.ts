// The live sun-path dial (DayArc with a `live` prop). One number drives each dial: the sun's arc angle.
// The moon sits opposite the sun, so whichever is above the horizon is the body the visitor sees: the sun in the
// light theme, the moon in the dark theme. Switching theme turns the dial half a turn (one sets, the other rises).
// Without this script the drawing stays at the example time, which is also where reduced motion leaves the scroll.
import { SAMPLE_DAY } from '../lib/sample-day';
import { at, type CardCopy, cardLines, CX, height, HY, marksAround, RX, RY, sunArcAt } from '../lib/sky';
import { gsap, ScrollTrigger } from './gsap';
import { theme, toggleTheme } from './theme';

const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
const mod = (n: number, m: number) => ((n % m) + m) % m;
const smooth = (lo: number, hi: number, x: number) => {
  const t = Math.min(1, Math.max(0, (x - lo) / (hi - lo)));
  return t * t * (3 - 2 * t);
};

/** The angle that puts the right body above the horizon: the sun in the light theme, the moon in the dark theme. */
const facing = (sunArc: number) => (height(sunArc) > 0 === (theme() === 'light') ? sunArc : sunArc - 180);

function mount(svg: SVGSVGElement) {
  const byClock = svg.dataset.live === 'clock'; // otherwise the page scroll carries the body across the sky
  const host = svg.closest<HTMLElement>('[data-sky]') ?? document.body;
  const [sun, ghost, moon, alidade, elapsed] = ['.sun', '.ghost', '.moon', '.alidade', '.elapsed'].map((selector) =>
    svg.querySelector(selector),
  );
  const marks = [...host.querySelectorAll('[data-key]')];
  const card = host.querySelector<HTMLElement>('[data-card]');
  const copy = card && (JSON.parse(card.dataset.card ?? '{}') as CardCopy);
  let shown = '';

  const target = () => {
    // The scroll carries this one from the eastern horizon; with reduced motion it rests at the example time instead.
    if (!byClock) return facing(still ? SAMPLE_DAY.sunArc : 180);
    const now = new Date();
    return facing(sunArcAt(now.getHours() * 60 + now.getMinutes()));
  };
  // Starts where the server drew it, so the first frame does not jump.
  const dial = { arc: facing(SAMPLE_DAY.sunArc), progress: 0 };

  const render = () => {
    // Scrolling moves time forward until the visible body reaches the western horizon.
    const arc = dial.arc - dial.progress * (byClock ? mod(target(), 180) : 180);
    const h = height(arc);
    const place = (el: Element | null | undefined, deg: number) =>
      el?.setAttribute('transform', `translate(${at(deg).join(' ')})`);
    place(sun, arc);
    place(ghost, arc);
    place(moon, arc + 180);
    const [x, y] = at(h >= 0 ? arc : arc + 180);
    alidade?.setAttribute('x2', String(x));
    alidade?.setAttribute('y2', String(y));
    elapsed?.setAttribute('d', `M${CX - RX} ${HY} A${RX} ${RY} 0 0 1 ${x} ${y}`);
    svg.dataset.up = h >= 0 ? 'sun' : 'moon';
    svg.style.setProperty('--up', String(smooth(-0.06, 0.06, h)));
    host.style.setProperty('--night', String(1 - smooth(-0.3, 0.2, h))); // twilight: the sky darkens after the sun sets
    host.style.setProperty('--low', String(1 - Math.min(1, Math.abs(h) / 0.45))); // the horizon warms near sunrise and sunset

    const { key } = marksAround(arc).last;
    if (key === shown) return;
    shown = key;
    for (const mark of marks) mark.classList.toggle('now', mark.getAttribute('data-key') === key);
    if (!card || !copy) return;
    const open = cardLines(copy, arc);
    card.querySelectorAll('[data-line]').forEach((line, i) => (line.textContent = open.lines[i] ?? ''));
    card.toggleAttribute('data-waiting', open.waiting);
  };

  const settle = () => {
    // The shortest way round, except that a half turn always goes forward (clockwise), as the sun does.
    const to = dial.arc + mod(target() - dial.arc + 190, 360) - 190;
    if (still) {
      dial.arc = to;
      render();
    } else {
      gsap.to(dial, { arc: to, duration: 1.4, ease: 'power3.inOut', overwrite: true, onUpdate: render });
    }
  };

  if (!still) {
    ScrollTrigger.create({
      trigger: svg,
      start: byClock ? 'clamp(center center)' : 'top bottom',
      end: 'bottom top',
      onUpdate: (self) => {
        dial.progress = self.progress;
        render();
      },
    });
  }
  document.addEventListener('themechange', settle);
  if (byClock) setInterval(settle, 60_000);
  svg.addEventListener('click', (event) => {
    if ((event.target as Element).closest('.sun, .moon, .ghost')) toggleTheme();
  });
  svg.classList.add('is-live');
  settle();
}

document.querySelectorAll<SVGSVGElement>('svg[data-live]').forEach(mount);
