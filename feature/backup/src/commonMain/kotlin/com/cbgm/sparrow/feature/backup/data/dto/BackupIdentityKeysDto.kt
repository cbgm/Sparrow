package com.cbgm.sparrow.feature.backup.data.dto

/** The identity keys read from a backup document. Its arrays move into `IdentityKeyMaterial`, which wipes them. */
internal class BackupIdentityKeysDto(
    val encryptionPublicKey: ByteArray,
    val signingPublicKey: ByteArray,
    val encryptionPrivateKey: ByteArray,
    val signingPrivateKey: ByteArray
)
