package com.cbgm.sparrow.core.util.time

import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarDateTest {
    @Test
    fun convertsKnownDays() {
        assertEquals(CalendarDate(1970, 1, 1), calendarDateOf(0L))
        assertEquals(CalendarDate(1969, 12, 31), calendarDateOf(-1L))
        assertEquals(CalendarDate(2024, 2, 29), calendarDateOf(19_782L))
        assertEquals(CalendarDate(2026, 12, 31), calendarDateOf(20_818L))
        assertEquals(CalendarDate(2027, 1, 1), calendarDateOf(20_819L))
    }

    @Test
    fun roundTripsEveryDayOverSeveralYears() {
        (18_000L..22_000L).forEach { day -> assertEquals(day, epochDayOf(calendarDateOf(day))) }
    }

    @Test
    fun countsDaysInMonth() {
        assertEquals(29, daysInMonth(2024, 2))
        assertEquals(28, daysInMonth(2026, 2))
        assertEquals(31, daysInMonth(2026, 12))
    }

    @Test
    fun knowsTheWeekday() {
        assertEquals(4, isoDayOfWeek(0L)) // 1970-01-01, Thursday
        assertEquals(2, isoDayOfWeek(20_788L)) // 2026-12-01, Tuesday
    }
}
