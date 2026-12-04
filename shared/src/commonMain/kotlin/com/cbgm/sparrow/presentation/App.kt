package com.cbgm.sparrow.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.core.ui.locale.AppLocaleEnvironment
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.feature.onboarding.presentation.localnetwork.LocalNetworkAccess
import com.cbgm.sparrow.navigation.routing.AppNavigation
import org.koin.compose.viewmodel.koinViewModel
import kotlin.random.Random

/**
 * Differs in every process. Saved screen state is keyed by it, so a process that Android restarted in the
 * background does not restore the old screens past startup and the app lock.
 */
private val processKey = Random.nextLong()

@Composable
fun App(
    onReleaseNativeSplash: () -> Unit = {},
    onAppLockEnabledChanged: (Boolean) -> Unit = {},
    appViewModel: AppViewModel = koinViewModel()
) {
    ObserveAppLifecycle(appViewModel = appViewModel)

    val appLockEnabled by appViewModel.appLockEnabled.collectAsStateWithLifecycle(initialValue = false)
    LaunchedEffect(appLockEnabled) { onAppLockEnabledChanged(appLockEnabled) }

    AppLocaleEnvironment {
        SparrowTheme {
            LocalNetworkAccess()
            PhoneWidthContent {
                key(processKey) {
                    AppNavigation(
                        onStartupContentReady = onReleaseNativeSplash
                    )
                }
            }
        }
    }
}

/**
 * The app has one layout, made for phones held upright. On a wider window (a tablet, an unfolded foldable, where
 * Android ignores the portrait lock) it stays [Dimens.AppWindow.maxContentWidth] wide and centered instead of
 * stretching; the sides show the theme's background.
 */
@Composable
private fun PhoneWidthContent(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(modifier = Modifier.fillMaxHeight().widthIn(max = Dimens.AppWindow.maxContentWidth)) {
            content()
        }
    }
}

@Composable
private fun ObserveAppLifecycle(appViewModel: AppViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, appViewModel) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> appViewModel.onAppVisible()
                    Lifecycle.Event.ON_STOP -> appViewModel.onAppHidden()
                    else -> Unit
                }
            }

        lifecycleOwner.lifecycle.addObserver(observer)

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            appViewModel.onAppVisible()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            appViewModel.onAppHidden()
        }
    }
}
