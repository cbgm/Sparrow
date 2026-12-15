package com.cbgm.sparrow.feature.voice.data.repository

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.voice.data.mapper.toVoiceAttachmentTranscript
import com.cbgm.sparrow.feature.voice.data.mapper.toVoiceTranscript
import com.cbgm.sparrow.feature.voice.domain.model.VoiceTranscript
import com.cbgm.sparrow.feature.voice.domain.repository.VoiceMessageRepository
import com.cbgm.sparrow.protocol.attachment.VoiceAttachmentSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class VoiceMessageRepositoryImpl(
    private val source: VoiceAttachmentSource
) : VoiceMessageRepository {
    private val logger = SparrowLog.withTag("VoiceMessageRepository")

    override suspend fun loadAudio(partId: String, pinnedBlob: EncryptedBlobReference?): Result<ByteArray> =
        safeSuspendCall {
            source.loadBytes(partId, pinnedBlob)
        }.onFailure { error ->
            logger.error(error) { "Could not load voice message audio $partId" }
        }

    override fun observeTranscript(partId: String): Flow<VoiceTranscript?> =
        source.observeTranscript(partId).map { transcript -> transcript?.toVoiceTranscript() }

    override suspend fun saveTranscript(partId: String, transcript: VoiceTranscript): Result<Unit> =
        safeSuspendCall {
            source.saveTranscript(partId, transcript.toVoiceAttachmentTranscript())
        }.onFailure { error ->
            logger.error(error) { "Could not save voice message transcript $partId" }
        }
}
