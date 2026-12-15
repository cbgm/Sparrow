package com.cbgm.sparrow.feature.settings.domain.usecase

import com.cbgm.sparrow.feature.backup.domain.usecase.ObserveLastBackupUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveBlockUnknownContactInvitesUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveBlockedContactIdsUseCase
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingState
import com.cbgm.sparrow.feature.embedding.domain.usecase.ObserveLocalEmbeddingStateUseCase
import com.cbgm.sparrow.feature.identity.domain.model.DirectIdentitySetupMode
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveDirectIdentitySetupModeUseCase
import com.cbgm.sparrow.feature.safety.domain.model.MessageSafetyState
import com.cbgm.sparrow.feature.safety.domain.usecase.ObserveMessageSafetyStateUseCase
import com.cbgm.sparrow.feature.search.domain.model.SemanticSearchState
import com.cbgm.sparrow.feature.search.domain.usecase.ObserveSemanticSearchStateUseCase
import com.cbgm.sparrow.feature.settings.domain.model.SettingsDomainContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class ObserveSettingsDomainContextUseCase(
    private val observeDirectIdentitySetupMode: ObserveDirectIdentitySetupModeUseCase,
    private val observeBlockUnknownContactInvites: ObserveBlockUnknownContactInvitesUseCase,
    private val observeBlockedContactIds: ObserveBlockedContactIdsUseCase,
    private val observeLastBackup: ObserveLastBackupUseCase,
    private val observeLocalEmbeddingState: ObserveLocalEmbeddingStateUseCase,
    private val observeSemanticSearchState: ObserveSemanticSearchStateUseCase,
    private val observeMessageSafetyState: ObserveMessageSafetyStateUseCase
) {
    operator fun invoke(): Flow<SettingsDomainContext> {
        val privacyContext =
            combine(
                observeDirectIdentitySetupMode(),
                observeBlockUnknownContactInvites(),
                observeBlockedContactIds(),
                observeLastBackup()
            ) { identitySetupMode, blockUnknownInvites, blockedContactIds, lastBackup ->
                PrivacyContext(
                    identitySetupMode = identitySetupMode,
                    blockUnknownContactInvites = blockUnknownInvites,
                    blockedContactCount = blockedContactIds.size,
                    lastBackupAtEpochMilliseconds = lastBackup?.createdAtEpochMilliseconds
                )
            }

        val localAiContext =
            combine(
                observeLocalEmbeddingState(),
                observeSemanticSearchState(),
                observeMessageSafetyState()
            ) { localEmbeddingState, semanticSearchState, messageSafetyState ->
                LocalAiContext(
                    localEmbeddingState = localEmbeddingState,
                    semanticSearchState = semanticSearchState,
                    messageSafetyState = messageSafetyState
                )
            }

        return combine(privacyContext, localAiContext) { privacy, localAi ->
            SettingsDomainContext(
                identitySetupMode = privacy.identitySetupMode,
                blockUnknownContactInvites = privacy.blockUnknownContactInvites,
                blockedContactCount = privacy.blockedContactCount,
                lastBackupAtEpochMilliseconds = privacy.lastBackupAtEpochMilliseconds,
                localEmbeddingState = localAi.localEmbeddingState,
                semanticSearchState = localAi.semanticSearchState,
                messageSafetyState = localAi.messageSafetyState
            )
        }
    }

    private data class PrivacyContext(
        val identitySetupMode: DirectIdentitySetupMode,
        val blockUnknownContactInvites: Boolean,
        val blockedContactCount: Int,
        val lastBackupAtEpochMilliseconds: Long?
    )

    private data class LocalAiContext(
        val localEmbeddingState: LocalEmbeddingState,
        val semanticSearchState: SemanticSearchState,
        val messageSafetyState: MessageSafetyState
    )
}
