package com.cbgm.sparrow.feature.share.di

import com.cbgm.sparrow.feature.share.data.datasource.PendingShareLocalDataSource
import com.cbgm.sparrow.feature.share.data.repository.PendingShareRepositoryImpl
import com.cbgm.sparrow.feature.share.domain.repository.PendingShareRepository
import com.cbgm.sparrow.feature.share.domain.usecase.AssignPendingShareUseCase
import com.cbgm.sparrow.feature.share.domain.usecase.DiscardPendingShareUseCase
import com.cbgm.sparrow.feature.share.domain.usecase.ObservePendingShareUseCase
import com.cbgm.sparrow.feature.share.domain.usecase.ReceiveSharedContentUseCase
import com.cbgm.sparrow.feature.share.domain.usecase.RemovePendingShareMediaUseCase
import com.cbgm.sparrow.feature.share.domain.usecase.TakePendingShareUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val shareModule =
    module {
        singleOf(::PendingShareLocalDataSource)
        singleOf(::PendingShareRepositoryImpl) bind PendingShareRepository::class
        factoryOf(::ReceiveSharedContentUseCase)
        factoryOf(::ObservePendingShareUseCase)
        factoryOf(::AssignPendingShareUseCase)
        factoryOf(::TakePendingShareUseCase)
        factoryOf(::DiscardPendingShareUseCase)
        factoryOf(::RemovePendingShareMediaUseCase)
    }
