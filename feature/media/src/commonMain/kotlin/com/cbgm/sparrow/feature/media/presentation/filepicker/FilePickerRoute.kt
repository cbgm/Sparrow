package com.cbgm.sparrow.feature.media.presentation.filepicker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.compose.getKoin

/** Sparrow's own file browser when this build includes it ([FileBrowserProvider]), otherwise the system file picker. */
@Composable
fun FilePickerRoute() {
    val koin = getKoin()
    val fileBrowser = remember(koin) { koin.getOrNull<FileBrowserProvider>() }
    if (fileBrowser != null) fileBrowser.Content() else SystemFilePickerRoute()
}
