import { defineConfig } from 'wxt';

// See https://wxt.dev/api/reference/wxt/interfaces/inlineconfig.html
export default defineConfig({
  manifest: {
    name: 'Sujoo',
    // Exactly these three, no host_permissions, no content scripts.
    permissions: ['storage', 'alarms', 'notifications'],
  },
});
