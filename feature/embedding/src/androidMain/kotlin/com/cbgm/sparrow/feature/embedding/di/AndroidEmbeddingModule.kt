package com.cbgm.sparrow.feature.embedding.di

import com.cbgm.sparrow.feature.embedding.data.datasource.EmbeddingModelLocalDataSource
import com.cbgm.sparrow.feature.embedding.data.datasource.LocalTextEmbedder
import com.cbgm.sparrow.feature.embedding.device.AndroidEmbeddingModelLocalDataSource
import com.cbgm.sparrow.feature.embedding.device.AndroidLocalEmbeddingModelFiles
import com.cbgm.sparrow.feature.embedding.device.MediaPipeLocalTextEmbedder
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val androidEmbeddingModule =
    module {
        single { AndroidLocalEmbeddingModelFiles(context = androidContext()) }
        single {
            AndroidEmbeddingModelLocalDataSource(
                context = androidContext(),
                modelFiles = get()
            )
        }
        single<EmbeddingModelLocalDataSource> { get<AndroidEmbeddingModelLocalDataSource>() }
        single<LocalTextEmbedder> {
            MediaPipeLocalTextEmbedder(
                context = androidContext(),
                modelDataSource = get()
            )
        }
    }
