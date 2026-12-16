package com.cbgm.sparrow.feature.safety.domain.repository

import com.cbgm.sparrow.feature.safety.domain.model.MessageSafetyReason

interface MessageSafetyAnalysisRepository {
    /** [embedding] is the message's sentence-similarity embedding; null when the text is blank. */
    suspend fun analyze(text: String, embedding: FloatArray?): Result<Set<MessageSafetyReason>>
}
