package com.cbgm.sparrow.di

import com.cbgm.sparrow.core.crypto.di.cryptoModule
import com.cbgm.sparrow.core.packet.di.packetModule
import com.cbgm.sparrow.core.ui.di.coreUiModule
import com.cbgm.sparrow.feature.applock.di.appLockModule
import com.cbgm.sparrow.feature.attachments.di.attachmentsModule
import com.cbgm.sparrow.feature.autoreply.di.autoReplyModule
import com.cbgm.sparrow.feature.avatar.di.avatarModule
import com.cbgm.sparrow.feature.backup.di.backupModule
import com.cbgm.sparrow.feature.chats.di.chatsModule
import com.cbgm.sparrow.feature.contactimport.di.contactImportModule
import com.cbgm.sparrow.feature.contacts.di.contactsModule
import com.cbgm.sparrow.feature.conversationorchestration.delivery.di.conversationDeliveryModule
import com.cbgm.sparrow.feature.conversationorchestration.engine.di.conversationEngineModule
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.di.conversationGroupStateModule
import com.cbgm.sparrow.feature.conversationorchestration.incoming.di.conversationIncomingModule
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.di.conversationLifecycleModule
import com.cbgm.sparrow.feature.conversationorchestration.membership.di.conversationMembershipModule
import com.cbgm.sparrow.feature.conversationorchestration.message.di.conversationMessageModule
import com.cbgm.sparrow.feature.embedding.di.embeddingModule
import com.cbgm.sparrow.feature.expenses.di.expensesModule
import com.cbgm.sparrow.feature.identity.di.identityModule
import com.cbgm.sparrow.feature.invite.di.inviteModule
import com.cbgm.sparrow.feature.linkpreview.di.linkPreviewModule
import com.cbgm.sparrow.feature.media.di.mediaModule
import com.cbgm.sparrow.feature.membership.di.membershipModule
import com.cbgm.sparrow.feature.messaging.di.messagingModule
import com.cbgm.sparrow.feature.messaging.di.transportModule
import com.cbgm.sparrow.feature.notification.di.notificationModule
import com.cbgm.sparrow.feature.ocr.di.ocrModule
import com.cbgm.sparrow.feature.onboarding.di.onboardingModule
import com.cbgm.sparrow.feature.payment.di.paymentModule
import com.cbgm.sparrow.feature.payment.di.platformPaymentModule
import com.cbgm.sparrow.feature.polls.di.pollsModule
import com.cbgm.sparrow.feature.safety.di.safetyModule
import com.cbgm.sparrow.feature.search.di.searchModule
import com.cbgm.sparrow.feature.settings.di.settingsModule
import com.cbgm.sparrow.feature.share.di.shareModule
import com.cbgm.sparrow.feature.voice.di.voiceModule
import com.cbgm.sparrow.navigation.di.navigationModule
import com.cbgm.sparrow.protocol.di.protocolModule
import com.cbgm.sparrow.startup.di.startupModule
import org.koin.core.module.Module

internal val commonApplicationModules: List<Module> =
    listOf(
        cryptoModule,
        embeddingModule,
        packetModule,
        protocolModule,
        coreUiModule,
        appLockModule,
        identityModule,
        onboardingModule,
        pollsModule,
        expensesModule,
        paymentModule,
        platformPaymentModule,
        contactsModule,
        inviteModule,
        conversationEngineModule,
        conversationDeliveryModule,
        conversationMessageModule,
        conversationGroupStateModule,
        conversationMembershipModule,
        conversationLifecycleModule,
        conversationIncomingModule,
        safetyModule,
        attachmentsModule,
        autoReplyModule,
        backupModule,
        avatarModule,
        mediaModule,
        ocrModule,
        voiceModule,
        chatsModule,
        membershipModule,
        transportModule,
        linkPreviewModule,
        messagingModule,
        notificationModule,
        contactImportModule,
        startupModule,
        settingsModule,
        searchModule,
        shareModule,
        navigationModule,
        sharedModule
    )
