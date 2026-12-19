# SwipeGap Developer README

This document is for developers, collaborators, and coding agents working on this repository.

SwipeGap is an Android focus tool built around deliberate app use, scheduled focus, and on-device review. The selector and subscription engine originates in GKD. Use [UPSTREAM.md](UPSTREAM.md) to distinguish that compatibility layer from SwipeGap's focus and blocking logic.

## Focus and Blocking Architecture

The main intervention systems share the same runtime:

- `Focus Mode`: temporary or scheduled focus sessions with a whitelist, lock window, and blocking overlay.
- `App Blocker`: time-based blocking for specific apps or app groups.
- `URL Blocker`: browser URL detection via accessibility tree inspection, optional redirect, and intercept overlay.
- `Auto Re-enable`: periodic recovery of disabled rules/groups so restrictions are harder to permanently turn off.
- `Constraint / intercept management`: extra state used to lock or guard rule groups beyond the original subscription enable/disable model.

## Tech Stack

- Android app, Kotlin, Jetpack Compose, Compose Destinations
- Room for structured data
- File-backed JSON/TXT state flows for lightweight settings
- Kotlinx Serialization
- Ktor client/server
- Shizuku + hidden API stubs + Rikka Refine for privileged integrations
- Kotlin Multiplatform `selector` module for selector parsing/matching

Important versions are centralized in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

Current Android/build settings:

- `applicationId`: `io.github.wskeei.swipegap`
- `minSdk`: 26
- `compileSdk` / `targetSdk`: 37
- Kotlin target: JVM 11
- Product flavors: `gkd` and `play`

Practical note: Gradle task plans in this repo have been run with JDK 21, while the app itself targets Java 11 bytecode.

### Quality gates

The protected `main` branch enforces `quality`, `build`, and `dependency-review`
plus CodeQL where applicable:

- `quality` runs the Python contract tests, release tooling checks, security
  dependency floor audit, `:selector:jvmTest`, `:app:testGkdDebugUnitTest`, and
  `:app:lintGkdDebug` / `:app:lintPlayDebug`.
- `build` assembles all four `gkd`/`play` debug and release variants and runs
  the API 35 minified release APK cold-start smoke test via
  `scripts/run-release-apk-smoke-emulator.sh`.

## Repository Shape

- [`app`](app): main Android application
- [`selector`](selector): selector parser/matcher shared logic, Kotlin Multiplatform
- [`hidden_api`](hidden_api): compile-only Android hidden API stubs used by Shizuku/refine code
- [`docs/plans`](docs/plans): implementation handoff notes and AI-oriented plans
- [`docs/releasing.md`](docs/releasing.md): versioning, signing and GitHub Release procedure
- [`docs/testing/release-smoke-checklist.md`](docs/testing/release-smoke-checklist.md): real-device release checks

Within `app`, the most important directories are:

- [`app/src/main/kotlin/io/github/wskeei/swipegap/a11y`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y): accessibility runtime, activity tracking, rule engines, feature hooks
- [`app/src/main/kotlin/io/github/wskeei/swipegap/service`](app/src/main/kotlin/io/github/wskeei/swipegap/service): Android services, overlays, background loops
- [`app/src/main/kotlin/io/github/wskeei/swipegap/ui`](app/src/main/kotlin/io/github/wskeei/swipegap/ui): Compose pages and view models
- [`app/src/main/kotlin/io/github/wskeei/swipegap/data`](app/src/main/kotlin/io/github/wskeei/swipegap/data): Room entities, DAOs, DTOs, rule models
- [`app/src/main/kotlin/io/github/wskeei/swipegap/store`](app/src/main/kotlin/io/github/wskeei/swipegap/store): file-backed settings/state flows
- [`app/src/main/kotlin/io/github/wskeei/swipegap/shizuku`](app/src/main/kotlin/io/github/wskeei/swipegap/shizuku): privileged helpers and binder wrappers
- [`app/src/test`](app/src/test): JVM unit tests
- [`app/schemas`](app/schemas): exported Room schemas

## Runtime Architecture

