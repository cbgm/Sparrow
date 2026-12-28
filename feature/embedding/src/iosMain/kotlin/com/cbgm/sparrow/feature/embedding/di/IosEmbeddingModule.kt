package com.cbgm.sparrow.feature.embedding.di

import com.cbgm.sparrow.feature.embedding.data.platform.EmbeddingModelLocalDataSource
import com.cbgm.sparrow.feature.embedding.data.platform.IosEmbeddingModelLocalDataSource
import com.cbgm.sparrow.feature.embedding.data.platform.IosLocalTextEmbedder
import com.cbgm.sparrow.feature.embedding.data.platform.LocalTextEmbedder
import org.koin.dsl.module

val iosEmbeddingModule =
    module {
        single<EmbeddingModelLocalDataSource> { IosEmbeddingModelLocalDataSource() }
        single<LocalTextEmbedder> { IosLocalTextEmbedder() }
    }
