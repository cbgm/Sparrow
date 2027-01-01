package com.cbgm.sparrow.core.ui.navigation

sealed interface AppNavigationEvent {
    /**
     * [below] are put on the back stack under [route] without being shown first. A navigation the app starts by itself
     * ([whenSettled]) waits until the current screen has settled instead of being dropped while it is still coming in.
     */
    data class NavigateTo(
        val route: AppRoute,
        val popUpTo: AppRoute? = null,
        val inclusive: Boolean = false,
        val below: List<AppRoute> = emptyList(),
        val whenSettled: Boolean = false
    ) : AppNavigationEvent

    data object PopBackStack : AppNavigationEvent

    data class PopBackStackTo(
        val route: AppRoute,
        val inclusive: Boolean = false
    ) : AppNavigationEvent
}
