package com.cbgm.sparrow.core.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material.ripple.createRippleModifierNode
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Alpha
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.divider
import com.cbgm.sparrow.core.ui.theme.spacing

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SparrowDetailRow(
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    title: String,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    showDivider: Boolean = true,
    iconTint: Color = MaterialTheme.colorScheme.outline,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    rippleColor: Color = titleColor
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null || onLongClick != null) {
                        Modifier.combinedClickable(
                            enabled = enabled,
                            interactionSource = null,
                            indication = rememberRowRipple(rippleColor),
                            onLongClick = onLongClick,
                            onClick = onClick ?: {}
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon?.let {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.SettingsScreen.primaryIconSize),
                    tint = if (enabled) iconTint else iconTint.copy(alpha = 0.45f)
                )
                Spacer(Modifier.size(MaterialTheme.spacing.small))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) {
                        titleColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showChevron) {
                Icon(
                    imageVector = SparrowIcons.Chevron,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.SettingsScreen.secondaryIconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.SettingsScreen.disabledIcon)
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = Dimens.SettingsScreen.primaryIconSize + MaterialTheme.spacing.small),
                thickness = Dimens.Base.dividerThickness,
                color = MaterialTheme.colorScheme.divider
            )
        }
    }
}

@Composable
fun SparrowSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    showDivider: Boolean = true
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = enabled,
                    interactionSource = null,
                    indication = rememberRowRipple(MaterialTheme.colorScheme.onSurface),
                    onClick = { onCheckedChange(!checked) }
                )
                .padding(vertical = MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(Dimens.SettingsScreen.primaryIconSize),
                tint = MaterialTheme.colorScheme.outline
            )
            Spacer(Modifier.size(MaterialTheme.spacing.small))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            SparrowSwitch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = Dimens.SettingsScreen.primaryIconSize + MaterialTheme.spacing.small),
                thickness = Dimens.Base.dividerThickness,
                color = MaterialTheme.colorScheme.divider
            )
        }
    }
}

/** A row with a checkbox: tapping the row toggles it. [enabled] false shows a fixed choice (e.g. always included). */
@Composable
fun SparrowCheckboxRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    showDivider: Boolean = true
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = enabled,
                    interactionSource = null,
                    indication = rememberRowRipple(MaterialTheme.colorScheme.onSurface),
                    onClick = { onCheckedChange(!checked) }
                )
                .padding(vertical = MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    uncheckedColor = MaterialTheme.colorScheme.outline,
                    disabledCheckedColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.size(Dimens.SettingsScreen.primaryIconSize)
            )
            Spacer(Modifier.size(MaterialTheme.spacing.small))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = Dimens.SettingsScreen.primaryIconSize + MaterialTheme.spacing.small),
                thickness = Dimens.Base.dividerThickness,
                color = MaterialTheme.colorScheme.divider
            )
        }
    }
}

@Composable
private fun rememberRowRipple(color: Color): IndicationNodeFactory =
    remember(color) { RowRippleNodeFactory(color) }

private class RowRippleNodeFactory(
    private val color: Color
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        createRippleModifierNode(
            interactionSource = interactionSource,
            bounded = true,
            radius = Dp.Unspecified,
            color = { color },
            rippleAlpha = { RowRippleAlpha }
        )

    override fun equals(other: Any?): Boolean =
        this === other || (other is RowRippleNodeFactory && color == other.color)

    override fun hashCode(): Int = color.hashCode()
}

private val RowRippleAlpha =
    RippleAlpha(
        pressedAlpha = Alpha.Ripple.pressed,
        focusedAlpha = Alpha.Ripple.pressed,
        draggedAlpha = Alpha.Ripple.pressed,
        hoveredAlpha = Alpha.Ripple.hovered
    )

@Preview
@Composable
private fun SparrowDetailRowPreview() {
    SparrowTheme {
        SparrowDetailRow(
            title = "Blalalalaa",
            subtitle = "fdsdfsedadfsdfsdf",
            onClick = {},
            showDivider = false
        )
    }
}
