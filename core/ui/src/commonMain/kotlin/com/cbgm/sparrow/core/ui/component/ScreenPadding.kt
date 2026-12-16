package com.cbgm.sparrow.core.ui.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.cbgm.sparrow.core.ui.theme.spacing

/**
 * The padding of a screen's content: the screen padding on every side, on top of the scaffold's [innerPadding]. For a
 * screen without full-width rows.
 */
@Composable
@ReadOnlyComposable
fun screenContentPadding(innerPadding: PaddingValues): PaddingValues {
    val screenPadding = MaterialTheme.spacing.screenPadding
    return PaddingValues(
        start = screenPadding,
        top = innerPadding.calculateTopPadding() + screenPadding,
        end = screenPadding,
        bottom = innerPadding.calculateBottomPadding() + screenPadding
    )
}

/**
 * The padding of a screen whose list rows reach the screen border, so their ripple covers the whole row: top and bottom
 * only. The rows inset their content themselves; other content gets [screenHorizontalPadding].
 */
@Composable
@ReadOnlyComposable
fun screenListPadding(innerPadding: PaddingValues): PaddingValues {
    val screenPadding = MaterialTheme.spacing.screenPadding
    return PaddingValues(
        top = innerPadding.calculateTopPadding() + screenPadding,
        bottom = innerPadding.calculateBottomPadding() + screenPadding
    )
}

/** The horizontal screen padding of content between full-width rows: section labels, text, cards and buttons. */
@Composable
@ReadOnlyComposable
fun screenHorizontalPadding(): PaddingValues = PaddingValues(horizontal = MaterialTheme.spacing.screenPadding)
