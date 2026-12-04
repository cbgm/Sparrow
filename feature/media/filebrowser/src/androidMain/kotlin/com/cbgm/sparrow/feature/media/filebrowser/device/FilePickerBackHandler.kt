package com.cbgm.sparrow.feature.media.filebrowser.device

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
fun FilePickerBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit
) {
    BackHandler(enabled = enabled, onBack = onBack)
}
