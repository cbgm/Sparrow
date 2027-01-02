package com.cbgm.sparrow.feature.membership.domain.model

import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.feature.identity.domain.model.LocalPublicIdentity

/**
 * This device as a group member: its keys, phone number and what invitations say about its profile picture, loaded
 * from identity by the use case.
 */
data class LocalGroupIdentity(
    val publicIdentity: LocalPublicIdentity,
    val signingKeyPair: LocalSigningKeyPair,
    val phoneNumber: String,
    val profilePicture: ProfilePictureMetadata = ProfilePictureMetadata()
)
