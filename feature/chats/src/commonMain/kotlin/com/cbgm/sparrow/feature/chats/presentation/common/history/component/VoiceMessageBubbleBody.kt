package com.cbgm.sparrow.feature.chats.presentation.common.history.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.cbgm.sparrow.core.base.messagepart.ui.model.VoiceUi
import com.cbgm.sparrow.feature.attachments.presentation.component.rememberLocalFileUiState
import com.cbgm.sparrow.feature.attachments.presentation.model.AttachmentUiState
import com.cbgm.sparrow.feature.voice.presentation.message.VoiceMessageContent

/** A voice message whose file is downloaded first when it is not on this device yet. */
@Composable
internal fun VoiceMessageBubbleBody(
    part: VoiceUi,
    buttonColor: Color,
    modifier: Modifier = Modifier
) {
    val fileState = rememberLocalFileUiState(part)
    VoiceMessageContent(
        part = part.copy(localFilePath = (fileState as? AttachmentUiState.Ready)?.value ?: part.localFilePath),
        buttonColor = buttonColor,
        modifier = modifier,
        isUnavailable = fileState is AttachmentUiState.Error
    )
}
