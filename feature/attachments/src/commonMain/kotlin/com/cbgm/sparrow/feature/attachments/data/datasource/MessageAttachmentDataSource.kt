package com.cbgm.sparrow.feature.attachments.data.datasource

import com.cbgm.sparrow.core.base.blob.data.model.EncryptedBlobReferenceDto
import com.cbgm.sparrow.core.base.messagepart.data.mapper.toMessagePart
import com.cbgm.sparrow.core.base.messagepart.data.model.ContactDto
import com.cbgm.sparrow.core.base.messagepart.data.model.FileDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ImageDto
import com.cbgm.sparrow.core.base.messagepart.data.model.LocationDto
import com.cbgm.sparrow.core.base.messagepart.data.model.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VideoDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VoiceDto
import com.cbgm.sparrow.core.base.messagepart.domain.model.Contact
import com.cbgm.sparrow.core.base.messagepart.domain.model.Location
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.data.database.dao.MessageAttachmentDao
import com.cbgm.sparrow.data.database.dao.VoiceTranscriptDao
import com.cbgm.sparrow.data.database.entity.MessageBlobEntity
import com.cbgm.sparrow.data.database.entity.MessagePartEntity
import com.cbgm.sparrow.data.database.entity.VoiceTranscriptEntity
import com.cbgm.sparrow.feature.attachments.data.mapper.ContactAttachmentPayload
import com.cbgm.sparrow.feature.attachments.data.mapper.LocationAttachmentPayload
import com.cbgm.sparrow.feature.attachments.data.mapper.flattenForPersistence
import com.cbgm.sparrow.feature.attachments.data.mapper.toDto
import com.cbgm.sparrow.feature.attachments.data.mapper.toDtos
import com.cbgm.sparrow.feature.attachments.data.mapper.toEncryptedBlobReferenceDto
import com.cbgm.sparrow.feature.attachments.data.mapper.toEntity
import com.cbgm.sparrow.feature.attachments.data.mapper.toMessageBlobEntityOrNull
import com.cbgm.sparrow.feature.attachments.data.mapper.toMessagePartEntity
import com.cbgm.sparrow.feature.attachments.data.mapper.toPersistedTranscript
import com.cbgm.sparrow.feature.attachments.data.mapper.toSavedFileMetadata
import com.cbgm.sparrow.feature.attachments.data.mapper.toVoiceAttachmentTranscript
import com.cbgm.sparrow.feature.attachments.data.model.AttachmentMessageContextDto
import com.cbgm.sparrow.feature.attachments.data.model.AttachmentStorageSummaryDto
import com.cbgm.sparrow.feature.attachments.data.model.LocalAttachmentDto
import com.cbgm.sparrow.protocol.attachment.GroupPinnedAttachmentSource
import com.cbgm.sparrow.protocol.attachment.MessageAttachmentType
import com.cbgm.sparrow.protocol.attachment.MessagePartContentSource
import com.cbgm.sparrow.protocol.attachment.VoiceAttachmentSource
import com.cbgm.sparrow.protocol.attachment.VoiceAttachmentTranscript
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

