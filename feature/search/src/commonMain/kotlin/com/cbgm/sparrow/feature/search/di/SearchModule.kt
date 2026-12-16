package com.cbgm.sparrow.feature.search.di

import com.cbgm.sparrow.feature.search.data.datasource.MessageSearchIndexDataSource
import com.cbgm.sparrow.feature.search.data.datasource.MessageSearchLocalDataSource
import com.cbgm.sparrow.feature.search.data.datasource.SemanticSearchEmbeddingDataSource
import com.cbgm.sparrow.feature.search.data.repository.MessageSearchRepositoryImpl
import com.cbgm.sparrow.feature.search.data.repository.SemanticSearchRepositoryImpl
import com.cbgm.sparrow.feature.search.domain.repository.MessageSearchRepository
import com.cbgm.sparrow.feature.search.domain.repository.SemanticSearchRepository
import com.cbgm.sparrow.feature.search.domain.usecase.IndexMissingMessagesUseCase
import com.cbgm.sparrow.feature.search.domain.usecase.InitializeSemanticSearchUseCase
import com.cbgm.sparrow.feature.search.domain.usecase.ObserveSemanticSearchStateUseCase
import com.cbgm.sparrow.feature.search.domain.usecase.PrepareSemanticSearchUseCase
import com.cbgm.sparrow.feature.search.domain.usecase.SearchMessagesUseCase
import com.cbgm.sparrow.feature.search.domain.usecase.SetSemanticSearchEnabledUseCase
import com.cbgm.sparrow.feature.search.presentation.overview.MessageSearchViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val searchModule =
    module {
        single { MessageSearchLocalDataSource(dao = get()) }
        single { MessageSearchIndexDataSource(dao = get()) }
        single { SemanticSearchEmbeddingDataSource() }

        single<MessageSearchRepository> {
            MessageSearchRepositoryImpl(localDataSource = get())
        }
        single<SemanticSearchRepository> {
            SemanticSearchRepositoryImpl(
                indexDataSource = get(),
                localDataSource = get(),
                embeddingDataSource = get()
            )
        }

        factory {
            InitializeSemanticSearchUseCase(
                observeLocalEmbeddingState = get(),
                semanticSearchRepository = get(),
                prepareSemanticSearch = get(),
                applicationScope = get()
            )
        }
        factory {
            ObserveSemanticSearchStateUseCase(
                observeLocalEmbeddingState = get(),
                semanticSearchRepository = get()
            )
        }
        factory {
            SetSemanticSearchEnabledUseCase(
                setLocalEmbeddingFeatureEnabled = get(),
                observeLocalEmbeddingState = get(),
                semanticSearchRepository = get(),
                prepareSemanticSearch = get()
            )
        }
        factory {
            SearchMessagesUseCase(
                messageSearchRepository = get(),
                semanticSearchRepository = get(),
                indexMissingMessages = get(),
                embedText = get()
            )
        }
        factory { IndexMissingMessagesUseCase(repository = get(), embedText = get()) }
        single { PrepareSemanticSearchUseCase(repository = get(), indexMissingMessages = get()) }
        viewModel { parameters ->
            MessageSearchViewModel(
                savedStateHandle = parameters.getOrNull(),
                observeSemanticSearchState = get(),
                searchMessages = get()
            )
        }
    }
