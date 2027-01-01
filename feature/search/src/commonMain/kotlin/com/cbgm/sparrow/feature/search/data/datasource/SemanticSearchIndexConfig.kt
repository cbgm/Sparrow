package com.cbgm.sparrow.feature.search.data.datasource

internal object SemanticSearchIndexConfig {
    /**
     * Version 2 embeds message metadata (sender and conversation) together with message text.
     * Changing the indexed representation must bump this version so the derived index rebuilds.
     */
    const val VERSION = 2
}
