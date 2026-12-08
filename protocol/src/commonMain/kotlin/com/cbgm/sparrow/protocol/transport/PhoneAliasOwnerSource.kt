package com.cbgm.sparrow.protocol.transport

/** Which device holds a phone alias now, as the user's Control Planes know it (asked through the relays). */
interface PhoneAliasOwnerSource {
    /** The device routing ID holding [aliasRoutingId], or null when no Control Plane knows the alias. */
    suspend fun findOwner(aliasRoutingId: String): Result<String?>
}
