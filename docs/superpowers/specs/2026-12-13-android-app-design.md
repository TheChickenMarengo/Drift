# Drift for Android: native app design

Date: 13 Dec 2026 · Game version at time of writing: v183 · Status: approved by the owner (13 Dec 2026)

## 1. Intent

Drift is an ambient-music pixel synth game in one self-contained HTML file (about 840 KB: markup, CSS, JS, an embedded pixel font). All sound is generated live with Web Audio; the world is drawn on a canvas. Today it ships as a GitHub Pages web app (installed on the owner's Pixel 6) and a private claude.ai artifact.

The owner wants Drift as a **proper Android app** for two reasons:

1. **Background play.** Drift should keep playing with the screen locked or while other apps are in use. Chrome on Android slows a hidden page's audio to about 30% of real time, and four in-page workarounds (v174–v177) failed. Background play in the web app is off by default since v178.
2. **Play Store.** The app should be fit to publish on Google Play, though publishing itself is a later step.

## 2. What the test app proved (13 Dec 2026)

A throwaway test app (`/home/user/drift/android-spike`, package `app.drift.bgtest`) was tried on the owner's Pixel 6 (Android 17, WebView 158):

- The game in an Android WebView, with `setRendererPriorityPolicy(RENDERER_PRIORITY_IMPORTANT, false)`, a `mediaPlayback` foreground service, a partial wake lock, and native code calling the game's background tick every 40 ms while hidden, ran its **audio clock at 99–102% of real time** in every hidden spell (up to 6.5 minutes, screen locked and other apps open).
- Never calling `WebView.onPause()`/`pauseTimers()` was part of this.
- The first test used the game's existing `latencyHint:'playback'`. The WebView gave only a **21 ms** output buffer, and there were audible dropouts/crackles when other apps opened. Asking for `latencyHint: 0.15` got a **152 ms** buffer, and crackles became much rarer (a few left when notifications arrive or apps switch).
- Movement felt fine with 150 ms. Faders were not tried.
- The frame rate feels less smooth than the owner would like. This is treated as a separate issue (see non-goals).
- The game's whole script is one closed arrow function `(()=>{ ... })()`, so native code cannot reach any game state. The test used a debug-only `window.__E=s=>eval(s)` hook. The real app needs a proper, small hook (section 6).

## 3. Goals

- G1. An Android app, name **Drift**, application ID **`io.github.thechickenmarengo.drift`** (approved by the owner; permanent once on Play).
- G2. Sound keeps playing at full speed when the app is hidden or the screen is locked, as in the test, until the player pauses or quits. The player can switch this off in the pause menu (on by default in the app).
- G3. Media controls outside the app: a media-style notification and lock-screen player with play/pause, next chord and previous chord (same meaning as the web app's Media Session: `unison(+1/-1,'',false)`), and the world name and age as the track text.
- G4. Behaves like a well-mannered audio app: pauses when another app takes audio focus (calls, music, navigation prompts that request exclusive focus), lowers volume for short "duck" requests, resumes after a transient loss if it was playing, and pauses when headphones are unplugged.
- G5. A pause-menu setting for the audio buffer, "low lag / steady / extra steady" (about 40 / 150 / 250 ms), default **steady (150 ms)**, applied on the next launch. Only shown in the app.
- G6. The web app keeps working exactly as today. **One game file** serves the web app, the artifact and the Android app.
- G7. Ready for Play: signed release build (AAB for Play, APK for sideloading), current target SDK, privacy policy page, store assets, and the Play Console declarations listed in section 9.
- G8. A repeatable release step: each new Drift version goes into the app with one command, and the app's version follows the game's.

## 4. Non-goals

- Frame rate / smoothness work. It's real but separate; measure in the app after it's built and treat it as its own project.
- Rewriting the game natively, or moving audio out of Web Audio.
- iOS.
- Moving worlds or settings from the web app into the app (the app starts fresh).
- Publishing to Play in this project (the owner creates the developer account and listing; the build makes everything ready for that).
- Changes to the game's look or layout (owner rule: no look changes without asking; full-screen layout changes only when asked).

## 5. Anti-goals (would count as failure even if it "works")

- The web app behaves differently or breaks because of app-only code.
- Two diverging copies of the game.
- The app needs network access or collects any data.
- The signing key is lost or published (a public repo must never hold it).
- Sound stops or stutters in the background worse than the test APK did.

## 6. The game-side hook (changes to `index.html`)

All app behaviour sits behind a check for the native host, so the web app is untouched.

- **Detecting the app.** The native side adds a JavaScript interface named `DriftHost` before the page loads (`addJavascriptInterface`). The game checks `window.DriftHost` once at start: `const NATIVE=!!window.DriftHost`.
- **API the game exposes**, only when `NATIVE`, as `window.DriftApp` (a small object created inside the closed script):
  - `hide()` and `show()`: the app went to background / foreground. They do what `bgHide`/`bgShow` do today with background play on, but without the Chrome-only channel element.
  - `tick()`: one background step (today's `bgTick`), called by native every 40 ms while hidden.
  - `play()`, `pause()`, `toggle()`: same as the pause button (`setKill`).
  - `next()`, `prev()`: chord shift, as the web Media Session's next/previous.
  - `duck(on)`: lower the output to about 30% and back (for transient "may duck" focus loss).
  - `state()`: returns `{playing, world, age}` for the notification.
  - `back()`: the Android back button: open the pause menu, or close it if open (same as Esc).
- **Game calls into native** (`DriftHost` methods, plain strings/booleans):
  - `playing(bool)` whenever pause/play changes (also from the in-game PAUSE button), so the notification and audio focus stay in step.
  - `meta(world, age)` when the world or age changes, for the notification text.
  - `shareLog(text)`: the Dev tools "copy" button uses the share sheet in the app.
  - `orientation(mode)` with `'landscape'` or `'auto'`, and `keepScreenOn(bool)`: used by TV view and the FULL button in place of browser fullscreen / orientation lock / wake lock (which don't work in a WebView).
  - `quit()`: from a new "quit" row in the pause menu (app only).
  - `bufferMs()`: returns the buffer setting in ms (40 / 150 / 250).
- **Audio buffer.** In `initAudio`, when `NATIVE`, create the AudioContext with `latencyHint: DriftHost.bufferMs()/1000` (fall back to `'playback'` if refused). The web keeps `'playback'`.
- **Background play in the app.** When `NATIVE`: the pause menu keeps its "keep playing in background" on/off row (owner's request), **default on in the app**, stored under its own key `driftBgApp` so the web app's setting (`driftBg2`, default off) is unaffected; its "experimental, stutters on android" note is not shown in the app. Off: hiding fades out and pauses as the web app does today, native sends no ticks, and play resumes on return; the notification stays, showing paused. The "background sound (buffered / stream / direct)" row is hidden; no `<audio>` channel element, MediaRecorder or silent loop is created; the in-page Media Session is not used (native owns the media session). Hidden-time behaviour otherwise matches today's background mode (game logic runs headless, WANDER switches on if not already, saves deferred as now).
- **Buffer setting row** in the pause menu Play section, app only: "sound buffer · low lag · steady · extra steady", with a note "applies next time Drift starts". Stored natively (SharedPreferences) through `DriftHost`.
- **Saving while hidden** (app only): the world's age and fog are today saved only when the page goes hidden or away, so hours of background ageing would be lost if Android kills the app. In the app the game also saves every 60 s while hidden (`ageSave`, `fogSave`), and on `DriftApp.saveNow()`, which native calls on quit and when the task is removed.
- **Audio log** keeps working; lines from the native side are written with a `NATIVE` prefix through a `DriftApp.log(text)` call or a `DriftHost` relay. The once-per-5-seconds hidden audio-clock check stays.

## 7. The native app

Language Kotlin. One Activity and one foreground service.

- **Activity**: full-screen (system bars hidden, swipe to reveal), a single WebView loading the game from the app's assets through `WebViewAssetLoader` at `https://appassets.androidplatform.net/assets/index.html` (so `localStorage` has a stable origin). JavaScript and DOM storage on, autoplay without gesture allowed, file and content access off, no network permission. Renderer priority IMPORTANT, never waived when not visible. Never call `onPause()`/`pauseTimers()` on the WebView. Handles configuration changes itself so rotation never reloads the game.
  - `onStop`: call `DriftApp.hide()` and start the 40 ms tick from a main-thread Handler (as in the test). `onStart`: stop the tick, call `DriftApp.show()`.
  - Back: `DriftApp.back()` (predictive-back callback on Android 13+).
  - Orientation and keep-screen-on requests from the game set `requestedOrientation` and `FLAG_KEEP_SCREEN_ON`.
  - **Swipe-away from recent apps ends the session**, like quit: `onTaskRemoved` in the service calls `DriftApp.saveNow()`, stops the service and clears the notification. Playback lives in the Activity's WebView, as in the test.
  - If the WebView's renderer process dies (`onRenderProcessGone`), recreate the WebView and reload rather than crash.
- **Playback service** (`mediaPlayback` foreground service type): started when the game first starts sound (after WAKE UP), stopped on quit. Holds a partial wake lock while playing (released when paused). Owns the media session, the media-style notification and audio focus.
  - Notification: Drift icon, "Drift" + world · age, actions previous / play-pause / next, tap opens the app. Low-importance channel, no sound.
  - Audio focus: request on play (usage MEDIA, content type MUSIC). Permanent loss → pause. Transient loss → pause and resume when focus returns if it was playing. Transient "can duck" → `duck(true)` then `duck(false)`.
  - "Becoming noisy" (headphones unplugged) → pause.
  - When paused for a while, the service may drop to non-foreground but keeps the notification so play works from the lock screen. Exact timing is left to the builder; Android's rules for restarting a foreground service from the background apply (a media button press is an allowed start).
- **Notifications permission** (Android 13+) asked once, after WAKE UP, with a one-line reason; Drift still plays if refused (the service runs; the notification may just not show).
- **Icon**: adaptive icon built from the existing Drift icon (`icon-maskable-512.png` from the web app as the foreground layer on a plain background matching the console colour). Monochrome layer for themed icons.
- **Splash**: Android 12+ system splash with the icon on the console colour; no custom splash screen.
- **SDK levels**: minSdk 26 (Android 8), targetSdk and compileSdk at the current Play requirement (36 at time of writing).

## 8. Repository, build and release

- **Where**: in the existing repo `TheChickenMarengo/Drift`, under `android/` (Gradle project), with this design under `docs/`. The repo is public and GitHub Pages serves it; the app source is fine to be public. The web-app files at the repo root stay as they are.
- **Game file**: the raw game file (the source, before the web-app build step adds the service worker, manifest and icon links) is added to the repo as `game/index.html`. It becomes the single source: `build.py` reads it to make the root web-app `index.html`, and `android/release.sh` copies it into the app's assets at build time. `android/app/src/main/assets/index.html` is not kept in the repo. The root web-app files stay as they are.
- **Versions**: `versionName` = game version ("183"), `versionCode` = game version number × 10 + build number within that version (e.g. 1830). The audio log's first line shows both.
- **Build script** `android/release.sh <version>` (reads `game/index.html`): copies the game in, builds the signed release AAB and APK, verifies signatures, prints paths. Uses the Gradle wrapper pinned in the repo.
- **Signing**: a new upload key (keystore) generated once. It must **never** be committed. It's handed to the owner to keep somewhere safe (with its passwords), and re-supplied to a session for each release build. With Play App Signing (Google holds the app signing key), a lost upload key can be reset through Google; before Play enrolment, losing it would mean sideloaded installs can't update. Sideloaded APKs use the same key so the owner's phone can update in place. The test app (`app.drift.bgtest`) is a separate app and can be uninstalled.
- **Tests**: the game changes are covered by Playwright tests in the existing tools style, run against the game file with a stub `DriftHost` (hook present / absent; web behaviour unchanged with it absent; all existing regression tests still pass). Native code is built and checked in the session; behaviour on device is checked by the owner with an audio log, as in the test.

## 9. Play Store readiness (prepared, not submitted)

- Signed AAB, target SDK current, 64-bit (WebView app, no native libraries of its own).
- **Privacy policy** page `privacy.html` on GitHub Pages: Drift collects no data, needs no account, has no ads or analytics, and stores settings and worlds only on the device.
- **Data safety form** answers: no data collected or shared.
- **Foreground service declaration** for `mediaPlayback`: a short description ("plays the user's generative music while the app is in the background") and a short screen recording showing background playback, which the owner records on the phone.
- **Content rating** questionnaire: no violence/user content; expect "Everyone".
- **Store listing** text (short and full description) and graphics: icon 512×512, feature graphic 1024×500, at least 2 phone screenshots (portrait and landscape), made from the game.
- **Developer account** (one-off US$25) is the owner's to create. Note: new personal developer accounts must run a closed test with a group of testers for a fixed period before they can publish to everyone; the owner should check the current numbers in the Play Console when they sign up.

## 10. Approaches considered

1. **Native Kotlin app around the game file (chosen).** Small native code; the game stays one file shared with the web app; proven by the test (100% audio clock hidden). Trade-off: still bound by WebView audio (buffer/crackle limits, frame rate as WebView renders it).
2. **Capacitor.** Same idea with a framework. Its background-audio plugins are for plain audio files, not live Web Audio, so the same native code would be needed anyway, plus the framework's weight. Rejected.
3. **Full native rewrite** (Kotlin or Godot). Full audio control, but months of work, a different sound, and two versions to maintain. Rejected; only worth revisiting if the WebView route hit a wall, which the test showed it doesn't.

## 11. Decided by the owner

- Native app around the game file, proven first with a test APK (done).
- Name "Drift", ID `io.github.thechickenmarengo.drift`.
- Background play and Play Store readiness are the reasons; the frame-rate feel is separate.
- Swiping Drift away from recent apps stops it (no playback after swipe-away).
- The pause menu keeps the option to switch background play off (on by default in the app).
- The app starts fresh: no carry-over of worlds or settings from the web app, so no export/import feature.

## 12. Calls made by Claude (owner can overrule)

- Audio buffer default 150 ms with a low lag / steady / extra steady setting (40 / 150 / 250 ms), next launch.
- Back button opens/closes the pause menu; quit in the menu and notification.
- Android project lives in the existing repo under `android/`; game copied in at build time.
- Version numbering tied to the game version.
- Audio focus and headphone-unplug behaviour as in section 7.
- Notification permission asked after WAKE UP.
- Saves every 60 s while hidden and on quit / task removal (app only).
- Raw game file kept in the repo as `game/index.html`, the one source for web app and Android app.

## 13. Left to the builder

- Media session library choice (Media3 `MediaSessionService` with a simple custom player, or `androidx.media` `MediaSessionCompat`), as long as lock-screen and notification controls and Android 13+ media controls work.
- Exact service lifecycle when paused for a long time.
- How native code waits for the page to be ready before calling `DriftApp`.
- Gradle/AGP/Kotlin versions (current stable, pinned with the wrapper).
