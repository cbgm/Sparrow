package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository

import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupPinState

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

    /** Groups whose pinned message holds a contact card or location stored without its content. */
    suspend fun findGroupIdsWithIncompleteParts(): Result<List<String>>

    /**
     * Fills in the content of the pinned contact cards and locations of [groupId] and marks the pin unpublished, so it
     * is sent to the members again; same version, so it changes nothing else. False when nothing could be completed.
     */
    suspend fun completeParts(groupId: String): Result<Boolean>

    suspend fun deleteLocal(groupId: String): Result<Unit>
}
