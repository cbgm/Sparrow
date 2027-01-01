package com.cbgm.sparrow.feature.backup.device

import androidx.core.content.FileProvider

/** Hands shared backups to the app picked in the share sheet (AndroidManifest.xml, res/xml/backup_file_paths.xml). */
class BackupFileProvider : FileProvider()
