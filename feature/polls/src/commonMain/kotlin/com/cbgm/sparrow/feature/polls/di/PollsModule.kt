package com.cbgm.sparrow.feature.polls.di

import com.cbgm.sparrow.feature.polls.data.datasource.PollDraftDataSource
import com.cbgm.sparrow.feature.polls.data.repository.PollComposerRepositoryImpl
import com.cbgm.sparrow.feature.polls.data.repository.PollDraftRepositoryImpl
import com.cbgm.sparrow.feature.polls.domain.repository.PollComposerRepository
import com.cbgm.sparrow.feature.polls.domain.repository.PollDraftRepository
import com.cbgm.sparrow.feature.polls.domain.usecase.ClearFinishedPollUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.DeletePollDraftUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.FindKeptPollDraftMediaUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.FinishPollUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.GetPollDraftUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.ObserveFinishedPollUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.SavePollDraftUseCase
import com.cbgm.sparrow.feature.polls.presentation.create.CreatePollViewModel
import com.cbgm.sparrow.feature.polls.presentation.message.PollMessageViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val pollsModule =
    module {
        single<PollComposerRepository> { PollComposerRepositoryImpl() }
        single { PollDraftDataSource(draftDao = get()) }
        single<PollDraftRepository> { PollDraftRepositoryImpl(dataSource = get()) }

        factory { FinishPollUseCase(repository = get()) }
        factory { ObserveFinishedPollUseCase(repository = get()) }
        factory { ClearFinishedPollUseCase(repository = get()) }
        factory { GetPollDraftUseCase(drafts = get(), mediaSelectionFileExists = get()) }
        factory { SavePollDraftUseCase(drafts = get()) }
        factory { DeletePollDraftUseCase(drafts = get(), deleteMediaSelectionFile = get()) }
        factory { FindKeptPollDraftMediaUseCase(drafts = get()) }

        viewModel {
            CreatePollViewModel(
                savedStateHandle = get(),
                deleteMediaSelectionFiles = get(),
                finishPoll = get(),
                getDraft = get(),
                saveDraft = get(),
                deleteDraft = get(),
                applicationScope = get()
            )
        }
        viewModel { PollMessageViewModel() }
    }
