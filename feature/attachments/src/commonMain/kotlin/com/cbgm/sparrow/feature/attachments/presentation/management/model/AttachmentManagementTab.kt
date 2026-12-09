package com.cbgm.sparrow.feature.attachments.presentation.management.model

import com.cbgm.sparrow.core.base.messagepart.ui.model.FileUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.MessagePartUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VideoUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VoiceUi

enum class AttachmentManagementTab {
    MEDIA,
    FILES,
    VOICE;

    fun contains(part: MessagePartUi): Boolean =
        when (this) {
            MEDIA -> part is ImageUi || part is VideoUi
            FILES -> part is FileUi
            VOICE -> part is VoiceUi
        }
}
