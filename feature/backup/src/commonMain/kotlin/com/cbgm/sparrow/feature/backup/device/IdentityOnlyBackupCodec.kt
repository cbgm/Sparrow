package com.cbgm.sparrow.feature.backup.device

import com.cbgm.sparrow.feature.backup.data.dto.BackupIdentityKeysDto

/**
 * Opens the backups older Sparrow versions made, which held only the identity keys. Android's implementation uses
 * PBKDF2-HMAC-SHA256 and AES-256-GCM.
 */
internal interface IdentityOnlyBackupCodec {
    fun decrypt(document: ByteArray, password: CharArray): BackupIdentityKeysDto
}
