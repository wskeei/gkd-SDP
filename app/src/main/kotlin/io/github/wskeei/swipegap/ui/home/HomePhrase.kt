package io.github.wskeei.swipegap.ui.home

import java.util.Locale

/** Paired copy for home presentation models shared with plain JVM tests. */
internal enum class HomePhrase(private val chinese: String, private val english: String) {
    A_RECORD_MUST_BE_SHORTER_THAN_24("一条记录须少于 24 小时。", "A record must be shorter than 24 hours."),
    ACTIVITY_ACROSS_PERIODS("%1\$s节律柱状图，共 %2\$s 个时段，", "%1\$s: activity across %2\$s periods. "),
    LIST_SEPARATOR("；", "; "),
    DATE_WITH_WEEKDAY("%1\$s（%2\$s）", "%1\$s (%2\$s)"),
    AFTERNOON("下午", "Afternoon"),
    AFTERNOON_14_00_18_00("下午 (14:00–18:00)", "Afternoon (14:00–18:00)"),
    APP_BLOCKING("应用拦截", "App blocking"),
    BEDTIME_MUST_BE_ON_THE_WAKE_DATE("入睡日期须为醒来当天或前一天。", "Bedtime must be on the wake date or the previous day."),
    BLOCK_SOURCES("拦截来源", "Block sources"),
    EARLY_MORNING("凌晨", "Early morning"),
    EARLY_MORNING_00_00_05_00("凌晨 (00:00–05:00)", "Early morning (00:00–05:00)"),
    EVENING("晚间", "Evening"),
    EVENING_18_00_21_00("晚间 (18:00–21:00)", "Evening (18:00–21:00)"),
    FOCUS_BLOCK("专注拦截", "Focus block"),
    FREQUENT_APPS("高频应用", "Frequent apps"),
    FRI("周五", "Fri"),
    HR("%1\$s 小时", "%1\$s hr"),
    HR_MIN("%1\$s 小时 %2\$s 分钟", "%1\$s hr %2\$s min"),
    MIDDAY("午间", "Midday"),
    MIDDAY_11_00_14_00("午间 (11:00–14:00)", "Midday (11:00–14:00)"),
    MIN("%1\$s 分钟", "%1\$s min"),
    MMM_D("M月d日", "MMM d"),
    MMM_D_HH_MM("M月d日 HH:mm", "MMM d HH:mm"),
    MON("周一", "Mon"),
    MORNING("上午", "Morning"),
    MORNING_05_00_11_00("上午 (05:00–11:00)", "Morning (05:00–11:00)"),
    MOST_BLOCKS_OCCURRED_IN_THE_PERIOD_CONSIDER("%1\$s拦截相对集中，可结合时段检查规则。", "Most blocks occurred in the %1\$s period. Consider reviewing the rules for that time."),
    NIGHT("夜间", "Night"),
    NIGHT_21_00_24_00("夜间 (21:00–24:00)", "Night (21:00–24:00)"),
    NO_CHANGE("持平", "No change"),
    NO_FREQUENT_INTERRUPTIONS_IN_THE_SELECTED_RANGE("所选范围暂无高频打断记录。", "No frequent interruptions in the selected range."),
    NO_LOCAL_RECORDS("%1\$s%2\$s暂无本地记录。", "%1\$s · %2\$s: no local records."),
    OCCURRENCES_ALT("%1\$s %2\$s 次（%3\$s）", "%1\$s: %2\$s (%3\$s)"),
    OTHER("其他", "Other"),
    REQUEST_TAGS("申请标签", "Request tags"),
    REQUESTS_BLOCKS("%1\$s：使用申请 %2\$s 次，拦截 %3\$s 次", "%1\$s: requests: %2\$s; blocks: %3\$s"),
    REQUESTS_BLOCKS_ABANDONED_AUTOMATIC_ACTIONS("合计使用申请 %1\$s 次、拦截 %2\$s 次、劝退 %3\$s 次、自动执行 %4\$s 次。", "Requests: %1\$s; blocks: %2\$s; abandoned: %3\$s; automatic actions: %4\$s."),
    SAT("周六", "Sat"),
    SELECT_A_BEDTIME_AND_WAKE_TIME("请选择入睡和醒来的时间。", "Select a bedtime and wake time."),
    SELECTOR_BLOCK("选择器拦截", "Selector block"),
    STEADY("平稳", "Steady"),
    SUN("周日", "Sun"),
    THAT_BEDTIME_DOES_NOT_EXIST_IN_THE("所选入睡时间在当地时区不存在，请重新选择。", "That bedtime does not exist in the local time zone. Select another time."),
    THAT_WAKE_TIME_DOES_NOT_EXIST_IN("所选醒来时间在当地时区不存在，请重新选择。", "That wake time does not exist in the local time zone. Select another time."),
    THU("周四", "Thu"),
    TOTAL_ALT("%1\$s%2\$s共 %3\$s 次：%4\$s。", "%1\$s · %2\$s, total: %3\$s. %4\$s."),
    TUE("周二", "Tue"),
    UNDER_1_MIN("不足 1 分钟", "Under 1 min"),
    UNKNOWN_APP("未知应用", "Unknown app"),
    UNKNOWN_TARGET("未知目标", "Unknown target"),
    WAKE_TIME_CANNOT_BE_IN_THE_FUTURE("醒来时间不能晚于现在。", "Wake time cannot be in the future."),
    WAKE_TIME_MUST_BE_AFTER_BEDTIME("醒来时间必须晚于入睡时间。", "Wake time must be after bedtime."),
    WEBSITE_BLOCKING("网址拦截", "Website blocking"),
    WED("周三", "Wed");

    fun text(vararg args: Any?): String {
        val locale = Locale.getDefault()
        val pattern = if (locale.language == "zh") chinese else english
        return if (args.isEmpty()) pattern else String.format(locale, pattern, *args)
    }
}
