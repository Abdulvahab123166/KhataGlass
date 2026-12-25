package com.khataglass.offline.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Date/time formatting utilities. Keeps ASCII digits for clear financial legibility
 * while using localized month names where appropriate.
 */
object TimeUtils {

    fun formatShortDate(millis: Long, locale: Locale = Locale.ENGLISH): String {
        val sdf = SimpleDateFormat("dd MMM yy", locale)
        return sdf.format(Date(millis))
    }

    fun formatTime(millis: Long): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun formatDateTime(millis: Long, locale: Locale = Locale.ENGLISH): String {
        return "${formatShortDate(millis, locale)} • ${formatTime(millis)}"
    }

    fun formatFileTimestamp(millis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun startOfDayMillis(millis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfWeekMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfDayMillis(nowMillis)
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        if (cal.timeInMillis > nowMillis) {
            cal.add(Calendar.WEEK_OF_YEAR, -1)
        }
        return cal.timeInMillis
    }

    fun startOfMonthMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfDayMillis(nowMillis)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.timeInMillis
    }

    fun daysAgo(fromMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val fromStart = startOfDayMillis(fromMillis)
        val nowStart = startOfDayMillis(nowMillis)
        val diff = nowStart - fromStart
        return (diff / MILLIS_PER_DAY).toInt().coerceAtLeast(0)
    }

    fun combineDateAndTime(dateUtcMillis: Long, hourOfDay: Int, minute: Int): Long {
        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        utc.timeInMillis = dateUtcMillis
        val local = Calendar.getInstance()
        local.set(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH),
            utc.get(Calendar.DAY_OF_MONTH),
            hourOfDay,
            minute,
            0
        )
        local.set(Calendar.MILLISECOND, 0)
        return local.timeInMillis
    }

    fun localDateToUtcPickerMillis(localMillis: Long): Long {
        val local = Calendar.getInstance()
        local.timeInMillis = localMillis
        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        utc.set(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH),
            0,
            0,
            0
        )
        utc.set(Calendar.MILLISECOND, 0)
        return utc.timeInMillis
    }

    fun hourAndMinute(localMillis: Long): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        cal.timeInMillis = localMillis
        return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
    }

    const val MILLIS_PER_DAY = 86_400_000L
}
