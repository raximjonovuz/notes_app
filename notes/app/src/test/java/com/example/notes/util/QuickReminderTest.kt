package com.example.notes.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class QuickReminderTest {
    private fun time(day: Int, hour: Int, minute: Int, second: Int = 0) =
        GregorianCalendar(2026, Calendar.DECEMBER, day, hour, minute, second).timeInMillis

    @Test
    fun `one hour later without seconds, also over midnight`() {
        assertEquals(time(25, 15, 7), QuickReminder.inOneHour(time(25, 14, 7, 42)))
        assertEquals(time(26, 0, 30), QuickReminder.inOneHour(time(25, 23, 30)))
    }

    @Test
    fun `evening is offered only until it comes`() {
        assertEquals(time(25, 19, 0), QuickReminder.thisEvening(time(25, 18, 59, 59)))
        assertNull(QuickReminder.thisEvening(time(25, 19, 0)))
        assertNull(QuickReminder.thisEvening(time(25, 23, 0)))
    }

    @Test
    fun `tomorrow morning also over the new year`() {
        assertEquals(time(26, 9, 0), QuickReminder.tomorrowMorning(time(25, 8, 0)))
        assertEquals(
            GregorianCalendar(2027, Calendar.JANUARY, 1, 9, 0).timeInMillis,
            QuickReminder.tomorrowMorning(time(31, 22, 15))
        )
    }
}
