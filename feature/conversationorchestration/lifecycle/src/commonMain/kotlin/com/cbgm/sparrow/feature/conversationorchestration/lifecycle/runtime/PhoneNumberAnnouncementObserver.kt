package com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime

import com.cbgm.sparrow.core.util.flow.collectUntilHandled
import com.cbgm.sparrow.core.util.flow.retryWithBackoff
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowEngine
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.domain.command.LifecycleCommand
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePhoneNumberToAnnounceUseCase
import kotlinx.coroutines.flow.filterNotNull

/**
 * Tells the contacts a changed own number. The change is persisted first, so one that was not announced before the app
 * stopped is announced at the next start; a failed announcement is tried again with backoff.
 */
class PhoneNumberAnnouncementObserver internal constructor(
    private val observePhoneNumberToAnnounce: ObservePhoneNumberToAnnounceUseCase,
    private val engine: WorkflowEngine
) {
    private val logger = SparrowLog.withTag("PhoneNumberAnnouncementObserver")

    suspend fun run() {
        observePhoneNumberToAnnounce().filterNotNull().retryWithBackoff().collectUntilHandled { announcement ->
            engine.run(LifecycleCommand.AnnouncePhoneNumber(announcement))
                .onFailure { error -> logger.error(error) { "Could not tell the contacts the new number" } }
                .isSuccess
        }
    }
}
