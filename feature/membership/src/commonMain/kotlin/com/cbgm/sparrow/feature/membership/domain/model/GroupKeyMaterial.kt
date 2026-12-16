package com.cbgm.sparrow.feature.membership.domain.model

/** One group key from the device key store, as a backup carries it. The holder wipes [key] when done. */
class GroupKeyMaterial(
    val groupId: String,
    val epoch: Int,
    val key: ByteArray
)
