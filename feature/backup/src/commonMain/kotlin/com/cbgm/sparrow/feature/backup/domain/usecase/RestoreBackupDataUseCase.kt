package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.core.util.result.flatMap
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository
import com.cbgm.sparrow.feature.membership.domain.usecase.RestoreGroupKeysUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.AwaitPhoneVerificationTokenUsedUseCase
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * Puts back the chats, groups, group keys, settings and files of a full backup once its identity was stored, then starts
 * the app again so the restored database is opened. [onProgress] gets 0–100. The phone verification token lives in
 * memory only, so the restart waits until the alias claim used it; after [TOKEN_WAIT] it restarts anyway and the number
 * has to be verified again.
 */
class RestoreBackupDataUseCase(
    private val repository: BackupRepository,
    private val restoreGroupKeys: RestoreGroupKeysUseCase,
    private val awaitPhoneVerificationTokenUsed: AwaitPhoneVerificationTokenUsedUseCase
) {
    suspend operator fun invoke(document: String, password: CharArray, onProgress: (Int) -> Unit): Result<Unit> =
        repository.restoreData(document, password, onProgress).flatMap { groupKeys ->
            try {
                restoreGroupKeys(groupKeys)
            } finally {
                groupKeys.forEach { key -> key.key.fill(0) }
            }
        }.onSuccess {
            withTimeoutOrNull(TOKEN_WAIT) { awaitPhoneVerificationTokenUsed() }
            repository.restartApp()
        }

    private companion object {
        val TOKEN_WAIT = 20.seconds
    }
}
