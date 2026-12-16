package com.cbgm.sparrow.feature.attachments.domain.model

/** A sent blob of a deleted message, to delete at its node with [deleteCapability]. */
class AttachmentBlobDeletion(
    val nodeId: String,
    val blobId: String,
    val deleteCapability: String
)
