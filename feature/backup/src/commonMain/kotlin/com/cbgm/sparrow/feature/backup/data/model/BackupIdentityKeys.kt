package com.cbgm.sparrow.feature.backup.data.model

/** The identity keys read from a backup document. Its arrays move into `IdentityKeyMaterial`, which wipes them. */
internal class BackupIdentityKeys(
    val encryptionPublicKey: ByteArray,
    val signingPublicKey: ByteArray,
    val encryptionPrivateKey: ByteArray,
    val signingPrivateKey: ByteArray
)
