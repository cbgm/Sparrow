
package com.cbgm.sparrow.navigation.routing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import com.cbgm.sparrow.core.ui.navigation.AppNavigationEvent
import com.cbgm.sparrow.core.ui.navigation.AppNavigator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest

@Suppress("ComposableNaming")
@Composable
fun NavHostController.bind(navigator: AppNavigator) {
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(navigator.navigationEvents, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            navigator.navigationEvents.collect { event ->
                when {
                    // The app's own navigation (after startup, an unlock) must not be lost: it waits for the screen.
                    // Dropped, startup stayed on its empty screen (iOS, started from the share sheet).
                    event is AppNavigationEvent.NavigateTo && event.whenSettled -> {
                        awaitCurrentEntryResumed()
                        handle(event)
                    }

                    // A tap's navigation is ignored while the current entry is transitioning (no double navigation).
                    currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED -> handle(event)
                }
            }
        }
    }
}

private fun NavHostController.handle(event: AppNavigationEvent) {
    when (event) {
        // All routes are navigated before the next frame, so only the last one is built and shown.
        is AppNavigationEvent.NavigateTo ->
            (event.below + event.route).forEachIndexed { index, destination ->
                navigate(destination) {
                    launchSingleTop = true

                    if (index == 0) {
                        event.popUpTo?.let { route ->
                            popUpTo(route) {
                                inclusive = event.inclusive
                            }
                        }
                    }
                }
            }

        AppNavigationEvent.PopBackStack -> popBackStack()

        is AppNavigationEvent.PopBackStackTo -> popBackStack(event.route, event.inclusive)
    }
}

/**
 * Waits until the current screen is shown and settled. [bind] drops navigation requested while a screen is still
 * coming in (right after startup, an unlock or the app coming back), so a navigation the app starts by itself waits
 * for this first.
 */
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun NavHostController.awaitCurrentEntryResumed() {
    currentBackStackEntryFlow
        .flatMapLatest { entry -> entry.lifecycle.currentStateFlow }
        .first { state -> state == Lifecycle.State.RESUMED }
}
