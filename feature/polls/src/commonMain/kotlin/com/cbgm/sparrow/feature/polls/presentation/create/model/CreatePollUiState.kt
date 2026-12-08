package com.cbgm.sparrow.feature.polls.presentation.create.model

import com.cbgm.sparrow.feature.media.presentation.model.VisualMediaSelectionUi

data class CreatePollUiState(
    val question: String = "",
    val description: String = "",
    val options: List<PollOptionEditorUi> = emptyList(),
    val media: List<VisualMediaSelectionUi> = emptyList(),
    val expiryEnabled: Boolean = false,
    val expiryMinutes: String = "",
    val expiryInvalid: Boolean = false,
    val allowMultipleSelection: Boolean = false,
    val allowVoteChange: Boolean = true,
    val isAnonymous: Boolean = false,
    val canCreate: Boolean = false,
    val isSending: Boolean = false,
    /** When the restored draft was last changed; null for a new poll. */
    val draftSavedAt: String? = null,
    /** Pictures of the restored draft whose copy was gone. */
    val missingPictureCount: Int = 0,
    val canDiscard: Boolean = false,
    val isDiscardConfirmationVisible: Boolean = false
)

data class PollOptionEditorUi(
    val id: String,
    val text: String = ""
)
