package com.cbgm.sparrow.feature.messaging.data.dto

import com.cbgm.sparrow.feature.messaging.domain.model.RouteProtection

/** What the route does right now: the shield shows [protection], the waiting banner shows [waiting]. */
internal data class RouteStateDto(
    val protection: RouteProtection,
    val waiting: Boolean
) {
    val isCalm: Boolean get() = protection == RouteProtection.PROTECTED && !waiting

    companion object {
        val CALM = RouteStateDto(RouteProtection.PROTECTED, waiting = false)
    }
}
