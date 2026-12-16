package com.cbgm.sparrow.feature.avatar.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.avatar.data.datasource.ContactProfilePictureDataSource
import com.cbgm.sparrow.feature.avatar.data.datasource.LocalProfilePictureDataSource
import com.cbgm.sparrow.feature.avatar.domain.model.LocalProfilePicture
import com.cbgm.sparrow.feature.avatar.domain.repository.ProfilePictureRepository
import kotlinx.coroutines.flow.Flow

internal class ProfilePictureRepositoryImpl(
    private val localDataSource: LocalProfilePictureDataSource,
    private val contactDataSource: ContactProfilePictureDataSource
) : ProfilePictureRepository {
    override fun observeLocal(): Flow<LocalProfilePicture> = localDataSource.observe()

    override suspend fun getLocal(): Result<LocalProfilePicture> = safeSuspendCall { localDataSource.get() }

    override suspend fun saveLocal(bytes: ByteArray, changedAtEpochMilliseconds: Long): Result<Unit> =
        safeSuspendCall {
            require(bytes.isNotEmpty()) { "Profile picture must not be empty" }
            localDataSource.save(bytes = bytes, changedAtEpochMilliseconds = changedAtEpochMilliseconds)
        }

    override suspend fun removeLocal(changedAtEpochMilliseconds: Long): Result<Unit> =
        safeSuspendCall { localDataSource.remove(changedAtEpochMilliseconds) }

    override suspend fun applyContactPicture(
        contactId: String,
        changedAtEpochMilliseconds: Long,
        hasPicture: Boolean,
        bytes: ByteArray?
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            contactDataSource.applyIfNewer(contactId, changedAtEpochMilliseconds, hasPicture, bytes)
        }
}
