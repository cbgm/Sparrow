package com.cbgm.sparrow.navigation.routing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cbgm.sparrow.core.ui.navigation.AppNavigator
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockRequiredUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveIdentityKeysUsableUseCase
import com.cbgm.sparrow.feature.messaging.domain.model.PhoneNumberBindingStatus
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObservePhoneNumberBindingUseCase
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
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.app_connection_offline_hint
import com.cbgm.sparrow.resources.app_connection_reconnected_hint
import com.cbgm.sparrow.resources.app_phone_network_unverified_hint
import com.cbgm.sparrow.startup.domain.model.AppConnectionAvailability
import com.cbgm.sparrow.startup.domain.usecase.ObserveAppConnectionAvailabilityUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds

// Longer than one circuit rebuild (a 5 s wait plus building): a single dropped circuit is not "offline".
private const val OFFLINE_HINT_DELAY_MILLIS = 15_000L

// The same error after it was dismissed stays silent this long.
private const val REPEATED_ERROR_SILENCE_MILLIS = 60_000L

private enum class FeedbackKind { ERROR, HINT }

/** Keep the feedback kind attached to each queued snackbar; never infer it from text. */
private data class FeedbackSnackbarVisuals(
    override val message: String,
    val kind: FeedbackKind,
    override val duration: SnackbarDuration,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = false
) : SnackbarVisuals

private val errorSnackbarColor = Color(0xFFB3261E)

@Composable
fun AppNavigation(
    onStartupContentReady: () -> Unit = {},
    notificationNavigationController: NotificationNavigationController = koinInject(),
    resolveNotificationConversation: ResolveNotificationConversationUseCase = koinInject(),
    navigator: AppNavigator = koinInject(),
    observeAppConnectionAvailability: ObserveAppConnectionAvailabilityUseCase = koinInject(),
    observeAppLockRequired: ObserveAppLockRequiredUseCase = koinInject(),
    observeIdentityKeysUsable: ObserveIdentityKeysUsableUseCase = koinInject(),
    observePhoneNumberBinding: ObservePhoneNumberBindingUseCase = koinInject(),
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

    ObserveConnectionSnackbar(
        startupComplete = startupComplete,
        observeAppConnectionAvailability = observeAppConnectionAvailability
    )

    // After a switch to another network the number has to be verified there; say so once per app start.
    val phoneUnverifiedHint = stringResource(Res.string.app_phone_network_unverified_hint)
    LaunchedEffect(startupComplete) {
        if (!startupComplete) return@LaunchedEffect
        observePhoneNumberBinding().first { status -> status == PhoneNumberBindingStatus.NEEDS_VERIFICATION }
        SparrowLog.hint(phoneUnverifiedHint)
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
            modifier = Modifier.align(Alignment.BottomCenter)
        ) { data ->
            val isError = (data.visuals as? FeedbackSnackbarVisuals)?.kind == FeedbackKind.ERROR
            Snackbar(
                snackbarData = data,
                containerColor = if (isError) errorSnackbarColor else Color.White,
                contentColor = if (isError) Color.White else Color.Black
            )
        }
    }
}

/** Collect for the whole lifetime of AppNavigation, independent of destinations. */
@Composable
private fun ObserveGlobalFeedback(
    host: SnackbarHostState
) {
    LaunchedEffect(host) {
        launch {
            // An error stays until the user dismisses it; the same text arriving again meanwhile or right after is
            // not shown a second time.
            var lastMessage: String? = null
            var lastDismissedAt = 0L
            SparrowLog.errors.collect { message ->
                val now = SystemClock.nowEpochMilliseconds()
                if (message == lastMessage && now - lastDismissedAt < REPEATED_ERROR_SILENCE_MILLIS) return@collect
                lastMessage = message
                host.showSnackbar(
                    FeedbackSnackbarVisuals(
                        message = message,
                        kind = FeedbackKind.ERROR,
                        duration = SnackbarDuration.Indefinite,
                        withDismissAction = true
                    )
                )
                lastDismissedAt = SystemClock.nowEpochMilliseconds()
            }
        }
        launch {
            SparrowLog.hints.collect { message ->
                host.showSnackbar(
                    FeedbackSnackbarVisuals(
                        message = message,
                        kind = FeedbackKind.HINT,
                        duration = SnackbarDuration.Short
                    )
                )
            }
        }
    }
}

@Composable
private fun ObserveConnectionSnackbar(
    startupComplete: Boolean,
    observeAppConnectionAvailability: ObserveAppConnectionAvailabilityUseCase
) {
    val offlineHint = stringResource(
        Res.string.app_connection_offline_hint
    )

    val reconnectedHint = stringResource(
        Res.string.app_connection_reconnected_hint
    )

    LaunchedEffect(
        startupComplete,
        offlineHint,
        reconnectedHint
    ) {
        if (!startupComplete) return@LaunchedEffect

        var connectionUnavailable = false
        var offlineHintWasShown = false

        var pendingOfflineHintJob: Job? = null

        fun scheduleOfflineHint() {
            pendingOfflineHintJob?.cancel()

            pendingOfflineHintJob = launch {
                // Do not report a transient Connecting state as offline.
                delay(OFFLINE_HINT_DELAY_MILLIS.milliseconds)

                offlineHintWasShown = true

                SparrowLog.hint(offlineHint)
            }
        }

        observeAppConnectionAvailability().collect { availability ->
            when {
                availability == AppConnectionAvailability.UNAVAILABLE &&
                    !connectionUnavailable -> {
                    connectionUnavailable = true
                    offlineHintWasShown = false

                    scheduleOfflineHint()
                }

                availability == AppConnectionAvailability.AVAILABLE &&
                    connectionUnavailable -> {
                    connectionUnavailable = false

                    pendingOfflineHintJob?.cancel()
                    // Do not announce a reconnection if the offline hint
                    // was never displayed.
                    if (offlineHintWasShown) {
                        offlineHintWasShown = false

                        SparrowLog.hint(reconnectedHint)
                    }
                }
            }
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
