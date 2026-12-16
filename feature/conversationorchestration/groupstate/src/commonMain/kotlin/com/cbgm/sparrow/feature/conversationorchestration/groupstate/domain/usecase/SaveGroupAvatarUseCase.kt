package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarState
import com.cbgm.sparrow.feature.avatar.domain.usecase.GetGroupAvatarUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.SaveGroupAvatarIfVersionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupStateVersionPolicy

/**
 * Stores a local or received avatar version unless a newer one is stored ([GroupStateVersionPolicy]). The save is
 * a compare-and-set on the version that was checked, so a concurrent save is never overwritten by an older
 * version; when another save wins the race, the check runs again. Returns whether [state] was stored.
 */
class SaveGroupAvatarUseCase(
    private val saveGroupAvatarIfVersion: SaveGroupAvatarIfVersionUseCase,
    private val getGroupAvatar: GetGroupAvatarUseCase
) {
    suspend operator fun invoke(state: GroupAvatarState): Result<Boolean> =
        safeSuspendCall(logFailure = false) { save(state) }

    private suspend fun save(state: GroupAvatarState): Boolean {
        while (true) {
            val currentChangedAt = getGroupAvatar(state.groupId).getOrThrow().changedAtEpochMilliseconds
            if (!GroupStateVersionPolicy.isNewer(state.changedAtEpochMilliseconds, currentChangedAt)) return false
            if (saveGroupAvatarIfVersion(state, currentChangedAt).getOrThrow()) return true
        }
    }
}
