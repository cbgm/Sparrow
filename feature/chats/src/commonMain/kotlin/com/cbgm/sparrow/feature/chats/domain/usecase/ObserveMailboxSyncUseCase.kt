package com.cbgm.sparrow.feature.chats.domain.usecase

import com.cbgm.sparrow.feature.chats.domain.repository.MailboxSyncRepository
import kotlinx.coroutines.flow.Flow

/**
 * True while the mailboxes are read. Updates that waited there (a pin or expense board changed several times while
 * the app was closed) arrive one after another; a screen holds them back and shows only the last.
 */
class ObserveMailboxSyncUseCase(
    private val repository: MailboxSyncRepository
) {
    operator fun invoke(): Flow<Boolean> = repository.observeSynchronizing()
}
