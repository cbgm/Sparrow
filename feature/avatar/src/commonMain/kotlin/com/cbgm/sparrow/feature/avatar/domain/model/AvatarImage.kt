package com.cbgm.sparrow.feature.avatar.domain.model

/** A stored avatar picture as encoded bytes; decoding it for display happens in presentation. */
class AvatarImage(
    val bytes: ByteArray?,
    val changedAtEpochMilliseconds: Long
)
