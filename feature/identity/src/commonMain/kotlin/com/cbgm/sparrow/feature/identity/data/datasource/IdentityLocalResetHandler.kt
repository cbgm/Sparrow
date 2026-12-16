package com.cbgm.sparrow.feature.identity.data.datasource

import com.cbgm.sparrow.data.database.identity.LocalIdentityDataResetter
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityChangeHandler

/** Resets what this device stored for its identity; RecoverIncompleteIdentityUseCase revokes the mailboxes first. */
internal class IdentityLocalResetHandler(
    private val localIdentityDataResetter: LocalIdentityDataResetter
) : LocalIdentityChangeHandler {
    override suspend fun onLocalIdentityChanged(): Result<Unit> = runCatching { localIdentityDataResetter.reset() }

    override suspend fun hasConversations(): Result<Boolean> = runCatching { localIdentityDataResetter.hasConversations() }
}
