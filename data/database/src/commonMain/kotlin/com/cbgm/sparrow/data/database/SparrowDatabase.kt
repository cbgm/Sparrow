package com.cbgm.sparrow.data.database

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import com.cbgm.sparrow.data.database.dao.ApprovedIdentityReconnectionDao
import com.cbgm.sparrow.data.database.dao.AutoReplyDao
import com.cbgm.sparrow.data.database.dao.ChatDao
import com.cbgm.sparrow.data.database.dao.ContactDao
import com.cbgm.sparrow.data.database.dao.ContactProfilePictureDao
import com.cbgm.sparrow.data.database.dao.ContactRoutingIdDao
import com.cbgm.sparrow.data.database.dao.ConversationDraftDao
import com.cbgm.sparrow.data.database.dao.GroupMembershipDao
import com.cbgm.sparrow.data.database.dao.GroupMetadataDao
import com.cbgm.sparrow.data.database.dao.GroupPinDao
import com.cbgm.sparrow.data.database.dao.GroupSecurityDao
import com.cbgm.sparrow.data.database.dao.GroupVerificationDao
import com.cbgm.sparrow.data.database.dao.IdentityExchangeDao
import com.cbgm.sparrow.data.database.dao.InvitationDao
import com.cbgm.sparrow.data.database.dao.LinkPreviewDao
import com.cbgm.sparrow.data.database.dao.MailboxRouteDao
import com.cbgm.sparrow.data.database.dao.MessageAttachmentDao
import com.cbgm.sparrow.data.database.dao.MessageDeliveryStatusDao
import com.cbgm.sparrow.data.database.dao.MessageReactionDao
import com.cbgm.sparrow.data.database.dao.MessageRecipientStateDao
import com.cbgm.sparrow.data.database.dao.MessageSafetyDao
import com.cbgm.sparrow.data.database.dao.MessageSearchDao
import com.cbgm.sparrow.data.database.dao.ParkedEnvelopeDao
import com.cbgm.sparrow.data.database.dao.ParkedMessageOperationDao
import com.cbgm.sparrow.data.database.dao.PendingGroupPacketDao
import com.cbgm.sparrow.data.database.dao.PendingIdentityPacketDao
import com.cbgm.sparrow.data.database.dao.PendingRemoteIdentityChangeDao
import com.cbgm.sparrow.data.database.dao.PollDraftDao
import com.cbgm.sparrow.data.database.dao.ProtocolOutboxDao
import com.cbgm.sparrow.data.database.dao.RemoteIdentityDao
import com.cbgm.sparrow.data.database.dao.VoiceTranscriptDao
import com.cbgm.sparrow.data.database.entity.ApprovedIdentityReconnectionEntity
import com.cbgm.sparrow.data.database.entity.AttachmentMessageContextEntity
import com.cbgm.sparrow.data.database.entity.AutoReplyEntity
import com.cbgm.sparrow.data.database.entity.AutoReplyRecipientEntity
import com.cbgm.sparrow.data.database.entity.ContactEntity
import com.cbgm.sparrow.data.database.entity.ContactPhoneNumberEntity
import com.cbgm.sparrow.data.database.entity.ContactProfilePictureEntity
import com.cbgm.sparrow.data.database.entity.ContactPublicIdentityEntity
import com.cbgm.sparrow.data.database.entity.ContactRoutingIdEntity
import com.cbgm.sparrow.data.database.entity.ConversationDraftEntity
import com.cbgm.sparrow.data.database.entity.ConversationDraftMediaEntity
import com.cbgm.sparrow.data.database.entity.ConversationEntity
import com.cbgm.sparrow.data.database.entity.ConversationParticipantEntity
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.data.database.entity.GroupMetadataEntity
import com.cbgm.sparrow.data.database.entity.GroupPinEntity
import com.cbgm.sparrow.data.database.entity.GroupSecurityStateEntity
import com.cbgm.sparrow.data.database.entity.GroupVerificationPairEntity
import com.cbgm.sparrow.data.database.entity.IdentityExchangeEntity
import com.cbgm.sparrow.data.database.entity.InvitationEntity
import com.cbgm.sparrow.data.database.entity.LinkPreviewEntity
import com.cbgm.sparrow.data.database.entity.LocalMailboxCredentialEntity
import com.cbgm.sparrow.data.database.entity.MessageBlobEntity
import com.cbgm.sparrow.data.database.entity.MessageEntity
import com.cbgm.sparrow.data.database.entity.MessagePartEntity
import com.cbgm.sparrow.data.database.entity.MessageReactionEntity
import com.cbgm.sparrow.data.database.entity.MessageRecipientStateEntity
import com.cbgm.sparrow.data.database.entity.MessageSafetyAssessmentEntity
import com.cbgm.sparrow.data.database.entity.MessageSearchEmbeddingEntity
import com.cbgm.sparrow.data.database.entity.MessageTextEntity
import com.cbgm.sparrow.data.database.entity.ParkedEnvelopeEntity
import com.cbgm.sparrow.data.database.entity.ParkedMessageOperationEntity
import com.cbgm.sparrow.data.database.entity.PendingGroupPacketEntity
import com.cbgm.sparrow.data.database.entity.PendingIdentityPacketEntity
import com.cbgm.sparrow.data.database.entity.PendingRemoteIdentityChangeEntity
import com.cbgm.sparrow.data.database.entity.PollDraftEntity
import com.cbgm.sparrow.data.database.entity.PollDraftMediaEntity
import com.cbgm.sparrow.data.database.entity.PollDraftOptionEntity
import com.cbgm.sparrow.data.database.entity.ProtocolOutboxEntity
import com.cbgm.sparrow.data.database.entity.ProtocolOutboxFailureEventEntity
import com.cbgm.sparrow.data.database.entity.RemoteMailboxRouteEntity
import com.cbgm.sparrow.data.database.entity.RetiringMailboxCredentialEntity
import com.cbgm.sparrow.data.database.entity.VoiceTranscriptEntity
import com.cbgm.sparrow.data.database.migration.IdentityExchangeMigration41To42
import com.cbgm.sparrow.data.database.util.DatabaseConstants

