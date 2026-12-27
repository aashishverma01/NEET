package com.example.analytics

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Authoritative study-day calendar where each day ends and automatically resets at 03:00 AM local time.
 *
 * Example:
 * - 2026-12-18 02:45 AM belongs to study day "2026-12-17"
 * - 2026-12-18 03:00 AM automatically rolls over into study day "2026-12-18"
 */
object StudyDayClock {

    const val RESET_HOUR_OF_DAY = 3

    fun studyDateIsoForTimestamp(
        timestampMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val shifted = Calendar.getInstance(timeZone).apply {
            timeInMillis = timestampMs
            add(Calendar.HOUR_OF_DAY, -RESET_HOUR_OF_DAY)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            this.timeZone = timeZone
        }.format(shifted.time)
    }

    fun todayStudyIso(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String = studyDateIsoForTimestamp(nowMillis, timeZone)

    fun studyDateIsoOffset(
        dayOffset: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val startMs = startOfStudyDayMillis(dayOffset, nowMillis, timeZone)
        return studyDateIsoForTimestamp(startMs, timeZone)
    }

    fun startOfStudyDayMillis(
        dayOffset: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.HOUR_OF_DAY, -RESET_HOUR_OF_DAY)
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, RESET_HOUR_OF_DAY)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun nextResetMillis(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long = startOfStudyDayMillis(dayOffset = 1, nowMillis = nowMillis, timeZone = timeZone)

    fun studyDayShortLabel(
        dayOffset: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = startOfStudyDayMillis(dayOffset, nowMillis, timeZone)
        }
        return SimpleDateFormat("EEE", Locale.US).apply {
            this.timeZone = timeZone
        }.format(cal.time)
    }

    fun studyShortDateLabel(
        dayOffset: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = startOfStudyDayMillis(dayOffset, nowMillis, timeZone)
        }
        return SimpleDateFormat("M/d", Locale.US).apply {
            this.timeZone = timeZone
        }.format(cal.time)
    }

    /**
     * Elapsed whole hours (0..23) since the 03:00 AM daily reset.
     * - 03:00..03:59 -> 0 (fresh reset)
     * - 04:00..04:59 -> 1
     * - ...
     * - 02:00..02:59 -> 23 (final late-night hour before reset)
     */
    fun elapsedHoursSinceReset(hourOfDay: Int): Int =
        ((hourOfDay.coerceIn(0, 23) - RESET_HOUR_OF_DAY) + 24) % 24

    fun studyDayNumber(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.HOUR_OF_DAY, -RESET_HOUR_OF_DAY)
        }
        return cal.get(Calendar.YEAR) * 366 + cal.get(Calendar.DAY_OF_YEAR)
    }
}
