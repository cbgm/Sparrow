package com.cbgm.sparrow.data.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.cbgm.sparrow.data.database.entity.ContactEntity
import com.cbgm.sparrow.data.database.entity.ContactPhoneNumberEntity
import com.cbgm.sparrow.data.database.entity.ContactPublicIdentityEntity
import com.cbgm.sparrow.data.database.model.ContactWithPhoneNumbersDto
import com.cbgm.sparrow.data.database.model.ContactWithPublicIdentityDto
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Upsert
    suspend fun upsertContact(contact: ContactEntity)

    /** For a contact that exists: an upsert first tries an insert, which SQLite logs as a UNIQUE constraint error. */
    @Update
    suspend fun updateContact(contact: ContactEntity)

    @Query(
        """
        UPDATE contacts
        SET displayName = :phoneNumber,
            updatedAtEpochMilliseconds = :updatedAtEpochMilliseconds
        WHERE id = :contactId
          AND (displayName IS NULL OR TRIM(displayName) = '')
        """
    )
    suspend fun usePhoneNumberAsDisplayNameWhenMissing(
        contactId: String,
        phoneNumber: String,
        updatedAtEpochMilliseconds: Long
    )

    @Query(
        """
    SELECT contacts.*
    FROM contacts
    INNER JOIN contact_phone_numbers
        ON contact_phone_numbers.contactId = contacts.id
    WHERE contact_phone_numbers.normalizedValue =
        :normalizedPhoneNumber
    LIMIT 1
    """
    )
    suspend fun findContactEntityByNormalizedPhoneNumber(normalizedPhoneNumber: String): ContactEntity?

    @Transaction
    @Query(
        """
        SELECT *
        FROM contacts
        WHERE id = :contactId
        LIMIT 1
        """
    )
    suspend fun findById(contactId: String): ContactWithPublicIdentityDto?

    @Transaction
    @Query(
        """
        SELECT *
        FROM contacts
        ORDER BY
            CASE
                WHEN displayName IS NULL THEN 1
                ELSE 0
            END,
            displayName COLLATE NOCASE,
            createdAtEpochMilliseconds
        """
    )
    fun observeAll(): Flow<List<ContactWithPublicIdentityDto>>

    /** Contact lookup for device-address-book reconciliation; no Identity relation is loaded. */
    @Transaction
    @Query("SELECT * FROM contacts WHERE deviceContactId = :deviceContactId LIMIT 1")
    suspend fun findContactWithPhoneNumbersByDeviceContactId(
        deviceContactId: String
    ): ContactWithPhoneNumbersDto?

    /** Contacts-only reads for incoming Identity peer resolution. */
    @Transaction
    @Query("SELECT * FROM contacts WHERE id = :contactId LIMIT 1")
    suspend fun findContactWithPhoneNumbers(contactId: String): ContactWithPhoneNumbersDto?

    @Transaction
    @Query(
        """SELECT contacts.* FROM contacts
        INNER JOIN contact_phone_numbers ON contact_phone_numbers.contactId = contacts.id
        WHERE contact_phone_numbers.normalizedValue = :normalizedPhoneNumber LIMIT 1"""
    )
    suspend fun findContactWithPhoneNumbersByNormalizedPhoneNumber(
        normalizedPhoneNumber: String
    ): ContactWithPhoneNumbersDto?

    @Transaction
    @Query(
        """SELECT * FROM contacts ORDER BY
        CASE WHEN displayName IS NULL THEN 1 ELSE 0 END,
        displayName COLLATE NOCASE, createdAtEpochMilliseconds"""
    )
    fun observeContactsWithPhoneNumbers(): Flow<List<ContactWithPhoneNumbersDto>>

    @Upsert
    suspend fun upsertPhoneNumbers(phoneNumbers: List<ContactPhoneNumberEntity>)

    @Query(
        """
        DELETE FROM contact_phone_numbers
        WHERE contactId = :contactId
        """
    )
    suspend fun deletePhoneNumbersForContact(contactId: String)

    @Query(
        """
        DELETE FROM contacts
        WHERE id = :contactId
        """
    )
    suspend fun deleteById(contactId: String)

    /** True when anything besides the contact's own phone numbers and picture refers to it. */
    @Query(
        """
        SELECT
            EXISTS(SELECT 1 FROM contact_public_identities WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM contact_routing_ids WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM conversations WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM conversation_participants WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM identity_exchanges WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM pending_remote_identity_changes WHERE peerId = :contactId) OR
            EXISTS(SELECT 1 FROM approved_identity_reconnections WHERE peerId = :contactId) OR
            EXISTS(SELECT 1 FROM group_memberships WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM group_member_keys WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM message_recipient_states WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM protocol_outbox WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM auto_reply_recipients WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM local_mailbox_credentials WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM retiring_mailbox_credentials WHERE contactId = :contactId) OR
            EXISTS(SELECT 1 FROM remote_mailbox_routes WHERE contactId = :contactId)
        """
    )
    suspend fun isReferenced(contactId: String): Boolean

    @Query(
        """
    SELECT *
    FROM contact_public_identities
    WHERE contactId = :contactId
    LIMIT 1
    """
    )
    suspend fun findPublicIdentityByContactId(contactId: String): ContactPublicIdentityEntity?

    @Query("SELECT contactId FROM conversations WHERE type = 'DIRECT' AND contactId IS NOT NULL")
    suspend fun findDirectConversationContactIds(): List<String>

    /** Participants of group conversations; leaving or losing a group removes its participants. */
    @Query(
        """
        SELECT DISTINCT conversation_participants.contactId
        FROM conversation_participants
        INNER JOIN conversations ON conversations.id = conversation_participants.conversationId
        WHERE conversations.type = 'GROUP'
        """
    )
    suspend fun findGroupParticipantContactIds(): List<String>
}
