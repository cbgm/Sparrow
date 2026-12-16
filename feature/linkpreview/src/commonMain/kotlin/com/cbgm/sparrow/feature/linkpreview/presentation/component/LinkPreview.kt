package com.cbgm.sparrow.feature.linkpreview.presentation.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.core.ui.component.SparrowImage
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.linkpreview.presentation.LinkPreviewViewModel
import com.cbgm.sparrow.feature.linkpreview.presentation.model.LinkPreviewUi
import com.cbgm.sparrow.feature.linkpreview.presentation.model.LinkPreviewUiState
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The preview of a link, made to fill a chat bubble to its edges: the picture spans the full width without own corners
 * or background, site, title and description follow with [textPadding] on both sides so they line up with the
 * bubble's text.
 */
@Composable
fun LinkPreview(
    url: String,
    textPadding: Dp,
    modifier: Modifier = Modifier
) {
    val viewModel =
        koinViewModel<LinkPreviewViewModel>(key = "link-preview:$url") {
            parametersOf(url)
        }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LinkPreviewContent(
        url = url,
        uiState = uiState,
        textPadding = textPadding,
        modifier = modifier
    )
}

@Composable
private fun LinkPreviewContent(
    url: String,
    uiState: LinkPreviewUiState,
    textPadding: Dp,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current

    Column(modifier = modifier.fillMaxWidth()) {
        when (uiState) {
            LinkPreviewUiState.Loading ->
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            is LinkPreviewUiState.Success ->
                LinkPreviewSuccess(
                    preview = uiState.preview,
                    url = url,
                    textPadding = textPadding,
                    onClick = { uriHandler.openUri(url) }
                )

            is LinkPreviewUiState.Error ->
                LinkPreviewFallback(url = url, textPadding = textPadding, onClick = { uriHandler.openUri(url) })
        }
    }
}

@Composable
private fun LinkPreviewSuccess(
    preview: LinkPreviewUi,
    url: String,
    textPadding: Dp,
    onClick: () -> Unit
) {
    if (preview.imageBytes != null) {
        LinkPreviewCard(preview = preview, textPadding = textPadding, onClick = onClick)
    } else {
        // No image is a normal outcome, not an error or snackbar event.
        LinkPreviewFallback(url = url, textPadding = textPadding, onClick = onClick)
    }
}

@Composable
private fun LinkPreviewFallback(
    url: String,
    textPadding: Dp,
    onClick: () -> Unit
) {
    Text(
        text = url,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = textPadding, vertical = MaterialTheme.spacing.micro),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun LinkPreviewCard(
    preview: LinkPreviewUi,
    textPadding: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBytes = preview.imageBytes ?: return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        SparrowImage(
            model = imageBytes,
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .height(PREVIEW_IMAGE_HEIGHT),
            contentScale = ContentScale.Crop,
            memoryCacheKey = "link-preview:${preview.url}"
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = textPadding, end = textPadding, top = MaterialTheme.spacing.base),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.micro)
        ) {
            preview.siteName?.takeIf(String::isNotBlank)?.let { site ->
                Text(
                    text = site,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            preview.title?.takeIf(String::isNotBlank)?.let { title ->
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            preview.description?.takeIf(String::isNotBlank)?.let { description ->
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private val PREVIEW_IMAGE_HEIGHT = 140.dp

@Preview
@Composable
private fun LinkPreviewContentPreview() {
    SparrowTheme {
        LinkPreviewContent(
            url = "https://example.com/article",
            textPadding = 16.dp,
            uiState =
                LinkPreviewUiState.Success(
                    LinkPreviewUi(
                        url = "https://example.com/article",
                        title = "Example article",
                        description = "A short description of the linked page.",
                        siteName = "Example",
                        imageBytes = byteArrayOf()
                    )
                )
        )
    }
}
