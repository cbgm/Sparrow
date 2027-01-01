package com.cbgm.sparrow.feature.share.data.datasource

import com.cbgm.sparrow.feature.share.domain.model.PendingShare
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/** Kept in memory only: a share is never written to disk until it is in a chat's draft. */
internal class PendingShareLocalDataSource {
    private val share = MutableStateFlow<PendingShare?>(null)

    val pending: StateFlow<PendingShare?> = share.asStateFlow()

    fun replace(value: PendingShare?): PendingShare? = share.getAndUpdate { value }

    fun update(transform: (PendingShare?) -> PendingShare?) = share.update(transform)

    /** Removes the share when [predicate] holds and returns it. */
    fun removeIf(predicate: (PendingShare) -> Boolean): PendingShare? {
        while (true) {
            val current = share.value ?: return null
            if (!predicate(current)) return null
            if (share.compareAndSet(current, null)) return current
        }
    }
}
