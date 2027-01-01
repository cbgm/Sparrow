package com.cbgm.sparrow.feature.embedding.data.repository

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.embedding.data.datasource.EmbeddingModelLocalDataSource
import com.cbgm.sparrow.feature.embedding.data.datasource.EmbeddingSettingsLocalDataSource
import com.cbgm.sparrow.feature.embedding.data.datasource.TextEmbeddingLocalDataSource
import com.cbgm.sparrow.feature.embedding.domain.model.EmbeddingInputType
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingFeature
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModel
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModelState
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingState
import com.cbgm.sparrow.feature.embedding.domain.repository.LocalEmbeddingRepository
import com.cbgm.sparrow.feature.embedding.domain.rule.normalizedPrefix
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class LocalEmbeddingRepositoryImpl(
    private val embeddingSettingsLocalDataSource: EmbeddingSettingsLocalDataSource,
    private val modelDataSource: EmbeddingModelLocalDataSource,
    private val textEmbeddingLocalDataSource: TextEmbeddingLocalDataSource,
    private val applicationScope: ApplicationCoroutineScope
) : LocalEmbeddingRepository {
    private val mutableState = MutableStateFlow(LocalEmbeddingState())
    override val state: StateFlow<LocalEmbeddingState> = mutableState
    private var preparationJob: Job? = null
    private val lifecycleMutex = Mutex()

    override suspend fun initialize(): Result<Unit> =
        safeSuspendCall {
            lifecycleMutex.withLock {
                val restored =
                    try {
                        LocalEmbeddingState(
                            semanticSearchEnabled = embeddingSettingsLocalDataSource.isSemanticSearchEnabled(),
                            messageSafetyEnabled = embeddingSettingsLocalDataSource.isMessageSafetyEnabled()
                        )
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (throwable: Throwable) {
                        SparrowLog.error("LocalEmbeddingRepository", "Could not restore local intelligence settings", throwable)
                        mutableState.value =
                            LocalEmbeddingState(
                                modelState =
                                    LocalEmbeddingModelState.Failed(
                                        throwable.message ?: "Local intelligence settings could not be restored"
                                    )
                            )
                        return@withLock
                    }
                mutableState.value = restored

                if (!restored.isModelNeeded) {
                    preparationJob?.cancelAndJoin()
                    preparationJob = null
                    textEmbeddingLocalDataSource.close()
                    modelDataSource.deleteModel()
                    mutableState.value = restored.copy(modelState = LocalEmbeddingModelState.NotNeeded)
                    return@withLock
                }
                startPreparationIfNeeded()
            }
        }

    override suspend fun setFeatureEnabled(
        feature: LocalEmbeddingFeature,
        enabled: Boolean
    ): Result<Unit> =
        safeSuspendCall {
            lifecycleMutex.withLock {
                when (feature) {
                    LocalEmbeddingFeature.MESSAGE_SEARCH -> embeddingSettingsLocalDataSource.setSemanticSearchEnabled(enabled)
                    LocalEmbeddingFeature.MESSAGE_SAFETY -> embeddingSettingsLocalDataSource.setMessageSafetyEnabled(enabled)
                }

                val current = mutableState.value
                val updated =
                    when (feature) {
                        LocalEmbeddingFeature.MESSAGE_SEARCH -> current.copy(semanticSearchEnabled = enabled)
                        LocalEmbeddingFeature.MESSAGE_SAFETY -> current.copy(messageSafetyEnabled = enabled)
                    }
                mutableState.value = updated

                if (!updated.isModelNeeded) {
                    preparationJob?.cancelAndJoin()
                    preparationJob = null
                    textEmbeddingLocalDataSource.close()
                    modelDataSource.deleteModel()
                    mutableState.value = updated.copy(modelState = LocalEmbeddingModelState.NotNeeded)
                    return@withLock
                }

                startPreparationIfNeeded(forceRetry = updated.modelState is LocalEmbeddingModelState.Failed)
            }
        }

    private fun startPreparationIfNeeded(forceRetry: Boolean = false) {
        if (!forceRetry && (mutableState.value.modelState is LocalEmbeddingModelState.Ready || preparationJob?.isActive == true)) {
            return
        }
        preparationJob?.cancel()
        preparationJob = applicationScope.launch { prepareModel() }
    }

    private suspend fun prepareModel() {
        try {
            updateModelState(LocalEmbeddingModelState.Preparing)
            if (!modelDataSource.isModelReady()) {
                modelDataSource.downloadAndVerify { progress ->
                    updateModelState(LocalEmbeddingModelState.Downloading(progress))
                }
            }
            validateEmbedder()
            updateModelState(LocalEmbeddingModelState.Ready)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            SparrowLog.error("LocalEmbeddingRepository", "Could not prepare local embedding model", throwable)
            updateModelState(
                LocalEmbeddingModelState.Failed(
                    throwable.message ?: "Local embedding model could not be prepared"
                )
            )
        }
    }

    override suspend fun embed(
        text: String,
        inputType: EmbeddingInputType,
        dimensions: Int
    ): Result<FloatArray> =
        safeSuspendCall(logFailure = false) {
            textEmbeddingLocalDataSource.embed(text = text, inputType = inputType).normalizedPrefix(dimensions)
        }

    private suspend fun validateEmbedder() {
        val embedding =
            textEmbeddingLocalDataSource.embed(
                text = "local embedding readiness check",
                inputType = EmbeddingInputType.QUERY
            )
        check(embedding.size >= LocalEmbeddingModel.OUTPUT_DIMENSIONS) {
            "Embedding model returned ${embedding.size} dimensions; expected at least ${LocalEmbeddingModel.OUTPUT_DIMENSIONS}"
        }
        check(embedding.all { it.isFinite() }) {
            "Embedding model returned a non-finite embedding"
        }
        check(embedding.normalizedPrefix(LocalEmbeddingModel.OUTPUT_DIMENSIONS).any { it != 0f }) {
            "Embedding model returned an empty embedding"
        }
    }

    private fun updateModelState(modelState: LocalEmbeddingModelState) {
        mutableState.value = mutableState.value.copy(modelState = modelState)
    }
}
