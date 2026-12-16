package com.cbgm.sparrow.feature.attachments.domain.model

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference

/**
 * Part [partId] whose bytes have to be fetched from the node in [blob] before they can be read. [isPinned] marks a
 * group pin's part whose message never arrived on this device.
 */
class AttachmentDownload(
    val partId: String,
    val blob: EncryptedBlobReference,
    val isPinned: Boolean
)
