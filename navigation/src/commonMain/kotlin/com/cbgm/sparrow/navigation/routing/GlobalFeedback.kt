package com.cbgm.sparrow.navigation.routing

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.inverseError
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_close
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

// The same error after it was dismissed stays silent this long.
private const val REPEATED_ERROR_SILENCE_MILLIS = 60_000L
private const val CONFIRMATION_MILLIS = 1_000L
private const val SPARROW_FLIGHT_MILLIS = 350

private val CurveHeight = 14.dp
private val EdgeWidth = 3.dp
private val BarElevation = 6.dp

private enum class FeedbackKind { ERROR, HINT, CONFIRMATION }

/** Keep the feedback kind attached to each queued snackbar; never infer it from text. */
private data class FeedbackSnackbarVisuals(
    override val message: String,
    val kind: FeedbackKind,
    override val duration: SnackbarDuration,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = false
) : SnackbarVisuals

/** Collect for the whole lifetime of AppNavigation, independent of destinations. */
@Composable
internal fun ObserveGlobalFeedback(host: SnackbarHostState) {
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
                    FeedbackSnackbarVisuals(message = message, kind = FeedbackKind.HINT, duration = SnackbarDuration.Short)
                )
            }
        }
        launch {
            SparrowLog.confirmations.collect { message ->
                host.showSnackbar(
                    FeedbackSnackbarVisuals(
                        message = message,
                        kind = FeedbackKind.CONFIRMATION,
                        duration = SnackbarDuration.Indefinite
                    )
                )
            }
        }
    }
}

@Composable
internal fun FeedbackSnackbar(data: SnackbarData) {
    when ((data.visuals as? FeedbackSnackbarVisuals)?.kind) {
        FeedbackKind.CONFIRMATION -> FeedbackPill(data)
        FeedbackKind.ERROR -> FeedbackBar(data, accent = MaterialTheme.colorScheme.inverseError)
        else -> FeedbackBar(data, accent = MaterialTheme.colorScheme.inversePrimary)
    }
}

@Composable
private fun FeedbackBar(
    data: SnackbarData,
    accent: Color
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = -EdgeWidth)
                .shadow(BarElevation, CurvedTopShape)
                .background(accent, CurvedTopShape)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CurvedTopShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface
        ) {
            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(start = MaterialTheme.spacing.medium, top = CurveHeight, end = MaterialTheme.spacing.base),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlyingSparrow(color = accent)
                Text(
                    text = data.visuals.message,
                    modifier = Modifier.weight(1f).padding(MaterialTheme.spacing.small),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (data.visuals.withDismissAction) {
                    IconButton(onClick = data::dismiss) {
                        Icon(imageVector = SparrowIcons.Close, contentDescription = stringResource(Res.string.base_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackPill(data: SnackbarData) {
    LaunchedEffect(data) {
        delay(CONFIRMATION_MILLIS.milliseconds)
        data.dismiss()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = MaterialTheme.spacing.medium),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = BarElevation
        ) {
            Row(
                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.base),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlyingSparrow(color = MaterialTheme.colorScheme.inversePrimary)
                Text(
                    text = data.visuals.message,
                    modifier = Modifier.padding(start = MaterialTheme.spacing.base),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

/** The sparrow flies in from the left, two speed lines behind it. */
@Composable
private fun FlyingSparrow(color: Color) {
    val flight = remember { Animatable(0f) }
    LaunchedEffect(Unit) { flight.animateTo(1f, tween(SPARROW_FLIGHT_MILLIS)) }
    Row(
        modifier = Modifier.graphicsLayer {
            translationX = (flight.value - 1f) * size.width
            alpha = flight.value
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(width = 14.dp, height = 10.dp)) {
            val stroke = 1.5.dp.toPx()
            val upper = size.height * 0.3f
            val lower = size.height * 0.75f
            drawLine(color, Offset(0f, upper), Offset(size.width, upper), stroke, StrokeCap.Round)
            drawLine(color, Offset(size.width * 0.4f, lower), Offset(size.width, lower), stroke, StrokeCap.Round)
        }
        Icon(
            imageVector = SparrowIcons.Sparrow,
            contentDescription = null,
            modifier = Modifier.padding(start = 4.dp).size(width = 36.dp, height = 12.dp),
            tint = color
        )
    }
}

/** Flat bottom; the top edge bows up towards the middle. */
private object CurvedTopShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val rise = with(density) { CurveHeight.toPx() }
        val path =
            Path().apply {
                moveTo(0f, rise)
                quadraticTo(size.width / 2f, -rise, size.width, rise)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
        return Outline.Generic(path)
    }
}