The runtime model is easier to reason about if you separate it into four layers.

### 1. App bootstrap

[`app/src/main/kotlin/io/github/wskeei/swipegap/App.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/App.kt) is the process entry point. On startup it initializes:

- file-backed store flows
- notification channels
- app/subscription state caches
- Shizuku integration
- auto re-enable loop
- accessibility whitelist / cleanup helpers

[`app/src/main/kotlin/io/github/wskeei/swipegap/MainActivity.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/MainActivity.kt) hosts the Compose app and also calls `syncFixState()`, which refreshes permissions, service state, top-app state, and Shizuku-backed capabilities.

### 2. Accessibility and activity tracking

[`app/src/main/kotlin/io/github/wskeei/swipegap/service/A11yService.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/service/A11yService.kt) is the main accessibility service base class.

At runtime:

1. Accessibility events enter `A11yService`.
2. [`A11yRuleEngine`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/A11yRuleEngine.kt) consumes relevant events, keeps `topActivityFlow` in sync, queries the node tree, and executes upstream-style selector actions.
3. [`SdpRuntimeFeatureCoordinator`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/SdpRuntimeFeatureCoordinator.kt) is the single process-wide entry point for digital self-discipline features. Both `A11yService` and `AutomationService` attach their `A11yCommonImpl` owner through `A11yRuleEngine`; do not add feature hooks only to `A11yService`.

`A11yFeat.kt` remains for upstream/common event watchers (screenshots, subscription refresh, volume and screen state). It is not a second foreground-app collector.

Top activity detection is hybrid:

- accessibility events are the primary signal
- Shizuku task-stack queries are used as a fallback/correction path
- several caches and throttles exist because some apps are slow or inconsistent when exposing `rootInActiveWindow`

If you touch app-change logic, test both with and without Shizuku enabled.

### 3. Restriction engines

There are multiple engines, and they do not all trigger the same way.

- [`A11yRuleEngine`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/A11yRuleEngine.kt): upstream selector/subscription matching and action execution
- [`FocusModeEngine`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/FocusModeEngine.kt): reacts to foreground app changes and shows a full-screen focus overlay for non-whitelisted apps while a focus session or scheduled focus rule is active
- [`AppBlockerEngine`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/AppBlockerEngine.kt): reacts to foreground app changes and blocks configured apps/groups during active time windows
- [`UrlBlockerEngine`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/UrlBlockerEngine.kt): reacts to accessibility events inside supported browsers, reads the address bar, matches URL rules, optionally redirects, then may show an intercept overlay

The process-wide schedule clock listens for minute, clock, time zone and wake broadcasts.
App schedule transitions and changes in effective focus go through the coordinator for the
current visit. A dismissed visit stays invalid until a new foreground report. Timed URL
checks require a matching foreground browser and a visible configured address bar. They
do not retain URLs. Usage grants and manual focus sessions recheck their stored deadlines
after clock or wake signals.

This split matters. Not every restriction is a selector rule, and not every disable/enable action goes through the subscription system.

### 4. Overlays and services

Interventions are surfaced through Android services rather than only Compose screens.

Common examples:

- [`FocusOverlayService`](app/src/main/kotlin/io/github/wskeei/swipegap/service/FocusOverlayService.kt)
- [`AppBlockerOverlayService`](app/src/main/kotlin/io/github/wskeei/swipegap/service/AppBlockerOverlayService.kt)
- [`InterceptOverlayService`](app/src/main/kotlin/io/github/wskeei/swipegap/service/InterceptOverlayService.kt)
- [`StatusService`](app/src/main/kotlin/io/github/wskeei/swipegap/service/StatusService.kt)
- [`AutoReenableEnforcer`](app/src/main/kotlin/io/github/wskeei/swipegap/service/AutoReenableEnforcer.kt)

The app manifest is large because many behaviors are service-driven. See [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml) before changing permissions or background behavior.

All self-control overlay starts/stops go through [`SelfControlOverlayLauncher`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/SelfControlOverlayLauncher.kt). It checks `Settings.canDrawOverlays`, classifies service-start failures, and callers only commit cooldown state after an `Accepted` result. The overlay services still guard their final `WindowManager.addView` call because a start request can be accepted while a ROM later rejects the window.

System navigation from self-control overlays uses [`A11yRuleEngine.performActionHome`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/A11yRuleEngine.kt), which injects `KEYCODE_HOME` through Shizuku when possible and falls back to `GLOBAL_ACTION_HOME`. `SafeInputManager.key()` must return the actual down/up injection result; do not treat a non-null manager as success.

App Blocker debounces accepted starts for two seconds of elapsed time within
one observed foreground visit. A different foreground package ends that visit;
a same-app reconciliation does not. Rule schedules still use local wall time.

For App Blocker, the service checks the current foreground package and
requests Home before mounting the overlay. If Home succeeds, the button and
timer acknowledge the message. A rejected Home request keeps the overlay mounted. Both the
button and timer share one exit handler. A retry can succeed, or a fresh
foreground event for the configured launcher can confirm manual Home. The
observer lives only as long as the service; a cached launcher value does not
confirm an exit. Test this on devices with and without Shizuku.

### Digital Self-Discipline / Usage Guard

An approved usage request is persisted as a `UsageGuardRecord`. Its
`reasonText` remains the source of truth for the active countdown reminder;
the overlay must not keep an independently editable reason.

For resumable grants, an expired record with a recorded departure closes at
its deadline without overwriting the last real end. Show the request form on
return. A live foreground expiry still shows the timeout screen.

The app blocker consumes touch input without taking key focus. A focusable
blocker can hide the launcher accessibility event after manual Home. If the
initial Home request fails, observe new launcher events immediately, even
before the first retry. Keep the observer scoped to the overlay service.

The usage-request form is a focusable `TYPE_APPLICATION_OVERLAY`. Its window
keeps `FLAG_SECURE`, uses `SOFT_INPUT_ADJUST_RESIZE`, excludes
`FLAG_LAYOUT_NO_LIMITS` and `FLAG_ALT_FOCUSABLE_IM`, consumes the Compose IME
inset in its single vertical scroll container, and relocates the focused
request input after IME visibility changes.

The countdown service renders remaining time and reason in one movable
`TYPE_APPLICATION_OVERLAY` window. That window uses `FLAG_SECURE`, so neither
field should be readable while the window is mounted. Tapping the countdown
pill opens `使用控制`, where the user can explicitly choose
`隐藏 10 秒用于截图`. The service removes the secure window for exactly ten
seconds while the active record and countdown continue, then restores the
same unexpired session only if the foreground app and runtime owner still
match. Android/OEM capture behavior may still produce a blank or black
protected region, or the target app may independently reject capture; the app
does not promise reconstruction of third-party app pixels.

Screenshot mode and the mounted-window protection require
physical-device/manual verification; JVM unit tests only validate the policy,
lifecycle, and configured flag contracts.

#### Interception attribution and rhythm data

Selector interception has two separate persistence boundaries. `A11yRuleEngine`
captures a safe `SelectorRuleSnapshot` and an exact v2 event key, launches the
overlay, and returns without calling `rule.trigger()`. After `WindowManager.addView`
actually succeeds, `MountedInterceptRecorder` writes the `ActionLog` row with
`INTERCEPTED` outcome and the append-only attempt event. A rejected, duplicate, or
failed mount writes neither displayed history nor a fake interval. Both accessibility
and automation/Shizuku owners enter this same engine path.

The selector key is scoped by subscription, actual app, group type/key, and exact
rule identity (key when present, otherwise subscription version plus rule index),
so different rules cannot share an interval. URL attempts keep
`url_intercept:<ruleId>`; app-blocker attempts keep `app_blocker:<packageName>` while
their immutable matched `BlockTimeRule` snapshot is used for the source card.

Usage-request rhythm data has a different fact boundary. `lastUsageEndedAt` is the
last confirmed real foreground-use end on the active `UsageGuardRecord`; resumable
leave is mark-only and a return clears the candidate. A successful request freezes
`requestGapMs = requestedAt - previous.lastUsageEndedAt`. A cancelled request does
not write a row or reset the anchor, and an active replacement receives a null gap.
The pure `UsageRequestRhythmPolicy` calculates “间用比” as gap divided by the
selected request duration. Overlays load one 30-day raw dataset and switch 24-hour,
7-day, or 30-day windows in memory; current request feedback is never inserted into
historical statistics.

The review repository reads a minimal `UsageReviewRow` projection and keeps every row in
the selected window, including rows whose frozen `requestGapMs` is null. Null or negative
gaps count toward total records but never enter interval averages, ratio calculations, or
chart values. A window with at most 24/28/30 valid samples is rendered point-for-point;
only larger windows use the existing 1-hour/6-hour/1-day buckets. Each aggregated point
keeps its `sourceIds`, so a current event is marked by ID rather than by a timestamp bucket.
Ratio arithmetic remains millisecond-based while visible formulas choose a common
seconds/minutes/hours unit. The review page derives current and previous periods through one
unified summary/UI-state flow, with no reason text, URL, selector, or node text in the
projection or presentation.

These columns and the outcome snapshots are added by the explicit, non-destructive Room
32 → 33 migration `MIGRATION_32_33`. Room 2.8.4/KSP could not process this entity graph
reliably as an auto migration, so the SQL is kept explicit and covered by the exported
schema/CI contract instead of weakening the upgrade path. Keep `app/schemas` in sync
with Room processor output and preserve nullable legacy values; old records are not
reconstructed as if an end event had been observed.

### Accessibility Guard

The accessibility guard is a `gkd`-channel feature exposed under the Digital
Self-Discipline page. The `play` flavor keeps the shared code compiling, but
strict guard behavior is disabled there. Enabling the guard does **not** require
the app's accessibility component to be running; it requires the A11y mode plus
the following runtime capabilities:

- notification permission and an enabled notification channel for the reminder banners
- the `StatusService` special-use foreground service staying available
- the Android “draw over other apps” permission for the final blocking overlay
- the app's accessibility service state is read at runtime to decide whether a
  tracking session is needed (the guard may be enabled while that state is off)

The guard's production schedule is fixed at cumulative offsets of
`[15, 25, 30, 33, 35, 36]` minutes after accessibility is disabled. At `T+0`
the coordinator posts one ongoing status notification with a SystemUI
chronometer to the next checkpoint; the six high-priority stage notifications
remain separate. Stage reminders open Home. The ongoing notification opens
`swipegap://page/4`, which routes to the Digital Self-Discipline page. It uses local notifications and the existing
foreground service; it does not use FCM, WorkManager, exact alarms, or a
full-screen notification intent. The `StatusService` is therefore part of the
guard's runtime contract and should remain enabled while the feature is in use.

Only an explicit successful enable arms the persisted enrollment marker for
automatic recovery. A later user disable leaves that marker armed, so
`AutoReenableEnforcer` may restore the guard at its next legal check. Guard
disable is serialized and checks the read-only
`DigitalSelfDisciplineLockDao` plus the shared daily disable quota; any active
digital self-discipline lock blocks the action. The home-page “服务状态” A11y
switch is intentionally one-way: an on gesture starts/repairs the service, an
off gesture only explains the system-settings path without a shortcut and never calls
`AccessibilityService.disableSelf()`.

After the sixth checkpoint, the coordinator rechecks the ongoing notification
and overlay on minute boundaries while interactive and unlocked. It reuses the
same notification ID with onlyAlertOnce and does not replay the six stages.
The auto-reenable interval value 0 still represents 15 seconds on disk. A
changed interval restarts the pending wait without an extra enforcement pass.

These platform limits are expected and should be reflected in tests and support guidance:

- A user-disabled notification channel or Do Not Disturb mode can prevent a top-of-screen reminder banner from appearing.
- Doze and OEM background scheduling can delay a check past its nominal checkpoint. On recovery, the coordinator emits only the latest reminder that is due; it does not replay every missed banner.
- Android places a package in the stopped state after “Force stop”; the app cannot restart itself until the user launches it again.
- Android 13+ exposes a foreground-service task-manager “Stop” action that ends the whole app process. Ordinary Back, Home, app switching, and dismissing the app from Recents are separate lifecycle paths and must be tested separately; do not label all of them “force stop”.
- System windows always sit above application overlays. The guard's “full-screen” prompt is therefore full-screen within the region Android permits an application overlay to occupy.

For manual testing, keep the production constants in minutes. Inject a test clock/schedule into the coordinator, or use a debug-only development configuration with `[15s, 25s, 30s, 33s, 35s, 36s]`. Release builds must continue to assert the minute-based schedule, and the debug switch must not be persisted as a production user setting.

## Persistence Model

This project uses both Room and file-backed state. Do not assume all toggles belong in the database.

### Room

The main Room database is defined in [`app/src/main/kotlin/io/github/wskeei/swipegap/db/AppDb.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/db/AppDb.kt) and stored under the app external files directory at `db/gkd.db`.

High-level table groups:

- Upstream GKD-style data: subscriptions, snapshots, action/activity/a11y logs, app config
- Focus mode: `focus_rule`, `focus_session`
- App blocker: `app_group`, `block_time_rule`, `app_blocker_lock`
- URL blocker: `browser_config`, `url_block_rule`, `url_rule_group`, `url_time_rule`, `url_blocker_lock`
- Constraint/intercept state: `intercept_config`, `constraint_config`

When you change entities:

- keep Room schema export enabled
- update migrations in `AppDb`
- preserve legacy columns when needed for compatibility
- check [`app/schemas`](app/schemas) diffs as part of review

The legacy `focus_lock` and `wechat_contact` tables are retained for database
compatibility. Current subscription, app and group locks use `constraint_config`.
The legacy tables have no active DAO.

### File-backed store

[`app/src/main/kotlin/io/github/wskeei/swipegap/store/StorageExt.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/store/StorageExt.kt) implements persistent `MutableStateFlow`s backed by JSON/TXT files.

Key points:

- `SettingsStore` lives in [`app/src/main/kotlin/io/github/wskeei/swipegap/store/SettingsStore.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/store/SettingsStore.kt)
- atomic writes use a temp file + move
- not every setting belongs in Room
- `privateStoreFolder` is separate from the regular external `store` folder

Filesystem locations are defined in [`app/src/main/kotlin/io/github/wskeei/swipegap/util/FolderExt.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/util/FolderExt.kt):

- `db/`
- `store/`
- `subscription/`
- `snapshot/`
- `log/`
- `sh/`

`ExposeService` also writes a helper shell script to `sh/expose.sh`.

## Important Mental Models

### Upstream naming still exists

The root project name is still `gkd`, upstream URLs are still present in several constants, and some strings/docs still describe the original automation app. That is historical carry-over, not a reliable signal of current product intent.

### `enabled`, `locked`, and `intercepted` are different concepts

Examples:

- global selector matching is controlled by `SettingsStore.enableMatch`
- focus mode active state is driven by `focus_session` and active `focus_rule`s
- app/url blocker rules have their own `enabled` fields
- intercept overlays are configured through `intercept_config`
- lock windows are enforced through `constraint_config`, `is_locked`, and `lock_end_time` fields depending on domain
- auto re-enable can turn disabled content back on later

If you change disable behavior, audit all related entry points instead of patching only one UI switch.

### Browser support is partly data-driven

URL blocking depends on `BrowserConfig.urlBarId`. Built-in browser definitions are seeded in [`app/src/main/kotlin/io/github/wskeei/swipegap/data/BrowserConfig.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/data/BrowserConfig.kt). If a browser cannot expose its address bar consistently, URL blocking will degrade.

### Accessibility code is timing-sensitive

`A11yRuleEngine` uses separate single-thread dispatchers for event ingestion, querying, and actions. A lot of logic exists to debounce noisy events, preserve ordering, and avoid stale node reads. Avoid “simple cleanup” refactors here unless you can prove behavior stays correct.

### Encoding matters

Gradle is configured with `-Dfile.encoding=UTF-8` in [`gradle.properties`](gradle.properties). Keep edits UTF-8. Some files already contain historical mojibake in comments or strings; do not spread that further when patching adjacent code.

## Build and Test

Local `--fast` verification uses Gradle’s configuration cache. The Git commit,
timestamp and exact tag are tracked inputs for Android manifest metadata.
Full verification and release workflows retain their existing Gradle flags.

The Gradle daemon reserves up to 512 MiB for JIT-compiled code to avoid
exhausting the code cache during repeated Lint and R8 runs.
Gradle build caching is enabled for reusable task outputs across builds.
Keep the local cache when switching branches. To diagnose a cache issue,
pass `--no-build-cache` through `bash scripts/verify-local.sh --gradlew` with
the affected tasks. The dependency audit collects all seven reports in one
Gradle invocation and rejects missing or duplicate task sections.

Iterate locally and run `--full` before opening a PR. The PR checks in GitHub
Actions are the final merge gate; Nightly builds are not a substitute.

Use [`scripts/verify-local.sh`](scripts/verify-local.sh) as the unified local entrypoint. It auto-detects JDK 21 (including Homebrew `openjdk@21` and `JAVA_HOME`) and the Android SDK (`ANDROID_HOME`, `ANDROID_SDK_ROOT`, `local.properties`, or standard macOS/Linux SDK paths):

```bash
# Check detected JDK 21 and Android SDK paths
bash scripts/verify-local.sh --doctor

# Fast inner-loop check while developing (git diff --check + unit tests + gkd/play debug builds)
bash scripts/verify-local.sh --fast

# Run any targeted Gradle task using the auto-detected local toolchain
bash scripts/verify-local.sh --gradlew :app:testGkdDebugUnitTest

# Full pre-push gate matching CI quality + all 4 APK variants (add --smoke if emulator + cmdline-tools are installed)
bash scripts/verify-local.sh --full
```

Only if JDK 21 or the Android SDK is unavailable, or a required dependency
cannot be downloaded, review the affected code and run these offline checks:

```bash
git diff --check
git diff --cached --check
python3 -m unittest discover -s scripts/tests -p 'test_*.py' -v
bash scripts/test-verify-release-metadata.sh
bash scripts/test-generate-update-manifest.sh
```

The Python suite checks relative Markdown links in the root, maintenance,
testing, migration and release guides without fetching external URLs or
auditing historical plans. Report skipped checks and their cause in the PR.
Do not treat a test failure as a missing toolchain. Wait for `quality`,
`build`, `dependency-review` and applicable CodeQL checks before merging
(`gh pr checks --watch`).

Formal SwipeGap versions are maintained separately from the upstream GKD base. The source of truth is [`gradle/version.properties`](gradle/version.properties), and [`scripts/verify-release-metadata.sh`](scripts/verify-release-metadata.sh) checks tag, changelog, and `versionCode` rules. Do not add hard-coded version values to workflows or documentation; see [`docs/releasing.md`](docs/releasing.md) for the release procedure.

Equivalent direct Gradle commands when `JAVA_HOME` (JDK 21) and `ANDROID_HOME` (or `local.properties`) are already configured:

```bash
./gradlew :app:assembleGkdDebug
./gradlew :app:testGkdDebugUnitTest
./gradlew :selector:jvmTest
```

For Windows PowerShell, use:

```powershell
.\gradlew.bat :app:assembleGkdDebug
.\gradlew.bat :app:testGkdDebugUnitTest
.\gradlew.bat :selector:jvmTest
```

Other useful tasks:

- `:app:assemblePlayDebug`
- `dependencyUpdates`
- `versionCatalogUpdate`

Signing is optional for local debug work. Release/play signing configs are loaded only when matching Gradle properties are present in the local environment.

## Compare Android pages for a local preset

In Codex, use [`$analyze-app-page`](.agents/skills/analyze-app-page/SKILL.md)
to inspect the current page or compare it with nearby screens before choosing selectors.

Connect one authorized Android device with USB debugging and run the following from the
repository root. Python 3 and ADB are sufficient. For multiple devices, select one with
`ANDROID_SERIAL` in your local shell.

```bash
python3 scripts/analyze_app_page.py --package com.jingdong.app.mall --label 首页 --label 逛
```

Press Enter on a normal page, then twice on the target page (vary the content or let
the bottom bar disappear), then once after returning. Use `--targets N` to change the
number of target samples or `--inspect` for a single snapshot. The script reports
the foreground activity and the centers and selection states of clickable controls
matching the supplied public labels. It never taps, presses Back or installs a rule.

The JSON lists up to eight candidate selectors shared by all target samples and absent
from both controls. Pick a small stable subset and test it on unrelated screens and
repeat visits. An empty list means the tool found no distinguishing resource IDs.
A hidden address bar, custom drawing or a changing activity can prevent capture.
Check selectors with the actual matcher and verify the action on a device.

The UI hierarchy stays in memory. Only use public navigation names as labels.
Treat activity names, resource IDs and coordinates as local debugging data.
Use synthetic fixtures in tests and do not publish device output.

## Suggested Reading Order

If you are new to the codebase, read in this order:

1. [`app/build.gradle.kts`](app/build.gradle.kts)
2. [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml)
3. [`app/src/main/kotlin/io/github/wskeei/swipegap/App.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/App.kt)
4. [`app/src/main/kotlin/io/github/wskeei/swipegap/MainActivity.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/MainActivity.kt)
5. [`app/src/main/kotlin/io/github/wskeei/swipegap/a11y/A11yState.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/A11yState.kt)
6. [`app/src/main/kotlin/io/github/wskeei/swipegap/a11y/SdpRuntimeFeatureCoordinator.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/SdpRuntimeFeatureCoordinator.kt)
7. [`app/src/main/kotlin/io/github/wskeei/swipegap/a11y/A11yRuleEngine.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/A11yRuleEngine.kt)
8. [`app/src/main/kotlin/io/github/wskeei/swipegap/db/AppDb.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/db/AppDb.kt)
9. [`app/src/main/kotlin/io/github/wskeei/swipegap/store/SettingsStore.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/store/SettingsStore.kt)
10. domain engines:
    - [`app/src/main/kotlin/io/github/wskeei/swipegap/a11y/FocusModeEngine.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/FocusModeEngine.kt)
    - [`app/src/main/kotlin/io/github/wskeei/swipegap/a11y/AppBlockerEngine.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/AppBlockerEngine.kt)
    - [`app/src/main/kotlin/io/github/wskeei/swipegap/a11y/UrlBlockerEngine.kt`](app/src/main/kotlin/io/github/wskeei/swipegap/a11y/UrlBlockerEngine.kt)

Then move to the view models for the feature you want to change.

## When Modifying Features

### If you change focus mode

Audit at least:

- `FocusModeEngine`
- `FocusSession`
- `FocusRule`
- `FocusModeVm`
- `FocusLockVm`
- `FocusOverlayService`

### If you change app or URL blocking

Audit at least:

- the Room entities and DAOs for that domain
- the engine object
- the related VM/page
- auto re-enable interactions
- lock state interactions

### If you change “turn off” behavior

Audit all disable entry points. In this codebase, “disable” is product-sensitive and may be guarded by quota, lock windows, or later automatic re-enable. Do not assume a single switch is authoritative.

## Agent Notes

For coding agents, the main trap is treating this as only a GKD selector project. It is not. The selector engine is only one subsystem. Many user-facing restrictions are implemented as separate Room-backed domain models plus overlay services, and they are merely coordinated through the same accessibility/runtime layer.

A second trap is over-trusting names. `gkd`, `subs`, `match`, `enable`, and `lock` have different meanings depending on the layer. Read the data model before changing behavior.

For any new or changed self-control feature, register the foreground-app/event handler in `SdpRuntimeFeatureCoordinator`, use `SelfControlOverlayLauncher` for overlays, and use the common HOME/BACK bridge for system navigation. This keeps accessibility and Automation/Shizuku mode behavior identical and makes failures visible in the runtime status card.
