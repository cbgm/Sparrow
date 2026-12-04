package com.cbgm.sparrow.feature.media.presentation.filepicker

import androidx.compose.runtime.Composable

/**
 * Sparrow's own file browser, registered only by builds that include `:feature:media:filebrowser` (the website build).
 * Without it the file picker uses the system file picker, which needs no storage permission.
 */
fun interface FileBrowserProvider {
    @Composable
    fun Content()
}
