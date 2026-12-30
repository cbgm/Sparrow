package com.cbgm.sparrow.feature.backup.domain.model

/** Whose backup it is: restoring takes the number (verified by SMS) and the name from it instead of asking for them. */
data class BackupOwner(
    val phoneNumber: String,
    val name: String
)
