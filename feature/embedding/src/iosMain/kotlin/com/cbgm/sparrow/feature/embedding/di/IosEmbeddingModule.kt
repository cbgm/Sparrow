package com.cbgm.sparrow.feature.embedding.di

import com.cbgm.sparrow.feature.embedding.data.datasource.EmbeddingModelLocalDataSource
import com.cbgm.sparrow.feature.embedding.data.datasource.TextEmbeddingLocalDataSource
import com.cbgm.sparrow.feature.embedding.device.IosEmbeddingModelLocalDataSource
import com.cbgm.sparrow.feature.embedding.device.IosLocalEmbeddingModelDownloader
import com.cbgm.sparrow.feature.embedding.device.IosLocalEmbeddingModelFiles
import com.cbgm.sparrow.feature.embedding.device.IosTextEmbeddingDataSource
import com.cbgm.sparrow.feature.embedding.device.TextEmbeddingEngine
import org.koin.dsl.module

/** [engine] is MediaPipe's text embedder, which the iOS app implements in Swift. */
fun iosEmbeddingModule(engine: TextEmbeddingEngine) =
    module {
        single { IosLocalEmbeddingModelFiles() }
        single { IosLocalEmbeddingModelDownloader(modelFiles = get()) }
        single<EmbeddingModelLocalDataSource> { IosEmbeddingModelLocalDataSource(modelFiles = get(), downloader = get()) }
        single<TextEmbeddingLocalDataSource> { IosTextEmbeddingDataSource(engine = engine, modelFiles = get()) }
    }
