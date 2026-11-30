// The core is a static import (through lib/worker): MV3 service workers don't allow dynamic import().
import type { Command } from '@/lib/model';
import { button, command, inOrder, openPopup, wake } from '@/lib/worker';

// Every listener is registered synchronously here: Chrome only wakes a stopped worker for events it saw registered.
export default defineBackground(() => {
  // An install or update clears every alarm, so the desired set is rebuilt. A first install opens the setup page.
  browser.runtime.onInstalled.addListener(({ reason }) => {
    void inOrder(() => wake());
    if (reason === 'install') void browser.runtime.openOptionsPage();
  });
  // The browser started: re-arm, and show one reminder if a window opened while it was closed.
  browser.runtime.onStartup.addListener(() => void inOrder(() => wake()));
  browser.alarms.onAlarm.addListener(() => void inOrder(() => wake()));
  browser.notifications.onButtonClicked.addListener((id, index) => void inOrder(() => button(id, index)));
  browser.notifications.onClicked.addListener(() => void openPopup());
  browser.runtime.onMessage.addListener((message: Command, _sender, reply) => {
    inOrder(() => command(message)).then(reply, (error) => reply({ error: String(error) }));
    return true;
  });
});
