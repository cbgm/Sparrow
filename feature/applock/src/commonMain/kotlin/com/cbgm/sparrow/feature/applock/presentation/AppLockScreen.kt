package com.cbgm.sparrow.feature.applock.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.BlockScreenshotEffect
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.circle
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.applock.presentation.model.AppLockUiState
import com.cbgm.sparrow.feature.applock.presentation.model.PatternError
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_applock_draw_unlock_pattern
import com.cbgm.sparrow.resources.feature_applock_pattern_too_short
import com.cbgm.sparrow.resources.feature_applock_pattern_verification_failed
import com.cbgm.sparrow.resources.feature_applock_wipe_failed
import com.cbgm.sparrow.resources.feature_applock_wiped_data
import com.cbgm.sparrow.resources.feature_applock_wiping_data
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun AppLockScreen(
    uiState: AppLockUiState,
    onPatternDrawn: (List<Int>) -> Unit,
    modifier: Modifier = Modifier
) {
    when (uiState) {
        AppLockUiState.Loading -> Surface(modifier = modifier.fillMaxSize()) { }
        AppLockUiState.Unlocked -> Unit
        is AppLockUiState.LockScreen -> {
            BlockScreenshotEffect(enabled = true)

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(MaterialTheme.spacing.screenPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when (val state = uiState) {
                    AppLockUiState.Wiping -> {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                        Text(stringResource(Res.string.feature_applock_wiping_data))
                    }

                    AppLockUiState.Wiped -> {
                        Text(stringResource(Res.string.feature_applock_wiped_data))
                    }

                    is AppLockUiState.Locked -> LockedContent(state = state, onPatternDrawn = onPatternDrawn)
                }
            }
        }
    }
}

/**
 * A wrong pattern speaks through the grid alone: it stays on the grid in the error color for a moment while the grid
 * shakes and the phone vibrates, then the grid is empty again. Only errors the pattern cannot show (too short, a failed
 * check or erase) appear as a short chip below the grid, in space that is always kept, so nothing moves.
 */
@Composable
private fun LockedContent(
    state: AppLockUiState.Locked,
    onPatternDrawn: (List<Int>) -> Unit
) {
    var heldPattern by remember { mutableStateOf(emptyList<Int>()) }
    var attempt by remember { mutableIntStateOf(0) }
    var chipError by remember { mutableStateOf<PatternError?>(null) }
    val shake = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current
    val error = state.patternError?.takeUnless { state.isVerifyingPattern }

    LaunchedEffect(attempt, error) {
        chipError = error?.takeUnless { it == PatternError.NO_MATCH }
        if (error == null) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        SHAKE_OFFSETS.forEach { offset -> shake.animateTo(offset, tween(durationMillis = SHAKE_STEP_MILLISECONDS)) }
        delay(ERROR_PATTERN_VISIBLE_MILLISECONDS.milliseconds)
        heldPattern = emptyList()
        if (error != PatternError.WIPE_FAILED) {
            delay(ERROR_CHIP_EXTRA_MILLISECONDS.milliseconds)
            chipError = null
        }
    }

    Text(
        text = stringResource(Res.string.feature_applock_draw_unlock_pattern),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))
    AppLockPatternGrid(
        enabled = !state.isVerifyingPattern,
        heldPattern = heldPattern,
        isError = error != null,
        onPatternStarted = { heldPattern = emptyList() },
        onPatternCompleted = { pattern ->
            heldPattern = pattern
            attempt += 1
            onPatternDrawn(pattern)
        },
        modifier = Modifier
            .size(Dimens.AppLockScreen.patternGridSize)
            .graphicsLayer { translationX = shake.value * density }
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))
    Box(
        modifier = Modifier.height(Dimens.AppLockScreen.errorChipAreaHeight),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(visible = chipError != null, enter = fadeIn(), exit = fadeOut()) {
            // Keeps the last text while fading out.
            var lastError by remember { mutableStateOf(chipError) }
            chipError?.let { lastError = it }
            lastError?.let { ErrorChip(text = patternErrorText(it)) }
        }
    }
}

@Composable
private fun ErrorChip(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        modifier = Modifier
            .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.circle)
            .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.size(Dimens.AppLockScreen.errorChipIconSize)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

@Composable
private fun patternErrorText(error: PatternError): String =
    when (error) {
        PatternError.TOO_SHORT -> stringResource(Res.string.feature_applock_pattern_too_short)
        // Never a chip: a wrong pattern shows on the grid only.
        PatternError.NO_MATCH -> ""
        PatternError.VERIFICATION_FAILED -> stringResource(Res.string.feature_applock_pattern_verification_failed)
        PatternError.WIPE_FAILED -> stringResource(Res.string.feature_applock_wipe_failed)
    }

private const val SHAKE_STEP_MILLISECONDS = 45
private const val ERROR_PATTERN_VISIBLE_MILLISECONDS = 900L
private const val ERROR_CHIP_EXTRA_MILLISECONDS = 1_100L

// In dp: a short, fading side-to-side shake.
private val SHAKE_OFFSETS = listOf(-14f, 12f, -9f, 6f, -3f, 0f)

@Preview
@Composable
private fun AppLockScreenPreview() {
    SparrowTheme {
        AppLockScreen(
            uiState = AppLockUiState.Locked(patternError = PatternError.TOO_SHORT),
            onPatternDrawn = {}
        )
    }
}
