package io.github.wskeei.swipegap.util

const val REPOSITORY_URL = "https://github.com/wskeei/SwipeGap"
const val ISSUES_URL = "${REPOSITORY_URL}/issues"

/** Product-owned destinations. External docs use the system browser, never an app JS bridge. */
object ProjectLinks {
    private const val FILES = "$REPOSITORY_URL/blob/main"
    const val GUIDE = "$FILES/docs/guide.md"
    const val ACCESSIBILITY = "$GUIDE#accessibility"
    const val AUTHORIZATION = "$GUIDE#authorization"
    const val SHIZUKU = "$GUIDE#shizuku"
    const val SUBSCRIPTIONS = "$GUIDE#subscriptions"
    const val PERFORMANCE = "$GUIDE#performance"
    const val SNAPSHOTS = "$GUIDE#snapshots"
    const val LOCAL_SERVICE = "$GUIDE#local-service"
    const val TERMS = "$FILES/docs/terms.md"
    const val PRIVACY = "$FILES/PRIVACY.md"
}

const val LOCAL_SUBS_ID = -2L
const val LOCAL_HTTP_SUBS_ID = -1L
val LOCAL_SUBS_IDS = arrayOf(LOCAL_SUBS_ID, LOCAL_HTTP_SUBS_ID)

const val EMPTY_RULE_TIP = "暂无规则"

const val shizukuAppId = "moe.shizuku.privileged.api"

const val systemUiAppId = "com.android.systemui"
