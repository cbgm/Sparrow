package com.cbgm.sparrow.feature.attachments.presentation.management.model

import com.cbgm.sparrow.core.base.messagepart.ui.model.MessagePartUi

data class AttachmentManagementUiState(
    /** The saved attachments of the chosen [timeSpan], newest first. */
    val attachments: List<MessagePartUi> = emptyList(),
    val createdAtById: Map<String, Long> = emptyMap(),
    val selectedTab: AttachmentManagementTab = AttachmentManagementTab.MEDIA,
    val timeSpan: AttachmentTimeSpan = AttachmentTimeSpan.ALL,
    val customRange: AttachmentDateRange? = null,
    val showDateRangePicker: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val viewerAttachmentId: String? = null,
    val isDeleting: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val deleteError: String? = null
) {
    val hasAttachments: Boolean
        get() = attachments.isNotEmpty()

    /** The attachments the selected tab shows. */
    val tabAttachments: List<MessagePartUi>
        get() = attachments.filter(selectedTab::contains)

    val isAllTabSelected: Boolean
        get() = tabAttachments.isNotEmpty() && tabAttachments.all { attachment -> attachment.id in selectedIds }
}
