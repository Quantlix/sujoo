// @ts-check
import { defineConfig, fontProviders } from 'astro/config';

export default defineConfig({
  i18n: {
    // ur and ar join when native writers deliver their copy; keep in step with src/i18n/index.ts.
    locales: ['en'],
    defaultLocale: 'en',
    routing: { prefixDefaultLocale: true, redirectToDefaultLocale: false },
  },
  // Downloaded at build time and served from our own origin: no font CDN at runtime.
  fonts: [
    {
      provider: fontProviders.google(),
      name: 'Sora',
      cssVariable: '--font-sora',
      weights: ['500 700'],
      styles: ['normal'],
      subsets: ['latin'],
      fallbacks: ['sans-serif'],
    },
    {
      provider: fontProviders.google(),
      name: 'Inter',
      cssVariable: '--font-inter',
      weights: ['400 700'],
      styles: ['normal'],
      subsets: ['latin'],
      fallbacks: ['sans-serif'],
    },
  ],
  // Strict CSP: Astro hashes the few inline styles (font faces); scripts and stylesheets ship as files.
  security: { csp: true },
  // Shiki writes inline styles the CSP blocks; Prism does not.
  markdown: { syntaxHighlight: 'prism' },
  build: { inlineStylesheets: 'never' },
  vite: { build: { assetsInlineLimit: 0 } },
});
