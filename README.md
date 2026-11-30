# Sujoo

_A gentle reminder. A moment for prayer._ An open-source, offline-first salah companion for the workday.

Status: early development. A first reminder slice runs on Windows (desktop) and in the Chrome extension: today's prayer windows, a reminder as each opens, Prayed, Snooze and Undo. Android and the site's city pages are still shells.

## Layout

```text
apps/            every shipped product
  site/          Astro website (pnpm)
  extension/     WXT browser extension, MV3 (pnpm)
  desktop/       Compose Desktop host for Windows, MSI installer (Gradle)
  android/       Android host (Gradle)
shared/          Kotlin shared by the apps
  core/          pure engine: prayer times, state, reminder plan. Also built as a JS package for apps/site and apps/extension
  client/        shared Compose UI and app state for desktop and android
build-logic/     Gradle convention plugins (sujoo.*)
gradle/          wrapper, version catalog, Kotlin/JS lockfile
scripts/         repo tooling run by package.json scripts
.github/         CI and deploy workflows
```

The root files are the two build systems' entry points: Gradle (`settings.gradle.kts`, `gradlew`) and pnpm (`package.json`, `pnpm-workspace.yaml`). The rest are shared lint and format configs.

## Commands

| What                                           | Command                                                  |
| ---------------------------------------------- | -------------------------------------------------------- |
| Core tests (jvm, js, android host)             | `./gradlew :shared:core:allTests`                        |
| Shared UI and desktop tests                    | `./gradlew :shared:client:jvmTest :apps:desktop:jvmTest` |
| Lint Kotlin                                    | `./gradlew ktlintCheck`                                  |
| Run the desktop app                            | `./gradlew :apps:desktop:run`                            |
| Desktop installer (Windows)                    | `./gradlew :apps:desktop:packageMsi`                     |
| Android debug APK                              | `./gradlew :apps:android:assembleDebug`                  |
| Web install                                    | `pnpm install`                                           |
| Web build (builds the core's JS package first) | `pnpm build`                                             |
| Web type checks                                | `pnpm check`                                             |
| Web lint and format check                      | `pnpm lint` (fix with `pnpm format`)                     |

On Windows use `gradlew.bat`. Requirements:

- any JDK 17+ to start Gradle, which then downloads and uses the pinned JDK 25 (`gradle/gradle-daemon-jvm.properties`)
- Node and pnpm, both pinned in `package.json` `devEngines` (pnpm downloads the pinned Node itself)
- the Android SDK (`ANDROID_HOME`) for Android builds

## CI/CD

| Workflow                            | Runs on                                          | Does                                                                                                        |
| ----------------------------------- | ------------------------------------------------ | ----------------------------------------------------------------------------------------------------------- |
| `.github/workflows/ci.yml`          | every pull request and push to `main`            | ktlint and core tests, then web lint, type checks and builds, the Android release build and the Windows MSI |
| `.github/workflows/release.yml`     | a pushed `vMAJOR.MINOR.PATCH` tag                | runs `ci.yml` with packaging, publishes the GitHub Release, then redeploys the site                         |
| `.github/workflows/deploy-site.yml` | push to `main` touching the site or core, manual | builds `apps/site` with the latest release's installer and deploys it to Vercel as prebuilt static output   |

The site deploy needs the `VERCEL_TOKEN` secret and the `VERCEL_ORG_ID` and `VERCEL_PROJECT_ID` variables. Pull-request workflows never get secrets.

## Releasing

One version covers every platform. Tag a commit on `main` and push the tag:

```sh
git tag v1.1.0
git push origin v1.1.0
```

`release.yml` then:

1. checks the version against the MSI limits: MAJOR 1–255, MINOR 0–255, PATCH 0–65535
2. runs the full CI and packages the Windows MSI and the Chrome extension zip at that version
3. publishes the GitHub Release with both files, `SHA256SUMS.txt` and `release.json`
4. redeploys the site, which serves the installer from `/downloads/` and shows its download button

The Chrome zip is ready to upload to the Chrome Web Store; until the listing exists, the site shows Chrome as coming. Every later site deploy carries the latest release, so a site change never drops the download.
