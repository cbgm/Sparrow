package com.cbgm.sparrow.feature.chats.presentation.common.history.mapper

import com.cbgm.sparrow.core.base.messagepart.ui.model.VoiceUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.partsOf
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageBubbleUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageContextUiState
import com.cbgm.sparrow.feature.voice.domain.usecase.ObserveVoiceMessageTranscriptUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Adds what Copy copies for the selected message: its text, or the transcript of its voice message once there is one. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<MessageContextUiState<MessageBubbleUi>>.withCopyText(
    observeVoiceMessageTranscript: ObserveVoiceMessageTranscriptUseCase
): Flow<MessageContextUiState<MessageBubbleUi>> =
    flatMapLatest { context ->
        val message = context.message
        val text = message?.textOrNull()?.takeIf(String::isNotBlank)
        val voicePartId = message?.parts?.partsOf(VoiceUi::class)?.firstOrNull()?.id
        val copyText =
            when {
                text != null -> flowOf(text)
                voicePartId != null ->
                    observeVoiceMessageTranscript(voicePartId).map { transcript ->
                        transcript?.text?.takeIf(String::isNotBlank)
                    }
                else -> flowOf(null)
            }
        copyText.map { value -> context.copy(copyText = value) }
    }
