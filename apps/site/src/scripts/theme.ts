// The theme follows the system until the visitor picks one. The pick is kept in localStorage, and theme-init.js
// applies it before first paint. Anything that reacts to the theme listens for `themechange` on document.
export type Theme = 'light' | 'dark';

const root = document.documentElement;
const system = matchMedia('(prefers-color-scheme: dark)');

export const theme = (): Theme => (root.dataset.theme as Theme | undefined) ?? (system.matches ? 'dark' : 'light');

const syncToggles = () => {
  for (const button of document.querySelectorAll('[data-theme-toggle]')) {
    button.setAttribute('aria-pressed', String(theme() === 'dark'));
    button.setAttribute('data-ready', ''); // toggles stay invisible until this script can serve them
  }
};

const changed = () => {
  syncToggles();
  document.dispatchEvent(new CustomEvent('themechange'));
};

export const toggleTheme = () => {
  const next: Theme = theme() === 'dark' ? 'light' : 'dark';
  root.dataset.theme = next;
  try {
    localStorage.setItem('theme', next);
  } catch {
    // Storage is blocked (private mode): the pick lasts for this page only.
  }
  // Colours ease instead of snapping; global.css scopes this class to visitors who allow motion.
  root.classList.add('theme-anim');
  setTimeout(() => root.classList.remove('theme-anim'), 700);
  changed();
};

system.addEventListener('change', () => {
  if (!root.dataset.theme) changed();
});
document.addEventListener('click', (event) => {
  if ((event.target as Element).closest('[data-theme-toggle]')) toggleTheme();
});
syncToggles();
