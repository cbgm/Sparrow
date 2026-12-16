package com.cbgm.sparrow.core.ui.navigation

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class AppNavigator {
    private val _navigationEvents =
        MutableSharedFlow<AppNavigationEvent>(
            replay = 0,
            extraBufferCapacity = 1
        )

    val navigationEvents: SharedFlow<AppNavigationEvent> = _navigationEvents.asSharedFlow()

    fun navigateTo(route: AppRoute) {
        _navigationEvents.tryEmit(AppNavigationEvent.NavigateTo(route))
    }

    /** [below] go on the back stack under [route] (back leads there) without being shown or built first. */
    fun navigateTo(
        route: AppRoute,
        popUpTo: AppRoute? = null,
        inclusive: Boolean = false,
        below: List<AppRoute> = emptyList()
    ) {
        _navigationEvents.tryEmit(
            AppNavigationEvent.NavigateTo(
                route = route,
                popUpTo = popUpTo,
                inclusive = inclusive,
                below = below
            )
        )
    }

    fun popBackStack() {
        _navigationEvents.tryEmit(AppNavigationEvent.PopBackStack)
    }

    fun popBackStackTo(
        route: AppRoute,
        inclusive: Boolean = false
    ) {
        _navigationEvents.tryEmit(
            AppNavigationEvent.PopBackStackTo(
                route = route,
                inclusive = inclusive
            )
        )
    }
}
