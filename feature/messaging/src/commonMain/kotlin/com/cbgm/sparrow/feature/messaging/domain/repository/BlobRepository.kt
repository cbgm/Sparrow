package com.cbgm.sparrow.feature.messaging.domain.repository

import com.cbgm.sparrow.feature.messaging.domain.model.BlobUpload
import com.cbgm.sparrow.feature.messaging.domain.model.StoredBlob

/** Encrypted blobs at their nodes, sent, fetched and deleted in chunks, each transfer through a circuit of its own. */
interface BlobRepository {
    suspend fun upload(blob: BlobUpload): Result<StoredBlob>

    /** The [ciphertextByteSize] bytes of blob [blobId] at [nodeId]. */
    suspend fun download(
        nodeId: String,
        blobId: String,
        readCapability: String,
        ciphertextByteSize: Long
    ): Result<ByteArray>

    suspend fun delete(
        nodeId: String,
        blobId: String,
        deleteCapability: String
    ): Result<Unit>
}
