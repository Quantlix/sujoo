// Builds the core's Kotlin/JS package that apps/site and apps/extension link to.
import { execFileSync } from 'node:child_process';

// Explicit .\ because pnpm sets NoDefaultCurrentDirectoryInExePath, so cmd won't search the cwd.
const win = process.platform === 'win32';
execFileSync(win ? '.\\gradlew.bat' : './gradlew', [':shared:core:jsNodeProductionLibraryDistribution', '-q'], {
  stdio: 'inherit',
  shell: win, // Node can only start .bat files through a shell
});
