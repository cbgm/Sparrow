package com.cbgm.sparrow.di

import com.cbgm.sparrow.BuildKonfig
import com.cbgm.sparrow.data.database.di.iosDatabaseModule
import com.cbgm.sparrow.data.datastore.di.iosDataStoreModule
import com.cbgm.sparrow.device.installCrashReportFile
import com.cbgm.sparrow.feature.applock.di.platformAppLockModule
import com.cbgm.sparrow.feature.attachments.di.iosAttachmentsModule
import com.cbgm.sparrow.feature.avatar.di.iosAvatarStorageModule
import com.cbgm.sparrow.feature.backup.di.iosBackupModule
import com.cbgm.sparrow.feature.contacts.di.iosContactsModule
import com.cbgm.sparrow.feature.embedding.di.iosEmbeddingModule
import com.cbgm.sparrow.feature.identity.device.FirebasePhoneAuthBridge
import com.cbgm.sparrow.feature.identity.di.DEBUG_SMS_CODE_PROPERTY
import com.cbgm.sparrow.feature.identity.di.FIREBASE_API_KEY_PROPERTY
import com.cbgm.sparrow.feature.identity.di.FIREBASE_APP_ID_PROPERTY
import com.cbgm.sparrow.feature.identity.di.FIREBASE_PROJECT_ID_PROPERTY
import com.cbgm.sparrow.feature.identity.di.iosIdentityStorageModule
import com.cbgm.sparrow.feature.media.device.deleteDecryptedFileCopies
import com.cbgm.sparrow.feature.media.device.installEncryptedImageLoader
import com.cbgm.sparrow.feature.media.di.platformMediaModule
import com.cbgm.sparrow.feature.membership.di.iosMembershipModule
import com.cbgm.sparrow.feature.notification.di.iosNotificationModule
import com.cbgm.sparrow.feature.ocr.di.platformOcrModule
import com.cbgm.sparrow.feature.settings.di.iosSettingsModule
import com.cbgm.sparrow.feature.voice.di.platformVoiceModule
import okio.FileSystem
import org.koin.core.Koin
import org.koin.core.annotation.KoinViewModelScopeApi
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.option.viewModelScopeFactory
import kotlin.experimental.ExperimentalNativeApi

private var applicationKoin: Koin? = null

private fun iosApplicationModules(phoneAuth: FirebasePhoneAuthBridge): List<Module> =
    listOf(
        iosDataStoreModule,
        platformAppLockModule,
        iosEmbeddingModule,
        iosDatabaseModule,
        iosIdentityStorageModule(phoneAuth),
        iosAvatarStorageModule,
        iosContactsModule,
        iosAttachmentsModule,
        iosBackupModule,
        platformMediaModule,
        platformOcrModule,
        platformVoiceModule,
        iosMembershipModule,
        iosNotificationModule,
        iosSettingsModule
    )

/** Starts Koin once, before the first screen; the iOS counterpart of `initializeAndroidDependencyInjection`. */
@OptIn(KoinViewModelScopeApi::class, ExperimentalNativeApi::class)
fun initializeIosDependencyInjection(phoneAuth: FirebasePhoneAuthBridge) {
    if (applicationKoin != null) return
    installCrashReportFile()
    applicationKoin =
        startKoin {
            options(viewModelScopeFactory())
            properties(
                mapOf(
                    FIREBASE_APP_ID_PROPERTY to BuildKonfig.FIREBASE_IOS_APP_ID,
                    FIREBASE_API_KEY_PROPERTY to BuildKonfig.FIREBASE_IOS_API_KEY,
                    FIREBASE_PROJECT_ID_PROPERTY to BuildKonfig.FIREBASE_PROJECT_ID
                )
            )
            // The Firebase test mode exists only in debug builds.
            if (Platform.isDebugBinary) {
                properties(mapOf(DEBUG_SMS_CODE_PROPERTY to BuildKonfig.DEBUG_SMS_CODE))
            }
            modules(commonApplicationModules + iosApplicationModules(phoneAuth))
        }.koin
    deleteDecryptedFileCopies()
    installEncryptedImageLoader(fileSystem = requireNotNull(applicationKoin).get<FileSystem>())
}
