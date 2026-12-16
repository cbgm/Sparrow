package com.cbgm.sparrow.feature.attachments.data.datasource

import com.cbgm.sparrow.core.base.blob.data.model.EncryptedBlobReferenceDto
import com.cbgm.sparrow.core.base.messagepart.data.mapper.toDto
import com.cbgm.sparrow.core.base.messagepart.data.mapper.toEncryptedBlobReference
import com.cbgm.sparrow.core.base.messagepart.data.mapper.toMessagePart
import com.cbgm.sparrow.core.base.messagepart.data.model.FileDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ImageDto
import com.cbgm.sparrow.core.base.messagepart.data.model.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VideoDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VoiceDto
import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.data.database.dao.MessageAttachmentDao
import com.cbgm.sparrow.data.database.dao.VoiceTranscriptDao
import com.cbgm.sparrow.data.database.entity.MessageBlobEntity
import com.cbgm.sparrow.data.database.entity.MessagePartEntity
import com.cbgm.sparrow.data.database.entity.VoiceTranscriptEntity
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
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentBlobDeletion
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentDownload
import com.cbgm.sparrow.protocol.attachment.MessageAttachmentType
import com.cbgm.sparrow.protocol.attachment.VoiceAttachmentSource
import com.cbgm.sparrow.protocol.attachment.VoiceAttachmentTranscript
import kotlinx.coroutines.Dispatchers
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
    private val blobCipherDataSource: BlobCipherDataSource
) : VoiceAttachmentSource {
    private val logger = SparrowLog.withTag("MessageAttachmentDataSource")

    // Cache files of pinned parts whose message never arrived here; downloaded again after a restart.
    // Copy-on-write map in an atomic reference: java.util.concurrent is not available on iOS.
    @OptIn(ExperimentalAtomicApi::class)
    private val pinnedFileNames = AtomicReference(emptyMap<String, String>())
    private val cachingMessageIds = mutableSetOf<String>()
    private val cachingMessageIdsMutex = Mutex()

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

    /** Part [partId] with its blob reference, or null when it is unknown. */
    suspend fun messagePart(partId: String): MessagePartDto? =
        withContext(Dispatchers.IO) {
            val part = attachmentDao.findPartById(partId) ?: return@withContext null
            part.toDto(attachmentDao.findBlobByPartId(partId), fileDataSource::resolveCacheFilePath)
        }

    /** Whether the part's blob is stored, that is, its message arrived on this device. */
    suspend fun hasBlob(partId: String): Boolean =
        withContext(Dispatchers.IO) { attachmentDao.findBlobByPartId(partId) != null }

    /**
     * The bytes of a pinned part whose message never arrived on this device (the member joined after it was pinned),
     * downloaded once with the blob reference the pin carries ([storeDownload]) and kept in the cache directory.
     */
    suspend fun loadPinnedBytes(partId: String): ByteArray =
        withContext(Dispatchers.IO) {
            pinnedFileName(partId)?.let(fileDataSource::read) ?: error("Pinned message part was not downloaded")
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
            blob.localFilePath?.let(fileDataSource::read) ?: error("Message part was not downloaded")
        }

    /** False when the parts of message [messageId] are already being cached; [finishCaching] ends it. */
    suspend fun startCaching(messageId: String): Boolean =
        cachingMessageIdsMutex.withLock { cachingMessageIds.add(messageId) }

    suspend fun finishCaching(messageId: String) {
        cachingMessageIdsMutex.withLock { cachingMessageIds.remove(messageId) }
    }

    /** The parts of message [messageId] that have a blob. */
    suspend fun blobPartIds(messageId: String): List<String> =
        attachmentDao.findBlobPartsByMessageId(messageId).map(MessagePartEntity::id)

    /**
     * What has to be downloaded before the bytes of part [partId] can be read, or null when they are stored here.
     * [pinnedBlob] is the blob a group pin carries for the part, for a member who never received the message.
     */
    suspend fun pendingDownload(partId: String, pinnedBlob: EncryptedBlobReference?): AttachmentDownload? =
        withContext(Dispatchers.IO) {
            val blob = attachmentDao.findBlobByPartId(partId)
            when {
                blob != null ->
                    if (blob.localFilePath?.let(fileDataSource::resolveCacheFilePath) != null) {
                        null
                    } else {
                        AttachmentDownload(partId, blob.toEncryptedBlobReferenceDto().toEncryptedBlobReference(), isPinned = false)
                    }
                pinnedBlob != null ->
                    if (resolvePinnedFilePath(partId) != null) null else AttachmentDownload(partId, pinnedBlob, isPinned = true)
                else -> error("Message blob was not found")
            }
        }

    /** Decrypts the [ciphertext] downloaded for [download] and keeps the bytes in the cache directory. */
    suspend fun storeDownload(download: AttachmentDownload, ciphertext: ByteArray) {
        withContext(Dispatchers.IO) {
            val bytes = blobCipherDataSource.open(download.blob.toDto(), ciphertext)
            val fileName = fileDataSource.write(bytes)
            if (download.isPinned) {
                rememberPinnedFileName(download.partId, fileName)
                return@withContext
            }
            check(attachmentDao.updateLocalFilePath(download.partId, fileName) == 1) {
                "Message part disappeared while it was cached"
            }
            val part = attachmentDao.findPartById(download.partId) ?: return@withContext
            val blob = attachmentDao.findBlobByPartId(download.partId) ?: return@withContext
            if (part.type != MessageAttachmentType.VOICE.name) {
                saveIncomingConversationCopy(part.messageId, part.toDto(blob, fileDataSource::resolveCacheFilePath), bytes)
            }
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
            val bytes = blob.localFilePath?.let(fileDataSource::read) ?: error("Message part was not downloaded")

            if (part.type != MessageAttachmentType.VOICE.name) {
                saveIncomingConversationCopy(
                    messageId = part.messageId,
                    part = partDto,
                    bytes = bytes
                )
            }
            bytes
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
        deleteLocal(parts.mapTo(mutableSetOf(), MessagePartEntity::id))
        attachmentDao.deleteByMessageIds(messageIds)
    }

    /** The sent blobs of messages [messageIds], which this device may delete at their nodes. */
    suspend fun remoteBlobDeletions(messageIds: List<String>): List<AttachmentBlobDeletion> {
        if (messageIds.isEmpty()) return emptyList()
        return loadBlobs(attachmentDao.findBlobPartsByMessageIds(messageIds)).mapNotNull { blob ->
            blob.deleteCapability?.let { deleteCapability ->
                AttachmentBlobDeletion(nodeId = blob.nodeId, blobId = blob.blobId, deleteCapability = deleteCapability)
            }
        }
    }

    private suspend fun loadBlobs(parts: List<MessagePartEntity>): List<MessageBlobEntity> =
        if (parts.isEmpty()) {
            emptyList()
        } else {
            attachmentDao.findBlobsByPartIds(parts.map(MessagePartEntity::id))
        }

    // Parts and their files: own messages and group pins.

    /** [pinnedBlob] is the blob a group pin carries for the part, for a member who never received the message. */
    suspend fun loadLocalFile(partId: String, pinnedBlob: EncryptedBlobReference?): String {
        require(partId.isNotBlank()) { "Message part ID must not be blank" }
        localFilePath(partId, pinnedBlob)?.let { localFilePath ->
            return localFilePath
        }

        loadBytes(partId, pinnedBlob)

        return requireNotNull(localFilePath(partId, pinnedBlob)) {
            "Message part was loaded but no local cache file exists"
        }
    }

    /** [pinnedBlob] is the blob a group pin carries for the part, for a member who never received the message. */
    override suspend fun loadBytes(partId: String, pinnedBlob: EncryptedBlobReference?): ByteArray {
        require(partId.isNotBlank()) { "Message part ID must not be blank" }
        if (pinnedBlob == null) return loadBytes(partId)
        if (hasBlob(partId)) return loadDetachedBytes(partId)
        return loadPinnedBytes(partId)
    }

    private suspend fun localFilePath(partId: String, pinnedBlob: EncryptedBlobReference?): String? =
        resolveLocalFilePath(partId)
            ?: pinnedBlob?.let { resolvePinnedFilePath(partId) }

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
