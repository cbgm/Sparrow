package com.cbgm.sparrow.data.database.entity

enum class ConversationType {
    DIRECT,
    GROUP,

    /** The chat with yourself: kept only on this phone, never sent. */
    NOTES
}
