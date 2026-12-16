package com.cbgm.sparrow.feature.avatar.domain.repository

import com.cbgm.sparrow.feature.avatar.domain.model.LocalProfilePicture
import kotlinx.coroutines.flow.Flow

/** This device's profile picture and the pictures its contacts sent. */
interface ProfilePictureRepository {
    fun observeLocal(): Flow<LocalProfilePicture>

    suspend fun getLocal(): Result<LocalProfilePicture>

    suspend fun saveLocal(bytes: ByteArray, changedAtEpochMilliseconds: Long): Result<Unit>

    suspend fun removeLocal(changedAtEpochMilliseconds: Long): Result<Unit>

    /**
     * Stores what a contact sent about its picture, unless a newer version is stored: [hasPicture] false removes it,
     * [bytes] null with [hasPicture] keeps the stored image (the sender left it out).
     */
    suspend fun applyContactPicture(
        contactId: String,
        changedAtEpochMilliseconds: Long,
        hasPicture: Boolean,
        bytes: ByteArray?
    ): Result<Unit>
}
