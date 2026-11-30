// Applies a visitor's saved theme before first paint. A file, not inline code: the site's CSP allows no inline script.
try {
  const saved = localStorage.getItem('theme');
  if (saved === 'light' || saved === 'dark') document.documentElement.dataset.theme = saved;
} catch {
  // Storage is blocked: the theme follows the system.
}
