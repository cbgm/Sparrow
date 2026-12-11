package com.cbgm.sparrow.feature.backup.data.model

import com.cbgm.sparrow.protocol.backup.BackupIdentityKeys
import kotlinx.serialization.Serializable

/** The first entry of every backup: what is in it, readable before anything is restored. */
@Serializable
internal data class BackupManifestDto(
    val formatVersion: Int,
    val createdAtEpochMilliseconds: Long,
    val databaseSchemaVersion: Int,
    val includesMessages: Boolean,
    val includesAttachments: Boolean,
    val conversationCount: Int
) {
    companion object {
        const val FORMAT_VERSION = 1
    }
}

@Serializable
internal data class PreferenceEntryDto(
    val key: String,
    val type: String,
    val value: String
) {
    companion object {
        const val TYPE_STRING = "string"
        const val TYPE_LONG = "long"
        const val TYPE_BOOLEAN = "boolean"
    }
}

@Serializable
internal data class GroupKeyDto(
    val groupId: String,
    val epoch: Int,
    val key: String
)

/** A backup opened with its password: the identity keys, and the overview when it is a full backup. */
internal class OpenedBackupDto(
    val keys: BackupIdentityKeys,
    val manifest: BackupManifestDto?
)
