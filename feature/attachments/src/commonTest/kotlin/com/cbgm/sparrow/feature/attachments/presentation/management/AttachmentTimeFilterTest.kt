package com.cbgm.sparrow.feature.attachments.presentation.management

import com.cbgm.sparrow.core.base.messagepart.ui.model.FileUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VoiceUi
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentDateRange
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentManagementTab
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentManagementUiState
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentTimeSpan
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AttachmentTimeFilterTest {
    private val now = 100 * DAY

    private fun matches(
        createdAt: Long,
        timeSpan: AttachmentTimeSpan,
        customRange: AttachmentDateRange? = null
    ): Boolean =
        isInTimeSpan(
            createdAtEpochMilliseconds = createdAt,
            timeSpan = timeSpan,
            customRange = customRange,
            nowEpochMilliseconds = now,
            localEpochDayOf = { millis -> millis.floorDiv(DAY) }
        )

    @Test
    fun allKeepsEverything() {
        assertTrue(matches(0L, AttachmentTimeSpan.ALL))
    }

    @Test
    fun weekKeepsTheLastSevenDays() {
        assertTrue(matches(now - 7 * DAY, AttachmentTimeSpan.WEEK))
        assertFalse(matches(now - 7 * DAY - 1, AttachmentTimeSpan.WEEK))
    }

    @Test
    fun monthAndYearUseThirtyAndThreeHundredSixtyFiveDays() {
        assertTrue(matches(now - 30 * DAY, AttachmentTimeSpan.MONTH))
        assertFalse(matches(now - 31 * DAY, AttachmentTimeSpan.MONTH))
        assertTrue(matches(now - 99 * DAY, AttachmentTimeSpan.YEAR))
    }

    @Test
    fun customRangeIncludesBothDays() {
        val range = AttachmentDateRange(startUtcDayMilliseconds = 10 * DAY, endUtcDayMilliseconds = 12 * DAY)
        assertTrue(matches(10 * DAY, AttachmentTimeSpan.CUSTOM, range))
        assertTrue(matches(12 * DAY + DAY - 1, AttachmentTimeSpan.CUSTOM, range))
        assertFalse(matches(13 * DAY, AttachmentTimeSpan.CUSTOM, range))
        assertFalse(matches(10 * DAY - 1, AttachmentTimeSpan.CUSTOM, range))
    }

    @Test
    fun customWithoutRangeKeepsEverything() {
        assertTrue(matches(0L, AttachmentTimeSpan.CUSTOM))
    }

    @Test
    fun allTabSelectedOnlyCountsTheSelectedTab() {
        val image = ImageUi(id = "image", mimeType = "image/jpeg", byteSize = 1L)
        val file = FileUi(id = "file", mimeType = "application/pdf", byteSize = 1L, fileName = "a.pdf")
        val voice = VoiceUi(id = "voice", mimeType = "audio/mp4", byteSize = 1L, durationMilliseconds = 1_000L)
        val state = AttachmentManagementUiState(
            attachments = listOf(image, file, voice),
            selectedTab = AttachmentManagementTab.VOICE,
            isSelectionMode = true,
            selectedIds = setOf("voice")
        )

        assertTrue(state.isAllTabSelected)
        assertFalse(state.copy(selectedTab = AttachmentManagementTab.MEDIA).isAllTabSelected)
    }

    private companion object {
        const val DAY = 86_400_000L
    }
}
