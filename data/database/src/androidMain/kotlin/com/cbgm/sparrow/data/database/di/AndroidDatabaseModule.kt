package com.cbgm.sparrow.data.database.di

import com.cbgm.sparrow.data.database.SparrowDatabase
import com.cbgm.sparrow.data.database.device.buildSparrowDatabase
import com.cbgm.sparrow.data.database.factory.createAndroidDatabaseBuilder
import com.cbgm.sparrow.data.database.identity.LocalIdentityDataResetter
import com.cbgm.sparrow.data.database.identity.RoomLocalIdentityDataResetter
import com.cbgm.sparrow.data.database.mailbox.RoomMailboxRouteRepository
import com.cbgm.sparrow.data.database.outbox.RoomProtocolOutbox
import com.cbgm.sparrow.data.database.security.AndroidDatabaseKeyStorage
import com.cbgm.sparrow.data.database.security.DatabaseKeyProtection
import com.cbgm.sparrow.data.database.security.EncryptedDatabaseDriver
import com.cbgm.sparrow.data.database.transaction.DatabaseTransactionRunner
import com.cbgm.sparrow.data.database.transaction.RoomDatabaseTransactionRunner
import com.cbgm.sparrow.protocol.mailbox.MailboxRouteRepository
import com.cbgm.sparrow.protocol.outbox.ProtocolOutbox
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import java.io.File

/**
 * Android database dependency graph.
 */
private const val DATABASE_KEY_FILE_NAME = "sparrow.db.key"

val androidDatabaseModule =
    module {

        single {
            AndroidDatabaseKeyStorage(
                wrappedKeyFile = File(androidContext().noBackupFilesDir, DATABASE_KEY_FILE_NAME)
            )
        }

        single<DatabaseKeyProtection> {
            get<AndroidDatabaseKeyStorage>()
        }

        single<SparrowDatabase> {
            buildSparrowDatabase(
                builder = createAndroidDatabaseBuilder(context = androidContext()),
                driver = EncryptedDatabaseDriver(keyStorage = get())
            )
        }

        single<DatabaseTransactionRunner> {
            RoomDatabaseTransactionRunner(database = get())
        }

        single<LocalIdentityDataResetter> {
            RoomLocalIdentityDataResetter(database = get())
        }

        single {
            get<SparrowDatabase>().autoReplyDao()
        }

        single {
            get<SparrowDatabase>().contactDao()
        }

        single {
            get<SparrowDatabase>().groupVerificationDao()
        }

        single {
            get<SparrowDatabase>().chatDao()
        }

        single {
            get<SparrowDatabase>().groupSecurityDao()
        }

        single {
            get<SparrowDatabase>().groupMembershipDao()
        }

        single {
            get<SparrowDatabase>().invitationDao()
        }

        single {
            get<SparrowDatabase>().groupPinDao()
        }

        single {
            get<SparrowDatabase>().groupMetadataDao()
        }

        single {
            get<SparrowDatabase>().contactProfilePictureDao()
        }

        single {
            get<SparrowDatabase>().conversationDraftDao()
        }

        single {
            get<SparrowDatabase>().pollDraftDao()
        }

        single {
            get<SparrowDatabase>().identityExchangeDao()
        }

        single {
            get<SparrowDatabase>().remoteIdentityDao()
        }

        single {
            get<SparrowDatabase>().pendingRemoteIdentityChangeDao()
        }

        single {
            get<SparrowDatabase>().approvedIdentityReconnectionDao()
        }

        single {
            get<SparrowDatabase>().contactRoutingIdDao()
        }

        single {
            get<SparrowDatabase>().protocolOutboxDao()
        }

        single {
            get<SparrowDatabase>().messageDeliveryStatusDao()
        }

        single {
            get<SparrowDatabase>().messageAttachmentDao()
        }

        single {
            get<SparrowDatabase>().messageRecipientStateDao()
        }

        single {
            get<SparrowDatabase>().messageReactionDao()
        }

        single {
            get<SparrowDatabase>().parkedMessageOperationDao()
        }

        single {
            get<SparrowDatabase>().parkedEnvelopeDao()
        }

        single {
            get<SparrowDatabase>().messageSearchDao()
        }

        single {
            get<SparrowDatabase>().messageSafetyDao()
        }

        single {
            get<SparrowDatabase>().voiceTranscriptDao()
        }

        single {
            get<SparrowDatabase>().mailboxRouteDao()
        }

        single {
            get<SparrowDatabase>().linkPreviewDao()
        }

        single<MailboxRouteRepository> {
            RoomMailboxRouteRepository(dao = get())
        }

        single<ProtocolOutbox> {
            RoomProtocolOutbox(
                outboxDao = get(),
                packetCodec = get()
            )
        }
    }
