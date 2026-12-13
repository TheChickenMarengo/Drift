# Drift Android App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A native Android app "Drift" (`io.github.thechickenmarengo.drift`) that runs the Drift game file, keeps playing in the background with lock-screen controls, and is ready for Play Store submission, while the web app stays unchanged.

**Architecture:** The raw game file becomes the single source in the repo (`game/index.html`). The game gains an app-only hook: when the page finds `window.DriftHost` (a Kotlin `@JavascriptInterface`), it exposes `window.DriftApp` and switches to app behaviour. A small Kotlin app (one Activity with a WebView, one `mediaPlayback` foreground service) drives `DriftApp` from Android lifecycle, media buttons and audio focus.

**Tech Stack:** HTML/JS (the existing game, edited with exact-string Python replaces), Playwright (Node) tests, Kotlin, Android Gradle Plugin 8.13.x, Gradle wrapper 8.14.x, compile/target SDK 36, minSdk 26, `androidx.webkit`, `androidx.core`, `androidx.media` (MediaSessionCompat + MediaStyle).

**Spec:** `docs/superpowers/specs/2026-12-13-android-app-design.md` (approved 13 Dec 2026). Background on the game: the handover `HANDOFF.md` sections 0 and 38–48.

## Global Constraints

- Application ID `io.github.thechickenmarengo.drift`, label "Drift". Permanent.
- minSdk 26; compileSdk and targetSdk 36.
- No `INTERNET` permission; no data collected; no analytics.
- One game file. The web app (`/index.html` at the repo root, built from `game/index.html`) must behave exactly as before when `window.DriftHost` is absent.
- Owner rule: no change to the game's look or layout beyond the app-only pause-menu rows named here.
- Game edits: small Python scripts doing exact string replaces, each asserting the old text occurs exactly once (`game/` edits only; never hand-edit the built root `index.html`).
- The signing keystore and its passwords never enter the repo. `.gitignore` covers `*.jks`, `*.keystore`, `keystore.properties`, `local.properties`, `android/app/src/main/assets/index.html`.
- Audio buffer setting values: low lag 40 ms, steady 150 ms (default), extra steady 250 ms; applies on next launch.
- Background play in the app: on by default, localStorage key `driftBgApp` (`'1'`/`'0'`); the web key `driftBg2` is untouched.
- While hidden in the app: native calls `DriftApp.tick()` every 40 ms; the game saves age and fog every 60 s.
- WebView: renderer priority IMPORTANT, not waived when invisible; never call `WebView.onPause()` or `pauseTimers()`.
- versionName = game version (e.g. `"184"`); versionCode = version × 10 + build (e.g. 1840).
- Commits authored as TheChickenMarengo with the session's Co-Authored-By trailer; push with `git -c push.negotiate=true push`.

## Review Focus

1. Pressing the in-game PAUSE button (or opening the pause menu) while the notification is showing → notification and audio focus follow (`DriftHost.playing(false)`), and lock-screen play resumes. Test in Task 2.
2. App sent to the background before WAKE UP (no audio yet) → `hide()`/`tick()` do nothing and never start sound; `show()` doesn't throw. Test in Task 2.
3. Background play switched off in the app → hiding pauses (fade), ticks do nothing, showing resumes only if it was playing before. Test in Task 2.
4. Audio focus loss while the player had paused on purpose → regaining focus must not start playback. Test in Task 5 (native) and Task 2 (`play()` only called by native when its own "paused by focus" flag is set).
5. Rotation, FULL and TV view in the app → no page reload, landscape requested natively, screen kept on in TV view and released on exit. Test in Task 3 (stub calls) and device checklist Task 8.

---

### Task 1: Game source in the repo, web build and test harness

