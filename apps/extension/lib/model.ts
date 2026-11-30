// The contract between the service worker and the pages. The worker builds a View with the core and the pages only paint
// it, so they hold no rules and never load the core.

export type Prayer = 'fajr' | 'dhuhr' | 'asr' | 'maghrib' | 'isha';

// shortcut: English only; move the names to the translated copy when it lands.
export const NAMES: Record<Prayer, string> = {
  fajr: 'Fajr',
  dhuhr: 'Dhuhr',
  asr: 'Asr',
  maghrib: 'Maghrib',
  isha: 'Isha',
};

/** There is no "missed" state: a window that ends unmarked is only CLOSED_UNMARKED. */
export type State =
  'UPCOMING' | 'OPEN' | 'DUE' | 'SNOOZED' | 'PRAYED' | 'CLOSED_PRAYED' | 'CLOSED_UNMARKED' | 'UNCOMPUTABLE';

/** One prayer instance. Instants are UTC milliseconds; the clock strings are the city's wall time. */
export type Row = {
  id: string;
  prayer: Prayer;
  state: State;
  computable: boolean;
  start: number;
  end: number;
  startClock: string;
  endClock: string;
  snoozeClock: string;
  /** Valid snooze minutes right now. Empty unless the reminder is due. */
  snoozeOptions: number[];
  dueId: string | null;
  /** True when office hours are set and this window's first reminder would land outside them, so none is planned. */
  outsideOfficeHours?: boolean;
};

export type View = {
  city: string;
  method: string;
  civilDate: string;
  /** 0 = Sunday. */
  weekday: number;
  /** Windows of yesterday's prayer day that are still open: Isha after midnight. */
  carryOver: Row[];
  today: Row[];
  current: Row | null;
  next: Row | null;
  /** The one reminder to show now, if it was not shown already. */
  remind: Row | null;
  intents: { id: string; at: number; instanceId: string }[];
  nextChangeAt: number;
  /** "Mon–Fri · 09:00–18:00", or empty when reminders arrive any time. */
  officeHours?: string;
};

/** A block of the working day, in the active place's wall clock. `days` are `sun`..`sat`; times are `HH:mm`, `24:00` allowed. */
export type WorkHours = { days: string[]; from: string; to: string };

export type Settings = {
  cityId: string;
  methodId: string;
  asrHanafi: boolean;
  offsetMin: number;
};

export type City = {
  id: string;
  name: string;
  country: string;
  suggestedMethod: string | null;
  suggestedHanafi: boolean | null;
};

export type Command =
  | { type: 'view' }
  | { type: 'prayed' | 'undo'; id: string }
  | { type: 'snooze'; id: string; minutes: number }
  | { type: 'save'; settings: Settings; customPlace?: string; officeHours?: string }
  | { type: 'test' };

export type Reply = {
  view: View | null;
  settings: Settings | null;
  cities: City[];
  methods: { id: string; name: string }[];
  /** The bundled time zones a typed-in place may choose (never the device's zone). */
  zones: string[];
  /** `name|lat|lon|zoneId` for the saved typed-in place, or "". */
  customPlace: string;
  /** The saved office-hours line, or "" for any time. */
  officeHours: string;
  /** When the test reminder is due, or 0. */
  testAt: number;
  /** False when Chrome is blocking this extension's notifications. */
  notificationsAllowed: boolean;
  error?: string;
};
