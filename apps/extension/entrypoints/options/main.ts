// Settings, and the first-run setup a fresh install opens on. Every write is one command to the service worker.
import '@/lib/ui.css';
import { customPlaceId, customPlaceLine, officeHoursLine } from '@sujoo/core';
import type { WorkHours } from '@/lib/model';
import { h, send } from '@/lib/ui';

const reply = await send({ type: 'view' });
const saved = reply.settings;

const option = (value: string | number, label: string, selected = false) =>
  h('option', { value: String(value), selected }, label);
const placeholder = (label: string, selected: boolean) => h('option', { value: '', disabled: true, selected }, label);
const field = (label: string, control: HTMLElement) =>
  h('label', { className: 'field' }, h('span', null, label), control);
const text = (label: string, value: string, placeholderText = '') => {
  const input = h('input', { type: 'text', value, placeholder: placeholderText });
  input.setAttribute('aria-label', label);
  return input;
};

// ---------------------------------------------------------------- place
const custom = parsePlace(reply.customPlace);
let mode: 'city' | 'coordinates' = custom ? 'coordinates' : 'city';

const savingCustom = custom ?? { name: '', lat: '', lon: '', zoneId: '' };
const nameInput = text('Name', savingCustom.name, 'For example, my office or my village');
const latInput = text('Latitude', String(savingCustom.lat), '31.5204');
const lonInput = text('Longitude', String(savingCustom.lon), '74.3587');
const zone = h(
  'select',
  { required: true },
  placeholder('Choose a time zone', !custom?.zoneId),
  ...reply.zones.map((id) => option(id, id, id === custom?.zoneId)),
);

const countries = [...new Set(reply.cities.map((city) => city.country))];
const city = h(
  'select',
  { required: true },
  placeholder('Choose your city', !saved || Boolean(custom)),
  ...countries.map((country) =>
    h(
      'optgroup',
      { label: country },
      ...reply.cities
        .filter((each) => each.country === country)
        .map((each) => option(each.id, each.name, each.id === saved?.cityId)),
    ),
  ),
);

const coordinates = h(
  'div',
  { className: 'fields' },
  field('Name', nameInput),
  h('div', { className: 'pair' }, field('Latitude', latInput), field('Longitude', lonInput)),
  field('Time zone', zone),
  h(
    'p',
    { className: 'muted' },
    'Coordinates stay on this device. Times are computed here, with Sujoo’s own time-zone rules.',
  ),
);
const cityRow = field('City', city);

const toggleMode = h(
  'fieldset',
  null,
  h('legend', null, 'How to set it'),
  ...(['city', 'coordinates'] as const).map((value) => {
    const input = h('input', { type: 'radio', name: 'placeMode', value, checked: value === mode });
    input.onchange = () => setMode(value);
    return h('label', { className: 'choice' }, input, value === 'city' ? 'City list' : 'Exact coordinates');
  }),
);

function setMode(next: 'city' | 'coordinates') {
  mode = next;
  cityRow.hidden = next !== 'city';
  coordinates.hidden = next !== 'coordinates';
  refreshSave();
}

function customLine(): string {
  if (mode !== 'coordinates') return '';
  const lat = Number(latInput.value);
  const lon = Number(lonInput.value);
  return customPlaceLine(nameInput.value, lat, lon, zone.value);
}

/** The city id the form will save: the typed-in place's stable id, or the chosen bundled city. */
function activeCityId(): string {
  if (mode === 'coordinates') {
    const lat = Number(latInput.value);
    const lon = Number(lonInput.value);
    return customPlaceId(nameInput.value, lat, lon, zone.value);
  }
  return city.value;
}

// ---------------------------------------------------------------- method
const method = h(
  'select',
  { required: true },
  placeholder('Choose a method', !saved),
  ...reply.methods.map((each) => option(each.id, each.name, each.id === saved?.methodId)),
);
const school = (value: string, label: string, checked: boolean) =>
  h('label', { className: 'choice' }, h('input', { type: 'radio', name: 'asr', value, checked }), label);
const standard = school('standard', "Standard (Shafi'i, Maliki, Hanbali)", !saved?.asrHanafi);
const hanafi = school('hanafi', 'Hanafi', Boolean(saved?.asrHanafi));
const offset = h(
  'select',
  null,
  ...[0, 5, 10, 15].map((minutes) =>
    option(minutes, minutes ? `${minutes} min after it begins` : 'When it begins', minutes === (saved?.offsetMin ?? 0)),
  ),
);

// ---------------------------------------------------------------- office hours
const DAY_KEYS = ['sun', 'mon', 'tue', 'wed', 'thu', 'fri', 'sat'];
const DAY_LABELS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
let blocks: WorkHours[] = parseHours(reply.officeHours);
let editing: number | null = null;

