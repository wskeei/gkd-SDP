# SwipeGap guide

[中文](guide.md) · [Download](https://github.com/wskeei/SwipeGap/releases/latest) · [Privacy](../PRIVACY.en.md)

Start with one change you actually want: for example, keep messaging but stop yourself from entering an endless feed. Enable only the relevant rule, and test a page where it should **not** trigger as well.

<a name="analytics"></a>

## Analytics and review

Choose today, seven days or thirty days. The current period includes today so far. The previous period covers the same number of complete calendar days. Compare sample counts before interpreting averages. Dates without valid averages leave gaps. For small samples today, horizontal spacing represents event order.

- The cancellation share is cancellations divided by successful and cancelled requests combined. Three successes and one cancellation yield 25%. Blocks count displays. Automatic actions are separate.
- Authorized time belongs to the request date and includes time away. Overlapping grants count separately. A grant from 10:00 to 10:10 counts ten minutes even if you leave and return.
- Each valid gap runs from the previous confirmed end for the same app to the next request. Divide each gap by its requested duration before averaging. Missing gaps remain unknown.
- Select a time bucket or ranking to see up to ten matching records. Rankings group entries beyond the top five under Other. Tag shares use all tag occurrences, so one request can contribute several tags. End reasons cover completed grants only.
- Retry a failed query in place. History remains available after rule deletion within the retention window. Opening settings does not change rules.

<a name="accessibility"></a>

## Enable accessibility

1. Open runtime details on Home, go to the working-mode settings and choose manual authorization. Select SwipeGap in Android's accessibility settings.
2. Check the app name and installation source first. Accessibility can read screen information and perform actions allowed by your enabled rules.
3. If Android reports restricted settings, review the restriction in **Settings → Apps → SwipeGap**. Menus differ by device. On a managed device, contact your administrator rather than bypassing restrictions.
4. Return to Home and check the service status. If it is running but a rule does not trigger, check the subscription, app and rule-group switches before granting permission again. Revoke access in Android's accessibility settings.

<a name="subscriptions"></a>

## Subscriptions

A subscription is an updatable rule collection. Its provider controls the rules and can change their actions in an update.

- **Add:** Open Subscriptions, tap Add and paste the provider's rule-file URL. Prefer HTTPS. An article or repository preview page is not a rule file.
- **Enable:** Check the name, version and scope, then enable the groups you need. Start with one subscription to avoid overlapping actions.
- **Update:** Confirm the URL still returns the rule file and does not duplicate or point to a different subscription. Changing a subscription's URL should not change its ID.
- **Connected but no prompt** — Check overlay permission on Home and return after granting it. You can also open the current focus session. Manage the persistent notification in Settings. It must stay on while the accessibility guard is enabled.
- **Today’s activity** — Tap the daily summary for requests, cancellations and displayed blocks in the local calendar day. Cancellations and automatic actions do not count as displayed blocks. Retry if loading fails. The Analytics tab keeps your selected range.
- **Unexpected triggers:** Open runtime details on Home. Identify the subscription and group in the trigger history. Disable that group temporarily to compare. Report third-party rule errors to their provider. Never publish a URL containing credentials.

<a name="selectors"></a>

## Selectors

A selector describes **which control**, not **what action**. A rule can also limit the app, page and action. For example, `[vid="close_promo"][clickable=true]` matches a clickable control with the short ID `close_promo`. This is a fictional example; check a snapshot of the actual app version first. Narrow the app and page before matching a distinctive control. Test both the intended page and unaffected pages such as search or chat. Recheck after target-app updates.

<a name="performance"></a>

## Lag and battery use

Disable duplicate rule groups and repeat the same action on the same page. Broad rules on a frequently changing screen can increase queries. Prefer a narrow page scope and stable control IDs over common words. Turn off unused snapshot buttons, interface services and debugging tools after testing.

<a name="snapshots"></a>

## Snapshots and logs

Open **Settings → Advanced settings → Snapshots**. Use the snapshot button for a manual capture; open snapshot history to view it. Screenshot-triggered snapshots require both the app ID that emits the screenshot event and a matching event selector. They match an accessibility event, not any control visible in the screenshot. Some devices do not expose a suitable event; protected content may be hidden.

Select a snapshot in history to export it. For logs, open **Settings → About → Export logs**. Save the ZIP to Downloads to review it, or choose a recipient in Android's share sheet. No upload to an image host or repository is needed. Replacing a screenshot does not remove node text from the snapshot. Log bundles can contain databases, installed apps, subscriptions and records. Do not share an unreviewed, unredacted archive.

<a name="authorization"></a>

## Optional command authorization

Ordinary accessibility use can start with manual authorization. For advanced commands, verify the connected device and authorize only a trusted computer. Use the command displayed by your installed SwipeGap version, not one copied from an older version, another app or an unfamiliar site. Stop if permission is denied, a device policy restricts access or the command is unfamiliar. Turn off unused debugging permissions afterward.

<a name="shizuku"></a>

## Shizuku

Shizuku is a separate optional tool. Obtain it from the [official download page](https://shizuku.rikka.app/download/) and follow its startup instructions. In SwipeGap's advanced settings, enable Shizuku optimization and check that the authorization prompt names SwipeGap. If connection fails, check the Shizuku service and its authorized apps. Disable optimization and revoke authorization in Shizuku when no longer needed.

<a name="local-service"></a>

## Local HTTP service

Everyday use does not need the local debug server. In Advanced settings, enable the HTTP service only on a trusted network. Use the displayed loopback URL on your phone, or the LAN address and port from another trusted device. Opening the address displays connection information; it does not open a web debugger or request a snapshot. Use a compatible standalone client for the existing debugging APIs. Clients that can reach the port may read snapshots, submit temporary subscriptions or perform debug actions. Never expose this port to the internet. Turn off the service after use.

[Terms](terms.en.md) · [Support](../SUPPORT.en.md)
