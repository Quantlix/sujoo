// The service worker's work. It hosts the core and is the only writer to storage. It keeps nothing in
// memory, because Chrome stops it after 30 s idle: every wake starts again from storage and the wall clock.
import { cities, eventLine, methods, resolveSnooze, view as coreView, zones } from '@sujoo/core';
import { NAMES, type City, type Command, type Reply, type Settings, type View } from './model';

type Stored = {
  settings: Settings | null;
  /** `name|lat|lon|zoneId` for a typed-in place, or "". */
  customPlace: string;
  /** The office-hours line, or "" for any time. */
  officeHours: string;
  events: string[];
  delivered: string[];
  testAt: number;
};

const MINUTE = 60_000;

const load = () =>
  browser.storage.local.get({
    settings: null,
    customPlace: '',
    officeHours: '',
    events: [],
    delivered: [],
    testAt: 0,
  }) as Promise<Stored>;

const model = (stored: Stored, now: number) =>
  stored.settings &&
  (coreView(
    stored.settings.cityId,
    stored.settings.methodId,
    stored.settings.asrHanafi,
    stored.settings.offsetMin,
    stored.events,
    stored.delivered,
    now,
    stored.customPlace,
    stored.officeHours,
  ) as View | null);

let queue: Promise<unknown> = Promise.resolve();

/** Runs jobs one at a time, so a popup tap and a notification button never interleave their writes. */
export function inOrder<T>(job: () => Promise<T>): Promise<T> {
  const done = queue.then(job);
  queue = done.catch(() => undefined);
  return done;
}

const notify = (id: string, title: string, message: string, buttons: string[]) =>
  browser.notifications.create(id, {
    type: 'basic',
    iconUrl: browser.runtime.getURL('/icon/128.png'),
    title,
    message,
    buttons: buttons.map((label) => ({ title: label })),
  });

/**
 * Brings everything the browser shows into line with the core's model: the alarms, the one reminder, stale
 * notifications and the badge. It is idempotent, so every alarm, command and browser start just calls it.
 */
export async function wake(now = Date.now()): Promise<Reply> {
  const stored = await load();
  const view = model(stored, now);

  // Alarms are a projection of the desired set: clear what left it, create what is missing, keep the rest.
  const wanted = new Map<string, number>();
  for (const intent of view?.intents ?? []) wanted.set(`r:${intent.id}`, intent.at);
  if (view) wanted.set('tick', view.nextChangeAt);
  if (stored.testAt > now) wanted.set('test', stored.testAt);
  for (const alarm of await browser.alarms.getAll()) {
    if (wanted.get(alarm.name) === alarm.scheduledTime) wanted.delete(alarm.name);
    else await browser.alarms.clear(alarm.name);
  }
  for (const [name, when] of wanted) await browser.alarms.create(name, { when });

  // The one reminder: after sleep or a restart this is the open window's, and nothing for windows that closed.
  // It is shown first and recorded after, so a worker stopped in between repeats a reminder instead of losing one.
  const due = view?.remind;
  if (due) {
    const title = now - due.start < 2 * MINUTE ? `${NAMES[due.prayer]} has begun` : `${NAMES[due.prayer]} is open`;
    // Two buttons at most: Prayed and the smallest valid snooze. The popup has the rest.
    await notify(`n:${due.id}`, title, `Until ${due.endClock}`, [
      'Prayed',
      ...due.snoozeOptions.slice(0, 1).map((m) => `${m} min`),
    ]);
    await browser.storage.local.set({ delivered: [...stored.delivered, due.dueId].slice(-50) });
  }
  // A reminder stays on screen only while its window is still due: prayed, snoozed and closed windows take it down.
  for (const id of Object.keys(await browser.notifications.getAll())) {
    const stillDue = view?.current?.state === 'DUE' && id === `n:${view.current.id}`;
    if (id.startsWith('n:') && !stillDue) await browser.notifications.clear(id);
  }
  if (stored.testAt && stored.testAt <= now) {
    await notify('test', 'Sujoo test reminder', 'Reminders arrive like this while Chrome is running.', []);
    await browser.storage.local.set({ testAt: 0 });
    stored.testAt = 0;
  }

  // The toolbar: a dot while a reminder is due, a check once it is prayed, and the full sentence in the tooltip.
  const current = view?.current;
  let title = 'Sujoo · choose your city';
  if (view) title = view.next ? `${NAMES[view.next.prayer]} begins at ${view.next.startClock} · ${view.city}` : 'Sujoo';
  if (view && current && current.state !== 'PRAYED')
    title = `${NAMES[current.prayer]} is open until ${current.endClock} · ${view.city}`;
  await browser.action.setBadgeBackgroundColor({ color: '#F2C879' });
  await browser.action.setBadgeTextColor({ color: '#1A1204' });
  await browser.action.setBadgeText({ text: current?.state === 'DUE' ? '●' : current?.state === 'PRAYED' ? '✓' : '' });
  await browser.action.setTitle({ title });

  return {
    view,
    settings: stored.settings,
    cities: cities() as City[],
    methods: methods() as Reply['methods'],
    zones: zones() as string[],
    customPlace: stored.customPlace,
    officeHours: stored.officeHours,
    testAt: stored.testAt,
    notificationsAllowed: (await browser.notifications.getPermissionLevel()) === 'granted',
  };
}

