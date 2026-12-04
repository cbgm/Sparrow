package com.cbgm.sparrow.navigation.routing.graph

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.feature.media.presentation.filepicker.FilePickerRoute

fun NavGraphBuilder.mediaNavGraph() {
    // The system file picker opens on top at once, so this screen appears and goes without a slide.
    composable<AppRoute.FilePicker>(
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None }
    ) {
        FilePickerRoute()
    }
}
