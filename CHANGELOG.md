# Changelog

All notable SwipeGap changes are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### 中文

- 使用申请在离开应用后到期，返回时直接重新申请；在前台到期仍显示超时提醒。
- 命中应用拦截时先请求返回桌面；系统拒绝时可重试或手动返回。拦截、申请和超时页使用不透明背景。
- 自动重开设置明确显示 15 秒巡检选项，修改间隔后重新排期。无障碍守护进入最后阶段后，仅在亮屏解锁时每分钟复查；首页关闭提示不再直接跳转系统设置。
- 应用内更新说明随语言显示中文或英文；GitHub 发布页保留两种语言。
- 应用拦截、规则拦截、使用申请、超时、专注模式和无障碍提醒采用统一的液态玻璃面板，支持查看图表、切换时间范围和展开详情。
- 全屏浮层为刘海、系统栏及大字体留出空间；查看图表或规则详情时暂停自动退出，规则拦截返回桌面失败时可重试。
- 使用控制显示完整申请理由，关闭后保留倒计时浮窗的位置；超时提醒保护画面隐私，申请表单防重复取消并校验标签、时长；专注拦截可直接返回桌面。

### English

- Prompt for a fresh request if a resumable grant expired while away. Foreground expiry still shows the timeout notice.
- Request Home before showing the app blocker; allow retry or manual Home when rejected. Keep blocking, request, and timeout screens opaque.
- Show the 15-second auto-reenable option and reschedule interval changes. Recheck the final accessibility guard stage each minute only while awake and unlocked; remove the settings shortcut from the home off dialog.
- Show update notes in Chinese or English according to the app locale. GitHub releases include both languages.
- Overhaul all digital self-discipline overlays (App Blocker, Rule/URL Intercept,
  Usage Request, Usage Timeout, Floating Countdown Pill & Control Dialog, Focus
  Mode & Whitelist Picker, and Accessibility Guard) under the Liquid Glass
  design system with concentric inset panels, app identity headers, scannable
  tabular KPI metrics, segmented 24h/7d/30d controls, interactive rounded-bar
  charts with average baselines and current-event highlights, collapsible rule
  details, and progressive request form sections.

- Respect system safe-drawing, display-cutout, and navigation bar insets across
  all full-screen overlays and add vertical scroll support to prevent clipping
  on small/landscape screens or large font scales.
- Pause automatic exit countdowns on App Blocker and Rule/URL Intercept
  overlays while the user interacts with charts, time windows, or rule details,
  and keep Rule/URL Intercept mounted with a retry state if Home injection
  fails.
- Preserve dragged floating countdown pill coordinates when opening and
  dismissing the Usage Control dialog, display the full untruncated request
  reason inside Usage Control, and allow tapping the backdrop scrim to dismiss.
- Add `FLAG_SECURE` to the Usage Timeout overlay, persist its Home-exit record
  update on `appScope` with double-tap protection, guard against duplicate
  Usage Request cancellations, canonicalize case-insensitive custom tags, cap
  custom duration digits to prevent integer overflow, and add a Home exit
  action to the Focus Mode overlay.

## [3.3.0] - 2026-12-19

### Added

- Add on-device sleep estimates under Analytics, with a recent trend and manual
  corrections. Ignore alarm-only screen wakes and briefly checking the phone at
  night; leave days empty when there is not enough evidence.

### Changed

- Keep Home, Analytics, Subscriptions, and Settings in the bottom navigation.
  Move the Applications list and the Digital Self-Discipline entry to the top
  of Settings, and omit lock-status text from shortcuts while retaining
  the underlying protection.

### Fixed

- Avoid recomposing the main screen on every scroll update just to animate the
  title. Calculate analytics summaries in the background and reuse glass drawing
  layers without reducing blur, refraction, or animation fidelity.

## [3.2.0] - 2026-12-18

### Added

- Add an optional X rule that returns from the immersive video feed while
  leaving inline timeline videos alone.
- Add a "降低透明度" (Reduce Transparency) appearance setting in Settings so
  floating bars, sheets, dialogs, and overlays switch to high-contrast opaque
  surfaces on demand.

### Changed

- Adopt the Liquid Glass design language across primary tabs, secondary pages,
  shared controls (dialogs, bottom sheets, menus, switches, segmented controls,
  chips, text fields, and grouped top-bar pills), and system overlays with
  tiered Android 12+/13+ backdrop blur, adaptive accessibility fallbacks, and
  cross-window blur behind where supported by the system while preserving
  `FLAG_SECURE` and existing runtime invariants.

### Fixed

- Make live glass blur follow scrolling content with less rendering work.
  Reuse blur layers and effects, keep edge fades softer, and concentrate
  color refraction near the glass rim.