/** Applies one command from a page or a notification button, then answers with the fresh model. */
export async function command(message: Command, now = Date.now()): Promise<Reply> {
  const stored = await load();
  // Events are appended, never edited, each with the next device sequence number.
  const seq = Number(stored.events.at(-1)?.split('|')[0] ?? 0) + 1;
  const append = (type: string, id: string, until = 0) =>
    browser.storage.local.set({ events: [...stored.events, eventLine(seq, now, type, id, until)] });

  if (message.type === 'prayed' || message.type === 'undo') await append(message.type, message.id);
  if (message.type === 'snooze') {
    // The tap is checked again now, so a stale button snoozes for less or not at all, never past the end.
    const row = model(stored, now)?.current;
    const minutes = row?.id === message.id ? resolveSnooze(now, message.minutes, row.end) : 0;
    if (minutes) await append('snooze', message.id, now + minutes * MINUTE);
  }
  if (message.type === 'save') {
    // A typed-in place and office hours are stored beside the four-field settings, the same shape the desktop app keeps.
    const customPlace = message.customPlace ?? '';
    const officeHours = message.officeHours ?? '';
    await browser.storage.local.set({ settings: message.settings, customPlace, officeHours });
  }
  if (message.type === 'test') await browser.storage.local.set({ testAt: now + MINUTE });
  return wake(now);
}

/** A notification button: 0 is Prayed, 1 is the snooze it showed. */
export async function button(notificationId: string, index: number, now = Date.now()): Promise<Reply> {
  const id = notificationId.slice(2);
  if (index === 0) return command({ type: 'prayed', id }, now);
  const row = model(await load(), now)?.current;
  const minutes = row?.id === id ? row.snoozeOptions[0] : undefined;
  if (minutes) return command({ type: 'snooze', id, minutes }, now);
  // The button was valid when it was drawn and is not any more: say so calmly, with Prayed still there.
  if (row?.id === id)
    await notify(notificationId, `${NAMES[row.prayer]} is open`, 'Only a few minutes left in this window.', ['Prayed']);
  return wake(now);
}

/** A click on a reminder's body opens the popup, where every valid option is. */
export async function openPopup() {
  try {
    await browser.action.openPopup();
  } catch {
    // Chrome refuses when no browser window is focused: show the same page in a small window instead.
    await browser.windows.create({
      url: browser.runtime.getURL('/popup.html'),
      type: 'popup',
      width: 400,
      height: 640,
    });
  }
}
