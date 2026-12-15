package com.cbgm.sparrow.feature.avatar.di

import com.cbgm.sparrow.feature.avatar.data.datasource.AvatarDataSource
import com.cbgm.sparrow.feature.avatar.data.datasource.ContactProfilePictureDataSource
import com.cbgm.sparrow.feature.avatar.data.datasource.GroupAvatarDataSource
import com.cbgm.sparrow.feature.avatar.data.datasource.LocalAvatarEditorDataSource
import com.cbgm.sparrow.feature.avatar.data.datasource.LocalProfilePictureDataSource
import com.cbgm.sparrow.feature.avatar.data.repository.AvatarEditorRepositoryImpl
import com.cbgm.sparrow.feature.avatar.data.repository.AvatarRepositoryImpl
import com.cbgm.sparrow.feature.avatar.data.repository.GroupAvatarRepositoryImpl
import com.cbgm.sparrow.feature.avatar.data.repository.ProfilePictureRepositoryImpl
import com.cbgm.sparrow.feature.avatar.domain.model.AvatarTarget
import com.cbgm.sparrow.feature.avatar.domain.repository.AvatarEditorRepository
import com.cbgm.sparrow.feature.avatar.domain.repository.AvatarRepository
import com.cbgm.sparrow.feature.avatar.domain.repository.GroupAvatarRepository
import com.cbgm.sparrow.feature.avatar.domain.repository.ProfilePictureRepository
import com.cbgm.sparrow.feature.avatar.domain.usecase.ApplyContactProfilePictureUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.ClearAvatarEditorUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.ConsumeAvatarEditResultUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.CropAvatarEditorSourceUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.DeleteLocalGroupAvatarUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.FindPublishPendingGroupAvatarsUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.GetGroupAvatarUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.GetLocalProfilePictureUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.MarkGroupAvatarPublishedUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.ObserveAvatarUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.ObserveGroupAvatarMetadataUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.ObserveGroupAvatarUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.ObserveLocalProfilePictureUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.PrepareAvatarEditorSourceUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.RemoveLocalProfilePictureUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.SaveGroupAvatarIfVersionUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.SetLocalProfilePictureUseCase
import com.cbgm.sparrow.feature.avatar.presentation.AvatarViewModel
import com.cbgm.sparrow.feature.avatar.presentation.DecodedAvatarCache
import com.cbgm.sparrow.feature.avatar.presentation.editor.AvatarEditorViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val avatarModule =
    module {
        single { DecodedAvatarCache() }
        single { LocalProfilePictureDataSource(dataStore = get(), fileDataSource = get()) }
        single { ContactProfilePictureDataSource(profilePictureDao = get(), fileDataSource = get(), cryptoHash = get()) }
        single { GroupAvatarDataSource(groupMetadataDao = get(), fileStore = get()) }
        single<ProfilePictureRepository> { ProfilePictureRepositoryImpl(localDataSource = get(), contactDataSource = get()) }
        single<GroupAvatarRepository> { GroupAvatarRepositoryImpl(dataSource = get()) }
        factoryOf(::ObserveLocalProfilePictureUseCase)
        factoryOf(::GetLocalProfilePictureUseCase)
        factoryOf(::SetLocalProfilePictureUseCase)
        factoryOf(::RemoveLocalProfilePictureUseCase)
        factoryOf(::ApplyContactProfilePictureUseCase)
        factoryOf(::ObserveGroupAvatarUseCase)
        factoryOf(::ObserveGroupAvatarMetadataUseCase)
        factoryOf(::GetGroupAvatarUseCase)
        factoryOf(::SaveGroupAvatarIfVersionUseCase)
        factoryOf(::MarkGroupAvatarPublishedUseCase)
        factoryOf(::FindPublishPendingGroupAvatarsUseCase)
        factoryOf(::DeleteLocalGroupAvatarUseCase)

        single {
            AvatarDataSource(
                localProfilePicture = get(),
                contactProfilePictures = get(),
                groupAvatars = get()
            )
        }

        single { LocalAvatarEditorDataSource() }

        single<AvatarEditorRepository> {
            AvatarEditorRepositoryImpl(localDataSource = get())
        }

        factory { PrepareAvatarEditorSourceUseCase(repository = get()) }
        factory { CropAvatarEditorSourceUseCase(repository = get()) }
        factory { ConsumeAvatarEditResultUseCase(repository = get()) }
        factory { ClearAvatarEditorUseCase(repository = get()) }

        single<AvatarRepository> {
            AvatarRepositoryImpl(
                dataSource = get(),
                applicationScope = get()
            )
        }

        factory { ObserveAvatarUseCase(repository = get()) }

        viewModel { parameters ->
            AvatarViewModel(
                target = parameters.get<AvatarTarget>(),
                observeAvatar = get(),
                decodedAvatarCache = get()
            )
        }

        viewModel {
            AvatarEditorViewModel(
                prepareSource = get(),
                cropSource = get(),
                clearEditor = get()
            )
        }
    }
