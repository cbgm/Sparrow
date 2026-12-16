package com.cbgm.sparrow.feature.media.di

import com.cbgm.sparrow.feature.media.data.repository.GalleryMediaRepositoryImpl
import com.cbgm.sparrow.feature.media.data.repository.MediaSelectionFileRepositoryImpl
import com.cbgm.sparrow.feature.media.data.repository.PickedFileRepositoryImpl
import com.cbgm.sparrow.feature.media.domain.repository.GalleryMediaRepository
import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository
import com.cbgm.sparrow.feature.media.domain.repository.PickedFileRepository
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFileUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFilesUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteStaleMediaSelectionFilesUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.MediaSelectionFileExistsUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.PrepareMediaSelectionUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.ReadGalleryMediaUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.ReadPickedFileUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.SaveMediaSelectionFileUseCase
import com.cbgm.sparrow.feature.media.presentation.filepicker.FilePickerLauncher
import com.cbgm.sparrow.feature.media.presentation.filepicker.FilePickerSessionController
import com.cbgm.sparrow.feature.media.presentation.filepicker.SystemFilePickerViewModel
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val mediaModule =
    module {
        singleOf(::MediaSelectionFileRepositoryImpl) { bind<MediaSelectionFileRepository>() }
        singleOf(::PickedFileRepositoryImpl) {
            bind<PickedFileRepository>()
        }
        singleOf(::GalleryMediaRepositoryImpl) {
            bind<GalleryMediaRepository>()
        }
        factory { ReadPickedFileUseCase(repository = get()) }
        factory { ReadGalleryMediaUseCase(repository = get()) }
        factory { PrepareMediaSelectionUseCase(files = get()) }
        factory { DeleteMediaSelectionFilesUseCase(files = get()) }
        factory { DeleteMediaSelectionFileUseCase(files = get()) }
        factory { MediaSelectionFileExistsUseCase(files = get()) }
        factory { DeleteStaleMediaSelectionFilesUseCase(files = get()) }
        factory { SaveMediaSelectionFileUseCase(files = get()) }

        singleOf(::FilePickerSessionController)
        singleOf(::FilePickerLauncher)
        viewModel {
            SystemFilePickerViewModel(
                savedStateHandle = get(),
                sessions = get(),
                readFile = get(),
                deleteMediaSelectionFiles = get(),
                prepareMediaSelection = get()
            )
        }
    }
