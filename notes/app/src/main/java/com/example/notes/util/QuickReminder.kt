package com.example.notes.util

import java.util.Calendar

/** Times behind the one-tap reminder buttons. */
object QuickReminder {
    const val EVENING_HOUR = 19
    const val MORNING_HOUR = 9

    /** Seconds are dropped, as in the picker. */
    fun inOneHour(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.HOUR_OF_DAY, 1)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Null once the evening has come. */
    fun thisEvening(now: Long): Long? = at(now, 0, EVENING_HOUR).takeIf { it > now }

    fun tomorrowMorning(now: Long): Long = at(now, 1, MORNING_HOUR)

    private fun at(now: Long, daysLater: Int, hour: Int): Long = Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, daysLater)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