@Database(
    entities = [
        AutoReplyEntity::class,
        AutoReplyRecipientEntity::class,
        ContactEntity::class,
        ContactPhoneNumberEntity::class,
        ContactPublicIdentityEntity::class,
        PendingRemoteIdentityChangeEntity::class,
        ApprovedIdentityReconnectionEntity::class,
        ContactRoutingIdEntity::class,
        ConversationEntity::class,
        ConversationParticipantEntity::class,
        GroupSecurityStateEntity::class,
        GroupMemberKeyEntity::class,
        GroupMembershipEntity::class,
        InvitationEntity::class,
        GroupPinEntity::class,
        GroupVerificationPairEntity::class,
        IdentityExchangeEntity::class,
        MessageEntity::class,
        MessagePartEntity::class,
        MessageTextEntity::class,
        MessageBlobEntity::class,
        VoiceTranscriptEntity::class,
        AttachmentMessageContextEntity::class,
        MessageSearchEmbeddingEntity::class,
        MessageSafetyAssessmentEntity::class,
        MessageRecipientStateEntity::class,
        MessageReactionEntity::class,
        ProtocolOutboxEntity::class,
        ProtocolOutboxFailureEventEntity::class,
        LocalMailboxCredentialEntity::class,
        RemoteMailboxRouteEntity::class,
        RetiringMailboxCredentialEntity::class,
        LinkPreviewEntity::class,
        GroupMetadataEntity::class,
        ContactProfilePictureEntity::class,
        ParkedMessageOperationEntity::class,
        ParkedEnvelopeEntity::class,
        ConversationDraftEntity::class,
        ConversationDraftMediaEntity::class,
        PollDraftEntity::class,
        PollDraftOptionEntity::class,
        PollDraftMediaEntity::class,
        PendingGroupPacketEntity::class,
        PendingIdentityPacketEntity::class
    ],
    version = DatabaseConstants.SCHEMA_VERSION,
    autoMigrations = [
        AutoMigration(from = 26, to = 27),
        AutoMigration(from = 27, to = 28),
        AutoMigration(from = 28, to = 29),
        AutoMigration(from = 29, to = 30),
        AutoMigration(from = 30, to = 31),
        AutoMigration(from = 31, to = 32),
        AutoMigration(from = 32, to = 33),
        AutoMigration(from = 33, to = 34),
        AutoMigration(from = 34, to = 35),
        AutoMigration(from = 35, to = 36),
        AutoMigration(from = 36, to = 37),
        AutoMigration(from = 37, to = 38),
        AutoMigration(from = 38, to = 39),
        AutoMigration(from = 39, to = 40),
        AutoMigration(from = 41, to = 42, spec = IdentityExchangeMigration41To42::class),
        AutoMigration(from = 42, to = 43),
        AutoMigration(from = 55, to = 56),
        AutoMigration(from = 56, to = 57),
        AutoMigration(from = 57, to = 58),
        AutoMigration(from = 58, to = 59),
        AutoMigration(from = 59, to = 60),
        AutoMigration(from = 60, to = 61),
        AutoMigration(from = 61, to = 62),
        AutoMigration(from = 62, to = 63),
        AutoMigration(from = 63, to = 64),
        AutoMigration(from = 64, to = 65),
        AutoMigration(from = 65, to = 66),
        AutoMigration(from = 66, to = 67),
        AutoMigration(from = 67, to = 68),
        AutoMigration(from = 68, to = 69)
    ],
    exportSchema = true
)
@ConstructedBy(SparrowDatabaseConstructor::class)
abstract class SparrowDatabase : RoomDatabase() {
    abstract fun autoReplyDao(): AutoReplyDao

