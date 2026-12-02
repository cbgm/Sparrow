package com.cbgm.sparrow.feature.media.presentation.model

import org.jetbrains.compose.resources.StringResource

sealed interface MediaSelectionResultUi {
    data class Selected(
        val media: List<MediaSelectionUi>
    ) : MediaSelectionResultUi

    data object Dismissed : MediaSelectionResultUi

    /** [text] is what the user reads; the technical cause is already in the developer log. */
    data class Error(
        val text: StringResource
    ) : MediaSelectionResultUi
}
