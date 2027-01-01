package com.cbgm.sparrow.navigation.di

import com.cbgm.sparrow.navigation.presentation.inbox.RecoveryInboxViewModel
import com.cbgm.sparrow.navigation.presentation.main.MainViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val navigationModule =
    module {
        viewModel {
            MainViewModel(
                observePendingInvitationCount = get(),
                observeRecoveryRequests = get(),
                observeAppConnectionAvailability = get(),
                observePhoneNumberBinding = get()
            )
        }
        viewModel {
            RecoveryInboxViewModel(
                observeRequests = get(),
                getPeerDisplayName = get(),
                getContact = get(),
                approveReplacement = get(),
                dismissReplacement = get(),
                declineReplacement = get(),
                blockContact = get(),
                getMembershipHandshake = get(),
                declineGroupInvitation = get(),
                applicationScope = get()
            )
        }
    }