**Files:**
- Create: `game/index.html` (copy of the v183 game file from the handover bundle, `drift-handover/index.html`; it already contains the `claude:search` meta tag)
- Create: `tools/build_web.py` (port of the bundle's `build.py`, reads `game/index.html`, writes `index.html` at the repo root; no fixed `/home/claude` paths: paths relative to the script)
- Create: `tests/harness.js` (Node helper), `tests/t_web_build.js`
- Create: `.gitignore`

**Interfaces:**
- Produces: `node tests/harness.js` exports `{ debugCopy(srcPath) -> string /* path of a temp copy with window.__E=s=>eval(s); inserted before document.getElementById('devSynth').addEventListener */, open({host?: object, viewport?}) -> {page, E(js), errors[]} }`. With `host`, the page gets `window.DriftHost` defined by an init script before load; each host method records its calls in `window.__hostCalls` (array of `[name,...args]`) and returns the value given in `host` (e.g. `{bufferMs:150}`).
- Produces: `python3 tools/build_web.py` → rewrites `/index.html`.

- [ ] **Step 1: Write `tests/t_web_build.js`**: runs `python3 tools/build_web.py` into a temp path and asserts the output is byte-identical to the current root `index.html` (commit `6fc4547`).
- [ ] **Step 2: Run** `NODE_PATH=$(npm root -g) node tests/t_web_build.js` → FAIL (no build script yet).
- [ ] **Step 3: Add `game/index.html`, `tools/build_web.py`, `tests/harness.js`, `.gitignore`.** `build_web.py` takes optional `--out PATH`.
- [ ] **Step 4: Run** the test → PASS ("identical").
- [ ] **Step 5: Commit** `game/ tools/build_web.py tests/ .gitignore` — "Repo: game source file, web build script, test harness".

### Task 2: Game hook core (app detection, DriftApp API, background play)

**Files:**
- Modify: `game/index.html` (via `tools/edits/e184_hook.py`, exact replaces)
- Create: `tests/t_hook_core.js`, `tools/edits/e184_hook.py`

**Interfaces:**
- Consumes: Task 1 harness.
- Produces (game side, only when `window.DriftHost` exists at script start; `const NATIVE=!!window.DriftHost` inside the closed script):
  - `window.DriftApp.hide(): void`, `.show(): void`, `.tick(): void`, `.play(): void`, `.pause(): void`, `.toggle(): void`, `.next(): void` (= `unison(1,'',false)` after `ensureAudio()`), `.prev(): void` (`unison(-1,'',false)`), `.duck(on: boolean): void` (a 0.3 s ramp of an extra multiplier to ×0.3 and back to ×1 on the final output; the GLOBAL LEVEL value itself is not changed), `.state(): string` (JSON `{"playing":bool,"started":bool,"world":string,"age":string}`), `.back(): void` (Esc behaviour: `PAUSE.open?closePause():openPause()`), `.saveNow(): void` (`ageSave();fogSave();`), `.log(text: string): void` (`dlog('NATIVE '+text)`).
  - Game → host calls: `DriftHost.ready()` once at the end of the script; `DriftHost.playing(bool)` from `setKill` whenever `S.killed` changes and once after audio starts; `DriftHost.meta(world: string, age: string)` on world load (`resetWorld`) and whenever `AGE.i` changes (check in `ageTick` or the 1 s age UI tick); `DriftHost.bufferMs(): int` read in `initAudio`.
  - Behaviour when `NATIVE`: `initAudio` uses `latencyHint: DriftHost.bufferMs()/1000` (fallback `'playback'`); `BG.on` from `localStorage.driftBgApp` (default on); `setBg` writes `driftBgApp`; `bgPrep` creates no `<audio>` element, MediaRecorder or MediaStreamDestination and doesn't call `bgSession`; `setKill` does not touch `navigator.mediaSession`; the page's own `visibilitychange` → `bgHide/bgShow` path is skipped (native drives hide/show); `hide()` = `bgHide()` minus channel/route/session work, without starting `BG.iv` (native ticks); `tick()` = `bgTick()` only while `BG.headless`; while hidden and playing, `ageSave();fogSave()` every 60 s (counted inside `tick`).
  - Web (no `DriftHost`): no `DriftApp`, everything as v183.

- [ ] **Step 1: Write `tests/t_hook_core.js`** with Node `assert`, one block per case:
  - `web_unchanged`: open without host → `typeof window.DriftApp==='undefined'`; after WAKE UP `E("BG.on")===false`, `E("BG.mode")` unchanged from v183 default, `E("!!BG.el")` equals v183 behaviour (false with bg off).
  - `app_detect`: open with host `{bufferMs:150}` → `DriftApp` defined; `__hostCalls` contains `['ready']`; after `#start` click, `E("A.ctx.baseLatency")>0.1` (Chromium honours 0.15) and `__hostCalls` has `['bufferMs']` and `['playing',true]`.
  - `no_channel`: with host, after start: `E("!!BG.el")===false`, `E("!!BG.dest")===false`.
  - `hide_tick_show`: with host, start, `DriftApp.hide()`; then 125 × `DriftApp.tick()` 40 ms apart; audio clock advance / wall time between 0.9 and 1.1; `E("BG.headless")===true`; `DriftApp.show()` → `E("BG.headless")===false`, `E("S.killed")===false`.
  - `hide_before_start` (Review Focus 2): with host, no start click: `hide()`, 10 × `tick()`, `show()` → no page errors, `E("A")===null`.
  - `bg_off` (Review Focus 3): with host, start, `localStorage.driftBgApp` set via the pause-menu row button `#bgRow [data-bg="0"]`; `hide()` → `E("S.killed")===true`, `__hostCalls` ends with `['playing',false]`; `show()` → `E("S.killed")===false`. Repeat with the game paused before hiding → stays paused after `show()`.
  - `pause_button_reports` (Review Focus 1): with host, start, click `#kill` (opens pause menu, pauses) → `['playing',false]` recorded; click `#pResume` → `['playing',true]`.
  - `meta`: with host, `E("goWorld('hooktest')")` → a `['meta','hooktest',<age name>]` call; `JSON.parse(DriftApp.state())` has `world:'hooktest'`.
  - `periodic_save`: with host, start, `hide()`, set `E("BG.saveT=59.9")` (the 60 s counter name you choose must be `BG.saveT`, seconds accumulated) then 5 ticks → `localStorage` `driftAge:hooktest` updated (compare its `t` before/after).
  - `duck`: `DriftApp.duck(true)` then after 0.5 s the output gain node value ≈ 0.3 × before; `duck(false)` restores.
- [ ] **Step 2: Run** `NODE_PATH=$(npm root -g) node tests/t_hook_core.js` → FAIL (`DriftApp` undefined).
- [ ] **Step 3: Implement in `tools/edits/e184_hook.py`** and apply to `game/index.html`. Put the `DriftApp` object in one new block titled `/* ==== ANDROID APP HOOK (only when window.DriftHost exists) ==== */` just before the closing `})();`; keep the other edits to one-condition changes at the named functions (`initAudio`, `setBg` + `BG.on` init line, `bgPrep`, `setKill`, `resetWorld`, the `visibilitychange` listener, `ageTick`). Bump `'Drift v183 audio log'` → `'Drift v184 audio log'`.
- [ ] **Step 4: Run** `t_hook_core.js` → all PASS. Run `t_web_build.js` after `python3 tools/build_web.py` (expected now to differ from 6fc4547: update its baseline to "builds without error and contains no `DriftApp` reference outside the hook block"). Run the handover regression scripts that exist (`tclk tbpm tdel thz t179 tbg178 tperc tauto twand tsat tfog ttv tbear twhale tmode tfix183`) against a debug copy of `game/index.html` → all as before, 0 page errors.
- [ ] **Step 5: Commit** — "v184: Android app hook (DriftApp/DriftHost), app-only background play".

### Task 3: Game hook extras (pause-menu rows, share log, full screen and TV)

**Files:**
- Modify: `game/index.html` via `tools/edits/e184_extras.py`
- Create: `tests/t_hook_extras.js`

**Interfaces:**
- Consumes: Task 2 (`NATIVE`, `DriftHost`).
- Produces: game → host calls `DriftHost.setBufferMs(ms: int)`, `DriftHost.shareLog(text: string)`, `DriftHost.orientation(mode: 'landscape'|'auto')`, `DriftHost.keepScreenOn(on: boolean)`, `DriftHost.quit()`.
- Markup added inside the Play section, shown only when `NATIVE` (rows start `hidden`, unhidden by script):
  - `<div class="wsize" id="bufRow"><span>sound buffer · applies next time drift starts</span><button data-buf="40">low lag</button><button data-buf="150">steady</button><button data-buf="250">extra steady</button></div>`
  - `<div class="wsize" id="quitRow"><span>close drift</span><button id="quitGo">quit</button></div>`
- When `NATIVE`: `#bgModeRow` hidden; `#bgRow` label text becomes `keep playing in background` (no "experimental" note); `#diagCopy` calls `DriftHost.shareLog('Drift v184 audio log\n'+navigator.userAgent+'\n'+DIAG.log.join('\n'))` instead of the clipboard path; `browserFS()` does nothing in the app (the app is already full screen); `enterImm`/`exitImm` call `DriftHost.orientation('landscape')` / `('auto')`; `enterTV` calls `orientation('landscape')` + `keepScreenOn(true)`, `exitTV` calls `keepScreenOn(false)` and, if not `IMM.on`, `orientation('auto')`; `tvWake` does nothing.

- [ ] **Step 1: Write `tests/t_hook_extras.js`**: with host `{bufferMs:150}`: `#bufRow` and `#quitRow` visible, `#bgModeRow` hidden, `#bgRow span` text is `keep playing in background`; clicking `[data-buf="250"]` → `['setBufferMs',250]` and that button gets class `on`; `#quitGo` click → `['quit']`; `#diagCopy` click → a `shareLog` call whose text starts `Drift v184 audio log`; `E("enterTV()")` → `['orientation','landscape']`,`['keepScreenOn',true]`; `E("exitTV()")` → `['keepScreenOn',false]`,`['orientation','auto']`; FULL in landscape (`#fsBtn` at 915×412) → `['orientation','landscape']`, `E("exitImm()")` → `['orientation','auto']`. Without host: `#bufRow`, `#quitRow` hidden; `#bgModeRow` visible; label unchanged.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement** `e184_extras.py`; the `bufRow` "on" state comes from `DriftHost.bufferMs()`.
- [ ] **Step 4: Run** `t_hook_extras.js` and `t_hook_core.js` → PASS; screenshot the pause menu with host at 412×915 (`tests/out/pause_app.png`) and without host (`pause_web.png`) for the owner; web screenshot must match v183's pause menu.
- [ ] **Step 5: Commit** — "v184: app-only pause-menu rows, log share, native orientation/keep-screen-on".

### Task 4: Android project and the Activity

**Files:**
- Create: `android/settings.gradle.kts`, `android/build.gradle.kts`, `android/gradle.properties`, `android/gradle/wrapper/*` + `android/gradlew` (wrapper 8.14.x via `gradle wrapper`), `android/app/build.gradle.kts`, `android/app/src/main/AndroidManifest.xml`
- Create: `android/app/src/main/java/io/github/thechickenmarengo/drift/MainActivity.kt`, `HostBridge.kt`, `Prefs.kt`, `Version.kt`
- Test: `android/app/src/test/java/io/github/thechickenmarengo/drift/PrefsTest.kt`, `VersionTest.kt`

**Interfaces:**
- Consumes: Tasks 2–3 JS API (`DriftApp.*`, `DriftHost.*` names above).
- Produces:
  - `object Prefs { fun bufferMs(ctx: Context): Int /* 40|150|250, default 150; any other stored value → 150 */; fun setBufferMs(ctx: Context, ms: Int) /* ignores values not in 40,150,250 */ }` (SharedPreferences `drift`).
  - `object Version { fun code(game: Int, build: Int): Int = game * 10 + build }` used by Gradle via a property, so `release.sh` can pass `-PgameVersion=184 -PbuildNo=0`.
  - `class HostBridge(val act: MainActivity)` with `@JavascriptInterface` methods exactly: `ready()`, `playing(on: Boolean)`, `meta(world: String, age: String)`, `bufferMs(): Int`, `setBufferMs(ms: Int)`, `shareLog(text: String)`, `orientation(mode: String)`, `keepScreenOn(on: Boolean)`, `quit()`; registered as `DriftHost` before `loadUrl`.
  - `MainActivity.app(js: String)`: posts `webView.evaluateJavascript("window.DriftApp&&DriftApp.$js", null)` on the main thread, queued until `ready()` has been called.
  - `MainActivity` exposes to the service: `fun appPlay()`, `appPause()`, `appToggle()`, `appNext()`, `appPrev()`, `appDuck(on: Boolean)`, `appSaveNow()`, `finishSession()`; and calls `PlaybackService.onPlaying(ctx, on: Boolean)` / `PlaybackService.onMeta(ctx, world, age)` (defined in Task 5; until then stubs in `PlaybackService.kt` that do nothing).
- Manifest: activity `singleTask`, `configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboard|keyboardHidden|navigation|uiMode|density"`, `screenOrientation` unspecified; no INTERNET permission.
- Lifecycle as the spike (`/home/user/drift/android-spike/.../MainActivity.kt`) but through `DriftApp`: `onStop` → `app("hide()")`, start a 40 ms Handler loop calling `app("tick()")`; `onStart` → stop loop, `app("show()")`. Back → `app("back()")` (OnBackInvokedCallback on API 33+, `onBackPressed` below). `onRenderProcessGone` → destroy the WebView, create and load a new one, return true. `orientation('landscape')` → `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, `'auto'` → `UNSPECIFIED`. `keepScreenOn` → `FLAG_KEEP_SCREEN_ON`. `shareLog` → share sheet. `quit` → `finishSession()` (saveNow, stop service, `finishAndRemoveTask()`).

- [ ] **Step 1: Write `PrefsTest.kt`** (Robolectric not needed: test the pure mapping `Prefs.normalize(ms: Int): Int` → 40→40, 150→150, 250→250, 0→150, 999→150) and **`VersionTest.kt`** (`Version.code(184,0)==1840`, `Version.code(184,3)==1843`).
- [ ] **Step 2: Run** `cd android && ./gradlew testDebugUnitTest` → FAIL (classes missing).
- [ ] **Step 3: Implement** the files above. Dependencies: `androidx.webkit:webkit`, `androidx.core:core-ktx`, latest stable versions compatible with compileSdk 36 (pin them).
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest assembleDebug lint` → tests PASS, build OK, lint has no errors. Copy `game/index.html` into assets first (release.sh does this later; for now `cp ../game/index.html app/src/main/assets/`).
- [ ] **Step 5: Commit** — "Android: project, Activity with WebView and DriftHost bridge".

### Task 5: Playback service (media session, notification, audio focus)

**Files:**
- Create/replace: `android/app/src/main/java/io/github/thechickenmarengo/drift/PlaybackService.kt`, `FocusPolicy.kt`
- Modify: `AndroidManifest.xml` (service `mediaPlayback`, permissions `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `POST_NOTIFICATIONS`), `MainActivity.kt` (start service on first `playing(true)`; ask notification permission once after first `playing(true)`, stored in Prefs)
- Test: `android/app/src/test/.../FocusPolicyTest.kt`

**Interfaces:**
- Consumes: Task 4 `MainActivity.app*` methods, `finishSession()`.
- Produces: `PlaybackService.onPlaying(ctx: Context, on: Boolean)`, `PlaybackService.onMeta(ctx: Context, world: String, age: String)` (companion functions; start the service if needed, update session + notification).
- `class FocusPolicy` (pure Kotlin, no Android types): `fun onFocusChange(change: Int, playing: Boolean): Action` where change is one of `GAIN, LOSS, LOSS_TRANSIENT, LOSS_TRANSIENT_CAN_DUCK` (own enum mirroring AudioManager constants) and `enum class Action { NONE, PAUSE, RESUME, DUCK, UNDUCK }`. Keeps `pausedByFocus`: LOSS → PAUSE (pausedByFocus=false, no auto-resume); LOSS_TRANSIENT while playing → PAUSE, pausedByFocus=true; GAIN after that → RESUME (once), GAIN otherwise → UNDUCK if ducked else NONE; CAN_DUCK while playing → DUCK. LOSS_TRANSIENT while already paused → NONE and pausedByFocus stays false (Review Focus 4).
- Service: `MediaSessionCompat` (`androidx.media:media`) with callbacks play/pause/skipToNext/skipToPrevious → activity `appPlay/appPause/appNext/appPrev`; MediaStyle notification (small icon from the app icon set, title "Drift", text "<world> · <age> age", actions previous / play-pause / next, plus "quit" action → `finishSession()`), channel `playback` IMPORTANCE_LOW. Audio focus requested on playing(true) (`AudioFocusRequest`, USAGE_MEDIA, CONTENT_TYPE_MUSIC, `setWillPauseWhenDucked(false)`), abandoned on quit. `ACTION_AUDIO_BECOMING_NOISY` receiver while playing → `appPause()`. Partial wake lock held while playing, released on pause. `onTaskRemoved` → `appSaveNow()`, stop foreground, `stopSelf()` (swipe-away ends the session).

- [ ] **Step 1: Write `FocusPolicyTest.kt`**: the transitions above, including: `LOSS_TRANSIENT(playing=false)` then `GAIN` → `NONE`; `LOSS_TRANSIENT(playing=true)` then `GAIN` → `RESUME`, then another `GAIN` → `NONE`; `CAN_DUCK(playing=true)` → `DUCK`, `GAIN` → `UNDUCK`; `LOSS(playing=true)` → `PAUSE`, then `GAIN` → `NONE`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest` → FAIL.
- [ ] **Step 3: Implement** `FocusPolicy.kt`, `PlaybackService.kt`, wire into `MainActivity`.
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest assembleDebug lint` → PASS, no lint errors (check `ForegroundServiceType`, `MissingPermission` clean).
- [ ] **Step 5: Commit** — "Android: playback service, media session, notification, audio focus".

### Task 6: Icon, splash, signing and the release script

**Files:**
- Create: `android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` (adaptive: foreground from the web app's `icon-maskable-512.png` scaled into the 108 dp safe zone, background colour `#0e0d0b`, monochrome layer from the same artwork as a single-colour silhouette), density PNGs as needed, `values/themes.xml` (`Theme.SplashScreen`-style system splash via `android:windowSplashScreenBackground` `#0e0d0b` and the icon)
- Create: `android/release.sh`, `android/keystore.properties.example`
- Modify: `android/app/build.gradle.kts` (release `signingConfig` read from `keystore.properties` if present; `versionCode`/`versionName` from `-PgameVersion`/`-PbuildNo`), `.gitignore`

**Interfaces:**
- Produces: `android/release.sh <gameVersion> [buildNo=0]`: copies `../game/index.html` into assets, checks the copy contains `'Drift v<gameVersion> audio log'` (fail otherwise), runs `./gradlew clean testDebugUnitTest bundleRelease assembleRelease -PgameVersion=.. -PbuildNo=..`, runs `apksigner verify --print-certs` on the APK, copies outputs to `android/dist/Drift-<v>.apk` and `.aab` (dist ignored by git), prints SHA-256 of the signing cert.
- `keystore.properties` keys: `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. Missing file → release task fails with a message naming it.

- [ ] **Step 1: Generate the upload key** once outside the repo: `keytool -genkeypair -v -keystore ~/drift-upload.jks -alias drift -keyalg RSA -keysize 4096 -validity 10000` with a strong generated password and DN `CN=Drift`. Write `android/keystore.properties` (ignored). Confirm `git status` shows neither file.
- [ ] **Step 2: Run** `./release.sh 184` → produces signed APK and AAB; `apksigner verify` OK; `aapt2 dump badging` shows package `io.github.thechickenmarengo.drift`, versionCode 1840, versionName 184, label Drift, no INTERNET.
- [ ] **Step 3: Check the icon**: render the adaptive icon foreground over background at 512 px into `tests/out/icon_check.png` (any script) and look at it: artwork inside the safe zone, not cropped.
- [ ] **Step 4: Hand the keystore to the owner**: send `drift-upload.jks` via SendUserFile and the passwords in the chat message, with the instruction to store both somewhere safe and private; note in HANDOFF that every future release session needs them uploaded.
- [ ] **Step 5: Commit** (no keystore, no properties) — "Android: icon, splash, signed release script".

### Task 7: Play Store preparation

**Files:**
- Create: `privacy.html` (repo root, served by Pages at `/drift/privacy.html`): plain page, Drift collects no personal data, no account, no ads or analytics, no network access in the app, settings and worlds stay on the device, contact via the GitHub repo's issues page.
- Create: `store/listing.md` (app name; short description ≤ 80 chars; full description ≤ 4000 chars, written from the game's own guide and HANDOFF section 1, no invented claims; category Music; contact; privacy URL), `store/play-console-checklist.md` (data safety answers: no data collected/shared; content rating answers; foreground service declaration text "Drift plays the user's generative music while the app is in the background, controlled from the notification and lock screen" plus what the owner's screen recording must show; closed-testing requirement for new personal accounts: check current numbers in Play Console), `store/feature-graphic.png` (1024×500), `store/icon-512.png`, `store/screens/*.png` (at least 2 portrait 1080×1920-ratio, 1 landscape, captured from the game with Playwright at deviceScaleFactor 2, WAKE UP done, a settled world)
- Test: `tests/t_store_assets.js`

- [ ] **Step 1: Write `tests/t_store_assets.js`**: asserts image sizes (feature 1024×500, icon 512×512, each screenshot within Play limits: min side ≥ 320, max side ≤ 3840, ratio ≤ 2:1), `listing.md` short description ≤ 80 chars, full ≤ 4000, `privacy.html` exists and contains "does not collect".
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Create** the files; screenshots taken from `game/index.html`, no UI changes.
- [ ] **Step 4: Run** → PASS; show the owner the feature graphic and screenshots before committing (owner rule: show visuals first).
- [ ] **Step 5: Commit** — "Play Store: privacy policy, listing, graphics, checklist".

### Task 8: Release v184 and device test round

**Files:**
- Modify: root `index.html`, `sw.js` (`CACHE='drift-v184'`), via `python3 tools/build_web.py`
- Modify: handover bundle `HANDOFF.md` (new section 49 + section 0 updates: repo layout `game/`, `android/`, `tests/`, release steps for web and app, keystore handling)

- [ ] **Step 1: Run** every test: `tests/t_*.js`, the handover regression scripts, `./gradlew testDebugUnitTest lint` → all PASS.
- [ ] **Step 2: Ask the owner** before releasing (owner rule): web v184 to GitHub Pages + artifact, and the app APK to them for the device test. On yes: build web, commit, push; `publish_files` the game file to artifact slug `94a2e2ad-3971-4432-b8b9-fd576305c073` with the live `base_version`; send `android/dist/Drift-184.apk`.
- [ ] **Step 3: Device checklist for the owner** (in the message): uninstall "Drift test"; install; WAKE UP; lock screen 10 min; open several apps and notifications; use notification and lock-screen prev/play/next; take a phone call or play another app's audio (Drift should pause, and resume after a short interruption); unplug headphones (pauses); switch background play off in the menu and hide (pauses), on again; try each buffer setting (restart the app between); FULL, TV view; swipe away from recents (stops, notification gone); reopen: world age kept. Then paste the audio log.
- [ ] **Step 4: Fix** anything the log or the owner reports (each fix: test first where possible, then code).
- [ ] **Step 5: Commit** HANDOFF and fixes; push.
