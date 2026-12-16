package com.cbgm.sparrow.core.ui.navigation

sealed interface AppNavigationEvent {
    /** [below] are put on the back stack under [route] without being shown first. */
    data class NavigateTo(
        val route: AppRoute,
        val popUpTo: AppRoute? = null,
        val inclusive: Boolean = false,
        val below: List<AppRoute> = emptyList()
    ) : AppNavigationEvent

    data object PopBackStack : AppNavigationEvent

    data class PopBackStackTo(
        val route: AppRoute,
        val inclusive: Boolean = false
    ) : AppNavigationEvent
}
