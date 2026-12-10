package com.cbgm.sparrow.protocol.backup

/** The identity's key pairs read from a backup. The private keys are sensitive: call [wipe] when done. */
class BackupIdentityKeys(
    val encryptionPublicKey: ByteArray,
    val signingPublicKey: ByteArray,
    val encryptionPrivateKey: ByteArray,
    val signingPrivateKey: ByteArray
) {
    fun wipe() {
        encryptionPrivateKey.fill(0)
        signingPrivateKey.fill(0)
    }
}

/** The backup was made with a newer Sparrow than this one. */
class BackupFromNewerAppException : IllegalStateException("The backup was made with a newer version of Sparrow")

/**
 * Reads the identity keys from a backup document the user picked with the system file picker, a full backup or an
 * older identity-only one. Used to put back lost keys while the chats stay.
 */
interface BackupRestoreSource {
    suspend fun readIdentityKeys(document: String, password: CharArray): BackupIdentityKeys
}
