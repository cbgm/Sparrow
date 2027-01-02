package com.cbgm.sparrow.feature.attachments.data.repository

import com.cbgm.sparrow.core.base.messagepart.data.mapper.toMessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.data.datasource.MessageAttachmentDataSource
import com.cbgm.sparrow.feature.attachments.data.mapper.ContactAttachmentPayloadMapper
import com.cbgm.sparrow.feature.attachments.data.mapper.LocationAttachmentPayloadMapper
import com.cbgm.sparrow.feature.attachments.data.mapper.toAttachmentStorageSummary
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentStorageSummary
import com.cbgm.sparrow.feature.attachments.domain.model.CurrentLocation
import com.cbgm.sparrow.feature.attachments.domain.model.LocalAttachment
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class MessageAttachmentRepositoryImpl(
    private val dataSource: MessageAttachmentDataSource
) : MessageAttachmentRepository {
    private val logger = SparrowLog.withTag("MessageAttachmentRepository")

    override fun observePartsByMessageIds(messageIds: List<String>): Flow<Map<String, List<MessagePart>>> =
        dataSource.observeByMessageIds(messageIds)

    override suspend fun loadLocalFile(partId: String, pinnedBlob: EncryptedBlobReference?): Result<String> =
        safeSuspendCall {
            dataSource.loadLocalFile(partId, pinnedBlob)
        }.onFailure { error ->
            logger.error(error) { "Could not load local message-part content $partId" }
        }

    override suspend fun loadLocation(partId: String, pinnedBlob: EncryptedBlobReference?): Result<CurrentLocation> =
        safeSuspendCall {
            val bytes = dataSource.loadBytes(partId, pinnedBlob)
            requireNotNull(LocationAttachmentPayloadMapper.decode(bytes)) {
                "Location message-part payload is invalid"
            }
        }.onFailure { error ->
            logger.error(error) { "Could not load location message part $partId" }
        }

    override suspend fun loadContact(partId: String, pinnedBlob: EncryptedBlobReference?): Result<SharedContact> =
        safeSuspendCall {
            val bytes = dataSource.loadBytes(partId, pinnedBlob)
            requireNotNull(ContactAttachmentPayloadMapper.decode(bytes)) {
                "Contact message-part payload is invalid"
            }
        }.onFailure { error ->
            logger.error(error) { "Could not load contact message part $partId" }
        }

    override fun observeLocalAttachments(conversationId: String): Flow<List<LocalAttachment>> =
        dataSource.observeLocalByConversation(conversationId)
            .map { attachments ->
                attachments.map { attachment ->
                    LocalAttachment(
                        part = attachment.part.toMessagePart(),
                        createdAtEpochMilliseconds = attachment.createdAtEpochMilliseconds
                    )
                }
            }

    override fun observeStorageSummaries(): Flow<List<AttachmentStorageSummary>> =
        dataSource.observeStorageSummaries()
            .map { summaries -> summaries.map { summary -> summary.toAttachmentStorageSummary() } }

    override suspend fun deleteLocalAttachments(attachmentIds: Set<String>): Result<Unit> = safeSuspendCall {
        dataSource.deleteLocal(attachmentIds)
    }

    override suspend fun deleteLocalAttachmentsForConversation(conversationId: String): Result<Unit> = safeSuspendCall {
        dataSource.deleteLocalForConversation(conversationId)
    }
}
