package com.cbgm.sparrow.feature.identity.presentation.changenumber.model

data class ChangePhoneNumberUiState(
    val phoneNumber: String = "",
    val errorMessage: String? = null,
    /** The normalized new number while its SMS verification is open. */
    val phoneToVerify: String? = null,
    val isSaving: Boolean = false
) {
    val canContinue: Boolean
        get() = phoneNumber.isNotBlank() && phoneToVerify == null && !isSaving
}
