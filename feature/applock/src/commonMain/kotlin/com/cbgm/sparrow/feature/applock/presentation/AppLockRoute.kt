package com.cbgm.sparrow.feature.applock.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.feature.applock.device.AppLockBackHandler
import com.cbgm.sparrow.feature.applock.presentation.model.AppLockUiState
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AppLockRoute(
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppLockViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val state = uiState

    LaunchedEffect(state is AppLockUiState.Unlocked) {
        if (state is AppLockUiState.Unlocked) onUnlocked()
    }
    AppLockScreen(
        uiState = state,
        onPatternDrawn = viewModel::onPatternDrawn,
        modifier = modifier
    )

    if (state is AppLockUiState.LockScreen) {
        AppLockBackHandler()
    }
}
