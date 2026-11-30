// Smooth scrolling (Lenis), scroll-linked animation (GSAP) and spring gestures (Motion).
// None of it runs for a visitor who asked for reduced motion, and no content depends on it: only this script
// ever fades anything out, and only below the fold, so a page without it is complete.
// It fades with opacity alone, never visibility: a block that waits to rise in must stay readable by screen readers
// and findable by the browser's find-in-page.
import Lenis from 'lenis';
import { hover, spring } from 'motion';
import { animate } from 'motion/mini';
import { gsap, ScrollTrigger } from './gsap';

const dir = document.documentElement.dir === 'rtl' ? -1 : 1;

/** The explanatory drawings: each builds the timeline that plays once when it scrolls into view. */
const drawings: Record<string, (el: HTMLElement) => gsap.core.Timeline> = {
  // The reminder window fills up to "now", then the snooze marks appear, each still inside the window.
  window: (el) => {
    const travel = () => -dir * 0.582 * el.offsetWidth; // "now" sits 58.2% along the window
    return gsap
      .timeline({ defaults: { ease: 'power3.out' } })
      .from(el.querySelector('.fill'), {
        scaleX: 0,
        transformOrigin: dir > 0 ? 'left center' : 'right center',
        duration: 1.2,
      })
      .from(el.querySelectorAll('.knob, .tl-now'), { x: travel, duration: 1.2 }, 0)
      .from(el.querySelector('.tl-now'), { opacity: 0, duration: 0.5 }, 0.5) // it starts over the Dhuhr label
      .from(el.querySelectorAll('.snooze > *'), { opacity: 0, y: -6, duration: 0.4, stagger: 0.12 }, 0.9);
  },
  // The needle leaves north and settles on the Qibla bearing.
  compass: (el) =>
    gsap
      .timeline()
      .from(el.querySelector('.needle'), { rotation: 0, svgOrigin: '100 100', duration: 1.6, ease: 'power3.out' }),
  // The sun sinks to 18 degrees below the horizon, the angle that starts Fajr.
  twilight: (el) => {
    const angle = el.querySelector<SVGPathElement>('.angle');
    const length = angle?.getTotalLength() ?? 0;
    return gsap
      .timeline({ defaults: { duration: 1.4, ease: 'power2.inOut' } })
      .from(el.querySelector('.dip'), { rotation: 0, svgOrigin: '40 90' })
      .fromTo(angle, { strokeDasharray: length, strokeDashoffset: length }, { strokeDashoffset: 0 }, 0);
  },
  // The bottom sheet rises over the dimmed screen, the way it opens on a phone.
  sheet: (el) =>
    gsap
      .timeline({ defaults: { duration: 0.7, ease: 'power3.out' } })
      .from(el.querySelector('.scrim'), { opacity: 0 })
      .from(el.querySelector('.sheet-demo'), { yPercent: 100 }, 0.1),
};

if (matchMedia('(prefers-reduced-motion: no-preference)').matches) {
  // Lenis eases the wheel; ScrollTrigger reads its position on GSAP's ticker, so both run on one clock.
  // It honours scroll-padding for the sticky nav, and leaves touch scrolling native.
  const lenis = new Lenis({ anchors: true });
  lenis.on('scroll', ScrollTrigger.update);
  gsap.ticker.add((time) => lenis.raf(time * 1000));
  gsap.ticker.lagSmoothing(0);

  // Blocks below the fold rise into place as they arrive.
  const below = gsap.utils
    .toArray<HTMLElement>('[data-reveal]')
    .filter((el) => el.getBoundingClientRect().top > innerHeight);
  if (below.length) {
    gsap.set(below, { opacity: 0, y: 28 });
    ScrollTrigger.batch(below, {
      start: 'top 90%',
      once: true,
      onEnter: (batch) =>
        gsap.to(batch, {
          opacity: 1,
          y: 0,
          duration: 0.9,
          ease: 'power3.out',
          stagger: 0.08,
          clearProps: 'opacity,transform', // hand the element back to CSS, so hover transforms still work
        }),
    });
  }

  for (const el of document.querySelectorAll<HTMLElement>('[data-anim]')) {
    const timeline = drawings[el.dataset.anim ?? '']?.(el).pause();
    if (!timeline) continue;
    ScrollTrigger.create({ trigger: el, start: 'top 75%', once: true, onEnter: () => timeline.play() });
    // A pointer over the drawing's cell plays it again.
    hover(el.closest('[data-cell]'), () => {
      timeline.restart();
    });
  }

  // The sun and the moon swell under the pointer: they are the theme switch.
  hover('svg[data-live] .orb', (orb) => {
    animate(orb, { scale: 1.18 }, { type: spring, stiffness: 320, damping: 16 });
    return () => animate(orb, { scale: 1 }, { type: spring, stiffness: 320, damping: 22 });
  });
}