internal class MessageAttachmentDataSource(
    private val attachmentDao: MessageAttachmentDao,
    private val voiceTranscriptDao: VoiceTranscriptDao,
    private val fileDataSource: MessageAttachmentFileDataSource,
    private val blobTransferDataSource: BlobTransferDataSource,
    private val groupPinnedAttachmentSource: GroupPinnedAttachmentSource
) : MessagePartContentSource,
    VoiceAttachmentSource {
    private val logger = SparrowLog.withTag("MessageAttachmentDataSource")

    // Cache files of pinned parts whose message never arrived here; downloaded again after a restart.
    // Copy-on-write map in an atomic reference: java.util.concurrent is not available on iOS.
    @OptIn(ExperimentalAtomicApi::class)
    private val pinnedFileNames = AtomicReference(emptyMap<String, String>())
    private val cachingMessageIds = mutableSetOf<String>()
    private val cachingMessageIdsMutex = Mutex()

    override suspend fun contact(partId: String): Contact? =
        runCatching { ContactAttachmentPayload.decode(loadBytes(partId)) }
            .onFailure { error -> if (error is CancellationException) throw error }
            .getOrNull()
            ?.let { card -> Contact(id = partId, displayName = card.displayName, phoneNumber = card.phoneNumber) }

    override suspend fun parts(messageId: String): List<MessagePartDto> = messageParts(messageId)

    override suspend fun location(partId: String): Location? =
        runCatching { LocationAttachmentPayload.decode(loadBytes(partId)) }
            .onFailure { error -> if (error is CancellationException) throw error }
            .getOrNull()
            ?.let { point -> Location(id = partId, latitude = point.latitude, longitude = point.longitude) }

    suspend fun persistOutgoing(
        messageId: String,
        parts: List<MessagePartDto>,
        deleteCapabilities: Map<String, String>,
        localFileNames: Map<String, String>,
        context: AttachmentMessageContextDto
    ) {
        if (parts.isEmpty()) return
        saveMessageContext(messageId, context)
        val persistedParts = parts.flattenForPersistence()
        attachmentDao.upsertMessageParts(
            parts = persistedParts.mapIndexed { index, part -> part.toMessagePartEntity(messageId, index + 1) },
            blobs = persistedParts.mapNotNull { part ->
                part.toMessageBlobEntityOrNull(
                    deleteCapability = deleteCapabilities[part.id],
                    localFilePath = localFileNames[part.id]
                )
            }
        )
    }

    suspend fun updateRemoteBlobReference(
        partId: String,
        blobReference: EncryptedBlobReferenceDto,
        deleteCapability: String
    ) {
        check(
            attachmentDao.updateRemoteBlobReference(
                partId = partId,
                nodeId = blobReference.nodeId,
                blobId = blobReference.blobId,
                readCapability = blobReference.readCapability,
                ciphertextByteSize = blobReference.ciphertextByteSize,
                blobExpiresAtEpochMilliseconds = blobReference.expiresAtEpochMilliseconds,
                encryptionKey = blobReference.encryptionKey,
                nonce = blobReference.nonce,
                ciphertextSha256 = blobReference.ciphertextSha256,
                deleteCapability = deleteCapability
            ) == 1
        ) { "Message blob was not found to update remote reference" }
    }

    suspend fun persistIncoming(
        messageId: String,
        parts: List<MessagePartDto>,
        context: AttachmentMessageContextDto
    ) {
        if (parts.isEmpty()) return
        saveMessageContext(messageId, context)
        val persistedParts = parts.flattenForPersistence()
        persistedParts.forEach { part ->
            val existing = attachmentDao.findPartById(part.id)
            check(existing == null || existing.messageId == messageId) { "Message part ID belongs to another message" }
        }
        attachmentDao.upsertMessageParts(
            parts = persistedParts.mapIndexed { index, part -> part.toMessagePartEntity(messageId, index + 1) },
            blobs = persistedParts.mapNotNull { part ->
                part.toMessageBlobEntityOrNull(
                    deleteCapability = null,
                    localFilePath = attachmentDao.findBlobByPartId(part.id)?.localFilePath
                )
            }
        )
    }

    private suspend fun saveMessageContext(messageId: String, context: AttachmentMessageContextDto) {
        require(context.conversationId.isNotBlank())
        attachmentDao.upsertMessageContext(context.toEntity(messageId))
    }

    suspend fun updateConversationDisplayName(conversationId: String, displayName: String, isGroup: Boolean) {
        require(conversationId.isNotBlank())
        val normalizedName = displayName.ifBlank { conversationId }
        attachmentDao.updateConversationDisplayName(conversationId, normalizedName, isGroup)
        fileDataSource.updateSavedConversationName(conversationId, normalizedName)
    }

    suspend fun updateMessagePart(messageId: String, part: MessagePartDto) {
        val existing = attachmentDao.findPartById(part.id) ?: error("Message part was not found")
        check(existing.messageId == messageId) { "Message part belongs to another message" }
        attachmentDao.upsertParts(
            listOf(part.toMessagePartEntity(messageId = messageId, position = existing.position))
        )
    }

    suspend fun messageParts(messageId: String): List<MessagePartDto> {
        val parts = attachmentDao.findMessagePartsByMessageId(messageId)
        return parts.toDtos(
            blobs = loadBlobs(parts),
            resolveLocalFilePath = fileDataSource::resolveCacheFilePath
        )
    }

    /** Whether the part's blob is stored, that is, its message arrived on this device. */
    suspend fun hasBlob(partId: String): Boolean =
        withContext(Dispatchers.IO) { attachmentDao.findBlobByPartId(partId) != null }

    /**
     * The bytes of a pinned part whose message never arrived on this device (the member joined after it was pinned),
     * downloaded once with the blob reference the pin carries and kept in the cache directory.
     */
    suspend fun loadPinnedBytes(partId: String, blob: EncryptedBlobReferenceDto): ByteArray =
        withContext(Dispatchers.IO) {
            pinnedFileName(partId)?.let(fileDataSource::read)?.let { bytes -> return@withContext bytes }
            val bytes = blobTransferDataSource.download(blob)
            rememberPinnedFileName(partId, fileDataSource.write(bytes))
            bytes
        }

    fun resolvePinnedFilePath(partId: String): String? = pinnedFileName(partId)?.let(fileDataSource::resolveCacheFilePath)

    @OptIn(ExperimentalAtomicApi::class)
    private fun pinnedFileName(partId: String): String? = pinnedFileNames.load()[partId]

    @OptIn(ExperimentalAtomicApi::class)
    private fun rememberPinnedFileName(partId: String, fileName: String) {
        while (true) {
            val current = pinnedFileNames.load()
            if (pinnedFileNames.compareAndSet(current, current + (partId to fileName))) return
        }
    }

    suspend fun loadDetachedBytes(partId: String): ByteArray =
        withContext(Dispatchers.IO) {
            val blob = attachmentDao.findBlobByPartId(partId) ?: error("Message blob was not found")
            blob.localFilePath?.let(fileDataSource::read) ?: downloadAndCacheFile(blob)
        }

    suspend fun cacheIncoming(messageId: String) {
        if (messageId.isBlank()) return
        val shouldCache = cachingMessageIdsMutex.withLock { cachingMessageIds.add(messageId) }
        if (!shouldCache) return
        try {
            cacheIncomingParts(messageId)
        } finally {
            cachingMessageIdsMutex.withLock { cachingMessageIds.remove(messageId) }
        }
    }

    private suspend fun cacheIncomingParts(messageId: String) {
        coroutineScope {
            attachmentDao.findBlobPartsByMessageId(messageId)
                .map { part ->
                    async {
                        try {
                            loadBytes(part.id)
                        } catch (error: Exception) {
                            logger.error(error) { "Could not cache message part ${part.id}" }
                        }
                    }
                }.awaitAll()
        }
    }

    override suspend fun saveTranscript(partId: String, transcript: VoiceAttachmentTranscript) {
        voiceTranscriptDao.upsert(
            VoiceTranscriptEntity(
                partId = partId,
                transcript = transcript.toPersistedTranscript()
            )
        )
    }

    override fun observeTranscript(partId: String): Flow<VoiceAttachmentTranscript?> =
        voiceTranscriptDao.observe(partId).map { value -> value?.toVoiceAttachmentTranscript() }

    suspend fun resolveLocalFilePath(attachmentId: String): String? =
        withContext(Dispatchers.IO) {
            attachmentDao.findBlobByPartId(attachmentId)
                ?.localFilePath
                ?.let(fileDataSource::resolveCacheFilePath)
        }

    suspend fun loadBytes(attachmentId: String): ByteArray =
        withContext(Dispatchers.IO) {
            val part = attachmentDao.findPartById(attachmentId) ?: error("Message part was not found")
            val blob = attachmentDao.findBlobByPartId(attachmentId) ?: error("Message blob was not found")
            val partDto = part.toDto(blob, fileDataSource::resolveCacheFilePath)
            val bytes = blob.localFilePath?.let(fileDataSource::read) ?: downloadAndCacheFile(blob)

            if (part.type != MessageAttachmentType.VOICE.name) {
                saveIncomingConversationCopy(
                    messageId = part.messageId,
                    part = partDto,
                    bytes = bytes
                )
            }
            bytes
        }

    private suspend fun downloadAndCacheFile(blob: MessageBlobEntity): ByteArray {
        val bytes = blobTransferDataSource.download(blob.toEncryptedBlobReferenceDto())
        val localFilePath = fileDataSource.write(bytes)
        check(attachmentDao.updateLocalFilePath(blob.partId, localFilePath) == 1) {
            "Message part disappeared while it was cached"
        }
        return bytes
    }

    fun observeByMessageIds(messageIds: List<String>): Flow<Map<String, List<MessagePart>>> =
        attachmentDao.observeMessagePartsByMessageIds(messageIds)
            .map { parts ->
                val blobs = loadBlobs(parts)
                parts.groupBy(MessagePartEntity::messageId).mapValues { (_, messageParts) ->
                    messageParts
                        .toDtos(blobs = blobs, resolveLocalFilePath = fileDataSource::resolveCacheFilePath)
                        .map { part -> part.toMessagePart() }
                }
            }

    fun observeExpenseState(conversationId: String): Flow<List<MessagePartDto>> =
        attachmentDao.observeMessagePartsByConversationIdAndTypes(
            conversationId,
            listOf(MessageAttachmentType.EXPENSE.name, MessageAttachmentType.PAYMENT_TRANSFER.name)
        ).map { parts ->
            val blobs = loadBlobs(parts)
            parts.groupBy(MessagePartEntity::messageId).values.flatMap { messageParts ->
                messageParts.toDtos(blobs, fileDataSource::resolveCacheFilePath)
            }
        }

    fun observeByConversationIdAndType(
        conversationId: String,
        type: MessageAttachmentType
    ): Flow<Map<String, List<MessagePartDto>>> =
        attachmentDao.observeMessagePartsByConversationIdAndType(conversationId, type.name)
            .map { parts ->
                val blobs = loadBlobs(parts)
                parts.groupBy(MessagePartEntity::messageId).mapValues { (_, messageParts) ->
                    messageParts.toDtos(
                        blobs = blobs,
                        resolveLocalFilePath = fileDataSource::resolveCacheFilePath
                    )
                }
            }

    suspend fun deleteForMessages(messageIds: List<String>) {
        if (messageIds.isEmpty()) return
        val parts = attachmentDao.findBlobPartsByMessageIds(messageIds)
        val blobs = loadBlobs(parts)
        deleteLocal(parts.mapTo(mutableSetOf(), MessagePartEntity::id))

        blobs.forEach { blob ->
            blob.deleteCapability?.let { deleteCapability ->
                try {
                    blobTransferDataSource.delete(
                        reference = blob.toEncryptedBlobReferenceDto(),
                        deleteCapability = deleteCapability
                    )
                } catch (error: Throwable) {
                    logger.error(error) { "Could not delete remote message blob ${blob.blobId}" }
                }
            }
        }
        attachmentDao.deleteByMessageIds(messageIds)
    }

    private suspend fun loadBlobs(parts: List<MessagePartEntity>): List<MessageBlobEntity> =
        if (parts.isEmpty()) {
            emptyList()
        } else {
            attachmentDao.findBlobsByPartIds(parts.map(MessagePartEntity::id))
        }

    // Parts and their files: own messages and group pins.
    suspend fun loadLocalFile(partId: String, groupId: String?): String {
        require(partId.isNotBlank()) { "Message part ID must not be blank" }
        localFilePath(partId, groupId)?.let { localFilePath ->
            return localFilePath
        }

        loadBytes(partId, groupId)

        return requireNotNull(localFilePath(partId, groupId)) {
            "Message part was loaded but no local cache file exists"
        }
    }

    /** [groupId] reads a part of that group's pinned snapshot, also for a member who never received the message. */
    override suspend fun loadBytes(partId: String, groupId: String?): ByteArray {
        require(partId.isNotBlank()) { "Message part ID must not be blank" }
        if (groupId == null) return loadBytes(partId)
        check(groupPinnedAttachmentSource.isPinned(groupId, partId)) { "Pinned message attachment was not found" }
        if (hasBlob(partId)) return loadDetachedBytes(partId)
        // A member who joined after the message was pinned never received it: the pin carries the blob reference.
        val blob =
            requireNotNull(groupPinnedAttachmentSource.pinnedPart(groupId, partId)?.blobReference()) {
                "The pinned message carries no blob for this part"
            }
        return loadPinnedBytes(partId, blob)
    }

    private suspend fun localFilePath(partId: String, groupId: String?): String? =
        resolveLocalFilePath(partId)
            ?: groupId?.let { resolvePinnedFilePath(partId) }

    private fun MessagePartDto.blobReference(): EncryptedBlobReferenceDto? =
        when (this) {
            is ImageDto -> blob
            is VideoDto -> blob
            is FileDto -> blob
            is VoiceDto -> blob
            is LocationDto -> blob
            is ContactDto -> blob
            else -> null
        }

    // Copies saved on this device: the Media & files list, storage summary and deletion.
    private suspend fun saveIncomingConversationCopy(
        messageId: String,
        part: MessagePartDto,
        bytes: ByteArray
    ) {
        val saveMetadata = part.toSavedFileMetadata() ?: return

        try {
            val context = attachmentDao.findMessageContext(messageId) ?: return
            if (context.isMine) return

            fileDataSource.saveForConversation(
                conversationId = context.conversationId,
                displayName = context.displayName,
                attachmentId = part.id,
                isMedia = saveMetadata.isMedia,
                mimeType = saveMetadata.mimeType,
                bytes = bytes
            )
        } catch (error: Throwable) {
            logger.error(error) { "Could not save Sparrow conversation copy for message part ${part.id}" }
        }
    }

    fun observeLocalByConversation(conversationId: String): Flow<List<LocalAttachmentDto>> {
        require(conversationId.isNotBlank()) { "Conversation ID must not be blank" }
        return attachmentDao.observeLocalPartsByConversationId(conversationId)
            .map { parts ->
                if (parts.isEmpty()) return@map emptyList()

                val createdAtByMessageId =
                    attachmentDao.findMessageContexts(parts.map(MessagePartEntity::messageId).distinct())
                        .associate { context -> context.messageId to context.createdAtEpochMilliseconds }
                val messageIdByPartId = parts.associate { part -> part.id to part.messageId }

                parts.toDtos(loadBlobs(parts), fileDataSource::resolveCacheFilePath)
                    .filter { part -> part.isManagedLocalPart() }
                    .map { part ->
                        LocalAttachmentDto(
                            part = part,
                            createdAtEpochMilliseconds =
                                messageIdByPartId[part.id]?.let(createdAtByMessageId::get) ?: 0L
                        )
                    }
            }
    }

    fun observeStorageSummaries(): Flow<List<AttachmentStorageSummaryDto>> =
        attachmentDao.observeAllLocalParts()
            .map { parts ->
                if (parts.isEmpty()) return@map emptyList()

                val blobsByPartId = loadBlobs(parts).associateBy(MessageBlobEntity::partId)
                val contextsByMessageId =
                    attachmentDao.findMessageContexts(parts.map(MessagePartEntity::messageId).distinct())
                        .associateBy { context -> context.messageId }

                parts.mapNotNull { part ->
                    val context = contextsByMessageId[part.messageId] ?: return@mapNotNull null
                    val blob = blobsByPartId[part.id] ?: return@mapNotNull null
                    part.toDto(blob, fileDataSource::resolveCacheFilePath)
                        .takeIf { partDto -> partDto.isManagedLocalPart() }
                        ?.let { partDto ->
                            StoredPart(
                                conversationId = context.conversationId,
                                displayName = context.displayName,
                                isGroup = context.isGroup,
                                part = partDto
                            )
                        }
                }.groupBy(StoredPart::conversationId)
                    .mapNotNull { (conversationId, storedParts) ->
                        val first = storedParts.firstOrNull() ?: return@mapNotNull null
                        AttachmentStorageSummaryDto(
                            conversationId = conversationId,
                            displayName = first.displayName,
                            isGroup = first.isGroup,
                            parts = storedParts.map(StoredPart::part)
                        )
                    }.sortedBy { summary -> summary.displayName.lowercase() }
            }

    suspend fun deleteLocal(attachmentIds: Set<String>) {
        if (attachmentIds.isEmpty()) return

        val parts = attachmentDao.findLocalPartsByIds(attachmentIds.toList())
        if (parts.isEmpty()) return

        val blobsByPartId = loadBlobs(parts).associateBy(MessageBlobEntity::partId)
        val contextsByMessageId =
            attachmentDao.findMessageContexts(parts.map(MessagePartEntity::messageId).distinct())
                .associateBy { context -> context.messageId }

        parts.forEach { part ->
            blobsByPartId[part.id]?.localFilePath?.let(fileDataSource::delete)
            contextsByMessageId[part.messageId]?.let { context ->
                fileDataSource.deleteSavedAttachment(
                    conversationId = context.conversationId,
                    attachmentId = part.id
                )
            }
        }

        attachmentDao.clearLocalFilePaths(parts.map(MessagePartEntity::id))
    }

    suspend fun deleteLocalForConversation(conversationId: String) {
        require(conversationId.isNotBlank()) { "Conversation ID must not be blank" }
        val parts = attachmentDao.findBlobPartsByConversationId(conversationId)
        loadBlobs(parts).forEach { blob ->
            blob.localFilePath?.let(fileDataSource::delete)
        }
        fileDataSource.deleteSavedConversation(conversationId)
        attachmentDao.clearLocalFilePathsForConversation(conversationId)
    }

    private fun MessagePartDto.isManagedLocalPart(): Boolean =
        this is ImageDto || this is VideoDto || this is FileDto || this is VoiceDto

    private data class StoredPart(
        val conversationId: String,
        val displayName: String,
        val isGroup: Boolean,
        val part: MessagePartDto
    )
}
