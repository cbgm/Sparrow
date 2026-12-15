package com.cbgm.sparrow.feature.contacts.device

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Composable
actual fun rememberDeviceContactsPermissionRequest(
    onPermissionGranted: () -> Unit,
    onPermissionDenied: () -> Unit
): () -> Unit {
    val context =
        LocalContext.current

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val readGranted = permissions[Manifest.permission.READ_CONTACTS] ?: false
            val writeGranted = permissions[Manifest.permission.WRITE_CONTACTS] ?: false
            if (readGranted && writeGranted) {
                onPermissionGranted()
            } else {
                onPermissionDenied()
            }
        }

    return remember(
        context,
        permissionLauncher,
        onPermissionGranted,
        onPermissionDenied
    ) {
        {
            val readGranted =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_CONTACTS
                ) == PackageManager.PERMISSION_GRANTED

            val writeGranted =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_CONTACTS
                ) == PackageManager.PERMISSION_GRANTED

            if (readGranted && writeGranted) {
                onPermissionGranted()
            } else {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_CONTACTS,
                        Manifest.permission.WRITE_CONTACTS
                    )
                )
            }
        }
    }
}
