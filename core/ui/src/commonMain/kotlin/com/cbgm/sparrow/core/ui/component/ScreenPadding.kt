package com.cbgm.sparrow.core.ui.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cbgm.sparrow.core.ui.theme.spacing

/**
 * The padding of a screen's content: the screen padding on every side, on top of the scaffold's [innerPadding]. For a
 * screen without full-width rows.
 */
@Composable
@ReadOnlyComposable
fun screenContentPadding(innerPadding: PaddingValues): PaddingValues {
    val screenPadding = MaterialTheme.spacing.screenPadding
    return AddedPadding(inner = innerPadding, vertical = screenPadding, horizontal = screenPadding)
}

/**
 * The padding of a screen whose list rows reach the screen border, so their ripple covers the whole row: top and bottom
 * only. The rows inset their content themselves; other content gets [screenHorizontalPadding].
 */
@Composable
@ReadOnlyComposable
fun screenListPadding(innerPadding: PaddingValues): PaddingValues {
    val screenPadding = MaterialTheme.spacing.screenPadding
    return AddedPadding(inner = innerPadding, vertical = screenPadding, horizontal = 0.dp)
}

/** The horizontal screen padding of content between full-width rows: section labels, text, cards and buttons. */
@Composable
@ReadOnlyComposable
fun screenHorizontalPadding(): PaddingValues = PaddingValues(horizontal = MaterialTheme.spacing.screenPadding)

/**
 * The scaffold's padding plus the screen padding, read when the content is laid out. The scaffold's padding follows the
 * top bar's height; reading it once while composing keeps a stale height when the top bar grows later (a search field
 * or a header that appears), and the content then slides under the top bar.
 */
private data class AddedPadding(
    private val inner: PaddingValues,
    private val vertical: Dp,
    private val horizontal: Dp
) : PaddingValues {
    override fun calculateTopPadding(): Dp = inner.calculateTopPadding() + vertical

    override fun calculateBottomPadding(): Dp = inner.calculateBottomPadding() + vertical

    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = horizontal

    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = horizontal
}
