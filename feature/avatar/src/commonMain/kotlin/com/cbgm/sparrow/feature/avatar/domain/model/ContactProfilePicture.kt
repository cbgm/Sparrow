package com.cbgm.sparrow.feature.avatar.domain.model

/** A contact's profile picture as last received; [changedAtEpochMilliseconds] 0 means none was received yet. */
data class ContactProfilePicture(
    val contactId: String,
    val changedAtEpochMilliseconds: Long = 0L,
    val bytes: ByteArray? = null
) {
    val hasPicture: Boolean
        get() = bytes != null

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as ContactProfilePicture

        if (changedAtEpochMilliseconds != other.changedAtEpochMilliseconds) return false
        if (contactId != other.contactId) return false
        if (!bytes.contentEquals(other.bytes)) return false
        if (hasPicture != other.hasPicture) return false

        return true
    }

    override fun hashCode(): Int {
        var result = changedAtEpochMilliseconds.hashCode()
        result = 31 * result + contactId.hashCode()
        result = 31 * result + (bytes?.contentHashCode() ?: 0)
        result = 31 * result + hasPicture.hashCode()
        return result
    }
}
