package com.cbgm.sparrow.feature.contacts.domain.model

data class IncomingContactResolution(
    val peerId: String,
    val wasKnownPeer: Boolean,
    val merges: List<ContactMerge> = emptyList(),
    /** An unused phone book contact with the claimed number; linked only when the user accepts. */
    val phoneContactPeerId: String? = null,
    /** The sender claims a blocked contact's number or merges a blocked contact: it is blocked as well. */
    val inheritsBlock: Boolean = false
)

data class ContactMerge(
    val fromPeerId: String,
    val toPeerId: String,
    val moveBootstrapRouting: Boolean
)
