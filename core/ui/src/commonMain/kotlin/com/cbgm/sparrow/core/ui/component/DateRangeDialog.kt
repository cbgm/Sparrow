package com.cbgm.sparrow.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Alpha
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.core.util.time.CalendarDate
import com.cbgm.sparrow.core.util.time.calendarDateOf
import com.cbgm.sparrow.core.util.time.daysInMonth
import com.cbgm.sparrow.core.util.time.epochDayOf
import com.cbgm.sparrow.core.util.time.isoDayOfWeek
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_cancel
import com.cbgm.sparrow.resources.base_date_range_hint
import com.cbgm.sparrow.resources.base_month_april
import com.cbgm.sparrow.resources.base_month_august
import com.cbgm.sparrow.resources.base_month_december
import com.cbgm.sparrow.resources.base_month_february
import com.cbgm.sparrow.resources.base_month_january
import com.cbgm.sparrow.resources.base_month_july
import com.cbgm.sparrow.resources.base_month_june
import com.cbgm.sparrow.resources.base_month_march
import com.cbgm.sparrow.resources.base_month_may
import com.cbgm.sparrow.resources.base_month_november
import com.cbgm.sparrow.resources.base_month_october
import com.cbgm.sparrow.resources.base_month_september
import com.cbgm.sparrow.resources.base_next_month
import com.cbgm.sparrow.resources.base_previous_month
import com.cbgm.sparrow.resources.base_weekday_friday_initial
import com.cbgm.sparrow.resources.base_weekday_monday_initial
import com.cbgm.sparrow.resources.base_weekday_saturday_initial
import com.cbgm.sparrow.resources.base_weekday_sunday_initial
import com.cbgm.sparrow.resources.base_weekday_thursday_initial
import com.cbgm.sparrow.resources.base_weekday_tuesday_initial
import com.cbgm.sparrow.resources.base_weekday_wednesday_initial
import org.jetbrains.compose.resources.stringResource

/**
 * Picks a range of days, one month at a time, in the app's dialog style. Days are counted from
 * 1970-01-01; nothing after [lastSelectableEpochDay] can be picked, and the calendar does not go past
 * that month. The first tap sets the start, the second the end; a third tap starts again.
 */
@Composable
fun SparrowDateRangeDialog(
    isVisible: Boolean,
    title: String,
    confirmText: String,
    lastSelectableEpochDay: Long,
    onConfirm: (startEpochDay: Long, endEpochDay: Long) -> Unit,
    onDismissRequest: () -> Unit,
    initialStartEpochDay: Long? = null,
    initialEndEpochDay: Long? = null
) {
    if (!isVisible) return

    var selection by remember {
        mutableStateOf(DateRangeSelection(start = initialStartEpochDay, end = initialEndEpochDay))
    }
    val lastMonth = remember(lastSelectableEpochDay) { calendarDateOf(lastSelectableEpochDay).firstOfMonth() }
    var month by remember {
        mutableStateOf(calendarDateOf(initialStartEpochDay ?: lastSelectableEpochDay).firstOfMonth())
    }

    SparrowAlertDialog(
        isVisible = true,
        onDismissRequest = onDismissRequest,
        title = title,
        confirmButton = {
            val start = selection.start
            SparrowDialogAction(
                onClick = { if (start != null) onConfirm(start, selection.end ?: start) },
                text = confirmText,
                enabled = start != null
            )
        },
        dismissButton = {
            SparrowDialogAction(
                onClick = onDismissRequest,
                text = stringResource(Res.string.base_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = selection.label() ?: stringResource(Res.string.base_date_range_hint),
                    color = if (selection.start != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                MonthHeader(
                    month = month,
                    canGoForward = month.isBefore(lastMonth),
                    onPrevious = { month = month.plusMonths(-1) },
                    onNext = { month = month.plusMonths(1) }
                )
                WeekdayRow()
                MonthGrid(
                    month = month,
                    selection = selection,
                    today = lastSelectableEpochDay,
                    onDayClick = { day -> selection = selection.tap(day) }
                )
            }
        }
    )
}

@Composable
private fun MonthHeader(
    month: CalendarDate,
    canGoForward: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(
                imageVector = SparrowIcons.ChevronLeft,
                contentDescription = stringResource(Res.string.base_previous_month)
            )
        }
        Text(
            text = "${monthName(month.month)} ${month.year}",
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onNext, enabled = canGoForward) {
            Icon(
                imageVector = SparrowIcons.ChevronRight,
                contentDescription = stringResource(Res.string.base_next_month)
            )
        }
    }
}

