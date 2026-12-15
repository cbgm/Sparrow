package com.cbgm.sparrow.feature.search.domain.model

/** A message that has no semantic search embedding yet, with the text that is embedded for it. */
data class MessageToIndex(
    val messageId: String,
    val text: String
)
