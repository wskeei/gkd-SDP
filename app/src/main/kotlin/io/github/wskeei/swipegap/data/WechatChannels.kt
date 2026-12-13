package io.github.wskeei.swipegap.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID

object WechatChannels {
    const val APP_ID = "com.tencent.mm"
    const val GROUP_KEY = 88080
    const val GROUP_NAME = "视频号-打开即退出"
    const val ASSET = "wechat-channels.json"

    fun isPreset(group: RawSubscription.RawGroupProps): Boolean =
        group is RawSubscription.RawAppGroup && group.key == GROUP_KEY && group.name == GROUP_NAME

    fun install(local: RawSubscription, source: String): RawSubscription {
        require(local.id == LOCAL_SUBS_ID)
        val app = local.apps.find { it.id == APP_ID } ?: RawSubscription.RawApp(APP_ID, "微信")
        if (app.groups.any(::isPreset)) return local
        check(app.groups.none { it.key == GROUP_KEY || it.name == GROUP_NAME }) {
            "微信已有同名或同编号规则，请先检查本地订阅"
        }
        val group = RawSubscription.parseAppGroup(Json.parseToJsonElement(source).jsonObject)
        check(isPreset(group) && group.valid) { "视频号预设无效" }
        val updated = app.copy(groups = app.groups + group)
        val apps = if (app in local.apps) {
            local.apps.map { if (it.id == APP_ID) updated else it }
        } else {
            local.apps + updated
        }
        return local.copy(apps = apps)
    }
}