const officeAnyTime = h('input', { type: 'radio', name: 'office', value: 'any', checked: blocks.length === 0 });
const officeOnly = h('input', { type: 'radio', name: 'office', value: 'only', checked: blocks.length > 0 });
const officeList = h('div', { className: 'blocks' });
const officeEditor = h('div', { className: 'editor' });
const officeBody = h('div', { className: 'fields' }, officeList, officeEditor);
const officeToggle = h(
  'fieldset',
  null,
  h('legend', null, 'Reminders arrive'),
  h('label', { className: 'choice' }, officeAnyTime, 'Any time'),
  h('label', { className: 'choice' }, officeOnly, 'Only in office hours'),
);
const officeNote = h(
  'p',
  { className: 'muted' },
  'A reminder whose time falls outside these hours is skipped. A snooze you ask for still arrives.',
);
const office = h('div', { className: 'field' }, h('span', null, 'Office hours'), officeToggle, officeNote, officeBody);

officeAnyTime.onchange = () => {
  if (officeAnyTime.checked) {
    blocks = [];
    editing = null;
    renderHours();
    refreshSave();
  }
};
officeOnly.onchange = () => {
  if (officeOnly.checked && blocks.length === 0) {
    blocks = [defaultBlock()];
    renderHours();
  }
};

function defaultBlock(): WorkHours {
  return { days: ['mon', 'tue', 'wed', 'thu', 'fri'], from: '09:00', to: '18:00' };
}

function setBlock(index: number, next: WorkHours) {
  blocks = blocks.map((block, i) => (i === index ? next : block));
  editing = null;
  renderHours();
  refreshSave();
}

function formatBlock(block: WorkHours): string {
  const days =
    block.days.length === 7
      ? 'Every day'
      : block.days.length === 5 && ['mon', 'tue', 'wed', 'thu', 'fri'].every((d) => block.days.includes(d))
        ? 'Mon–Fri'
        : block.days.map((d) => DAY_LABELS[DAY_KEYS.indexOf(d)]).join(', ');
  return `${days} · ${block.from}–${block.to}`;
}

function renderHours() {
  const on = blocks.length > 0;
  officeAnyTime.checked = !on;
  officeOnly.checked = on;
  officeBody.hidden = !on;
  officeList.replaceChildren(
    ...blocks.map((block, index) => {
      const edit = h('button', { className: 'btn', type: 'button' }, 'Edit');
      const remove = h('button', { className: 'btn', type: 'button' }, 'Remove');
      edit.onclick = () => {
        editing = index;
        renderHours();
      };
      remove.onclick = () => {
        blocks = blocks.filter((_, i) => i !== index);
        editing = null;
        renderHours();
        refreshSave();
      };
      return h(
        'div',
        { className: 'block' },
        h('span', null, formatBlock(block)),
        h('div', { className: 'block-actions' }, edit, remove),
      );
    }),
  );
  if (editing != null && editing < blocks.length) {
    officeEditor.hidden = false;
    officeEditor.replaceChildren(...editorFor(blocks[editing]!));
  } else {
    officeEditor.hidden = true;
    officeEditor.replaceChildren();
  }
  if (on && editing == null) {
    const add = h('button', { className: 'btn', type: 'button' }, 'Add hours');
    add.onclick = () => {
      blocks = [...blocks, defaultBlock()];
      editing = blocks.length - 1;
      renderHours();
    };
    officeList.append(add);
  }
}

/** The block editor: day chips, a start and an end. Invalid input explains itself and cannot be saved. */
function editorFor(block: WorkHours): HTMLElement[] {
  let days = [...block.days];
  const fromInput = text('From', block.from, '09:00');
  const toInput = text('To', block.to, '18:00');
  const problem = h('p', { className: 'problem' });
  const dayChips = h('div', { className: 'days' });
  const saveButton = h('button', { className: 'btn primary', type: 'button' }, 'Save');
  const cancelButton = h('button', { className: 'btn', type: 'button' }, 'Cancel');

  const validate = () => {
    const ok = /^\d{1,2}:\d{2}$/.test(fromInput.value) && /^\d{1,2}:\d{2}$/.test(toInput.value) && days.length > 0;
    const same = fromInput.value === toInput.value;
    const crosses = ok && !same && toInput.value < fromInput.value;
    problem.textContent = !ok
      ? 'Pick at least one day and a start and end in HH:mm.'
      : same
        ? "Start and end can't be the same."
        : crosses
          ? 'This block runs past midnight, which is allowed.'
          : '';
    saveButton.disabled = !ok || same;
  };

  const chips = () => {
    dayChips.replaceChildren(
      ...DAY_KEYS.map((key, index) => {
        const chip = h('button', { className: 'day', type: 'button' }, DAY_LABELS[index]);
        chip.setAttribute('aria-pressed', String(days.includes(key)));
        chip.onclick = () => {
          days = days.includes(key) ? days.filter((d) => d !== key) : [...days, key];
          chips();
          validate();
        };
        return chip;
      }),
    );
  };

  fromInput.oninput = validate;
  toInput.oninput = validate;
  cancelButton.onclick = () => {
    editing = null;
    renderHours();
  };
  saveButton.onclick = () => {
    const index = editing;
    if (index == null) return;
    setBlock(index, {
      days: [...days].sort((a, b) => DAY_KEYS.indexOf(a) - DAY_KEYS.indexOf(b)),
      from: fromInput.value,
      to: toInput.value,
    });
  };

  chips();
  validate();
  return [
    h('div', { className: 'field' }, h('span', null, 'Days'), dayChips),
    h('div', { className: 'pair' }, field('From', fromInput), field('To', toInput)),
    problem,
    h('div', { className: 'split' }, cancelButton, saveButton),
  ];
}

