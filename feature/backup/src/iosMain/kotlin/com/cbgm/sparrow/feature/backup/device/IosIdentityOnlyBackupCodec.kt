package com.cbgm.sparrow.feature.backup.device

import com.cbgm.sparrow.feature.backup.data.model.BackupIdentityKeys

/** Identity-only backups were only ever made on Android. */
internal class IosIdentityOnlyBackupCodec : IdentityOnlyBackupCodec {
    override fun decrypt(document: ByteArray, password: CharArray): BackupIdentityKeys =
        throw UnsupportedOperationException("Restoring backups is not available on iOS yet")
}
