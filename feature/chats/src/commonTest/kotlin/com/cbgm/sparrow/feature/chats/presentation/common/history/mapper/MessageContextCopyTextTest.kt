package com.cbgm.sparrow.feature.chats.presentation.common.history.mapper

import com.cbgm.sparrow.core.base.message.domain.model.MessageContentStatus
import com.cbgm.sparrow.core.base.message.domain.model.MessageDeliveryStatus
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.MessagePartUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.TextUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VoiceUi
import com.cbgm.sparrow.feature.chats.domain.model.MessageSecurity
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageBubbleUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageContextUiState
import com.cbgm.sparrow.feature.voice.domain.model.VoiceTranscript
import com.cbgm.sparrow.feature.voice.domain.repository.VoiceMessageRepository
import com.cbgm.sparrow.feature.voice.domain.usecase.ObserveVoiceMessageTranscriptUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MessageContextCopyTextTest {
    private val observeTranscript = ObserveVoiceMessageTranscriptUseCase(Transcripts(mapOf(VOICE_ID to "Bis morgen")))

    @Test
    fun aMessageCopiesItsText() =
        runTest {
            assertEquals("Hello", copyText(TextUi(id = "text", text = "Hello")))
        }

    @Test
    fun aVoiceMessageCopiesItsTranscript() =
        runTest {
            assertEquals("Bis morgen", copyText(voice(VOICE_ID)))
        }

    @Test
    fun withoutTextOrTranscriptNothingIsCopied() =
        runTest {
            assertNull(copyText(voice("voice-without-transcript")))
            assertNull(copyText(ImageUi(id = "image", mimeType = "image/jpeg", byteSize = 1L)))
            assertNull(flowOf(MessageContextUiState<MessageBubbleUi>()).withCopyText(observeTranscript).first().copyText)
        }

    private suspend fun copyText(part: MessagePartUi): String? =
        flowOf(MessageContextUiState(message = bubble(part))).withCopyText(observeTranscript).first().copyText

    private fun voice(id: String) = VoiceUi(id = id, mimeType = "audio/ogg", byteSize = 1L, durationMilliseconds = 1_000L)

    private fun bubble(part: MessagePartUi) =
        MessageBubbleUi(
            id = "message",
            isMine = false,
            security = MessageSecurity.END_TO_END_ENCRYPTED,
            contentStatus = MessageContentStatus.READABLE,
            deliveryStatus = MessageDeliveryStatus.NOT_APPLICABLE,
            parts = listOf(part)
        )

    private class Transcripts(
        private val texts: Map<String, String>
    ) : VoiceMessageRepository {
        override fun observeTranscript(partId: String): Flow<VoiceTranscript?> =
            flowOf(texts[partId]?.let { text -> VoiceTranscript(text = text) })

        override suspend fun loadAudio(localFilePath: String): Result<ByteArray> = error("Not used")

        override suspend fun saveTranscript(partId: String, transcript: VoiceTranscript): Result<Unit> = error("Not used")
    }

    private companion object {
        const val VOICE_ID = "voice"
    }
}
