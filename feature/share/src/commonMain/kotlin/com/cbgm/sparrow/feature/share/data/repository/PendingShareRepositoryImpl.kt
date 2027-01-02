package com.cbgm.sparrow.feature.share.data.repository

import com.cbgm.sparrow.feature.media.domain.model.MediaSelection
import com.cbgm.sparrow.feature.share.data.datasource.PendingShareLocalDataSource
import com.cbgm.sparrow.feature.share.domain.model.PendingShare
import com.cbgm.sparrow.feature.share.domain.model.SharedContent
import com.cbgm.sparrow.feature.share.domain.repository.PendingShareRepository
import kotlinx.coroutines.flow.StateFlow

internal class PendingShareRepositoryImpl(
    private val dataSource: PendingShareLocalDataSource
) : PendingShareRepository {
    override val pending: StateFlow<PendingShare?> = dataSource.pending

    override fun start(share: PendingShare): SharedContent? = dataSource.replace(share)?.content

    override fun update(
        shareId: String,
        transform: (PendingShare) -> PendingShare
    ): Boolean {
        var updated = false
        dataSource.update { share ->
            updated = share?.id == shareId
            if (share != null && updated) transform(share) else share
        }
        return updated
    }

    override fun removeMedia(mediaId: String): MediaSelection? {
        var removed: MediaSelection? = null
        dataSource.update { share ->
            val content = share?.content ?: return@update share
            removed = content.media.firstOrNull { item -> item.id == mediaId }
            share.copy(content = content.copy(media = content.media.filterNot { item -> item.id == mediaId }))
        }
        return removed
    }

    override fun assign(conversationId: String) {
        dataSource.update { share -> share?.copy(conversationId = conversationId) }
    }

    override fun takeFor(conversationId: String): SharedContent? =
        dataSource.removeIf { share -> share.conversationId == conversationId && share.isReady }?.content

    override fun remove(shareId: String): SharedContent? = dataSource.removeIf { share -> share.id == shareId }?.content

    override fun take(): SharedContent? = dataSource.replace(null)?.content
}
