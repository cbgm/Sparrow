package com.cbgm.sparrow.feature.backup.domain.model

import com.cbgm.sparrow.feature.identity.domain.model.IdentityKeyMaterial

/** A backup picked on the welcome page, opened with its password. Nothing of it is stored yet. */
sealed interface OpenedBackup {
    val keys: IdentityKeyMaterial

    /** Null for backups made before the number and name were stored in them. */
    val owner: BackupOwner?

    /** An older backup that holds only the identity keys. */
    data class IdentityOnly(
        override val keys: IdentityKeyMaterial
    ) : OpenedBackup {
        override val owner: BackupOwner? = null
    }

    /** A backup made on the Backup screen: the identity, plus what is restored after it. */
    data class Full(
        override val keys: IdentityKeyMaterial,
        val conversationCount: Int,
        val includesMessages: Boolean,
        val includesAttachments: Boolean,
        override val owner: BackupOwner?
    ) : OpenedBackup {
        override fun toString(): String =
            "Full(conversationCount=$conversationCount, includesMessages=$includesMessages, " +
                "includesAttachments=$includesAttachments)"
    }
}

/** The backup was made with a newer Sparrow than this one. */
class BackupFromNewerAppException : IllegalStateException("The backup was made with a newer version of Sparrow")

/** The backup was made with an older Sparrow whose database this version cannot open. */
class BackupFromOlderAppException : IllegalStateException("The backup was made with an older version of Sparrow")
