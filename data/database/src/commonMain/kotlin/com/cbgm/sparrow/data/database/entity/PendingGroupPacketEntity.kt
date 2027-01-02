package com.cbgm.sparrow.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A signed group message Membership saved together with its state change; it leaves once it sits in the outbox.
 * [message] is Membership's own form of it, which orchestration turns into a packet; [encodedPacket] holds the
 * messages Membership still saves as finished packets.
 */
@Entity(
    tableName = "pending_group_packets",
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
data class PendingGroupPacketEntity(
    @PrimaryKey
    val packetId: String,
    val contactId: String,
    val encodedPacket: ByteArray?,
    val message: ByteArray?,
    val createdAtEpochMilliseconds: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as PendingGroupPacketEntity

        if (createdAtEpochMilliseconds != other.createdAtEpochMilliseconds) return false
        if (packetId != other.packetId) return false
        if (contactId != other.contactId) return false
        if (!encodedPacket.contentEquals(other.encodedPacket)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = createdAtEpochMilliseconds.hashCode()
        result = 31 * result + packetId.hashCode()
        result = 31 * result + contactId.hashCode()
        result = 31 * result + encodedPacket.contentHashCode()
        return result
    }
}