- Make the floating tab bar and segmented selectors follow the finger without
  repeatedly loading intermediate pages; settle on the chosen destination
  when released.

## [3.1.0] - 2026-12-14

### Added

- Add an optional WeChat preset that closes the Zhihu mini program after a
  verified launch from search or recent mini programs. For missed launches,
  recheck the home screen and verify both name and publisher in WeChat’s menu.
- Add a dedicated "分析" bottom navigation tab displaying Today, 7-day, and
  30-day rhythm analytics: intercept/request bar charts, period-over-period
  trend lines (usage ratio, unused gap, and intercept interval), and breakdown
  donuts for intercept sources, top apps, and request tags.
- Record mounted focus-mode interceptions (`KIND_FOCUS_INTERCEPT`) and resisted
  usage-request cancellations (`KIND_USAGE_GUARD_CANCELLED`) without writing
  synthetic `UsageGuardRecord` rows or resetting usage-gap anchors.

### Changed

- Redesign the Home tab to surface core protection controls (service status,
  persistent notification, usage guard, focus mode, app blocker, URL blocker,
  lock/guard, and logs) alongside a Today data overview linking directly to the
  Analytics tab.
- Resolve human-readable app names for app-blocker interceptions and merge
  historical package-name labels across Home and Analytics breakdowns.
- Use original SwipeGap artwork on launch, on the Android launcher and in the
  app. Route built-in help to SwipeGap documentation and keep old internal
  shortcut formats readable without generating new ones.
- Share and save snapshots and diagnostics as local files instead of uploading
  them to an upstream short-link service. The HTTP service home page is now a
  connection guide; its existing API remains available to compatible clients.

### Fixed

- Preserve selected app rules and their scope links across subscriptions and
  key collisions. Fill missing keys without displacing explicit ones, and
  reject ambiguous batches instead of silently dropping groups.
- Distinguish “follow subscription” from “off” in the category switch for
  screen readers. Keep the same tap cycle and padding.
