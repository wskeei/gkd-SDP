# Privacy notes

[中文](PRIVACY.md) · [English guide](docs/guide.en.md)

These notes describe SwipeGap's implementation and permissions, not a guarantee about every Android device. Update both languages when the implementation changes.

## What stays on your device

SwipeGap may process the installed-app list and foreground app, accessibility events and nodes, snapshots and subscription rule matches; app and URL blocking settings, focus sessions and automatic recovery settings; usage requests (app, reason, tag, duration, start and end), reviews, logs, crash information and debug exports.

If the WeChat Zhihu mini-program preset is enabled and WeChat is in the foreground, the accessibility service temporarily receives click events without event-coalescing delay. Automation mode also receives click events. The preset checks the entry label locally and briefly associates its click time and target window ID. It verifies the mini-program's home navigation and may briefly open the WeChat menu to read the mini-program name and operator. This identification process does not store or upload these fields, clicked text, node trees or screenshots. Successful actions use the usual rule-trigger record.

Interval insights keep the action result and a snapshot of the subscription, group and rule names, the last confirmed end of usage and the unused interval calculated at request time. Ratios and rolling averages are calculated locally. The new fields do not include selector text, accessibility node text, actual URLs, URL patterns, screenshots, device IDs or duplicate request reasons. Reasons stay in the existing usage request record and can appear in reminders.

The request, timeout and app-blocking windows use Android's `FLAG_SECURE` to restrict screen capture. This cannot hide every system surface or recover content obscured by a window.

Sleep estimates are off by default. When enabled on a device with a secure screen lock, SwipeGap uses screen-off and unlock events it already receives. It does not request usage access for this feature, track which apps were used or save raw events. Only the estimated date, two times, time zone and your corrections are kept locally, outside system backups and app exports. Automatic entries cover up to 90 recent days. You can delete individual corrections. Turning estimates off stops new observations but keeps existing records; clearing app data deletes them. Not using a phone is not proof of sleep. Brief nighttime use, delayed signals, restarts and process termination can produce inaccurate or missing times.

These data support local matching, display, recovery and deliberate exports. Request reasons, screen text and URLs should not be uploaded as ordinary telemetry. The manifest allows system backups (`android:allowBackup="true"`); depending on Android, your device and settings, private app data may leave the device for your backup destination. This is separate from uploads by SwipeGap.

The action log trims in batches of 100 to the latest 500 rows (up to 599 between trims). Block events have a 90-day limit; exact-rule latest-state entries have a 10,000-row cap. The new insights do not extend those limits.

## Network, local HTTP and sharing

SwipeGap may fetch configured subscriptions or rules, open help or third-party tool documentation you choose and contact public GitHub APIs and release assets to check versions and download APKs. It does not embed a GitHub token or reuse your cookies or authorization headers to check for updates. Services may receive your IP address, request time and user agent. Subscription providers, CDNs and documentation hosts may log requests under their own policies.

The optional HTTP service in Advanced Settings exposes debugging functions to clients that can reach its port. On a LAN those clients may read snapshots or other debug data, submit subscriptions or use selector tools. This is not a GitHub upload, but information can leave the app process. Enable it briefly on a trusted network only; never expose it to untrusted networks.

Installation monitoring records install and uninstall events locally for monitored apps. Export creates a CSV in shared cache containing dates, times, app names, packages, actions and current installation states. You choose a recipient in the system share sheet. Canceling the share may leave the temporary file until cache cleanup.

SwipeGap no longer uploads logs or snapshots to generate short links. You can save a local file or send it via the system share sheet. Exported backup or log archives can exist in shared cache; file managers, other apps or system backup can retain copies elsewhere. Clearing SwipeGap data will not erase those copies. Before sharing, remove request reasons, accounts, credentials and private URL parameters, screen text and other identifying data.

## Permissions

- **Accessibility:** Read the events and nodes Android provides and act on enabled rules.
- **Display over other apps:** Show blockers, request forms and safety prompts.
- **Notifications and foreground services:** Show reminders and run background work that requires them.
- **Shizuku (optional):** Perform enhanced actions you explicitly enable.
- **Internet:** Fetch subscriptions, configured resources and release information.
- **Installed apps:** Enumerate packages for app selection, blocking and identifying the foreground app. An installed-app list is sensitive data.
- **Usage and AppOps:** Read usage statistics or permission status when enabled by you and permitted by Android.
- **Secure settings, battery optimization and media projection:** Optional enhanced settings, background reliability or capture/debugging, only through explicit authorization, Shizuku or an Android permission flow.

Without the necessary permission, a feature should show its limitation or fail safely, not grant itself broader access.

## Screenshots and secure windows

The countdown pill is a secure window that protects the countdown and request reason. You can hide it for ten seconds from Usage Control: this only removes the pill, does not pause the session or change the record, and attempts to restore it afterward. Capture protection depends on each window's flags and Android/OEM behavior; do not assume every overlay or underlying app can be captured or hidden. Protected apps may appear blank or black or refuse capture altogether.

## Control and retention

Revoke permissions in Android Settings, clear available records inside the app, or clear its private data in Android's app settings. Clearing app data normally deletes local configuration, databases, logs and usage requests, not copies you already exported, shared or backed up. Shared cache files expire under the app's cleanup policy. Unless a specific limit above applies, databases, configuration, logs and request records generally remain until cleared or uninstalled. System backups, exported files and GitHub or third-party copies have independent retention policies.

## Future changes

There are no current plans for first-party advertising, behavioral analytics, Sentry, Firebase Analytics or other commercial telemetry SDKs. Future telemetry must have a public design, be off by default, minimize data and be documented here.
