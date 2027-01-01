package com.cbgm.sparrow.feature.avatar.domain.model

data class GroupAvatar(
    val groupId: String,
    val changedAtEpochMilliseconds: Long = 0L,
    val bytes: ByteArray? = null
) {
    val hasAvatar: Boolean
        get() = bytes != null

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as GroupAvatar

        if (changedAtEpochMilliseconds != other.changedAtEpochMilliseconds) return false
        if (groupId != other.groupId) return false
        if (!bytes.contentEquals(other.bytes)) return false
        if (hasAvatar != other.hasAvatar) return false

        return true
    }

    override fun hashCode(): Int {
        var result = changedAtEpochMilliseconds.hashCode()
        result = 31 * result + groupId.hashCode()
        result = 31 * result + (bytes?.contentHashCode() ?: 0)
        result = 31 * result + hasAvatar.hashCode()
        return result
    }
}
