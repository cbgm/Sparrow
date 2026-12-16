package com.cbgm.sparrow.feature.attachments.domain.model

import com.cbgm.sparrow.feature.messaging.domain.model.BlobUpload

/**
 * Part [partId] encrypted and ready to be sent as [upload]; the capabilities and key stay on this device and make up the
 * part's blob reference once the node stored it.
 */
class PreparedAttachmentUpload(
    val partId: String,
    val upload: BlobUpload,
    val readCapability: String,
    val deleteCapability: String,
    val encryptionKey: ByteArray,
    val nonce: ByteArray,
    val ciphertextSha256: ByteArray
)
