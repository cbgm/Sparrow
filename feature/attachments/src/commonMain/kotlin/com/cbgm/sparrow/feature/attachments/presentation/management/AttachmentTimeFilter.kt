package com.cbgm.sparrow.feature.attachments.presentation.management

import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentDateRange
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentTimeSpan

private const val DAY_MILLISECONDS = 86_400_000L
private const val WEEK_DAYS = 7L
private const val MONTH_DAYS = 30L
private const val YEAR_DAYS = 365L

/**
 * Whether something written at [createdAtEpochMilliseconds] falls into [timeSpan].
 * [localEpochDayOf] turns a moment into the local calendar day, so a custom range matches the days
 * the user picked in their own time zone.
 */
internal fun isInTimeSpan(
    createdAtEpochMilliseconds: Long,
    timeSpan: AttachmentTimeSpan,
    customRange: AttachmentDateRange?,
    nowEpochMilliseconds: Long,
    localEpochDayOf: (Long) -> Long
): Boolean =
    when (timeSpan) {
        AttachmentTimeSpan.ALL -> true
        AttachmentTimeSpan.WEEK -> createdAtEpochMilliseconds >= nowEpochMilliseconds - WEEK_DAYS * DAY_MILLISECONDS
        AttachmentTimeSpan.MONTH -> createdAtEpochMilliseconds >= nowEpochMilliseconds - MONTH_DAYS * DAY_MILLISECONDS
        AttachmentTimeSpan.YEAR -> createdAtEpochMilliseconds >= nowEpochMilliseconds - YEAR_DAYS * DAY_MILLISECONDS
        AttachmentTimeSpan.CUSTOM -> {
            if (customRange == null) {
                true
            } else {
                val day = localEpochDayOf(createdAtEpochMilliseconds)
                day in customRange.startUtcDayMilliseconds.floorDiv(DAY_MILLISECONDS)..customRange.endUtcDayMilliseconds.floorDiv(DAY_MILLISECONDS)
            }
        }
    }
