package com.cbgm.sparrow.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A signed identity packet Identity saved together with its state change; it leaves once it sits in the outbox.
 * [resendIfQueued] sends an already queued packet with the same ID again; without [encodedPacket] the row only does
 * that.
 */
@Entity(
    tableName = "pending_identity_packets",
    foreignKeys = [
        ForeignKey(
            entity = ContactEntity::class,
            parentColumns = ["id"],
            childColumns = ["contactId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["contactId"])]
)
data class PendingIdentityPacketEntity(
    @PrimaryKey
    val packetId: String,
    val contactId: String,
    val encodedPacket: ByteArray?,
    val resendIfQueued: Boolean,
    val createdAtEpochMilliseconds: Long
)
