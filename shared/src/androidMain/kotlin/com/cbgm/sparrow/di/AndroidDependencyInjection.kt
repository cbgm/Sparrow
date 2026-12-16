package com.cbgm.sparrow.di

import android.app.Application
import android.content.pm.ApplicationInfo
import com.cbgm.sparrow.BuildKonfig
import com.cbgm.sparrow.data.database.di.androidDatabaseModule
import com.cbgm.sparrow.data.datastore.di.androidDataStoreModule
import com.cbgm.sparrow.feature.applock.di.platformAppLockModule
import com.cbgm.sparrow.feature.attachments.di.androidAttachmentsModule
import com.cbgm.sparrow.feature.avatar.di.androidAvatarStorageModule
import com.cbgm.sparrow.feature.backup.di.androidBackupModule
import com.cbgm.sparrow.feature.contacts.di.androidContactsModule
import com.cbgm.sparrow.feature.embedding.di.androidEmbeddingModule
import com.cbgm.sparrow.feature.identity.di.DEBUG_SMS_CODE_PROPERTY
import com.cbgm.sparrow.feature.identity.di.FIREBASE_API_KEY_PROPERTY
import com.cbgm.sparrow.feature.identity.di.FIREBASE_APP_ID_PROPERTY
import com.cbgm.sparrow.feature.identity.di.FIREBASE_PROJECT_ID_PROPERTY
import com.cbgm.sparrow.feature.identity.di.androidIdentityStorageModule
import com.cbgm.sparrow.feature.media.device.installEncryptedImageLoader
import com.cbgm.sparrow.feature.media.di.platformMediaModule
import com.cbgm.sparrow.feature.membership.di.androidMembershipModule
import com.cbgm.sparrow.feature.notification.di.notificationAndroidModule
import com.cbgm.sparrow.feature.ocr.di.platformOcrModule
import com.cbgm.sparrow.feature.settings.di.androidSettingsModule
import com.cbgm.sparrow.feature.share.di.shareAndroidModule
import com.cbgm.sparrow.feature.voice.di.platformVoiceModule
import okio.FileSystem
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.Koin
import org.koin.core.annotation.KoinViewModelScopeApi
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.option.viewModelScopeFactory

private lateinit var applicationKoin: Koin

private val androidApplicationModules: List<Module> =
    listOf(
        androidDataStoreModule,
        platformAppLockModule,
        androidEmbeddingModule,
        androidDatabaseModule,
        androidIdentityStorageModule,
        androidAvatarStorageModule,
        androidContactsModule,
        androidAttachmentsModule,
        androidBackupModule,
        platformMediaModule,
        platformOcrModule,
        platformVoiceModule,
        androidMembershipModule,
        notificationAndroidModule,
        shareAndroidModule,
        androidSettingsModule
    )

/** [buildModules]: what only one build of the app adds (the website build: Sparrow's own file browser). */
@OptIn(KoinViewModelScopeApi::class)
fun initializeAndroidDependencyInjection(
    application: Application,
    buildModules: List<Module> = emptyList()
) {
    applicationKoin =
        startKoin {
            options(viewModelScopeFactory())
            androidLogger()
            androidContext(application)
            properties(
                mapOf(
                    FIREBASE_APP_ID_PROPERTY to BuildKonfig.FIREBASE_APP_ID,
                    FIREBASE_API_KEY_PROPERTY to BuildKonfig.FIREBASE_API_KEY,
                    FIREBASE_PROJECT_ID_PROPERTY to BuildKonfig.FIREBASE_PROJECT_ID
                )
            )
            // The Firebase test mode exists only in debuggable builds.
            if (application.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                properties(mapOf(DEBUG_SMS_CODE_PROPERTY to BuildKonfig.DEBUG_SMS_CODE))
            }
            workManagerFactory()
            modules(commonApplicationModules + androidApplicationModules + buildModules)
        }.koin
    installEncryptedImageLoader(fileSystem = applicationKoin.get<FileSystem>())
}

internal fun androidApplicationKoin(): Koin {
    check(::applicationKoin.isInitialized) {
        "Android dependency injection has not been initialized"
    }
    return applicationKoin
}
