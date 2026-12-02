package com.cbgm.sparrow.navigation.presentation.main

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePendingRemoteIdentityChangesUseCase
import com.cbgm.sparrow.feature.invite.domain.usecase.ObservePendingInvitationCountUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class MainViewModel(
    observePendingInvitationCount: ObservePendingInvitationCountUseCase,
    observeRecoveryRequests: ObservePendingRemoteIdentityChangesUseCase
) : BaseViewModel() {
    val invitationCount: StateFlow<Int> =
        combine(observePendingInvitationCount(), observeRecoveryRequests()) { invites, recoveries ->
            invites + recoveries.size
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = 0
        )

    /** Search over all chats; inside a chat the search covers only that chat. */
    fun openMessageSearch() {
        navigator.navigateTo(AppRoute.MessageSearch())
    }

    fun openInvitations() {
        navigator.navigateTo(AppRoute.Invitations())
    }
}
