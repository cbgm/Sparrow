package com.cbgm.sparrow.feature.voice.domain.repository

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.feature.voice.domain.model.VoiceTranscript
import kotlinx.coroutines.flow.Flow

/** The stored audio and transcript of received or sent voice messages. */
interface VoiceMessageRepository {
    suspend fun loadAudio(partId: String, pinnedBlob: EncryptedBlobReference?): Result<ByteArray>

    fun observeTranscript(partId: String): Flow<VoiceTranscript?>

    suspend fun saveTranscript(partId: String, transcript: VoiceTranscript): Result<Unit>
}
