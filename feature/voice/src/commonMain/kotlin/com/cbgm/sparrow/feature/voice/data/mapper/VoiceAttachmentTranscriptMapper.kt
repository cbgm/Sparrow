package com.cbgm.sparrow.feature.voice.data.mapper

import com.cbgm.sparrow.feature.voice.domain.model.VoiceTranscript
import com.cbgm.sparrow.feature.voice.domain.model.VoiceTranscriptCue
import com.cbgm.sparrow.protocol.attachment.VoiceAttachmentTranscript
import com.cbgm.sparrow.protocol.attachment.VoiceAttachmentTranscriptCue

internal fun VoiceAttachmentTranscript.toVoiceTranscript(): VoiceTranscript =
    VoiceTranscript(
        text = text,
        cues = cues.map { cue ->
            VoiceTranscriptCue(
                text = cue.text,
                startMilliseconds = cue.startMilliseconds,
                endMilliseconds = cue.endMilliseconds
            )
        }
    )

internal fun VoiceTranscript.toVoiceAttachmentTranscript(): VoiceAttachmentTranscript =
    VoiceAttachmentTranscript(
        text = text,
        cues = cues.map { cue ->
            VoiceAttachmentTranscriptCue(
                text = cue.text,
                startMilliseconds = cue.startMilliseconds,
                endMilliseconds = cue.endMilliseconds
            )
        }
    )
