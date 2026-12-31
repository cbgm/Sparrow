package com.cbgm.sparrow.navigation.routing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cbgm.sparrow.core.ui.navigation.AppNavigator
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockRequiredUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveIdentityKeysUsableUseCase
import com.cbgm.sparrow.feature.notification.domain.model.NotificationConversationTarget
import com.cbgm.sparrow.feature.notification.domain.usecase.ResolveNotificationConversationUseCase
import com.cbgm.sparrow.feature.notification.presentation.navigation.NotificationNavigationController
import com.cbgm.sparrow.feature.notification.presentation.navigation.NotificationNavigationTarget
import com.cbgm.sparrow.feature.share.domain.usecase.ObservePendingShareUseCase
import com.cbgm.sparrow.navigation.routing.graph.attachmentsNavGraph
import com.cbgm.sparrow.navigation.routing.graph.chatsNavGraph
import com.cbgm.sparrow.navigation.routing.graph.contactsNavGraph
import com.cbgm.sparrow.navigation.routing.graph.identityNavGraph
import com.cbgm.sparrow.navigation.routing.graph.inviteNavGraph
import com.cbgm.sparrow.navigation.routing.graph.mainNavGraph
import com.cbgm.sparrow.navigation.routing.graph.mediaNavGraph
import com.cbgm.sparrow.navigation.routing.graph.settingsNavGraph
import com.cbgm.sparrow.navigation.routing.graph.startupNavGraph
import org.koin.compose.koinInject

@Composable
fun AppNavigation(
    onStartupContentReady: () -> Unit = {},
    notificationNavigationController: NotificationNavigationController = koinInject(),
    resolveNotificationConversation: ResolveNotificationConversationUseCase = koinInject(),
    navigator: AppNavigator = koinInject(),
    observeAppLockRequired: ObserveAppLockRequiredUseCase = koinInject(),
    observeIdentityKeysUsable: ObserveIdentityKeysUsableUseCase = koinInject(),
    observePendingShare: ObservePendingShareUseCase = koinInject()
) {
    val navController = rememberNavController()

    val pendingNotificationTarget by notificationNavigationController
        .pendingTarget
        .collectAsStateWithLifecycle()

    var startupComplete by rememberSaveable {
        mutableStateOf(false)
    }

    val snackbarHostState = remember {
        SnackbarHostState()
    }

    navController.bind(navigator)

    ObserveGlobalFeedback(snackbarHostState)

    val lockRequired by observeAppLockRequired().collectAsStateWithLifecycle(initialValue = false)
    val identityKeysUsable by observeIdentityKeysUsable().collectAsStateWithLifecycle(initialValue = true)

    // Keys lost while running: startup runs again and offers restore or reset.
    LaunchedEffect(startupComplete, identityKeysUsable) {
        if (startupComplete && !identityKeysUsable) {
            navigator.navigateTo(AppRoute.Startup, popUpTo = AppRoute.Main, inclusive = true, whenSettled = true)
        }
    }
    val currentEntry by navController.currentBackStackEntryAsState()
    val lockShown = currentEntry?.destination?.hasRoute<AppRoute.AppLock>() == true

    // Startup shows the first lock itself; afterwards a lock that comes back covers the current screen.
    LaunchedEffect(startupComplete, lockRequired) {
        if (startupComplete && lockRequired) navigator.navigateTo(AppRoute.AppLock, whenSettled = true)
    }

    val unlocked = startupComplete && !lockRequired && !lockShown

    // A notification opens its chat only once the app is unlocked.
    HandlePendingNotificationNavigation(
        pendingNotificationTarget = pendingNotificationTarget,
        startupComplete = unlocked,
        navController = navController,
        notificationNavigationController = notificationNavigationController,
        resolveNotificationConversation = resolveNotificationConversation,
        navigator = navigator
    )

    // What another app shared opens "Send to", also only once the app is unlocked.
    val pendingShare by remember { observePendingShare() }.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(pendingShare?.id, unlocked) {
        if (pendingShare == null || !unlocked) return@LaunchedEffect
        navController.awaitCurrentEntryResumed()
        if (navController.currentDestination?.hasRoute<AppRoute.ShareTarget>() == true) return@LaunchedEffect
        navigator.navigateTo(AppRoute.ShareTarget, popUpTo = AppRoute.Main, whenSettled = true)
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        NavHost(
            navController = navController,
            startDestination = AppRoute.Startup,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            startupNavGraph(
                onStartupReady = { startupComplete = true },
                onStartupContentReady = onStartupContentReady,
                // A share waiting behind the lock opens right away instead of showing the screen below first.
                onAppLockUnlocked = {
                    if (pendingShare != null) {
                        navigator.navigateTo(AppRoute.ShareTarget, popUpTo = AppRoute.Main, whenSettled = true)
                    } else {
                        navigator.popBackStack()
                    }
                }
            )

            mainNavGraph(onContentReady = onStartupContentReady)

            chatsNavGraph()
            attachmentsNavGraph()
            mediaNavGraph()
            contactsNavGraph()
            inviteNavGraph()
            identityNavGraph()
            settingsNavGraph()
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        ) { data ->
            FeedbackSnackbar(data)
        }
    }
}

@Composable
private fun HandlePendingNotificationNavigation(
    pendingNotificationTarget: NotificationNavigationTarget?,
    startupComplete: Boolean,
    navController: NavHostController,
    notificationNavigationController: NotificationNavigationController,
    resolveNotificationConversation: ResolveNotificationConversationUseCase,
    navigator: AppNavigator
) {
    LaunchedEffect(
        pendingNotificationTarget,
        startupComplete
    ) {
        val target = pendingNotificationTarget
            ?: return@LaunchedEffect

        if (!startupComplete) return@LaunchedEffect

        navController.awaitCurrentEntryResumed()

        when (target) {
            is NotificationNavigationTarget.Conversation -> {
                when (
                    val conversation = resolveNotificationConversation(
                        conversationId = target.conversationId
                    ).onFailure { error ->
                        SparrowLog.error("AppNavigation", "Notification target not resolved", error)
                    }.getOrNull()
                ) {
                    is NotificationConversationTarget.Direct -> {
                        navigator.navigateTo(
                            route = AppRoute.Chat(
                                conversationId = conversation.conversationId,
                                contactId = conversation.contactId,
                                contactName = conversation.contactName
                            ),
                            popUpTo = AppRoute.Main,
                            whenSettled = true
                        )
                    }

                    is NotificationConversationTarget.Group -> {
                        navigator.navigateTo(
                            route = AppRoute.GroupConversation(
                                conversationId = conversation.conversationId
                            ),
                            popUpTo = AppRoute.Main,
                            whenSettled = true
                        )
                    }

                    null -> Unit
                }
            }
        }

        notificationNavigationController.consume(target)
    }
}
