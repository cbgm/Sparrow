package com.cbgm.sparrow.feature.polls.presentation.create

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessageAttachmentPolicy
import com.cbgm.sparrow.feature.media.presentation.model.MediaSourceUi
import com.cbgm.sparrow.feature.media.presentation.selection.rememberMediaSelectionLauncher
import com.cbgm.sparrow.feature.polls.domain.model.PollConstants
import com.cbgm.sparrow.feature.polls.presentation.create.model.CreatePollUiEvent
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CreatePollRoute(
    viewModel: CreatePollViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // The process may end while the app is in the background: the draft is saved right away, not a second later.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.saveDraftNow()
    }

    val mediaLauncher =
        rememberMediaSelectionLauncher(
            maxItems = PollConstants.MAX_MEDIA_ITEMS,
            galleryImagesOnly = true,
            maxImageDimension = MessageAttachmentPolicy.MAX_IMAGE_DIMENSION,
            maxImageBytes = MessageAttachmentPolicy.MAX_IMAGE_BYTES,
            maxVideoBytes = MessageAttachmentPolicy.MAX_VIDEO_BYTES,
            maxFileBytes = MessageAttachmentPolicy.MAX_FILE_BYTES,
            selectedMedia = uiState.media,
            onResult = { viewModel.onUiEvent(CreatePollUiEvent.MediaSelectionChanged(it)) },
            onFilePickerSessionStarted = {}
        )

    CreatePollScreen(
        uiState = uiState,
        onUiEvent = viewModel::onUiEvent,
        onAddMedia = { mediaLauncher.launch(MediaSourceUi.GALLERY) }
    )
}
