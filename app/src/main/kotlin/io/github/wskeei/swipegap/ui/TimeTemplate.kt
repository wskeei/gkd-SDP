package io.github.wskeei.swipegap.ui

data class TimeTemplate(
    val name: String,
    val startTime: String,
    val endTime: String,
    val daysOfWeek: String,
    val description: String
)

internal val timeTemplates = listOf(
    TimeTemplate("工作日", "09:00", "18:00", "1,2,3,4,5", "周一至周五 9:00-18:00"),
    TimeTemplate("周末", "00:00", "23:59", "6,7", "周六日全天"),
    TimeTemplate("每晚", "22:00", "08:00", "1,2,3,4,5,6,7", "每天 22:00-次日08:00"),
    TimeTemplate("午休", "12:00", "14:00", "1,2,3,4,5", "周一至周五 12:00-14:00"),
    TimeTemplate("全天候", "00:00", "23:59", "1,2,3,4,5,6,7", "每天全天"),
)
