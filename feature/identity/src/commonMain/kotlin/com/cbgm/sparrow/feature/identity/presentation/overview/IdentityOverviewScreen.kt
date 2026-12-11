package com.cbgm.sparrow.feature.identity.presentation.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cbgm.sparrow.core.ui.component.FeedbackBubble
import com.cbgm.sparrow.core.ui.component.SparrowApprovalButton
import com.cbgm.sparrow.core.ui.component.SparrowDetailRow
import com.cbgm.sparrow.core.ui.component.SparrowLink
import com.cbgm.sparrow.core.ui.component.rememberDelayedVisibility
import com.cbgm.sparrow.core.ui.device.clipboard.rememberClipboardWriter
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Alpha
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.core.util.time.formatDate
import com.cbgm.sparrow.feature.identity.presentation.component.IconBadge
import com.cbgm.sparrow.feature.identity.presentation.overview.model.IdentityOverviewUiEvent
import com.cbgm.sparrow.feature.identity.presentation.overview.model.IdentityOverviewUiState
import com.cbgm.sparrow.feature.identity.presentation.overview.profile.IdentityProfilePictureUiState
import com.cbgm.sparrow.feature.identity.presentation.setup.profile.IdentityProfilePictureSection
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_backup
import com.cbgm.sparrow.resources.base_backup_last
import com.cbgm.sparrow.resources.base_backup_missing
import com.cbgm.sparrow.resources.base_retry
import com.cbgm.sparrow.resources.common_copied
import com.cbgm.sparrow.resources.feature_identity_checking_secure_identity
import com.cbgm.sparrow.resources.feature_identity_key_pattern_hint
import com.cbgm.sparrow.resources.feature_identity_own_fingerprint_title
import com.cbgm.sparrow.resources.feature_identity_phone_network_unverified
import com.cbgm.sparrow.resources.feature_identity_phone_network_verify
import com.cbgm.sparrow.resources.feature_identity_phone_verification_limit
import com.cbgm.sparrow.resources.feature_identity_private_keys_protected
import com.cbgm.sparrow.resources.feature_identity_share_my_identity
import com.cbgm.sparrow.resources.feature_identity_something_went_wrong
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun IdentityOverviewScreen(
    uiState: IdentityOverviewUiState,
    profilePictureState: IdentityProfilePictureUiState?,
    modifier: Modifier = Modifier,
    onUiEvent: (IdentityOverviewUiEvent) -> Unit,
    scrollState: ScrollState,
    innerPadding: PaddingValues,
    onEditProfilePicture: () -> Unit = {}
) {
    var copiedEvent by remember { mutableIntStateOf(0) }
    val showLoading = rememberDelayedVisibility(uiState is IdentityOverviewUiState.Loading)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = MaterialTheme.spacing.screenPadding)
    ) {
        when {
            uiState is IdentityOverviewUiState.Ready -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(
                            top = innerPadding.calculateTopPadding() + MaterialTheme.spacing.screenPadding,
                            bottom = innerPadding.calculateBottomPadding() + MaterialTheme.spacing.screenPadding
                        )
                ) {
                    ReadyOverviewContent(
                        localPhoneNumber = uiState.localPhoneNumber,
                        signingFingerprint = uiState.signingFingerprint,
                        phoneVerificationLimitReached = uiState.phoneVerificationLimitReached,
                        phoneNeedsVerification = uiState.phoneNeedsVerification,
                        onVerifyPhone = { onUiEvent(IdentityOverviewUiEvent.VerifyPhoneClicked) },
                        profilePictureState = profilePictureState,
                        onShareIdentity = { onUiEvent(IdentityOverviewUiEvent.ShareIdentityClicked) },
                        onEditProfilePicture = onEditProfilePicture,
                        lastBackupAtEpochMilliseconds = uiState.lastBackupAtEpochMilliseconds,
                        onOpenKeys = { onUiEvent(IdentityOverviewUiEvent.OpenKeysClicked) },
                        onOpenBackup = { onUiEvent(IdentityOverviewUiEvent.OpenBackupClicked) },
                        onCopied = { copiedEvent++ }
                    )
                }
            }

            uiState is IdentityOverviewUiState.Loading && showLoading -> {
                LoadingContent()
            }

            uiState is IdentityOverviewUiState.Error -> {
                ErrorContent(
                    message = stringResource(Res.string.feature_identity_something_went_wrong),
                    onRetry = {
                        onUiEvent(IdentityOverviewUiEvent.RetryClicked)
                    }
                )
            }
        }

        if (copiedEvent > 0) {
            LaunchedEffect(copiedEvent) {
                delay(1000.milliseconds)
                copiedEvent = 0
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = innerPadding.calculateBottomPadding() + MaterialTheme.spacing.large)
            ) {
                FeedbackBubble(
                    text = stringResource(Res.string.common_copied),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
        Text(
            text = stringResource(Res.string.feature_identity_checking_secure_identity),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = Alpha.OpaqueText)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadyOverviewContent(
    localPhoneNumber: String,
    signingFingerprint: String,
    phoneVerificationLimitReached: Boolean,
    phoneNeedsVerification: Boolean,
    onVerifyPhone: () -> Unit,
    profilePictureState: IdentityProfilePictureUiState?,
    onShareIdentity: () -> Unit,
    onEditProfilePicture: () -> Unit,
    lastBackupAtEpochMilliseconds: Long?,
    onOpenKeys: () -> Unit,
    onOpenBackup: () -> Unit,
    onCopied: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(Dimens.IdentityOverviewScreen.keyRingsSize),
            contentAlignment = Alignment.Center
        ) {
            KeyRings(
                fingerprint = signingFingerprint,
                modifier = Modifier.fillMaxSize()
            )
            profilePictureState?.let { picture ->
                IdentityProfilePictureSection(state = picture, onEdit = onEditProfilePicture)
            }
        }
        Text(
            text = stringResource(Res.string.feature_identity_key_pattern_hint),
            modifier = Modifier.padding(top = MaterialTheme.spacing.base),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(MaterialTheme.spacing.large))
        val clipboard = rememberClipboardWriter()
        Text(
            text = localPhoneNumber,
            modifier = Modifier.combinedClickable(
                onClick = {},
                onLongClick = {
                    clipboard.copyText(localPhoneNumber)
                    onCopied()
                }
            ),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(Res.string.feature_identity_private_keys_protected),
            modifier = Modifier.padding(top = MaterialTheme.spacing.micro),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (phoneVerificationLimitReached) {
            Spacer(Modifier.height(MaterialTheme.spacing.small))
            Text(
                text = stringResource(Res.string.feature_identity_phone_verification_limit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        } else if (phoneNeedsVerification) {
            Spacer(Modifier.height(MaterialTheme.spacing.small))
            Text(
                text = stringResource(Res.string.feature_identity_phone_network_unverified),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
            SparrowLink(
                text = stringResource(Res.string.feature_identity_phone_network_verify),
                onClick = onVerifyPhone
            )
        }
    }
    Spacer(Modifier.height(MaterialTheme.spacing.times(4)))
    SparrowDetailRow(
        icon = SparrowIcons.Share,
        title = stringResource(Res.string.feature_identity_share_my_identity),
        onClick = onShareIdentity
    )
    SparrowDetailRow(
        icon = SparrowIcons.Fingerprint,
        title = stringResource(Res.string.feature_identity_own_fingerprint_title),
        subtitle = signingFingerprint.split('-').take(FingerprintPreviewGroups).joinToString(" ") + " \u2026",
        onClick = onOpenKeys
    )
    SparrowDetailRow(
        icon = SparrowIcons.Backup,
        title = stringResource(Res.string.base_backup),
        subtitle = lastBackupAtEpochMilliseconds?.let { createdAt ->
            stringResource(Res.string.base_backup_last, formatDate(createdAt))
        } ?: stringResource(Res.string.base_backup_missing),
        subtitleColor =
            if (lastBackupAtEpochMilliseconds == null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        onClick = onOpenBackup
    )
}

private const val FingerprintPreviewGroups = 4

/**
 * Rings of dashes around the picture, drawn from the signing key: every hex digit sets the length of one
 * dash or gap, so the same keys always draw the same rings.
 */
@Composable
private fun KeyRings(
    fingerprint: String,
    modifier: Modifier = Modifier
) {
    val bright = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.outlineVariant
    val digits = remember(fingerprint) {
        fingerprint.filter(Char::isLetterOrDigit).map { char -> char.digitToIntOrNull(radix = 16) ?: 0 }
    }
    Canvas(modifier = modifier) {
        if (digits.isEmpty()) return@Canvas
        val stroke = Dimens.IdentityOverviewScreen.keyRingStroke.toPx()
        val gap = Dimens.IdentityOverviewScreen.keyRingGap.toPx()
        val outer = size.minDimension / 2f - stroke
        var digit = 0
        repeat(KeyRingCount) { ring ->
            val radius = outer - ring * gap
            var angle = digits[digit % digits.size] * 22.5f
            while (angle < 360f + digits[ring % digits.size] * 22.5f - 12f) {
                val sweep = 8f + digits[digit % digits.size] * 2.2f
                val pause = 5f + digits[(digit + 1) % digits.size] * 1.1f
                drawArc(
                    color = if (digits[(digit + 2) % digits.size] % 3 == 0) dim else bright,
                    startAngle = angle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                angle += sweep + pause
                digit += 3
            }
        }
    }
}

private const val KeyRingCount = 3

@Composable
private fun ErrorContent(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.weight(1f))
        IconBadge(icon = Icons.Default.ErrorOutline, tint = MaterialTheme.colorScheme.error)
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
        Text(
            text = stringResource(Res.string.feature_identity_something_went_wrong),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
        SparrowApprovalButton(onClick = onRetry, text = stringResource(Res.string.base_retry))
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Preview
@Composable
private fun IdentityOverviewScreenPreview() {
    SparrowTheme {
        IdentityOverviewScreen(
            uiState = IdentityOverviewUiState.Ready(
                localPhoneNumber = "+491701234567",
                signingFingerprint = "0F8D-95C9-36C5-B3A4-77E1-0A9C-5D2B-E348"
            ),
            onUiEvent = {},
            scrollState = ScrollState(0),
            innerPadding = PaddingValues(0.dp),
            profilePictureState = IdentityProfilePictureUiState(
                hasPicture = false,
                isSaving = false
            )
        )
    }
}

@Preview
@Composable
private fun IdentityOverviewScreenLoadingPreview() {
    SparrowTheme {
        IdentityOverviewScreen(
            uiState = IdentityOverviewUiState.Error,
            onUiEvent = {},
            scrollState = ScrollState(0),
            innerPadding = PaddingValues(0.dp),
            profilePictureState = null
        )
    }
}
