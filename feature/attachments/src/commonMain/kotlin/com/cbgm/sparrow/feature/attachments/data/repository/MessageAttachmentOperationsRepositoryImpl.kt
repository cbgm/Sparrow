package com.cbgm.sparrow.feature.attachments.data.repository

import com.cbgm.sparrow.core.base.blob.data.dto.EncryptedBlobReferenceDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.CONTACT_MIME_TYPE
import com.cbgm.sparrow.core.base.messagepart.data.dto.ContactDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.ExpenseBoardClosedDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.ExpenseBoardDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.ExpenseDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.FileDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.ImageDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.LOCATION_MIME_TYPE
import com.cbgm.sparrow.core.base.messagepart.data.dto.LocationDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.PollDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.VideoDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.VoiceDto
import com.cbgm.sparrow.core.base.messagepart.data.mapper.toDto
import com.cbgm.sparrow.core.base.messagepart.data.mapper.toMessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.Contact
import com.cbgm.sparrow.core.base.messagepart.domain.model.Expense
import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseBoard
import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseBoardClosed
import com.cbgm.sparrow.core.base.messagepart.domain.model.File
import com.cbgm.sparrow.core.base.messagepart.domain.model.Image
import com.cbgm.sparrow.core.base.messagepart.domain.model.Location
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessageAttachmentPolicy
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.PaymentTransfer
import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.core.base.messagepart.domain.model.Text
import com.cbgm.sparrow.core.base.messagepart.domain.model.Video
import com.cbgm.sparrow.core.base.messagepart.domain.model.Voice
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.data.datasource.MessageAttachmentDataSource
import com.cbgm.sparrow.feature.attachments.data.datasource.MessageAttachmentFileDataSource
import com.cbgm.sparrow.feature.attachments.data.mapper.ContactAttachmentPayloadMapper
import com.cbgm.sparrow.feature.attachments.data.mapper.LocationAttachmentPayloadMapper
import com.cbgm.sparrow.feature.attachments.data.mapper.flattenForPersistence
import com.cbgm.sparrow.feature.attachments.data.mapper.toDto
import com.cbgm.sparrow.feature.attachments.data.mapper.withPersistedParts
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentMessageContext
import com.cbgm.sparrow.feature.attachments.domain.model.CurrentLocation
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class MessageAttachmentOperationsRepositoryImpl(
    private val dataSource: MessageAttachmentDataSource,
    private val fileDataSource: MessageAttachmentFileDataSource
) : MessageAttachmentOperationsRepository {
    override suspend fun persistOutgoing(
        messageId: String,
        parts: List<MessagePart>,
        context: AttachmentMessageContext
    ): Result<List<MessagePart>> = safeSuspendCall {
        if (parts.isEmpty()) return@safeSuspendCall emptyList()
        MessageAttachmentPolicy.requireValid(parts)
        require(parts.none { it is PaymentTransfer || it is Poll || it is Expense || it is ExpenseBoard || it is ExpenseBoardClosed } || context.isGroup) {
            "Polls and expenses are only supported in groups"
        }

        val preparedParts = parts.map { part -> createOutgoingDto(part) }
        val uploadableParts = preparedParts
            .flattenForPersistence()
            .filter { part -> part.payloadBytesOrNull() != null }

        MessageAttachmentPolicy.requireValidTotalPayloadBytes(
            uploadableParts.sumOf { part -> part.requirePayloadBytes().size.toLong() }
        )

        val localFileNames = linkedMapOf<String, String>()
        val localParts = uploadableParts.map { part ->
            val bytes = part.requirePayloadBytes()
            val localFileName = fileDataSource.write(bytes)
            localFileNames[part.id] = localFileName
            val localBlob = EncryptedBlobReferenceDto(
                nodeId = "",
                blobId = "local-${part.id}",
                readCapability = "",
                ciphertextByteSize = bytes.size.toLong(),
                expiresAtEpochMilliseconds = 0L,
                encryptionKey = ByteArray(0),
                nonce = ByteArray(0),
                ciphertextSha256 = ByteArray(0)
            )
            part.withBlob(localBlob)
        }

        dataSource.persistOutgoing(
            messageId = messageId,
            parts = preparedParts.withPersistedParts(localParts),
            deleteCapabilities = emptyMap(),
            localFileNames = localFileNames,
            context = context.toDto()
        )

        // Uploaded when the packet is made (`PrepareOutgoingAttachmentsUseCase`): a message whose upload has to wait stays with its files.
        dataSource.messageParts(messageId).map { it.toMessagePart() }
    }

    override suspend fun persistIncoming(
        messageId: String,
        parts: List<MessagePart>,
        context: AttachmentMessageContext
    ): Result<Unit> =
        safeSuspendCall {
            require(parts.none { it is PaymentTransfer || it is Poll || it is Expense || it is ExpenseBoard || it is ExpenseBoardClosed } || context.isGroup) {
                "Polls and expenses are only supported in groups"
            }
            val dtos = parts.map { it.toDto() }
            dataSource.persistIncoming(messageId, dtos, context.toDto())
        }

    override suspend fun updateConversationDisplayName(
        conversationId: String,
        displayName: String,
        isGroup: Boolean
    ): Result<Unit> =
        safeSuspendCall {
            dataSource.updateConversationDisplayName(conversationId, displayName, isGroup)
        }

    override suspend fun updateMessagePart(messageId: String, part: MessagePart): Result<Unit> =
        safeSuspendCall {
            dataSource.updateMessagePart(messageId = messageId, part = part.toDto())
        }

    override suspend fun messageParts(messageId: String): Result<List<MessagePart>> =
        safeSuspendCall {
            dataSource.messageParts(messageId).map { it.toMessagePart() }
        }

    override suspend fun deleteForMessages(messageIds: List<String>): Result<Unit> =
        safeSuspendCall { dataSource.deleteForMessages(messageIds) }

    override fun observeConversationParts(
        conversationId: String,
        types: Set<MessageAttachmentType>
    ): Flow<Map<String, List<MessagePart>>> =
        dataSource.observeByConversationIdAndTypes(conversationId, types)
            .map { partsByMessageId -> partsByMessageId.mapValues { (_, parts) -> parts.map { part -> part.toMessagePart() } } }

    private suspend fun createOutgoingDto(part: MessagePart): MessagePartDto =
        when (part) {
            is Image -> {
                val bytes = resolveFileBackedBytes(part.localFilePath, part.id)
                MessageAttachmentPolicy.requireValidPayload(part, bytes)
                ImageDto(
                    id = part.id,
                    mimeType = part.mimeType,
                    byteSize = bytes.size.toLong(),
                    width = part.width,
                    height = part.height,
                    fileName = part.fileName,
                    bytes = bytes.copyOf()
                )
            }

            is Video -> {
                val bytes = resolveFileBackedBytes(part.localFilePath, part.id)
                MessageAttachmentPolicy.requireValidPayload(part, bytes)
                VideoDto(
                    id = part.id,
                    mimeType = part.mimeType,
                    byteSize = bytes.size.toLong(),
                    fileName = part.fileName,
                    width = part.width,
                    height = part.height,
                    durationMilliseconds = part.durationMilliseconds,
                    bytes = bytes.copyOf()
                )
            }

            is File -> {
                val bytes = resolveFileBackedBytes(part.localFilePath, part.id)
                MessageAttachmentPolicy.requireValidPayload(part, bytes)
                FileDto(
                    id = part.id,
                    mimeType = part.mimeType,
                    byteSize = bytes.size.toLong(),
                    fileName = part.fileName,
                    bytes = bytes.copyOf()
                )
            }

            is Voice -> {
                val bytes = resolveFileBackedBytes(part.localFilePath, part.id)
                MessageAttachmentPolicy.requireValidPayload(part, bytes)
                VoiceDto(
                    id = part.id,
                    mimeType = part.mimeType,
                    byteSize = bytes.size.toLong(),
                    durationMilliseconds = part.durationMilliseconds,
                    bytes = bytes.copyOf()
                )
            }

            is Location -> {
                val latitude = part.latitude
                val longitude = part.longitude
                val bytes =
                    if (latitude != null && longitude != null) {
                        LocationAttachmentPayloadMapper.encode(CurrentLocation(latitude, longitude))
                    } else {
                        dataSource.loadBytes(part.id)
                    }
                MessageAttachmentPolicy.requireValidPayload(part, bytes)
                LocationDto(
                    id = part.id,
                    mimeType = LOCATION_MIME_TYPE,
                    byteSize = bytes.size.toLong(),
                    bytes = bytes.copyOf()
                )
            }

            is Contact -> {
                val phoneNumber = part.phoneNumber
                val bytes =
                    if (phoneNumber != null) {
                        ContactAttachmentPayloadMapper.encode(
                            SharedContact(
                                displayName = part.displayName,
                                phoneNumber = phoneNumber
                            )
                        )
                    } else {
                        dataSource.loadBytes(part.id)
                    }
                MessageAttachmentPolicy.requireValidPayload(part, bytes)
                ContactDto(
                    id = part.id,
                    mimeType = CONTACT_MIME_TYPE,
                    byteSize = bytes.size.toLong(),
                    bytes = bytes.copyOf()
                )
            }

            is Text -> error("Text is not uploaded as an attachment message part")
            is PaymentTransfer -> part.toDto()
            is ExpenseBoard -> part.toDto() as ExpenseBoardDto
            is ExpenseBoardClosed -> part.toDto() as ExpenseBoardClosedDto
            is Expense -> (part.toDto() as ExpenseDto).copy(
                receipt = part.receipt?.let { createOutgoingDto(it) as ImageDto }
            )
            is Poll -> (part.toDto() as PollDto).copy(
                images = part.images.map { image -> createOutgoingDto(image) as ImageDto }
            )
        }

    private suspend fun resolveFileBackedBytes(localFilePath: String?, sourcePartId: String): ByteArray =
        localFilePath?.let(fileDataSource::readLocalFile) ?: dataSource.loadBytes(sourcePartId)

    private fun MessagePartDto.payloadBytesOrNull(): ByteArray? =
        when (this) {
            is ImageDto -> bytes
            is VideoDto -> bytes
            is FileDto -> bytes
            is VoiceDto -> bytes
            is LocationDto -> bytes
            is ContactDto -> bytes
            else -> null
        }

    private fun MessagePartDto.requirePayloadBytes(): ByteArray =
        requireNotNull(payloadBytesOrNull()) { "Message part $id has no outgoing payload bytes" }

    private fun MessagePartDto.withBlob(blob: EncryptedBlobReferenceDto): MessagePartDto =
        when (this) {
            is ImageDto -> copy(blob = blob)
            is VideoDto -> copy(blob = blob)
            is FileDto -> copy(blob = blob)
            is VoiceDto -> copy(blob = blob)
            is LocationDto -> copy(blob = blob)
            is ContactDto -> copy(blob = blob)
            else -> error("Message part $id is not an uploadable attachment")
        }
}
