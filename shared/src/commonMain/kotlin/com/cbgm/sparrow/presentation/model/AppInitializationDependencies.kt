package com.cbgm.sparrow.presentation.model

import com.cbgm.sparrow.core.crypto.InitializeCryptoRuntime
import com.cbgm.sparrow.feature.applock.domain.usecase.EncryptStoredFilesUseCase
import com.cbgm.sparrow.feature.chats.domain.usecase.draft.DeleteUnusedComposerMediaUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.CanReadDeviceContactsUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ImportDeviceContactsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.LocalDeviceIdentityRelay
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowRegistry
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.runtime.UnpublishedGroupStateRunner
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime.ApprovedIdentityReconnectionObserver
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime.ContactBlockObserver
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime.IdentityResultObserver
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime.InvitationResultObserver
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime.MessagingTransportResultObserver
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime.PendingIdentityPacketForwarder
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime.PhoneNumberAnnouncementObserver
import com.cbgm.sparrow.feature.conversationorchestration.membership.runtime.MembershipResultObserver
import com.cbgm.sparrow.feature.conversationorchestration.membership.runtime.PendingGroupPacketForwarder
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RecoverInterruptedDirectSendsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.runtime.PendingAuthorizationCleanupRunner
import com.cbgm.sparrow.feature.embedding.domain.usecase.InitializeLocalEmbeddingUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveLocalIdentityReadyUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ResolveIdentityStatusUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetControlPlaneConfigurationSummaryUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.LoadControlPlaneConfigurationUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RefreshControlPlaneDirectoryUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RefreshControlPlaneHealthUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RestoreControlPlaneDirectoryUseCase
import com.cbgm.sparrow.feature.notification.device.PlatformNotificationRuntime
import com.cbgm.sparrow.feature.notification.presentation.NotificationDispatcher
import com.cbgm.sparrow.feature.safety.domain.usecase.InitializeMessageSafetyUseCase
import com.cbgm.sparrow.feature.search.domain.usecase.InitializeSemanticSearchUseCase
import com.cbgm.sparrow.runtime.AttachmentConversationNameObserver

data class AppInitializationDependencies(
    val initializeCryptoRuntime: InitializeCryptoRuntime,
    val resolveIdentityStatus: ResolveIdentityStatusUseCase,
    val initializeLocalEmbedding: InitializeLocalEmbeddingUseCase,
    val initializeSemanticSearch: InitializeSemanticSearchUseCase,
    val initializeMessageSafety: InitializeMessageSafetyUseCase,
    val platformNotificationRuntime: PlatformNotificationRuntime,
    val notificationDispatcher: NotificationDispatcher,
    val attachmentConversationNameObserver: AttachmentConversationNameObserver,
    val invitationResultObserver: InvitationResultObserver,
    val membershipResultObserver: MembershipResultObserver,
    val pendingGroupPacketForwarder: PendingGroupPacketForwarder,
    val pendingIdentityPacketForwarder: PendingIdentityPacketForwarder,
    val messagingTransportResultObserver: MessagingTransportResultObserver,
    val directIdentityResultObserver: IdentityResultObserver,
    val approvedIdentityReconnectionObserver: ApprovedIdentityReconnectionObserver,
    val contactBlockObserver: ContactBlockObserver,
    val phoneNumberAnnouncementObserver: PhoneNumberAnnouncementObserver,
    val localDeviceIdentityRelay: LocalDeviceIdentityRelay,
    val pendingAuthorizationCleanupRunner: PendingAuthorizationCleanupRunner,
    val recoverInterruptedDirectSends: RecoverInterruptedDirectSendsUseCase,
    val unpublishedGroupStateRunner: UnpublishedGroupStateRunner,
    val workflowRegistry: WorkflowRegistry,
    val loadControlPlaneConfiguration: LoadControlPlaneConfigurationUseCase,
    val restoreControlPlaneDirectory: RestoreControlPlaneDirectoryUseCase,
    val getControlPlaneConfigurationSummary: GetControlPlaneConfigurationSummaryUseCase,
    val refreshControlPlaneDirectory: RefreshControlPlaneDirectoryUseCase,
    val refreshControlPlaneHealth: RefreshControlPlaneHealthUseCase,
    val observeLocalIdentityReady: ObserveLocalIdentityReadyUseCase,
    val importDeviceContacts: ImportDeviceContactsUseCase,
    val canReadDeviceContacts: CanReadDeviceContactsUseCase,
    val deleteUnusedComposerMedia: DeleteUnusedComposerMediaUseCase,
    val encryptStoredFiles: EncryptStoredFilesUseCase
)
