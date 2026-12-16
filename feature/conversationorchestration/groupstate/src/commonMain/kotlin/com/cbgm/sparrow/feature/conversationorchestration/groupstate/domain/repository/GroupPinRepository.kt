package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupPinState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.IncompleteGroupPin

interface GroupPinRepository {
    suspend fun find(groupId: String): Result<GroupPinState?>

    /**
     * Saves [pin] only while [expectedChangedAtEpochMilliseconds] is still the stored version, atomically against
     * other saves; false when another version was stored meanwhile.
     */
    suspend fun saveIfVersion(pin: GroupPinState, expectedChangedAtEpochMilliseconds: Long): Result<Boolean>

    /** Clears the unpublished mark only while [changedAtEpochMilliseconds] is still the stored version. */
    suspend fun markPublished(groupId: String, changedAtEpochMilliseconds: Long): Result<Unit>

    /** Groups whose stored version was saved locally but not queued for the members yet. */
    suspend fun findPublishPendingGroupIds(): Result<List<String>>

    /** Pins whose pinned message is stored without some of its content (contact card, location, blob reference). */
    suspend fun findIncompletePins(): Result<List<IncompleteGroupPin>>

    /**
     * Fills in the pin of [groupId] from the [storedParts] of its pinned message and marks it unpublished, so it is sent
     * to the members again; same version, so it changes nothing else. False when nothing could be completed.
     */
    suspend fun completeParts(groupId: String, storedParts: List<MessagePart>): Result<Boolean>

    suspend fun deleteLocal(groupId: String): Result<Unit>
}
