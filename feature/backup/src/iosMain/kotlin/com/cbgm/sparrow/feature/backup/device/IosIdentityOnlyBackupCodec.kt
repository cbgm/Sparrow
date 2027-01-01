package com.cbgm.sparrow.feature.backup.device

import com.cbgm.sparrow.feature.backup.data.dto.BackupIdentityKeysDto

/**
 * Identity-only backups were only ever made by older Sparrow versions on Android, with AES-256-GCM, which iOS offers to
 * Swift only.
 */
internal class IosIdentityOnlyBackupCodec : IdentityOnlyBackupCodec {
    override fun decrypt(document: ByteArray, password: CharArray): BackupIdentityKeysDto =
        throw UnsupportedOperationException("Identity-only backups from older Android versions can't be opened on iOS")
}
