package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

data class TimeTemplate(
    val name: String,
    val startTime: String,
    val endTime: String,
    val daysOfWeek: String,
    val description: String
)

internal val timeTemplates: List<TimeTemplate> get() = listOf(
    TimeTemplate(pagesText(R.string.i18n_pages_weekdays), "09:00", "18:00", "1,2,3,4,5", pagesText(R.string.i18n_pages_monday_friday_09_00_18_00)),
    TimeTemplate(pagesText(R.string.i18n_pages_weekend), "00:00", "23:59", "6,7", pagesText(R.string.i18n_pages_all_day_saturday_and_sunday)),
    TimeTemplate(pagesText(R.string.i18n_pages_every_night), "22:00", "08:00", "1,2,3,4,5,6,7", pagesText(R.string.i18n_pages_daily_22_00_08_00_the)),
    TimeTemplate(pagesText(R.string.i18n_pages_lunch_break), "12:00", "14:00", "1,2,3,4,5", pagesText(R.string.i18n_pages_monday_friday_12_00_14_00)),
    TimeTemplate(pagesText(R.string.i18n_pages_all_the_time), "00:00", "23:59", "1,2,3,4,5,6,7", pagesText(R.string.i18n_pages_every_day_all_day)),
)
