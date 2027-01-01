package com.cbgm.sparrow.feature.voice.data.repository

import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.voice.data.datasource.VoiceMessageFileDataSource
import com.cbgm.sparrow.feature.voice.data.datasource.VoiceTranscriptLocalDataSource
import com.cbgm.sparrow.feature.voice.domain.model.VoiceTranscript
import com.cbgm.sparrow.feature.voice.domain.repository.VoiceMessageRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

internal class VoiceMessageRepositoryImpl(
    private val fileDataSource: VoiceMessageFileDataSource,
    private val transcriptDataSource: VoiceTranscriptLocalDataSource
) : VoiceMessageRepository {
    private val logger = SparrowLog.withTag("VoiceMessageRepository")

    override suspend fun loadAudio(localFilePath: String): Result<ByteArray> =
        safeSuspendCall {
            withContext(ioDispatcher) { fileDataSource.read(localFilePath) }
        }.onFailure { error ->
            logger.error(error) { "Could not load voice message audio" }
        }

    override fun observeTranscript(partId: String): Flow<VoiceTranscript?> = transcriptDataSource.observe(partId)

    override suspend fun saveTranscript(partId: String, transcript: VoiceTranscript): Result<Unit> =
        safeSuspendCall {
            transcriptDataSource.save(partId, transcript)
        }.onFailure { error ->
            logger.error(error) { "Could not save voice message transcript $partId" }
        }
}