function parseHours(line: string): WorkHours[] {
  if (!line) return [];
  return line
    .split(';')
    .map((part) => part.split('|'))
    .filter((fields) => fields.length === 3)
    .map(([days = '', from = '', to = '']) => ({
      days: days.split(',').filter((d) => DAY_KEYS.includes(d)),
      from,
      to,
    }))
    .filter((block) => block.days.length > 0 && block.from && block.to);
}

function parsePlace(line: string): { name: string; lat: string; lon: string; zoneId: string } | null {
  if (!line) return null;
  const [name = '', lat = '', lon = '', zoneId = ''] = line.split('|');
  return zoneId ? { name, lat, lon, zoneId } : null;
}

function hoursLine(): string {
  if (blocks.length === 0) return '';
  return officeHoursLine(blocks.map((block) => ({ days: block.days, from: block.from, to: block.to })));
}

// ---------------------------------------------------------------- form
const anytime = 'No method is the correct one, and you can change it at any time.';
const note = h('p', { className: 'muted' }, `Use the one your mosque or community follows. ${anytime}`);
const status = h('p', { className: 'muted', role: 'status' });
const save = h('button', { className: 'btn primary', type: 'submit', disabled: !saved }, 'Save');

function refreshSave() {
  save.disabled = !activeCityId() || !method.value;
}

city.onchange = () => {
  const picked = reply.cities.find((each) => each.id === city.value);
  // A first-run suggestion only: it never replaces a method that is already chosen.
  if (picked?.suggestedMethod && !method.value) {
    method.value = picked.suggestedMethod;
    (picked.suggestedHanafi ? hanafi : standard).querySelector('input')!.checked = true;
    note.textContent = `Suggested for ${picked.country}. ${anytime}`;
  }
  refreshSave();
};
method.onchange = () => {
  note.textContent = `Use the one your mosque or community follows. ${anytime}`;
  refreshSave();
};
nameInput.oninput = refreshSave;
latInput.oninput = refreshSave;
lonInput.oninput = refreshSave;
zone.onchange = refreshSave;

const form = h(
  'form',
  { className: 'fields' },
  h('h1', null, saved ? 'Settings' : 'Where are you?'),
  toggleMode,
  cityRow,
  coordinates,
  h('div', { className: 'field' }, field('Calculation method', method), note),
  h('fieldset', null, h('legend', null, 'Asr'), standard, hanafi),
  field('Remind me', offset),
  office,
  h('div', { className: 'split' }, status, save),
);
form.onsubmit = async (event) => {
  event.preventDefault();
  const cityId = activeCityId();
  const answer = await send({
    type: 'save',
    settings: {
      cityId,
      methodId: method.value,
      asrHanafi: hanafi.querySelector('input')!.checked,
      offsetMin: Number(offset.value),
    },
    customPlace: customLine(),
    officeHours: hoursLine(),
  });
  status.textContent = answer.view
    ? `Saved. Reminders now follow ${answer.view.city}.`
    : "Sujoo couldn't save that. Try again.";
};

const test = h('button', { className: 'btn', type: 'button', disabled: reply.testAt > 0 }, 'Send');
const testNote = h('p', { className: 'muted' }, 'Sends one in a minute, to show how reminders arrive.');
test.onclick = async () => {
  test.disabled = true;
  await send({ type: 'test' });
  testNote.textContent = 'On its way. It arrives within a minute.';
};

const blocked =
  'Chrome is blocking notifications from Sujoo, so reminders may not appear. Allow them in Chrome settings.';
document.body.append(
  h(
    'main',
    { className: 'page' },
    form,
    h('hr', { className: 'rule' }),
    h('div', { className: 'split' }, h('div', null, h('h2', null, 'Test reminder'), testNote), test),
    !reply.notificationsAllowed && h('p', null, blocked),
    // The honest limit of an extension: nothing fires while the browser is closed or the computer sleeps.
    h(
      'p',
      { className: 'muted' },
      'Reminders arrive while Chrome is running. After sleep or a restart, Sujoo shows one reminder for the prayer that is still open.',
    ),
  ),
);

setMode(mode);
renderHours();
refreshSave();
