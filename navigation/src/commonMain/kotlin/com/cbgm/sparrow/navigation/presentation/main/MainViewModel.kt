package com.cbgm.sparrow.navigation.presentation.main

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePendingRemoteIdentityChangesUseCase
import com.cbgm.sparrow.feature.invite.domain.usecase.ObservePendingInvitationCountUseCase
import com.cbgm.sparrow.feature.messaging.domain.model.PhoneNumberBindingStatus
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObservePhoneNumberBindingUseCase
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.app_connection_offline_hint
import com.cbgm.sparrow.resources.app_connection_reconnected_hint
import com.cbgm.sparrow.resources.app_phone_network_unverified_hint
import com.cbgm.sparrow.startup.domain.model.AppConnectionAvailability
import com.cbgm.sparrow.startup.domain.usecase.ObserveAppConnectionAvailabilityUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class MainViewModel(
    observePendingInvitationCount: ObservePendingInvitationCountUseCase,
    observeRecoveryRequests: ObservePendingRemoteIdentityChangesUseCase,
    private val observeAppConnectionAvailability: ObserveAppConnectionAvailabilityUseCase,
    private val observePhoneNumberBinding: ObservePhoneNumberBindingUseCase
) : BaseViewModel() {
    val invitationCount: StateFlow<Int> =
        combine(observePendingInvitationCount(), observeRecoveryRequests()) { invites, recoveries ->
            invites + recoveries.size
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = 0
        )

    private var connectionUnavailable = false
    private var offlineHintWasShown = false
    private var pendingOfflineHint: Job? = null

    init {
        viewModelScope.launch { hintPhoneNumberUnverified() }
        viewModelScope.launch { hintConnectionChanges() }
    }

    fun openInvitations() {
        navigator.navigateTo(AppRoute.Invitations())
    }

    // After a switch to another network the number has to be verified there; say so once.
    private suspend fun hintPhoneNumberUnverified() {
        observePhoneNumberBinding().first { status -> status == PhoneNumberBindingStatus.NEEDS_VERIFICATION }
        showHint(Res.string.app_phone_network_unverified_hint)
    }

    private suspend fun hintConnectionChanges() {
        observeAppConnectionAvailability().collect { availability ->
            when (availability) {
                AppConnectionAvailability.UNAVAILABLE -> onConnectionUnavailable()
                AppConnectionAvailability.AVAILABLE -> onConnectionAvailable()
            }
        }
    }

    private fun onConnectionUnavailable() {
        if (connectionUnavailable) return
        connectionUnavailable = true
        offlineHintWasShown = false
        pendingOfflineHint?.cancel()
        pendingOfflineHint =
            viewModelScope.launch {
                // Do not report a transient Connecting state as offline.
                delay(OFFLINE_HINT_DELAY_MILLISECONDS.milliseconds)
                offlineHintWasShown = true
                showHint(Res.string.app_connection_offline_hint)
            }
    }

    private fun onConnectionAvailable() {
        if (!connectionUnavailable) return
        connectionUnavailable = false
        pendingOfflineHint?.cancel()
        // Do not announce a reconnection if the offline hint was never displayed.
        if (!offlineHintWasShown) return
        offlineHintWasShown = false
        showHint(Res.string.app_connection_reconnected_hint)
    }

    private companion object {
        // Longer than one circuit rebuild (a 5 s wait plus building): a single dropped circuit is not "offline".
        const val OFFLINE_HINT_DELAY_MILLISECONDS = 15_000L
    }
}
