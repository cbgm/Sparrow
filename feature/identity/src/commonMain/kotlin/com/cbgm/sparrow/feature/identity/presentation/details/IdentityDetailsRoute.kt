package com.cbgm.sparrow.feature.identity.presentation.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.common_copied
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun IdentityDetailsRoute(
    modifier: Modifier = Modifier,
    viewModel: IdentityDetailsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    IdentityDetailsScreen(
        uiState = uiState,
        onUiEvent = { event ->
            viewModel.onUiEvent(event)
        },
        onTextCopied = { viewModel.showConfirmation(Res.string.common_copied) },
        modifier = modifier
    )
}
