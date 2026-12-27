package com.cbgm.sparrow.feature.identity.domain.model

/** An identity's key pairs read from a backup: sensitive and short-lived. Never log, persist unencrypted, or display the private keys. */
data class IdentityKeyMaterial(
    val publicIdentity: PublicIdentity,
    val encryptionPrivateKey: ByteArray,
    val signingPrivateKey: ByteArray
) {
    fun wipe() {
        encryptionPrivateKey.fill(0)
        signingPrivateKey.fill(0)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as IdentityKeyMaterial

        if (publicIdentity != other.publicIdentity) return false
        if (!encryptionPrivateKey.contentEquals(other.encryptionPrivateKey)) return false
        if (!signingPrivateKey.contentEquals(other.signingPrivateKey)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = publicIdentity.hashCode()
        result = 31 * result + encryptionPrivateKey.contentHashCode()
        result = 31 * result + signingPrivateKey.contentHashCode()
        return result
    }
}
