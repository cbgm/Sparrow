package com.cbgm.sparrow.feature.media.device

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall

/** The Storage Access Framework picker: no storage permission, access only to the chosen documents. */
@Composable
actual fun rememberSystemFilePickerLauncher(
    allowsMultiple: Boolean,
    onPicked: (List<String>) -> Unit,
    onError: (String) -> Unit
): SystemFilePickerLauncher {
    val currentOnPicked = rememberUpdatedState(onPicked)
    val currentOnError = rememberUpdatedState(onError)
    val single =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            currentOnPicked.value(listOfNotNull(uri?.toString()))
        }
    val multiple =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            currentOnPicked.value(uris.map { uri -> uri.toString() })
        }
    return remember(allowsMultiple, single, multiple) {
        object : SystemFilePickerLauncher {
            override fun launch() {
                safeCall(logFailure = false) {
                    if (allowsMultiple) multiple.launch(ALL_TYPES) else single.launch(ALL_TYPES)
                }.onFailure { error ->
                    SparrowLog.error("SystemFilePicker", "The file picker could not be opened", error)
                    currentOnError.value(error.message ?: "The file picker could not be opened")
                }
            }
        }
    }
}

private val ALL_TYPES = arrayOf("*/*")
