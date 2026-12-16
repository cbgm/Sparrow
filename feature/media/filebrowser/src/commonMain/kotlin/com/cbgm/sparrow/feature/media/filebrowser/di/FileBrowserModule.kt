package com.cbgm.sparrow.feature.media.filebrowser.di

import com.cbgm.sparrow.feature.media.filebrowser.data.repository.FileBrowserRepositoryImpl
import com.cbgm.sparrow.feature.media.filebrowser.domain.repository.FileBrowserRepository
import com.cbgm.sparrow.feature.media.filebrowser.domain.usecase.BrowseFileDirectoryUseCase
import com.cbgm.sparrow.feature.media.filebrowser.domain.usecase.CheckFileBrowserAccessUseCase
import com.cbgm.sparrow.feature.media.filebrowser.domain.usecase.GetFileBrowserRootUseCase
import com.cbgm.sparrow.feature.media.filebrowser.domain.usecase.ReadFileBrowserEntryUseCase
import com.cbgm.sparrow.feature.media.filebrowser.domain.usecase.SetFileBrowserRootUseCase
import com.cbgm.sparrow.feature.media.filebrowser.presentation.FileBrowserViewModel
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val fileBrowserModule =
    module {
        singleOf(::FileBrowserRepositoryImpl) {
            bind<FileBrowserRepository>()
        }
        factory { CheckFileBrowserAccessUseCase(repository = get()) }
        factory { SetFileBrowserRootUseCase(repository = get()) }
        factory { GetFileBrowserRootUseCase(repository = get()) }
        factory { BrowseFileDirectoryUseCase(repository = get()) }
        factory { ReadFileBrowserEntryUseCase(repository = get()) }
        viewModel {
            FileBrowserViewModel(
                savedStateHandle = get(),
                sessions = get(),
                checkAccess = get(),
                setRoot = get(),
                getRoot = get(),
                browseDirectory = get(),
                readFile = get(),
                deleteMediaSelectionFiles = get(),
                prepareMediaSelection = get()
            )
        }
    }
