// What the popup and the options page share. Plain TypeScript and the DOM, no UI framework.
import type { Command, Reply, View } from './model';

/** Sends one command to the service worker and waits for its fresh model. Pages never write to storage themselves. */
export const send = (command: Command): Promise<Reply> => browser.runtime.sendMessage(command);

type Child = Node | string | null | false | undefined;

/** A small DOM builder: `h('button', { className: 'btn', onclick }, 'Prayed')`. */
export function h<K extends keyof HTMLElementTagNameMap>(
  tag: K,
  props: Partial<HTMLElementTagNameMap[K]> | null,
  ...children: Child[]
): HTMLElementTagNameMap[K] {
  const element = Object.assign(document.createElement(tag), props);
  element.append(...children.filter((child): child is Node | string => Boolean(child)));
  return element;
}

const DAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/** "Fri 27 Nov", read from the city's civil date, so the device's zone is never consulted. */
export const dateLabel = (view: View) =>
  `${DAYS[view.weekday]} ${Number(view.civilDate.slice(8))} ${MONTHS[Number(view.civilDate.slice(5, 7)) - 1]}`;

/** "1 h 12 min", rounded up to the minute. Instant arithmetic only, never wall-clock subtraction. */
export function countdown(ms: number) {
  const minutes = Math.max(1, Math.ceil(ms / 60_000));
  return [minutes >= 60 && `${Math.floor(minutes / 60)} h`, minutes % 60 > 0 && `${minutes % 60} min`]
    .filter(Boolean)
    .join(' ');
}
