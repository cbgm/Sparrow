package com.cbgm.sparrow.feature.voice.domain.repository

import com.cbgm.sparrow.feature.voice.domain.model.VoiceTranscript
import kotlinx.coroutines.flow.Flow

/** The stored audio and transcript of received or sent voice messages. */
interface VoiceMessageRepository {
    /** The audio in the voice message file [localFilePath]. */
    suspend fun loadAudio(localFilePath: String): Result<ByteArray>

    fun observeTranscript(partId: String): Flow<VoiceTranscript?>

    suspend fun saveTranscript(partId: String, transcript: VoiceTranscript): Result<Unit>
}
