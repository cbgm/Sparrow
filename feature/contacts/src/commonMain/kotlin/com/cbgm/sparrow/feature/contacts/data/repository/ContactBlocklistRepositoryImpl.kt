package com.cbgm.sparrow.feature.contacts.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactBlocklistDataSource
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactBlocklistRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class ContactBlocklistRepositoryImpl(
    private val dataSource: ContactBlocklistDataSource
) : ContactBlocklistRepository {
    private val mutex = Mutex()
    private val blockUnknownContactInvites = MutableStateFlow(false)
    private val blockedContactIds = MutableStateFlow<Set<String>>(emptySet())

    override fun observeBlockUnknownContactInvites(): Flow<Boolean> =
        blockUnknownContactInvites
            .onStart {
                blockUnknownContactInvites.value = dataSource.getBlockUnknownContactInvites()
            }.distinctUntilChanged()

    override suspend fun getBlockUnknownContactInvites(): Result<Boolean> =
        safeSuspendCall {
            val enabled = dataSource.getBlockUnknownContactInvites()
            blockUnknownContactInvites.value = enabled
            enabled
        }

    override suspend fun setBlockUnknownContactInvites(enabled: Boolean): Result<Unit> =
        safeSuspendCall {
            dataSource.setBlockUnknownContactInvites(enabled)
            blockUnknownContactInvites.value = enabled
        }

    override fun observeBlockedContactIds(): Flow<Set<String>> =
        blockedContactIds
            .onStart {
                blockedContactIds.value = loadBlockedContactIds()
            }.distinctUntilChanged()

    override suspend fun getBlockedContactIds(): Result<Set<String>> =
        safeSuspendCall {
            val contactIds = loadBlockedContactIds()
            blockedContactIds.value = contactIds
            contactIds
        }

    override suspend fun isBlocked(contactId: String): Result<Boolean> =
        safeSuspendCall {
            require(contactId.isNotBlank()) {
                "Contact ID must not be blank"
            }

            getBlockedContactIds().getOrThrow().contains(contactId)
        }

    override suspend fun clear(): Result<Unit> =
        safeSuspendCall {
            dataSource.clear()
            blockUnknownContactInvites.value = false
            blockedContactIds.value = emptySet()
        }

    override suspend fun block(contactId: String): Result<Unit> =
        safeSuspendCall {
            updateBlockedContactIds(contactId = contactId, blocked = true)
        }

    override suspend fun unblock(contactId: String): Result<Unit> =
        safeSuspendCall {
            updateBlockedContactIds(contactId = contactId, blocked = false)
        }

    private suspend fun updateBlockedContactIds(
        contactId: String,
        blocked: Boolean
    ) {
        require(contactId.isNotBlank()) {
            "Contact ID must not be blank"
        }

        mutex.withLock {
            val updatedIds =
                loadBlockedContactIds()
                    .toMutableSet()
                    .apply {
                        if (blocked) {
                            add(contactId)
                        } else {
                            remove(contactId)
                        }
                    }.toSet()

            dataSource.setBlockedContactIds(updatedIds.sorted().joinToString(separator = CONTACT_ID_SEPARATOR))
            blockedContactIds.value = updatedIds
        }
    }

    private suspend fun loadBlockedContactIds(): Set<String> =
        dataSource
            .getBlockedContactIds()
            ?.split(CONTACT_ID_SEPARATOR)
            ?.map { contactId -> contactId.trim() }
            ?.filter { contactId -> contactId.isNotEmpty() }
            ?.toSet()
            .orEmpty()

    private companion object {
        const val CONTACT_ID_SEPARATOR = "\n"
    }
}
