package com.cbgm.sparrow.feature.identity.presentation.overview.model

import com.cbgm.sparrow.feature.identity.presentation.overview.profile.IdentityProfilePictureUiState

sealed interface IdentityOverviewUiState {
    data object Loading : IdentityOverviewUiState

    data class Ready(
        val localPhoneNumber: String,
        /** Grouped hex of the signing key; also draws the key rings. */
        val signingFingerprint: String = "",
        val phoneVerificationLimitReached: Boolean = false,
        /** The current network did not bind the number (another network): offer to verify it again. */
        val phoneNeedsVerification: Boolean = false,
        /** When the last backup was made; null when there is none. */
        val lastBackupAtEpochMilliseconds: Long? = null,
        val profilePicture: IdentityProfilePictureUiState = IdentityProfilePictureUiState()
    ) : IdentityOverviewUiState

    data object Error : IdentityOverviewUiState
}