    abstract fun contactDao(): ContactDao

    abstract fun chatDao(): ChatDao

    abstract fun groupSecurityDao(): GroupSecurityDao

    abstract fun groupMembershipDao(): GroupMembershipDao

    abstract fun invitationDao(): InvitationDao

    abstract fun groupPinDao(): GroupPinDao

    abstract fun groupVerificationDao(): GroupVerificationDao

    abstract fun identityExchangeDao(): IdentityExchangeDao

    abstract fun remoteIdentityDao(): RemoteIdentityDao

    abstract fun pendingRemoteIdentityChangeDao(): PendingRemoteIdentityChangeDao

    abstract fun approvedIdentityReconnectionDao(): ApprovedIdentityReconnectionDao

    abstract fun contactRoutingIdDao(): ContactRoutingIdDao

    abstract fun protocolOutboxDao(): ProtocolOutboxDao

    abstract fun messageDeliveryStatusDao(): MessageDeliveryStatusDao

    abstract fun messageAttachmentDao(): MessageAttachmentDao

    abstract fun messageRecipientStateDao(): MessageRecipientStateDao

    abstract fun messageReactionDao(): MessageReactionDao

    abstract fun parkedMessageOperationDao(): ParkedMessageOperationDao

    abstract fun parkedEnvelopeDao(): ParkedEnvelopeDao

    abstract fun messageSearchDao(): MessageSearchDao

    abstract fun messageSafetyDao(): MessageSafetyDao

    abstract fun voiceTranscriptDao(): VoiceTranscriptDao

    abstract fun mailboxRouteDao(): MailboxRouteDao

    abstract fun linkPreviewDao(): LinkPreviewDao

    abstract fun groupMetadataDao(): GroupMetadataDao

    abstract fun contactProfilePictureDao(): ContactProfilePictureDao

    abstract fun conversationDraftDao(): ConversationDraftDao

    abstract fun pollDraftDao(): PollDraftDao

    abstract fun pendingGroupPacketDao(): PendingGroupPacketDao

    abstract fun pendingIdentityPacketDao(): PendingIdentityPacketDao
}
