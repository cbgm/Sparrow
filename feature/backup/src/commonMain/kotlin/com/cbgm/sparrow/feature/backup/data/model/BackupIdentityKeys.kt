package com.cbgm.sparrow.feature.backup.data.model

/** The identity keys read from a backup document. The holder wipes the private keys when done. */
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
