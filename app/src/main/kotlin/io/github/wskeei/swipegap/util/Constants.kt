package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

const val REPOSITORY_URL = "https://github.com/wskeei/SwipeGap"
const val ISSUES_URL = "${REPOSITORY_URL}/issues"

/** Product-owned destinations. External docs use the system browser, never an app JS bridge. */
object ProjectLinks {
    private const val FILES = "$REPOSITORY_URL/blob/main"
    private val suffix get() = if (coreTextLocale().language == "zh") ".md" else ".en.md"
    val GUIDE: String get() = "$FILES/docs/guide$suffix"
    val ACCESSIBILITY: String get() = "$GUIDE#accessibility"
    val AUTHORIZATION: String get() = "$GUIDE#authorization"
    val SHIZUKU: String get() = "$GUIDE#shizuku"
    val SUBSCRIPTIONS: String get() = "$GUIDE#subscriptions"
    val PERFORMANCE: String get() = "$GUIDE#performance"
    val SNAPSHOTS: String get() = "$GUIDE#snapshots"
    val LOCAL_SERVICE: String get() = "$GUIDE#local-service"
    val TERMS: String get() = "$FILES/docs/terms$suffix"
    val PRIVACY: String get() = "$FILES/PRIVACY$suffix"
}

const val LOCAL_SUBS_ID = -2L
const val LOCAL_HTTP_SUBS_ID = -1L
val LOCAL_SUBS_IDS = arrayOf(LOCAL_SUBS_ID, LOCAL_HTTP_SUBS_ID)

val EMPTY_RULE_TIP: String get() = localizedCoreText(R.string.i18n_core_no_rules)

const val shizukuAppId = "moe.shizuku.privileged.api"

const val systemUiAppId = "com.android.systemui"
