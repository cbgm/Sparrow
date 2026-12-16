package com.cbgm.sparrow.feature.share.domain.repository

import com.cbgm.sparrow.feature.media.domain.model.MediaSelection
import com.cbgm.sparrow.feature.share.domain.model.PendingShare
import com.cbgm.sparrow.feature.share.domain.model.SharedContent
import kotlinx.coroutines.flow.StateFlow

/** The shared content waiting to reach a chat. It lives only while the app runs. */
interface PendingShareRepository {
    val pending: StateFlow<PendingShare?>

    /** Replaces the waiting share and returns the content it replaced. */
    fun start(share: PendingShare): SharedContent?

    /** Changes the share [shareId]; false when it is no longer waiting (closed or replaced). */
    fun update(
        shareId: String,
        transform: (PendingShare) -> PendingShare
    ): Boolean

    /** Takes one attachment out of the waiting share and returns it. */
    fun removeMedia(mediaId: String): MediaSelection?

    /** The waiting share goes to [conversationId]. */
    fun assign(conversationId: String)

    /** Removes the ready share that goes to [conversationId] and returns its content. */
    fun takeFor(conversationId: String): SharedContent?

    /** Removes the share [shareId] and returns its content. */
    fun remove(shareId: String): SharedContent?

    /** Removes the waiting share, whatever chat it goes to, and returns its content. */
    fun take(): SharedContent?
}
