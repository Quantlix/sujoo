import en from './en';

export type Messages = typeof en;

// Keep in step with i18n.locales in astro.config.mjs.
// shortcut: whole-catalog lookup; when ur/ar arrive, merge each over en so a missing string shows English, never a key.
const catalogs = { en } satisfies Record<string, Messages>;

export type Locale = keyof typeof catalogs;
export const locales = Object.keys(catalogs) as Locale[];

export const messages = (locale: string | undefined): Messages => catalogs[locale as Locale] ?? en;

export const dirOf = (locale: string): 'rtl' | 'ltr' => (locale === 'ur' || locale === 'ar' ? 'rtl' : 'ltr');
