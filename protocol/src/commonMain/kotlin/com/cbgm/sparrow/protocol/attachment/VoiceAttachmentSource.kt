package com.cbgm.sparrow.protocol.attachment

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import kotlinx.coroutines.flow.Flow

data class VoiceAttachmentTranscript(
    val text: String,
    val cues: List<VoiceAttachmentTranscriptCue> = emptyList()
)

data class VoiceAttachmentTranscriptCue(
    val text: String,
    val startMilliseconds: Long,
    val endMilliseconds: Long
)

/**
 * The stored audio and transcript of a voice part, for the module that plays and transcribes voice
 * messages. Implemented where the attachments are stored, so that module needs no dependency on it.
 */
interface VoiceAttachmentSource {
    /** The audio of voice part [partId]; [pinnedBlob] is the blob a group pin carries for it. Throws when unreadable. */
    suspend fun loadBytes(partId: String, pinnedBlob: EncryptedBlobReference?): ByteArray

    /** The saved transcript of voice part [partId], or null while it has none. */
    fun observeTranscript(partId: String): Flow<VoiceAttachmentTranscript?>

    /** Stores [transcript] with voice part [partId]. */
    suspend fun saveTranscript(partId: String, transcript: VoiceAttachmentTranscript)
}
