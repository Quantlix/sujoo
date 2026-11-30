// The popup is the extension's Today view. It paints the worker's model and sends commands; it holds no rules.
import '@/lib/ui.css';
import { NAMES, type Command, type Reply, type Row, type View } from '@/lib/model';
import { countdown, dateLabel, h, send } from '@/lib/ui';

/** Sends a command and repaints from the worker's answer. The buttons rest until it comes, so one tap is one event. */
async function act(command: Command) {
  for (const button of document.querySelectorAll('button')) button.disabled = true;
  render(await send(command).catch((error) => ({ error: String(error) }) as Reply));
}

/** The reminder card: its title and "until" line follow the open window, and every action on a prayer lives here. */
function card(view: View, now: number) {
  const row = view.current;
  if (!row) {
    // Between windows the card names the next prayer and its actions rest.
    const next = view.next;
    const line = next ? `Begins at ${next.startClock} · in ${countdown(next.start - now)}` : null;
    return [
      h('h1', null, next ? NAMES[next.prayer] : 'No prayer times'),
      h('p', { className: 'muted lead' }, line ?? "They can't be calculated for this place today."),
    ];
  }
  const name = NAMES[row.prayer];
  const tap = (label: string, about: string, command: Command, primary = false) =>
    h('button', { className: primary ? 'btn primary' : 'btn', ariaLabel: about, onclick: () => act(command) }, label);
  // Status is caption text with a mark, never a pill. Undo stays here until the window ends, with no time limit.
  const actions =
    row.state === 'PRAYED'
      ? [
          h('span', { className: 'prayed-mark' }, '✓ Prayed'),
          tap('Undo', `Undo prayed for ${name}`, { type: 'undo', id: row.id }),
        ]
      : [
          tap('Prayed', `Mark ${name} as prayed`, { type: 'prayed', id: row.id }, true),
          ...row.snoozeOptions.map((minutes) =>
            tap(minutes < 60 ? `${minutes} min` : '1 h', `Remind me about ${name} in ${minutes} minutes`, {
              type: 'snooze',
              id: row.id,
              minutes,
            }),
          ),
        ];
  let note = '';
  if (row.state === 'SNOOZED') note = `Reminding you at ${row.snoozeClock}`;
  if (row.state === 'DUE' && !row.snoozeOptions.length) note = 'Only a few minutes left in this window.';
  return [
    h('h1', null, view.carryOver.some((last) => last.id === row.id) ? `${name} · last night` : name),
    h('p', { className: 'until' }, `Open until ${row.endClock} · ${countdown(row.end - now)} left`),
    h('div', { className: 'actions' }, ...actions),
    note && h('p', { className: 'muted note' }, note),
  ];
}

/** A prayer timeline row: the name with its state as a caption, and the time at the far end. */
const entry = (name: string, caption: string, time: string, state = '') =>
  h(
    'li',
    { className: `row ${state}` },
    h('span', null, h('span', { className: 'name' }, name), caption && h('span', { className: 'state' }, caption)),
    h('span', { className: 'time' }, time),
  );

function line(row: Row, view: View, lastNight = false) {
  const current = row.id === view.current?.id;
  const prayed = row.state === 'PRAYED' || row.state === 'CLOSED_PRAYED';
  // A window that ended unmarked says nothing at all.
  let caption = current ? `Open until ${row.endClock}` : '';
  if (prayed) caption = '✓ Prayed';
  if (!row.computable) caption = "Can't be calculated at this latitude today";
  const name = NAMES[row.prayer] + (lastNight ? ' · last night' : '');
  return entry(name, caption, row.startClock || '—', `${current ? 'now' : ''} ${prayed ? 'prayed' : ''}`);
}

function render(reply: Reply) {
  const { view } = reply;
  const settings = () => void browser.runtime.openOptionsPage();
  if (!view) {
    const lead = reply.error
      ? "Sujoo couldn't start. Close this and open it again."
      : 'Choose your city to see its prayer times.';
    document.body.replaceChildren(
      h(
        'main',
        { className: 'popup head' },
        h('h1', null, 'Sujoo'),
        h('p', { className: 'muted lead' }, lead),
        h('div', { className: 'actions' }, h('button', { className: 'btn primary', onclick: settings }, 'Choose city')),
      ),
    );
    return;
  }
  const blocked = 'Chrome is blocking notifications from Sujoo, so reminders may not appear.';
  document.body.replaceChildren(
    h(
      'main',
      { className: 'popup' },
      h(
        'header',
        { className: 'head' },
        h('p', { className: 'muted' }, `${view.city} · ${dateLabel(view)}`),
        ...card(view, Date.now()),
        !reply.notificationsAllowed && h('p', { className: 'muted note' }, blocked),
      ),
      h(
        'ul',
        { className: 'rows' },
        ...view.carryOver.map((row) => line(row, view, true)),
        // Sunrise ends Fajr. It is on the list as information, because it is not a prayer.
        ...view.today.flatMap((row) => [
          line(row, view),
          row.prayer === 'fajr' && row.computable && entry('Sunrise', 'Not a prayer', row.endClock, 'info'),
        ]),
      ),
      h(
        'footer',
        { className: 'foot' },
        h(
          'p',
          { className: 'muted' },
          view.method,
          h('br', null),
          reply.settings?.asrHanafi ? 'Hanafi Asr' : 'Standard Asr',
          // Say why a prayer passed without a reminder, rather than leaving a silent gap.
          view.officeHours && h('br', null),
          view.officeHours && `Reminders ${view.officeHours}`,
        ),
        h('button', { className: 'btn', onclick: settings }, 'Settings'),
      ),
    ),
  );
}

// The countdown moves each minute, and a notification button may act while the popup is open. A refresh only repaints:
// it never rests the buttons, so it can't swallow a tap.
const refresh = () => void send({ type: 'view' }).then(render);
refresh();
setInterval(refresh, 60_000);
browser.storage.onChanged.addListener(refresh);
