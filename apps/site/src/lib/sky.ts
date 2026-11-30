// Geometry and time model of the sun-path drawing. The server-rendered SVG (DayArc.astro) and the live dial
// script (scripts/dial.ts) both read it, so the drawing and its motion cannot drift apart.
// Arc angles: 180 is the eastern horizon, 90 the top, 0 the western horizon; past those the path runs below it.
import { SAMPLE_DAY } from './sample-day';

export const CX = 400;
export const HY = 370; // horizon
export const RX = 330;
export const RY = 280; // day arc height
export const RY_NIGHT = 100;

const rad = (deg: number) => (deg * Math.PI) / 180;
const r1 = (n: number) => Math.round(n * 10) / 10;

export const at = (deg: number) => {
  const s = Math.sin(rad(deg));
  return [r1(CX + RX * Math.cos(rad(deg))), r1(HY - (s >= 0 ? RY : RY_NIGHT) * s)] as const;
};

/** Height of an arc angle above the horizon: 1 at the top, 0 on the horizon, -1 at the lowest point. */
export const height = (deg: number) => Math.sin(rad(deg));

const marks = SAMPLE_DAY.prayers;
const fajr = marks[0];
const minutes = (hhmm: string) => Number(hhmm.slice(0, 2)) * 60 + Number(hhmm.slice(3));
/** Degrees the sun has travelled since Fajr: 0 at Fajr, rising to 360 at the next Fajr. */
const travelled = (deg: number) => (((fajr.arc - deg) % 360) + 360) % 360;

// One day of (minute, degrees travelled) knots, closed by the next day's Fajr.
const knots = [
  ...marks.map((m) => [minutes(m.time), travelled(m.arc)] as const),
  [minutes(fajr.time) + 1440, 360] as const,
];

/** Where the sun sits on the example day at a wall-clock minute (0 to 1439), interpolated between the marks. */
export const sunArcAt = (minute: number) => {
  const m = minute < knots[0][0] ? minute + 1440 : minute; // before Fajr still belongs to last night
  const i = knots.findIndex(([t]) => t > m);
  const [t0, d0] = knots[i - 1];
  const [t1, d1] = knots[i];
  return fajr.arc - (d0 + ((m - t0) / (t1 - t0)) * (d1 - d0));
};

/** The mark the sun passed last and the one it reaches next, for a sun at this arc angle. */
export const marksAround = (deg: number) => {
  const d = travelled(deg);
  const i = marks.findLastIndex((m) => travelled(m.arc) <= d);
  return { last: marks[i], next: marks[(i + 1) % marks.length] };
};

/** The words of the hero's reminder card, with {prayer} and {time} slots (i18n: hero.card). */
export interface CardCopy {
  begun: string;
  until: string;
  next: string;
  at: string;
  names: Record<string, string>;
}

const fill = (template: string, values: Record<string, string>) =>
  template.replace(/\{(\w+)\}/g, (_, key: string) => values[key] ?? '');

/** The reminder card's two lines for a sun at this arc angle. Between sunrise and Dhuhr no window is open: it waits. */
export const cardLines = (copy: CardCopy, deg: number) => {
  const { last, next } = marksAround(deg);
  const waiting = last.key === 'sunrise';
  const prayer = copy.names[waiting ? next.key : last.key] ?? '';
  return {
    key: last.key,
    waiting,
    lines: [
      fill(waiting ? copy.next : copy.begun, { prayer }),
      fill(waiting ? copy.at : copy.until, { time: next.time }),
    ],
  };
};

if (import.meta.env.DEV) {
  // Self-check against the hand-placed example: 13:30 is the sun position the static drawing uses.
  console.assert(
    Math.round(sunArcAt(13 * 60 + 30)) === SAMPLE_DAY.sunArc,
    'sunArcAt(13:30) should match SAMPLE_DAY.sunArc',
  );
  console.assert(
    Math.round(sunArcAt(0)) === Math.round(sunArcAt(1440 - 1)),
    'sunArcAt should be continuous across midnight',
  );
  console.assert(
    marksAround(61).last.key === 'dhuhr' && marksAround(270).last.key === 'isha',
    'marksAround picks the open window',
  );
}
