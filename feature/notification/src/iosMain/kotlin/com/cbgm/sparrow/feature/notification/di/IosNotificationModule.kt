package com.cbgm.sparrow.feature.notification.di

import com.cbgm.sparrow.feature.notification.device.IosConnectionCheck
import com.cbgm.sparrow.feature.notification.device.IosConversationNotificationPresenter
import com.cbgm.sparrow.feature.notification.device.IosInvitationNotificationPresenter
import com.cbgm.sparrow.feature.notification.device.IosNotificationRuntime
import com.cbgm.sparrow.feature.notification.device.PlatformNotificationRuntime
import com.cbgm.sparrow.feature.notification.presentation.ConversationNotificationPresenter
import com.cbgm.sparrow.feature.notification.presentation.InvitationNotificationPresenter
import org.koin.dsl.module

/** The iOS counterpart of notificationAndroidModule. */
val iosNotificationModule =
    module {
        single<ConversationNotificationPresenter> { IosConversationNotificationPresenter(applicationScope = get()) }
        single<InvitationNotificationPresenter> { IosInvitationNotificationPresenter(applicationScope = get()) }
        single<PlatformNotificationRuntime> { IosNotificationRuntime() }
        factory {
            IosConnectionCheck(
                holdConnectionKeepAlive = get(),
                releaseConnectionKeepAlive = get(),
                headlessStartPort = get()
            )
        }
    }
