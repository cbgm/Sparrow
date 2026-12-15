package com.cbgm.sparrow.feature.identity.domain.repository

import com.cbgm.sparrow.feature.identity.domain.model.LocalProfilePicture
import com.cbgm.sparrow.protocol.profile.ProfilePictureMetadata
import kotlinx.coroutines.flow.Flow

interface LocalProfilePictureRepository {
    fun observe(): Flow<LocalProfilePicture>

    suspend fun get(): Result<LocalProfilePicture>

    suspend fun save(
        bytes: ByteArray,
        changedAtEpochMilliseconds: Long
    ): Result<Unit>

    suspend fun remove(changedAtEpochMilliseconds: Long): Result<Unit>

    /** What an invitation says about the local profile picture. */
    suspend fun getInviteMetadata(): Result<ProfilePictureMetadata>

    /** What a message says about the local profile picture. */
    suspend fun getMessageMetadata(): Result<ProfilePictureMetadata>
}
