package io.github.wskeei.swipegap.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID

enum class WechatPreset(
    val key: Int,
    val groupName: String,
    val asset: String,
    val subtitle: String,
) {
    Channels(88080, "视频号-打开即退出", "wechat-channels.json", "开启后添加到本地订阅，自动退出视频号并关闭直播"),
    Zhihu(88081, "知乎小程序-打开即退出", "wechat-zhihu.json", "加入本地订阅，打开知乎小程序时自动关闭。漏拦时可能短暂打开微信菜单核实身份");

    companion object {
        const val APP_ID = "com.tencent.mm"
    }

    fun isPreset(group: RawSubscription.RawGroupProps): Boolean =
        group is RawSubscription.RawAppGroup && group.key == key && group.name == groupName

    fun install(local: RawSubscription, source: String): RawSubscription {
        require(local.id == LOCAL_SUBS_ID)
        val app = local.apps.find { it.id == APP_ID } ?: RawSubscription.RawApp(APP_ID, "微信")
        if (app.groups.any(::isPreset)) return local
        check(app.groups.none { it.key == key || it.name == groupName }) {
            "微信已有同名或同编号规则，请先检查本地订阅"
        }
        val group = RawSubscription.parseAppGroup(Json.parseToJsonElement(source).jsonObject)
        check(isPreset(group) && group.valid) { "$groupName 预设无效" }
        val updated = app.copy(groups = app.groups + group)
        val apps = if (app in local.apps) {
            local.apps.map { if (it.id == APP_ID) updated else it }
        } else {
            local.apps + updated
        }
        return local.copy(apps = apps)
    }
}
