package com.cbgm.sparrow.feature.media.filebrowser.device

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall

/** Opens the system screen where the user grants Sparrow "All files access" (`MANAGE_EXTERNAL_STORAGE`). */
interface FileAccessLauncher {
    fun launch()
}

@Composable
fun rememberFileAccessLauncher(
    onReturned: (String?) -> Unit,
    onError: (String) -> Unit
): FileAccessLauncher {
    val context = LocalContext.current
    val currentOnReturned = rememberUpdatedState(onReturned)
    val currentOnError = rememberUpdatedState(onError)

    val legacyPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            currentOnReturned.value(null)
        }
    val settingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            currentOnReturned.value(null)
        }

    return remember(context, legacyPermissionLauncher, settingsLauncher) {
        object : FileAccessLauncher {
            override fun launch() {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val appIntent =
                        Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            "package:${context.packageName}".toUri()
                        )
                    safeCall(logFailure = false) { settingsLauncher.launch(appIntent) }
                        .recoverCatching {
                            settingsLauncher.launch(
                                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                            )
                        }
                        .onFailure { error ->
                            SparrowLog.error("FileAccessLauncher", "Media operation failed", error)

                            currentOnError.value(error.message ?: "File access settings could not be opened")
                        }
                } else {
                    legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
            }
        }
    }
}
