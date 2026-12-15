package com.cbgm.sparrow.feature.identity.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.data.datasource.LocalProfilePictureDataSource
import com.cbgm.sparrow.feature.identity.domain.model.LocalProfilePicture
import com.cbgm.sparrow.feature.identity.domain.repository.LocalProfilePictureRepository
import com.cbgm.sparrow.protocol.profile.ProfilePictureMetadata
import kotlinx.coroutines.flow.Flow

class LocalProfilePictureRepositoryImpl(
    private val dataSource: LocalProfilePictureDataSource
) : LocalProfilePictureRepository {
    override fun observe(): Flow<LocalProfilePicture> = dataSource.observePicture()

    override suspend fun get(): Result<LocalProfilePicture> =
        safeSuspendCall { dataSource.get() }

    override suspend fun save(
        bytes: ByteArray,
        changedAtEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall {
            require(bytes.isNotEmpty()) { "Profile picture must not be empty" }
            dataSource.save(bytes = bytes, changedAtEpochMilliseconds = changedAtEpochMilliseconds)
        }

    override suspend fun remove(changedAtEpochMilliseconds: Long): Result<Unit> =
        safeSuspendCall { dataSource.remove(changedAtEpochMilliseconds) }

    override suspend fun getInviteMetadata(): Result<ProfilePictureMetadata> = dataSource.forInvite()

    override suspend fun getMessageMetadata(): Result<ProfilePictureMetadata> = dataSource.forMessage()
}
