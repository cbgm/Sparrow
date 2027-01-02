package com.cbgm.sparrow.runtime.startup

import com.cbgm.sparrow.feature.contacts.domain.usecase.RepairPhoneNumberDisplayNamesUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.InitAppLanguageUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.InitAppThemeModeUseCase
import com.cbgm.sparrow.presentation.model.AppInitializationDependencies
import com.cbgm.sparrow.runtime.startup.task.DeleteUnusedComposerMediaStartupTask
import com.cbgm.sparrow.runtime.startup.task.EncryptStoredFilesStartupTask
import com.cbgm.sparrow.runtime.startup.task.InitializeAppLanguageStartupTask
import com.cbgm.sparrow.runtime.startup.task.InitializeAppThemeStartupTask
import com.cbgm.sparrow.runtime.startup.task.InitializeCryptoRuntimeStartupTask
import com.cbgm.sparrow.runtime.startup.task.InitializeLocalIntelligenceStartupTask
import com.cbgm.sparrow.runtime.startup.task.InitializeNotificationRuntimeStartupTask
import com.cbgm.sparrow.runtime.startup.task.LoadControlPlaneConfigurationStartupTask
import com.cbgm.sparrow.runtime.startup.task.MaintainControlPlaneDirectoryStartupTask
import com.cbgm.sparrow.runtime.startup.task.MaintainControlPlaneHealthStartupTask
import com.cbgm.sparrow.runtime.startup.task.PublishUnpublishedGroupStateStartupTask
import com.cbgm.sparrow.runtime.startup.task.RecoverInterruptedDirectSendsStartupTask
import com.cbgm.sparrow.runtime.startup.task.RelayLocalDeviceIdentityStartupTask
import com.cbgm.sparrow.runtime.startup.task.RepairPhoneNumberDisplayNamesStartupTask
import com.cbgm.sparrow.runtime.startup.task.ResolveIdentityStatusStartupTask
import com.cbgm.sparrow.runtime.startup.task.RestoreControlPlaneDirectoryStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartApprovedIdentityReconnectionObserverStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartAttachmentConversationNameObserverStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartContactBlockObserverStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartDirectIdentityResultObserverStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartInvitationResultObserverStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartMembershipResultObserverStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartMessagingTransportResultObserverStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartNotificationDispatcherStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartPendingAuthorizationCleanupStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartPendingGroupPacketForwarderStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartPendingIdentityPacketForwarderStartupTask
import com.cbgm.sparrow.runtime.startup.task.StartPhoneNumberAnnouncementObserverStartupTask
import com.cbgm.sparrow.runtime.startup.task.SynchronizeDeviceContactsStartupTask
import com.cbgm.sparrow.runtime.startup.task.ValidateConversationWorkflowsStartupTask

fun createApplicationStartupTasks(
    initAppLanguageUseCase: InitAppLanguageUseCase,
    initAppThemeModeUseCase: InitAppThemeModeUseCase,
    repairPhoneNumberDisplayNamesUseCase: RepairPhoneNumberDisplayNamesUseCase,
    initialization: AppInitializationDependencies
): List<StartupTask> =
    listOf(
        InitializeAppLanguageStartupTask(initAppLanguageUseCase),
        InitializeAppThemeStartupTask(initAppThemeModeUseCase),
        RepairPhoneNumberDisplayNamesStartupTask(repairPhoneNumberDisplayNamesUseCase),
        InitializeCryptoRuntimeStartupTask(initialization),
        ValidateConversationWorkflowsStartupTask(initialization),
        LoadControlPlaneConfigurationStartupTask(initialization),
        RelayLocalDeviceIdentityStartupTask(initialization),
        ResolveIdentityStatusStartupTask(initialization),
        RestoreControlPlaneDirectoryStartupTask(initialization),
        InitializeNotificationRuntimeStartupTask(initialization),
        StartNotificationDispatcherStartupTask(initialization),
        StartAttachmentConversationNameObserverStartupTask(initialization),
        StartInvitationResultObserverStartupTask(initialization),
        StartMembershipResultObserverStartupTask(initialization),
        StartPendingGroupPacketForwarderStartupTask(initialization),
        StartPendingIdentityPacketForwarderStartupTask(initialization),
        StartMessagingTransportResultObserverStartupTask(initialization),
        StartDirectIdentityResultObserverStartupTask(initialization),
        StartContactBlockObserverStartupTask(initialization),
        StartPhoneNumberAnnouncementObserverStartupTask(initialization),
        StartPendingAuthorizationCleanupStartupTask(initialization),
        DeleteUnusedComposerMediaStartupTask(initialization),
        EncryptStoredFilesStartupTask(initialization),
        RecoverInterruptedDirectSendsStartupTask(initialization),
        PublishUnpublishedGroupStateStartupTask(initialization),
        StartApprovedIdentityReconnectionObserverStartupTask(initialization),
        MaintainControlPlaneDirectoryStartupTask(initialization),
        MaintainControlPlaneHealthStartupTask(initialization),
        SynchronizeDeviceContactsStartupTask(initialization),
        InitializeLocalIntelligenceStartupTask(initialization)
    )
