package com.cbgm.sparrow.feature.media.device

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.os.ext.SdkExtensions
import android.widget.photopicker.EmbeddedPhotoPickerFeatureInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresExtension
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.photopicker.compose.EmbeddedPhotoPicker
import androidx.photopicker.compose.ExperimentalPhotoPickerComposeApi
import androidx.photopicker.compose.rememberEmbeddedPhotoPickerState
import com.cbgm.sparrow.core.ui.component.SparrowOverlayHost
import com.cbgm.sparrow.core.ui.component.SparrowStaticScaffold
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.rectangle
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.media.domain.model.GalleryMedia
import com.cbgm.sparrow.feature.media.domain.model.GalleryPickerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberGalleryPickerLauncher(
    config: GalleryPickerConfig,
    selectedSourceReferences: List<String>,
    strings: GalleryPickerStrings,
    onMediaSelected: (List<GalleryMedia>) -> Unit,
    onDismissed: () -> Unit,
    onError: (String) -> Unit
): GalleryPickerLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentConfig = rememberUpdatedState(config)
    val currentOnMediaSelected = rememberUpdatedState(onMediaSelected)
    val currentOnDismissed = rememberUpdatedState(onDismissed)
    val currentOnError = rememberUpdatedState(onError)
    var isEmbeddedPickerVisible by remember { mutableStateOf(false) }

    fun handleSelection(
        uris: List<Uri>,
        emptyMeansDismissed: Boolean
    ) {
        if (uris.isEmpty()) {
            if (emptyMeansDismissed) {
                currentOnDismissed.value()
            } else {
                currentOnMediaSelected.value(emptyList())
            }
            return
        }

        scope.launch {
            safeCall(logFailure = false) {
                withContext(Dispatchers.IO) {
                    uris
                        .distinctBy(Uri::toString)
                        .take(currentConfig.value.maxItems)
                        .map { uri -> decodeGalleryMedia(context, uri, currentConfig.value) }
                }
            }.onSuccess(currentOnMediaSelected.value)
                .onFailure { error ->
                    SparrowLog.error("GalleryPicker", "Media operation failed", error)

                    currentOnError.value(error.message ?: "Selected gallery media could not be read")
                }
        }
    }

    val singleLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            handleSelection(listOfNotNull(uri), emptyMeansDismissed = true)
        }

    val multipleLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickMultipleVisualMedia(config.maxItems.coerceAtLeast(2))
        ) { uris ->
            handleSelection(uris, emptyMeansDismissed = true)
        }

    if (isEmbeddedPickerVisible && supportsEmbeddedPhotoPicker()) {
        EmbeddedGalleryPickerDialog(
            maxItems = config.maxItems,
            imagesOnly = config.imagesOnly,
            selectedSourceReferences = selectedSourceReferences,
            strings = strings,
            onSelectionComplete = { uris ->
                isEmbeddedPickerVisible = false
                handleSelection(uris, emptyMeansDismissed = false)
            },
            onDismissed = {
                isEmbeddedPickerVisible = false
                currentOnDismissed.value()
            },
            onError = { message ->
                isEmbeddedPickerVisible = false
                currentOnError.value(message)
            }
        )
    }

    return remember(singleLauncher, multipleLauncher, config.maxItems, config.imagesOnly) {
        GalleryPickerLauncher(
            launch = {
                if (supportsEmbeddedPhotoPicker()) {
                    isEmbeddedPickerVisible = true
                } else {
                    val request =
                        PickVisualMediaRequest(
                            if (config.imagesOnly) {
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            } else {
                                ActivityResultContracts.PickVisualMedia.ImageAndVideo
                            }
                        )
                    if (config.maxItems == 1) {
                        singleLauncher.launch(request)
                    } else {
                        multipleLauncher.launch(request)
                    }
                }
            }
        )
    }
}

@SuppressLint("NewApi")
@OptIn(ExperimentalPhotoPickerComposeApi::class)
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@RequiresExtension(extension = Build.VERSION_CODES.UPSIDE_DOWN_CAKE, version = EMBEDDED_PICKER_EXTENSION)
@Composable
private fun EmbeddedGalleryPickerDialog(
    maxItems: Int,
    imagesOnly: Boolean,
    selectedSourceReferences: List<String>,
    strings: GalleryPickerStrings,
    onSelectionComplete: (List<Uri>) -> Unit,
    onDismissed: () -> Unit,
    onError: (String) -> Unit
) {
    val initialUris =
        remember(selectedSourceReferences) {
            selectedSourceReferences
                .map(Uri::parse)
                .toSet()
        }
    var currentSelection by remember(initialUris) { mutableStateOf(initialUris) }

    val pickerState =
        rememberEmbeddedPhotoPickerState(
            initialExpandedValue = true,
            initialMediaSelection = initialUris,
            onSessionError = { error ->
                onError(error.message ?: "Gallery picker could not be opened")
            },
            onUriPermissionGranted = { uris ->
                currentSelection = currentSelection + uris
            },
            onUriPermissionRevoked = { uris ->
                currentSelection = currentSelection - uris.toSet()
            },
            onSelectionComplete = {
                onSelectionComplete(currentSelection.toList())
            }
        )

    val featureInfo =
        remember(maxItems, imagesOnly) {
            EmbeddedPhotoPickerFeatureInfo.Builder()
                .setMaxSelectionLimit(maxItems)
                .setMimeTypes(if (imagesOnly) mutableListOf("image/*") else mutableListOf("image/*", "video/*"))
                .setOrderedSelection(true)
                .build()
        }

    val closePicker = {
        if (currentSelection.isEmpty()) {
            onSelectionComplete(emptyList())
        } else {
            onDismissed()
        }
    }

    SparrowOverlayHost(
        visible = true,
        onDismissRequest = closePicker,
        modifier = Modifier.fillMaxSize(),
        horizontalPadding = MaterialTheme.spacing.zero,
        topPadding = MaterialTheme.spacing.zero,
        shape = MaterialTheme.shapes.rectangle
    ) { dismissOverlay ->
        SparrowStaticScaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                SparrowTopBar(
                    title = {
                        Text(
                            text = strings.title
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (currentSelection.isEmpty()) {
                                    onSelectionComplete(emptyList())
                                } else {
                                    dismissOverlay()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = SparrowIcons.Close,
                                contentDescription = strings.closeContentDescription
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            EmbeddedPhotoPicker(
                state = pickerState,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                embeddedPhotoPickerFeatureInfo = featureInfo
            )
        }
    }
}

private fun supportsEmbeddedPhotoPicker(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) >= EMBEDDED_PICKER_EXTENSION

private const val EMBEDDED_PICKER_EXTENSION = 15
