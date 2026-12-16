package com.cbgm.sparrow.feature.voice.data.datasource

import com.cbgm.sparrow.data.database.dao.VoiceTranscriptDao
import com.cbgm.sparrow.data.database.entity.VoiceTranscriptEntity
import com.cbgm.sparrow.feature.voice.data.mapper.toPersistedTranscript
import com.cbgm.sparrow.feature.voice.data.mapper.toVoiceTranscript
import com.cbgm.sparrow.feature.voice.domain.model.VoiceTranscript
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The saved transcripts of voice parts. */
internal class VoiceTranscriptLocalDataSource(
    private val voiceTranscriptDao: VoiceTranscriptDao
) {
    fun observe(partId: String): Flow<VoiceTranscript?> =
        voiceTranscriptDao.observe(partId).map { value -> value?.toVoiceTranscript() }

    suspend fun save(partId: String, transcript: VoiceTranscript) {
        voiceTranscriptDao.upsert(VoiceTranscriptEntity(partId = partId, transcript = transcript.toPersistedTranscript()))
    }
}
