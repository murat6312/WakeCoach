package com.mehmetmetintekin.gorevlialarm.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.util.Locale

class TimeTextTest {

    @Test
    fun aSpanShowsItsTwoLargestUnits() {
        assertEquals(Span(), spanOf(0))
        assertEquals(Span(minutes = 12), spanOf(12))
        assertEquals(Span(hours = 7, minutes = 12), spanOf(7 * 60 + 12))
        assertEquals(Span(days = 5, hours = 23), spanOf(143 * 60 + 20))
        assertEquals(Span(days = 1), spanOf(24 * 60 + 30))
    }

    @Test
    fun theWeekStartsWhereTheReaderExpectsIt() {
        assertEquals(DayOfWeek.MONDAY, weekDays(Locale("tr", "TR")).first())
        assertEquals(DayOfWeek.SUNDAY, weekDays(Locale.US).first())
        assertEquals(7, weekDays(Locale.US).toSet().size)
    }
}
