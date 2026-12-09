package com.cbgm.sparrow.feature.attachments.presentation.management.model

/** The period the saved media/files screen shows. [CUSTOM] uses [AttachmentDateRange]. */
enum class AttachmentTimeSpan {
    ALL,
    WEEK,
    MONTH,
    YEAR,
    CUSTOM
}

/**
 * An inclusive range of calendar days, as the date picker reports them: midnight UTC of the first
 * and the last day.
 */
data class AttachmentDateRange(
    val startUtcDayMilliseconds: Long,
    val endUtcDayMilliseconds: Long
)
