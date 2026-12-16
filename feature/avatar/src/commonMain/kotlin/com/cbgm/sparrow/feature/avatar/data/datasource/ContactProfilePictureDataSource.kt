package com.cbgm.sparrow.feature.avatar.data.datasource

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.data.database.dao.ContactProfilePictureDao
import com.cbgm.sparrow.data.database.entity.ContactProfilePictureEntity
import com.cbgm.sparrow.feature.avatar.domain.model.ContactProfilePicture
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class ContactProfilePictureDataSource(
    private val profilePictureDao: ContactProfilePictureDao,
    private val fileDataSource: ProfilePictureFileDataSource,
    private val cryptoHash: CryptoHash
) {
    private val writeMutex = Mutex()

    fun observe(contactId: String): Flow<ContactProfilePicture> =
        profilePictureDao.observe(contactId).distinctUntilChanged().map { entity -> entity.toPicture(contactId) }

    suspend fun get(contactId: String): ContactProfilePicture = profilePictureDao.get(contactId).toPicture(contactId)

    private suspend fun save(
        contactId: String,
        bytes: ByteArray,
        changedAtEpochMilliseconds: Long
    ) {
        fileDataSource.writeRemote(fileName(contactId), bytes)
        profilePictureDao.upsert(ContactProfilePictureEntity(contactId, true, changedAtEpochMilliseconds))
    }

    private suspend fun remove(
        contactId: String,
        changedAtEpochMilliseconds: Long
    ) {
        fileDataSource.deleteRemote(fileName(contactId))
        profilePictureDao.upsert(ContactProfilePictureEntity(contactId, false, changedAtEpochMilliseconds))
    }

    /**
     * Stores what a contact sent about its picture, unless a newer version is stored: [hasPicture] false removes it,
     * [bytes] null with [hasPicture] keeps the stored image (the sender left it out).
     */
    suspend fun applyIfNewer(
        contactId: String,
        changedAtEpochMilliseconds: Long,
        hasPicture: Boolean,
        bytes: ByteArray?
    ) {
        require(contactId.isNotBlank()) { "Contact ID must not be blank" }

        writeMutex.withLock {
            val current = get(contactId)
            if (changedAtEpochMilliseconds <= current.changedAtEpochMilliseconds) {
                return@withLock
            }

            when {
                !hasPicture ->
                    remove(
                        contactId = contactId,
                        changedAtEpochMilliseconds = changedAtEpochMilliseconds
                    )

                bytes != null ->
                    save(
                        contactId = contactId,
                        bytes = bytes,
                        changedAtEpochMilliseconds = changedAtEpochMilliseconds
                    )

                else -> Unit
            }
        }
    }

    private fun ContactProfilePictureEntity?.toPicture(contactId: String): ContactProfilePicture =
        ContactProfilePicture(
            contactId = contactId,
            changedAtEpochMilliseconds = this?.changedAtEpochMilliseconds ?: 0L,
            bytes = if (this?.hasPicture == true) fileDataSource.readRemote(fileName(contactId)) else null
        )

    private fun fileName(contactId: String): String =
        cryptoHash
            .sha256(contactId.encodeToByteArray())
            .joinToString(separator = "") { byte ->
                (byte.toInt() and 0xff).toString(radix = 16).padStart(2, '0')
            } + ".jpg"
}
