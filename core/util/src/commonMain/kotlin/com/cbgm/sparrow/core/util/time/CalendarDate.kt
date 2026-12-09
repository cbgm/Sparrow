package com.cbgm.sparrow.core.util.time

/** A calendar day (proleptic Gregorian); [month] is 1–12. */
data class CalendarDate(
    val year: Int,
    val month: Int,
    val day: Int
)

/** The calendar day of a day counted from 1970-01-01 (Howard Hinnant's civil-from-days). */
fun calendarDateOf(epochDay: Long): CalendarDate {
    val shifted = epochDay + DAYS_FROM_0000_03_01_TO_EPOCH
    val era = shifted.floorDiv(DAYS_PER_ERA)
    val dayOfEra = shifted - era * DAYS_PER_ERA
    val yearOfEra = (dayOfEra - dayOfEra / 1_460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365
    val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
    val monthIndex = (5 * dayOfYear + 2) / 153
    val day = dayOfYear - (153 * monthIndex + 2) / 5 + 1
    val month = if (monthIndex < 10) monthIndex + 3 else monthIndex - 9
    val year = yearOfEra + era * 400 + if (month <= 2) 1 else 0
    return CalendarDate(year = year.toInt(), month = month.toInt(), day = day.toInt())
}

/** The day counted from 1970-01-01 of a calendar day (Howard Hinnant's days-from-civil). */
fun epochDayOf(date: CalendarDate): Long {
    val year = (if (date.month <= 2) date.year - 1 else date.year).toLong()
    val era = year.floorDiv(400L)
    val yearOfEra = year - era * 400
    val monthIndex = (if (date.month > 2) date.month - 3 else date.month + 9).toLong()
    val dayOfYear = (153 * monthIndex + 2) / 5 + date.day - 1
    val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
    return era * DAYS_PER_ERA + dayOfEra - DAYS_FROM_0000_03_01_TO_EPOCH
}

fun daysInMonth(year: Int, month: Int): Int {
    val nextMonth = if (month == 12) CalendarDate(year + 1, 1, 1) else CalendarDate(year, month + 1, 1)
    return (epochDayOf(nextMonth) - epochDayOf(CalendarDate(year, month, 1))).toInt()
}

/** 1 for Monday up to 7 for Sunday. */
fun isoDayOfWeek(epochDay: Long): Int = (epochDay + THURSDAY_OFFSET).mod(7) + 1

private const val DAYS_FROM_0000_03_01_TO_EPOCH = 719_468L
private const val DAYS_PER_ERA = 146_097L

/** 1970-01-01 was a Thursday (ISO 4). */
private const val THURSDAY_OFFSET = 3L