- Handle unnamed Android profiles and a disconnected Shizuku task listener
  during cleanup. See the [selective upstream review](UPSTREAM.md#selective-backports).
- Correct rejected accessibility gesture results and remove unnecessary waits
  after leaving Android Recents.
- Keep Android rotation settings on automation disconnect and preserve local
  platform-app selection. Avoid labeling a snapshot with another app's activity
  and omit known-empty folders from the diagnostic archive.
- Correct activity prefix matching for global rules without overriding their
  excluded pages.

### Known limitations

- The Zhihu preset was tested on WeChat 8.0.80 with the accessibility service.
  Other WeChat versions, Automation mode, and launches from chat cards or QR
  codes were not tested. The verification menu may briefly appear.

## [3.0.0] - 2026-12-13

### Changed

- Rename the Android app and project to SwipeGap. The application ID and
  Kotlin namespace are now `io.github.wskeei.swipegap`.
- Publish the SwipeGap APK and its updater manifest under separate names so
  the old and new application IDs do not share an update channel.

### Added

- Add an opt-in WeChat Channels preset to the WeChat app configuration page.
  The local subscription keeps the rule and its existing enable/disable settings.

### Fixed

- Recheck app blocking on a confirmed return to the same app, even within
  two seconds of the previous interception.
- Keep the app blocker visible if Android rejects the Home action. Retry
  without recording another interception, or return to the launcher manually.
- Restore installation history CSV export using the configured file provider.
  Quote CSV fields and guard against spreadsheet formula prefixes.
- Count each installed app once per local calendar day across the 90-day
  heatmap, including daylight saving transitions and same-day reinstalls.
- Restore the default focus message “专注当下” and omit session data from focus diagnostics.

### Security

- Upgrade Kotlin to `2.4.21` (with KSP `2.3.14`) and raise Gradle security
  dependency floors for Netty 4.1 (`4.1.137.Final`), Bouncy Castle (`1.85`),
  Apache FreeMarker (`2.3.35`), Square Wire 6 (`6.4.5`), and Guava
  (`33.7.2-jre` / `33.7.2-android`) to remediate open Dependabot alerts.

### Maintenance

- Fix links to the renamed Kotlin package, check maintained Markdown links
  offline in CI, and document the checks available without the Android SDK.
- Remove obsolete DAO queries, the unused focus selection state and redundant
  build dependencies. Keep legacy tables and all existing migration paths.
- Share selector traversal, date tracking and lock input logic. Use Gradle
  configuration caching in the local fast verification mode.
- Index app group membership and direct rules when the configuration changes.
- Enable Gradle build caching and generate all seven dependency reports in one run.
- Remove the unused WeChat contact picker, collection overlay, fetcher and DAO.
  Existing databases retain their contact table and legacy focus columns.
- Share weekly schedule evaluation across focus and blocking rules, and reuse
  the time templates and lock dialog for app and URL blocking.

- Streamline repository modules and CI/Nightly workflows by removing unused
  `baselineprofile`, `quality-lint`, Kover, screenshot-regression, and managed
  device gates while keeping unit tests, Android Lint, dependency security
  floors, four-variant builds, and API 35 minified release APK cold-start smoke
  checks.

### Known limitations

- Automated emulator checks do not establish physical-device behavior. Rapid
  re-entry has not been verified on physical devices.

## [2.3.0] - 2026-08-28

### Fixed

- Add an explicit ten-second screenshot mode that temporarily hides the active
  usage countdown without exposing the countdown or submitted reason.
- Restore the v2.1.0 development baseline and discard the incompatible later
  development route.

### Maintenance

- Restore v2.1.0-compatible coverage, screenshot, managed-device, release-smoke,
  and startup-performance quality gates without reintroducing later product
  modules or database changes.
- Restore v2.1.0-specific static policy tools for sensitive output, lifecycle,
  UI boundaries, behavioral tests, and localization, with legacy debt kept as
  an explicit baseline and new violations rejected.
- Enforce the restored hardcoded-text Lint detector with an explicit baseline
  for legacy v2.1.0 findings.

## [2.1.0] - 2026-08-09

This is the first stable GKD-SDP release. It promotes the tested
`2.0.0-beta.6` product state without changing Android runtime behavior, Room
schema, permissions, dependencies, signing identity, or application ID.

### Changed

- Adopt stable Semantic Versioning: incompatible changes increment MAJOR,
  compatible features increment MINOR, and compatible fixes or maintenance
  increment PATCH; routine test builds use Nightly instead of public betas.
- Make the versioned stable Release the only GitHub Latest target and retire the
  deprecated rolling Release and tag whose literal name was `latest`.

### Fixed

- Reject prerelease version names/tags, reused Android version codes, and
  backwards SemVer cores in release tooling, with the contracts enforced by CI.

### Known limitations

- Physical-device/OEM validation is left for the user after downloading this
  public stable Release and is not claimed by automated release evidence.

## [2.0.0-beta.6] - 2026-08-09

### Fixed

- Keep the active usage-request input visible above the software keyboard and
  preserve scrolling across tag, reason, and custom-duration editors.

### Security

- Preserve `FLAG_SECURE` while making the request overlay resize for the IME.

## [2.0.0-beta.5] - 2026-08-05

### Added

- Add a unified digital self-discipline review with overview, single-metric trends,
  distributions, coverage counts, and recent details for request and interception data.

### Changed

- Keep the “其他” usage tag last, move elapsed-use history to the top of the request form,
  and place ratio feedback beside the requested duration with a common-unit formula.
- Render low-volume interval samples point-for-point and aggregate only after the 24/28/30
  valid-sample limits; distinguish total records, valid samples, excluded rows, and chart points.

### Fixed

- Prevent missing-gap rows from disappearing from insight totals and prevent stable targets
  from splitting into duplicate ranking bars when their display label changes.

### Security

- Add no persistent fields and keep request reasons, URLs, selectors, and node text out of the
  new review projection, chart semantics, logs, and release notes.

### Known limitations

- Legacy rows and rows without a confirmed actual-use end remain unavailable for trusted gap
  and ratio calculations; no historical value is backfilled.

## [2.0.0-beta.4] - 2026-08-05

This prerelease makes interception attribution and usage rhythm easier to
understand while keeping the existing request, blocking, cooldown, and exit
behavior unchanged.

### Added

- Show the exact selector rule and safe app/URL blocker source on mounted interception overlays.
- Record mounted selector interceptions in Home trigger history with a separate outcome.
- Add rolling 24-hour, 7-day, and 30-day interval charts and the local “间用比” metric
  (request gap divided by requested duration), including current-value feedback in the form.
- Show the current interval, average, median, and sample count with readable chart summaries
  across request, app-blocker, selector-intercept, URL-intercept, and review surfaces.

### Changed

- Define usage-request gaps from the last observed end of use instead of the previous request time.
- Keep interval samples and exact-rule attribution bounded and local, with a non-destructive
  Room 32→33 migration and minimal projections for large datasets.

### Fixed

- Distinguish mounted interceptions from executed actions without calling the selector trigger,
  and preserve independent failure handling for ActionLog and interval persistence.
- Treat missing actual end times, clock rollback, future-dated rows, failed mounts, and malformed
  attribution as unavailable rather than inventing a duration or rule source.

### Security

- Store only bounded safe rule-name snapshots; exclude selectors, node text, actual URLs, patterns, and duplicate request reasons.
- Prune exact-rule latest-state keys after 90 days and cap them at 10,000 rows; action history remains capped at 500 rows.

### Known limitations

- Records from before this version do not have reliable actual-use end timestamps and are not
  backfilled into the new gap definition.
- Exact selector-rule interval samples start accumulating with this version because the new
  stable keys cannot safely merge legacy selector intervals.
- Force-stop, process termination, or runtime interruption can leave the actual end unknown;
  the UI shows unavailable instead of guessing.
- Physical-device/OEM validation is deferred until the maintainer downloads this public prerelease.

## [2.0.0-beta.3] - 2026-08-04

This prerelease adds local interval feedback and review tools for the digital
self-discipline flows while keeping the existing request, blocking, cooldown,
and exit behavior unchanged.

### Added

- Show a live interval card in usage-request, app-blocker, selector-intercept,
  and URL-intercept overlays with up to five completed intervals, a growing
  current interval, average, median, and sample count.
- Expand “数字自律复盘” with today/7-day/30-day ranges, request/intercept
  filters, daily median charts, recent details, target rankings, and previous
  period comparison when enough samples exist.
- Add a concise home summary for today’s usage requests and intercepts.
- Store bounded local intercept history (90 days, at most 10,000 rows) and
  migrate Room schema 31 to 32 without copying sensitive request content.

### Changed

- Use stable per-app, per-selector-target, and per-URL-rule keys so intervals
  never cross unrelated applications or rules.
- Keep chart values available as readable text and keep all interval statistics
  local to the device.

### Fixed

- Preserve the existing elapsed-time anchor and successful-mount boundaries;
  failed or duplicate overlay starts do not create interval events.
- Isolate interval storage, chart, and review failures from the original
  request submission and blocking/exit paths.

### Security

- Interval history excludes application reasons, intercept messages, actual
  URLs, URL patterns, page text, screenshots, device identifiers, and telemetry.

## [2.0.0-beta.2] - 2026-08-03

This prerelease contains the runtime repair for digital self-discipline usage
requests.

### Fixed

- Reconcile the current foreground app after controlled-app configuration is
  persisted, so adding an app to normal or strict mode immediately evaluates
  its usage request even when the app was already in the foreground.
- Re-evaluate usage-request policy changes after saving the related settings,
  preventing stale runtime decisions from suppressing the request form.

## [2.0.0-beta.1] - 2026-08-02

This is the first independently versioned GKD-SDP prerelease. It is based on
upstream GKD `v1.12.1`; the changes below describe the fork work included
since that base rather than repeating upstream release notes.

### Added

- Digital self-discipline features: focus mode, app and URL blocking, usage
  requests, automatic re-enable protection, and accessibility guarding.
- Elapsed-time awareness in usage-request forms and self-control intercept
  overlays, including the previous request/open interval.
- A reason overlay beside the usage countdown, protected from screenshots.
- Independent version metadata, release validation, and GitHub Actions release
  infrastructure for this fork.

### Changed

- Runtime ownership and handoff paths now keep self-discipline engines safe in
  both accessibility and automation/Shizuku modes.
- The accessibility service home status cannot be used to turn an active
  service off; disabling remains an explicit Android Settings action.

### Fixed

- Reconciled stale runtime events, foreground transitions, blocker decisions,
  and overlay launch failures across self-control modes.
- Stabilized coordinator and Room-related tests around deterministic runtime
  state transitions.

### Security

- Added accessibility-guard notifications and full-screen recovery behavior
  when the required service permission is disabled.
- Added screenshot protection for the usage reason overlay.

[Unreleased]: https://github.com/wskeei/SwipeGap/compare/v3.0.0...HEAD
[3.0.0]: https://github.com/wskeei/SwipeGap/compare/v2.3.0...v3.0.0
[2.3.0]: https://github.com/wskeei/SwipeGap/compare/v2.1.0...v2.3.0
[2.1.0]: https://github.com/wskeei/SwipeGap/compare/v2.0.0-beta.6...v2.1.0
[2.0.0-beta.6]: https://github.com/wskeei/SwipeGap/compare/v2.0.0-beta.5...v2.0.0-beta.6
[2.0.0-beta.5]: https://github.com/wskeei/SwipeGap/compare/v2.0.0-beta.4...v2.0.0-beta.5
[2.0.0-beta.4]: https://github.com/wskeei/SwipeGap/releases/tag/v2.0.0-beta.4
[2.0.0-beta.3]: https://github.com/wskeei/SwipeGap/releases/tag/v2.0.0-beta.3
[2.0.0-beta.2]: https://github.com/wskeei/SwipeGap/releases/tag/v2.0.0-beta.2
[2.0.0-beta.1]: https://github.com/wskeei/SwipeGap/releases/tag/v2.0.0-beta.1
