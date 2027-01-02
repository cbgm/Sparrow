package com.cbgm.sparrow.data.database.di

import com.cbgm.sparrow.data.database.SparrowDatabase
import com.cbgm.sparrow.data.database.identity.LocalIdentityDataResetter
import com.cbgm.sparrow.data.database.identity.RoomLocalIdentityDataResetter
import com.cbgm.sparrow.data.database.transaction.DatabaseTransactionRunner
import com.cbgm.sparrow.data.database.transaction.RoomDatabaseTransactionRunner
import org.koin.dsl.module

/** What every platform builds on the [SparrowDatabase] its own module provides: the DAOs, transactions and the outbox. */
internal val databaseModule =
    module {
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

        single {
            get<SparrowDatabase>().pendingGroupPacketDao()
        }

        single {
            get<SparrowDatabase>().pendingIdentityPacketDao()
        }
    }