@Composable
private fun WeekdayRow() {
    val initials = listOf(
        stringResource(Res.string.base_weekday_monday_initial),
        stringResource(Res.string.base_weekday_tuesday_initial),
        stringResource(Res.string.base_weekday_wednesday_initial),
        stringResource(Res.string.base_weekday_thursday_initial),
        stringResource(Res.string.base_weekday_friday_initial),
        stringResource(Res.string.base_weekday_saturday_initial),
        stringResource(Res.string.base_weekday_sunday_initial)
    )
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.micro)) {
        initials.forEach { initial ->
            Text(
                text = initial,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: CalendarDate,
    selection: DateRangeSelection,
    today: Long,
    onDayClick: (Long) -> Unit
) {
    val firstDay = epochDayOf(month)
    val leadingBlanks = isoDayOfWeek(firstDay) - 1
    val dayCount = daysInMonth(month.year, month.month)
    val weeks = (leadingBlanks + dayCount + DAYS_PER_WEEK - 1) / DAYS_PER_WEEK

    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.micro)) {
        repeat(weeks) { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(DAYS_PER_WEEK) { weekday ->
                    val dayOfMonth = week * DAYS_PER_WEEK + weekday - leadingBlanks + 1
                    val cellModifier = Modifier.weight(1f).height(Dimens.DateRange.dayHeight)
                    if (dayOfMonth in 1..dayCount) {
                        val day = firstDay + dayOfMonth - 1
                        DayCell(
                            dayOfMonth = dayOfMonth,
                            state = selection.stateOf(day),
                            isToday = day == today,
                            isSelectable = day <= today,
                            onClick = { onDayClick(day) },
                            modifier = cellModifier
                        )
                    } else {
                        Box(modifier = cellModifier)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    dayOfMonth: Int,
    state: DayState,
    isToday: Boolean,
    isSelectable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rangeColor = MaterialTheme.colorScheme.primary.copy(alpha = Alpha.Watermark)
    Box(
        modifier = modifier
            .then(if (state == DayState.BETWEEN) Modifier.background(rangeColor) else Modifier)
            .clickable(enabled = isSelectable, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val circle = Modifier.size(Dimens.DateRange.daySize)
        Box(
            modifier = when {
                state == DayState.END -> circle.background(MaterialTheme.colorScheme.primary, CircleShape)
                isToday -> circle.border(Dimens.Base.borderStrokeWidth, MaterialTheme.colorScheme.primary, CircleShape)
                else -> circle
            },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = dayOfMonth.toString(),
                color = when {
                    state == DayState.END -> MaterialTheme.colorScheme.onPrimary
                    isSelectable -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = Alpha.Disabled)
                }
            )
        }
    }
}

@Composable
private fun monthName(month: Int): String =
    stringResource(
        when (month) {
            1 -> Res.string.base_month_january
            2 -> Res.string.base_month_february
            3 -> Res.string.base_month_march
            4 -> Res.string.base_month_april
            5 -> Res.string.base_month_may
            6 -> Res.string.base_month_june
            7 -> Res.string.base_month_july
            8 -> Res.string.base_month_august
            9 -> Res.string.base_month_september
            10 -> Res.string.base_month_october
            11 -> Res.string.base_month_november
            else -> Res.string.base_month_december
        }
    )

private fun CalendarDate.firstOfMonth(): CalendarDate = copy(day = 1)

private fun CalendarDate.isBefore(other: CalendarDate): Boolean =
    year < other.year || (year == other.year && month < other.month)

private fun CalendarDate.plusMonths(months: Int): CalendarDate {
    val index = year * MONTHS_PER_YEAR + (month - 1) + months
    return CalendarDate(year = index.floorDiv(MONTHS_PER_YEAR), month = index.mod(MONTHS_PER_YEAR) + 1, day = 1)
}

private const val DAYS_PER_WEEK = 7
private const val MONTHS_PER_YEAR = 12

internal enum class DayState { NONE, END, BETWEEN }

/** The picked start and end, as days counted from 1970-01-01. */
internal data class DateRangeSelection(
    val start: Long? = null,
    val end: Long? = null
) {
    /** First tap sets the start, second the end (swapped when earlier), a third starts again. */
    fun tap(day: Long): DateRangeSelection =
        when {
            start == null || end != null -> DateRangeSelection(start = day)
            day < start -> DateRangeSelection(start = day, end = start)
            else -> DateRangeSelection(start = start, end = day)
        }

    fun stateOf(day: Long): DayState {
        val first = start ?: return DayState.NONE
        val last = end ?: first
        return when {
            day == first || day == last -> DayState.END
            day in first..last -> DayState.BETWEEN
            else -> DayState.NONE
        }
    }

    fun label(): String? {
        val first = start ?: return null
        val last = end ?: first
        return if (first == last) dayLabel(first) else "${dayLabel(first)} – ${dayLabel(last)}"
    }

    private fun dayLabel(day: Long): String {
        val date = calendarDateOf(day)
        return "${twoDigits(date.day)}.${twoDigits(date.month)}.${twoDigits(date.year % 100)}"
    }

    private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')
}

@Preview
@Composable
private fun SparrowDateRangeDialogPreview() {
    SparrowTheme {
        SparrowDateRangeDialog(
            isVisible = true,
            title = "Choose dates",
            confirmText = "Apply",
            lastSelectableEpochDay = 20_796L,
            initialStartEpochDay = 20_788L,
            initialEndEpochDay = 20_795L,
            onConfirm = { _, _ -> },
            onDismissRequest = {}
        )
    }
}
