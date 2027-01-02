package com.cbgm.sparrow.di

import com.cbgm.sparrow.BuildKonfig
import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.data.database.SparrowDatabase
import com.cbgm.sparrow.data.database.di.iosDatabaseModule
import com.cbgm.sparrow.data.datastore.di.iosDataStoreModule
import com.cbgm.sparrow.device.installCrashReportFile
import com.cbgm.sparrow.device.reloadApp
import com.cbgm.sparrow.feature.applock.di.platformAppLockModule
import com.cbgm.sparrow.feature.attachments.di.iosAttachmentsModule
import com.cbgm.sparrow.feature.avatar.di.iosAvatarStorageModule
import com.cbgm.sparrow.feature.backup.di.iosBackupModule
import com.cbgm.sparrow.feature.contacts.di.iosContactsModule
import com.cbgm.sparrow.feature.embedding.device.TextEmbeddingEngine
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
import com.cbgm.sparrow.feature.share.device.IosShareHandler
import com.cbgm.sparrow.feature.share.di.shareIosModule
import com.cbgm.sparrow.feature.voice.di.platformVoiceModule
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import org.koin.core.Koin
import org.koin.core.annotation.KoinViewModelScopeApi
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.Module
import org.koin.core.option.viewModelScopeFactory
import kotlin.experimental.ExperimentalNativeApi

private var applicationKoin: Koin? = null

/** Shared content that arrived before Koin started: text and file addresses; handled once it has. */
private val pendingSharedContent = mutableListOf<Pair<String, List<String>>>()

private fun iosApplicationModules(phoneAuth: FirebasePhoneAuthBridge, textEmbedding: TextEmbeddingEngine): List<Module> =
    listOf(
        iosDataStoreModule,
        platformAppLockModule,
        iosEmbeddingModule(textEmbedding),
        iosDatabaseModule,
        iosIdentityStorageModule(phoneAuth),
        iosAvatarStorageModule,
        iosContactsModule,
        iosAttachmentsModule,
        iosBackupModule(reloadApp = ::reloadApp),
        platformMediaModule,
        platformOcrModule,
        platformVoiceModule,
        iosMembershipModule,
        iosNotificationModule,
        iosSettingsModule,
        shareIosModule
    )

/** Starts Koin once, before the first screen; the iOS counterpart of `initializeAndroidDependencyInjection`. */
@OptIn(KoinViewModelScopeApi::class, ExperimentalNativeApi::class)
fun initializeIosDependencyInjection(phoneAuth: FirebasePhoneAuthBridge, textEmbedding: TextEmbeddingEngine) {
    if (applicationKoin != null) return
    installCrashReportFile()
    // Before anything reads an encrypted file (IosEncryptedFileSystem) or the Keychain keys.
    runBlocking { SodiumRuntime.initialize().getOrThrow() }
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
            modules(commonApplicationModules + iosApplicationModules(phoneAuth, textEmbedding))
        }.koin
    deleteDecryptedFileCopies()
    installEncryptedImageLoader(fileSystem = requireNotNull(applicationKoin).get<FileSystem>())
    pendingSharedContent.toList().also { pendingSharedContent.clear() }.forEach { (text, urls) -> handleSharedContent(text, urls) }
}

/**
 * Ends what [initializeIosDependencyInjection] started, for a reload inside the running app (AppReload.kt): the app's
 * background work stops and the database closes, so the next start opens it anew.
 */
internal fun stopIosDependencyInjection() {
    val koin = applicationKoin ?: return
    safeCall(logFailure = false) { koin.get<ApplicationCoroutineScope>().cancel() }
        .onFailure { error -> SparrowLog.error("IosDependencyInjection", "Background work not stopped", error) }
    safeCall(logFailure = false) { koin.get<SparrowDatabase>().close() }
        .onFailure { error -> SparrowLog.error("IosDependencyInjection", "Database not closed", error) }
    stopKoin()
    applicationKoin = null
}

/** A file another app opened in Sparrow ("Open in Sparrow"); called from iOSApp.swift. False when it is not one. */
fun handleOpenedFile(url: String): Boolean = handleSharedContent(text = "", urls = listOf(url))

/** Sparrow was opened by its share extension but nothing it left was found (ShareHandoff.swift); [reason] says why. */
fun reportSharedContentMissing(reason: String) {
    applicationKoin?.get<IosShareHandler>()?.reportNothingReceived(reason)
}

/** What was shared through Sparrow's share extension (ShareHandoff.swift); false when nothing of it can be used. */
@OptIn(ExperimentalNativeApi::class)
fun handleSharedContent(text: String, urls: List<String>): Boolean {
    val koin = applicationKoin ?: run {
        pendingSharedContent += text to urls
        return true
    }
    // A Kotlin exception reaching Swift ends the app: a failed handoff is logged instead (Settings → Developer).
    return safeCall(logFailure = false) { koin.get<IosShareHandler>().handle(text, urls) }
        .onFailure { error ->
            SparrowLog.error("IosShareHandoff", "What was shared to Sparrow could not be taken", error)
            if (Platform.isDebugBinary) SparrowLog.showError("Share handoff failed: ${error.message}")
        }
        .getOrDefault(false)
}
