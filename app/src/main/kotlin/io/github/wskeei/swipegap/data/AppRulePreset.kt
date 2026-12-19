package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

const val WECHAT_APP_ID = "com.tencent.mm"

private const val ALIPAY_APP_ID = "com.eg.android.AlipayGphone"

enum class AppRulePreset(
    val appId: String,
    val appName: String,
    val key: Int,
    val groupName: String,
    val asset: String,
    val subtitle: String,
) {
    Channels(
        WECHAT_APP_ID, "微信", 88080, "视频号-打开即退出", "wechat-channels.json",
        "开启后添加到本地订阅，自动退出视频号并关闭直播",
    ),
    Zhihu(
        WECHAT_APP_ID, "微信", 88081, "知乎小程序-打开即退出", "wechat-zhihu.json",
        "加入本地订阅，打开知乎小程序时自动关闭。漏拦时可能短暂打开微信菜单核实身份",
    ),
    XVideo(
        "com.twitter.android", "X", 88082, "X 视频-打开即退出", "x-video.json",
        "加入本地订阅，打开可上下滑动的沉浸式视频时自动返回。时间线内嵌视频不受影响",
    ),
    AlipayIndexPlus(
        ALIPAY_APP_ID, "支付宝", 88083, "指数+-打开即退出", "alipay-index-plus.json",
        "加入本地订阅，打开支付宝「指数+」首页时自动返回",
    ),
    AlipayGold(
        ALIPAY_APP_ID, "支付宝", 88084, "黄金-打开即退出", "alipay-gold.json",
        "加入本地订阅，打开支付宝「黄金」首页时自动返回",
    ),
    AlipayStock(
        ALIPAY_APP_ID, "支付宝", 88085, "股票-打开即退出", "alipay-stock.json",
        "加入本地订阅，打开支付宝「股票」首页时自动返回",
    ),
    AlipayFund(
        ALIPAY_APP_ID, "支付宝", 88086, "基金-打开即退出", "alipay-fund.json",
        "加入本地订阅，打开支付宝「基金」首页时自动返回",
    ),
    AlipayQuoteDetail(
        ALIPAY_APP_ID, "支付宝", 88087, "股票与指数详情-打开即退出", "alipay-quote-detail.json",
        "加入本地订阅，进入股票或指数行情详情时自动返回，保留搜索和结果列表",
    ),
    PddVideo(
        "com.xunmeng.pinduoduo", "拼多多", 88088, "多多视频-打开即退出", "pdd-video.json",
        "加入本地订阅，打开底部「多多视频」后自动点击视频页的返回按钮",
    );

    companion object {
        fun forApp(appId: String) = entries.filter { it.appId == appId }
    }

    fun isPreset(group: RawSubscription.RawGroupProps): Boolean =
        group is RawSubscription.RawAppGroup && group.key == key && group.name == groupName

    fun install(local: RawSubscription, source: String): RawSubscription {
        require(local.id == LOCAL_SUBS_ID)
        val app = local.apps.find { it.id == appId } ?: RawSubscription.RawApp(appId, appName)
        if (app.groups.any(::isPreset)) return local
        check(app.groups.none { it.key == key || it.name == groupName }) {
            "${appName}已有同名或同编号规则，请先检查本地订阅"
        }
        val group = RawSubscription.parseAppGroup(Json.parseToJsonElement(source).jsonObject)
        check(isPreset(group) && group.valid) { "$groupName 预设无效" }
        val updated = app.copy(groups = app.groups + group)
        val apps = if (app in local.apps) {
            local.apps.map { if (it.id == appId) updated else it }
        } else {
            local.apps + updated
        }
        return local.copy(apps = apps)
    }
}
