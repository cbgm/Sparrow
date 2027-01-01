package com.cbgm.sparrow.feature.backup.domain.model

/** For example "Sparrow-Backup-1733785502000.sparrow". */
fun backupFileName(nowEpochMilliseconds: Long): String = "Sparrow-Backup-$nowEpochMilliseconds.sparrow"
