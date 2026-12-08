package com.cbgm.sparrow.feature.applock.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import com.cbgm.sparrow.core.ui.theme.Dimens

/**
 * 3×3 pattern input. While nothing is drawn, [heldPattern] is shown (the pattern being checked, or a wrong one in the
 * error color when [isError]); a new drawing is always in the normal color. Each dot reached gives a light tick.
 */
@Composable
fun AppLockPatternGrid(
    enabled: Boolean,
    onPatternCompleted: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
    heldPattern: List<Int> = emptyList(),
    isError: Boolean = false,
    onPatternStarted: () -> Unit = {}
) {
    val selectedDots = remember { mutableStateOf<List<Int>>(emptyList()) }
    val pointerPosition = remember { mutableStateOf<Offset?>(null) }
    val canvasSize = remember { mutableStateOf(IntSize.Zero) }
    val haptic = LocalHapticFeedback.current
    // Only the held pattern can show the error; a new drawing always starts in the normal color.
    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val idleColor = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = modifier
            .size(Dimens.AppLockScreen.patternGridSize)
            .onSizeChanged { canvasSize.value = it }
            .pointerInput(enabled, canvasSize.value) {
                if (!enabled) return@pointerInput

                fun addDotAt(position: Offset) {
                    val width = canvasSize.value.width.toFloat()
                    val height = canvasSize.value.height.toFloat()
                    if (width <= 0f || height <= 0f) return

                    val stepX = width / GRID_SIZE
                    val stepY = height / GRID_SIZE
                    val nearest = (0 until DOT_COUNT).minByOrNull { dot ->
                        val center = dotCenter(dot, stepX, stepY)
                        (center - position).getDistance()
                    } ?: return
                    val distance = (dotCenter(nearest, stepX, stepY) - position).getDistance()
                    if (distance > minOf(stepX, stepY) * HIT_RADIUS_FRACTION || nearest in selectedDots.value) return

                    val previous = selectedDots.value.lastOrNull()
                    if (previous != null) {
                        val previousRow = previous / GRID_SIZE
                        val previousColumn = previous % GRID_SIZE
                        val row = nearest / GRID_SIZE
                        val column = nearest % GRID_SIZE
                        val rowDelta = row - previousRow
                        val columnDelta = column - previousColumn
                        if (rowDelta % 2 == 0 && columnDelta % 2 == 0) {
                            val middle = (previousRow + rowDelta / 2) * GRID_SIZE +
                                previousColumn + columnDelta / 2
                            if (middle !in selectedDots.value && middle != nearest) {
                                selectedDots.value += middle
                            }
                        }
                    }
                    selectedDots.value += nearest
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }

                detectDragGestures(
                    onDragStart = { start ->
                        onPatternStarted()
                        selectedDots.value = emptyList()
                        pointerPosition.value = start
                        addDotAt(start)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        pointerPosition.value = change.position
                        addDotAt(change.position)
                    },
                    onDragEnd = {
                        val completed = selectedDots.value
                        selectedDots.value = emptyList()
                        pointerPosition.value = null
                        if (completed.isNotEmpty()) onPatternCompleted(completed)
                    },
                    onDragCancel = {
                        selectedDots.value = emptyList()
                        pointerPosition.value = null
                    }
                )
            }
    ) {
        val stepX = size.width / GRID_SIZE
        val stepY = size.height / GRID_SIZE
        val dotRadius = minOf(stepX, stepY) * DOT_RADIUS_FRACTION
        val drawing = selectedDots.value.isNotEmpty()
        val shownDots = if (drawing) selectedDots.value else heldPattern
        val activeColor = if (isError && !drawing) errorColor else primaryColor

        shownDots.zipWithNext().forEach { (start, end) ->
            drawLine(
                color = activeColor,
                start = dotCenter(start, stepX, stepY),
                end = dotCenter(end, stepX, stepY),
                strokeWidth = dotRadius * 0.55f,
                cap = StrokeCap.Round
            )
        }
        pointerPosition.value?.let { pointer ->
            selectedDots.value.lastOrNull()?.let { last ->
                drawLine(
                    color = activeColor,
                    start = dotCenter(last, stepX, stepY),
                    end = pointer,
                    strokeWidth = dotRadius * 0.55f,
                    cap = StrokeCap.Round
                )
            }
        }

        (0 until DOT_COUNT).forEach { dot ->
            val center = dotCenter(dot, stepX, stepY)
            if (dot in shownDots) {
                drawCircle(color = activeColor, radius = dotRadius, center = center)
            } else {
                drawCircle(
                    color = idleColor,
                    radius = dotRadius,
                    center = center,
                    style = Stroke(width = dotRadius * 0.2f)
                )
            }
        }
    }
}

private fun dotCenter(
    dot: Int,
    stepX: Float,
    stepY: Float
): Offset =
    Offset(
        x = (dot % GRID_SIZE + 0.5f) * stepX,
        y = (dot / GRID_SIZE + 0.5f) * stepY
    )

private const val GRID_SIZE = 3
private const val DOT_COUNT = GRID_SIZE * GRID_SIZE
private const val HIT_RADIUS_FRACTION = 0.38f
private const val DOT_RADIUS_FRACTION = 0.095f
