package com.cbgm.sparrow.feature.identity.presentation.changenumber.model

sealed interface ChangePhoneNumberUiEvent {
    data class PhoneNumberChanged(
        val value: String
    ) : ChangePhoneNumberUiEvent

    data object ContinueClicked : ChangePhoneNumberUiEvent

    data object BackClicked : ChangePhoneNumberUiEvent
}
