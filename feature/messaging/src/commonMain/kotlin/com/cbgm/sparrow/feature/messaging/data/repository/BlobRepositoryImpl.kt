package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.data.datasource.HttpBlobRemoteDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.BlobUpload
import com.cbgm.sparrow.feature.messaging.domain.model.StoredBlob
import com.cbgm.sparrow.feature.messaging.domain.repository.BlobRepository

internal class BlobRepositoryImpl(
    private val remoteDataSource: HttpBlobRemoteDataSource
) : BlobRepository {
    override suspend fun upload(blob: BlobUpload): Result<StoredBlob> =
        safeSuspendCall { remoteDataSource.upload(blob) }

    override suspend fun download(
        nodeId: String,
        blobId: String,
        readCapability: String,
        ciphertextByteSize: Long
    ): Result<ByteArray> =
        safeSuspendCall { remoteDataSource.download(nodeId, blobId, readCapability, ciphertextByteSize) }

    override suspend fun delete(
        nodeId: String,
        blobId: String,
        deleteCapability: String
    ): Result<Unit> =
        safeSuspendCall { remoteDataSource.delete(nodeId, blobId, deleteCapability) }
}
