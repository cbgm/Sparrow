package com.cbgm.sparrow.feature.media.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowOverlayHost
import com.cbgm.sparrow.core.ui.component.SparrowStaticScaffold
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Alpha
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.FunctionalColors
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.rectangle
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.media.device.MediaImage
import com.cbgm.sparrow.feature.media.device.VideoPlayer
import com.cbgm.sparrow.feature.media.presentation.model.MediaItemUi
import com.cbgm.sparrow.feature.media.presentation.model.MediaTypeUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_close
import com.cbgm.sparrow.resources.feature_media_viewer_next
import com.cbgm.sparrow.resources.feature_media_viewer_previous
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Reusable full-screen media viewer. A one-item list is the single-photo case.
 */
@Composable
fun MediaViewer(
    media: List<MediaItemUi>,
    modifier: Modifier = Modifier,
    initialIndex: Int = 0,
    onDismiss: () -> Unit,
    onEnsureMediaLoaded: (String) -> Unit = {},
    localFilePathOf: (MediaItemUi) -> String? = MediaItemUi::localFilePath,
    title: (currentIndex: Int, total: Int) -> String = { currentIndex, total ->
        "${currentIndex + 1}/$total"
    },
    topBarActions: @Composable RowScope.() -> Unit = {}
) {
    if (media.isEmpty()) return

    val safeInitialIndex = initialIndex.coerceIn(0, media.lastIndex)

    val pagerState = rememberPagerState(
        initialPage = safeInitialIndex,
        pageCount = media::size
    )

    LaunchedEffect(initialIndex, media.size) {
        val requestedIndex = initialIndex.coerceIn(0, media.lastIndex)
        if (requestedIndex != pagerState.currentPage) {
            pagerState.scrollToPage(requestedIndex)
        }
    }

    SparrowOverlayHost(
        visible = true,
        onDismissRequest = onDismiss,
        modifier = modifier.fillMaxSize(),
        horizontalPadding = MaterialTheme.spacing.zero,
        topPadding = MaterialTheme.spacing.zero,
        shape = MaterialTheme.shapes.rectangle
    ) { dismissOverlay ->
        SparrowStaticScaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = FunctionalColors.MediaBackground,
            topBar = {
                MediaViewerTopBar(
                    title = title(pagerState.currentPage, media.size),
                    onBack = dismissOverlay,
                    actions = topBarActions
                )
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    key = { page -> media[page].id }
                ) { page ->
                    MediaViewerPage(
                        media = media[page],
                        isActive = page == pagerState.currentPage,
                        onEnsureMediaLoaded = onEnsureMediaLoaded,
                        localFilePath = localFilePathOf(media[page]),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                PageArrows(pagerState = pagerState)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaViewerTopBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    SparrowTopBar(
        containerColor = FunctionalColors.MediaBackground,
        contentColor = FunctionalColors.MediaForeground,
        title = {
            Text(
                text = title
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = SparrowIcons.Close,
                    contentDescription = stringResource(Res.string.base_close)
                )
            }
        },
        actions = actions
    )
}

/** Arrows at the sides to go to the previous and next item; an arrow shows only when there is an item that way. */
@Composable
private fun BoxScope.PageArrows(pagerState: PagerState) {
    val scope = rememberCoroutineScope()
    val page = pagerState.currentPage
    if (page > 0) {
        PageArrow(
            icon = SparrowIcons.ChevronLeft,
            description = stringResource(Res.string.feature_media_viewer_previous),
            modifier = Modifier.align(Alignment.CenterStart),
            onClick = { scope.launch { pagerState.animateScrollToPage(page - 1) } }
        )
    }
    if (page < pagerState.pageCount - 1) {
        PageArrow(
            icon = SparrowIcons.ChevronRight,
            description = stringResource(Res.string.feature_media_viewer_next),
            modifier = Modifier.align(Alignment.CenterEnd),
            onClick = { scope.launch { pagerState.animateScrollToPage(page + 1) } }
        )
    }
}

@Composable
private fun PageArrow(
    icon: ImageVector,
    description: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier =
            modifier
                .padding(MaterialTheme.spacing.base)
                .background(FunctionalColors.MediaBackground.copy(alpha = Alpha.OpaqueText), CircleShape)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = FunctionalColors.MediaForeground
        )
    }
}

@Composable
private fun MediaViewerPage(
    media: MediaItemUi,
    isActive: Boolean,
    onEnsureMediaLoaded: (String) -> Unit,
    localFilePath: String?,
    modifier: Modifier = Modifier
) {
    val isLoaded = localFilePath != null

    LaunchedEffect(media.id, localFilePath) {
        if (!isLoaded) {
            onEnsureMediaLoaded(media.id)
        }
    }

    if (!isLoaded) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(FunctionalColors.MediaBackground)
        )
        return
    }

    when (media.type) {
        MediaTypeUi.IMAGE ->
            MediaImage(
                data = null,
                localFilePath = localFilePath,
                cacheKey = "media-full:${media.id}",
                contentDescription = null,
                modifier = modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )

        MediaTypeUi.VIDEO ->
            VideoPage(
                media = media,
                localFilePath = localFilePath,
                isActive = isActive,
                modifier = modifier
            )
    }
}

@Composable
private fun VideoPage(
    media: MediaItemUi,
    localFilePath: String?,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    var playRequested by remember(media.id) { mutableStateOf(false) }

    LaunchedEffect(isActive) {
        if (!isActive) playRequested = false
    }

    if (isActive && playRequested) {
        VideoPlayer(
            media = media,
            localFilePath = localFilePath,
            isActive = true,
            modifier = modifier
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(enabled = isActive) { playRequested = true },
        contentAlignment = Alignment.Center
    ) {
        MediaThumbnail(
            media = media,
            localFilePath = localFilePath,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = null,
            tint = FunctionalColors.MediaForeground,
            modifier = Modifier.size(Dimens.Media.playIconSize)
        )
    }
}

@Preview
@Composable
private fun MediaViewerPreview() {
    SparrowTheme {
        MediaViewer(
            media =
                listOf(
                    MediaItemUi(
                        id = "preview-image",
                        type = MediaTypeUi.IMAGE,
                        mimeType = "image/jpeg",
                        localFilePath = "/preview/image.jpg"
                    )
                ),
            initialIndex = 0,
            onDismiss = {},
            onEnsureMediaLoaded = {}
        )
    }
}
