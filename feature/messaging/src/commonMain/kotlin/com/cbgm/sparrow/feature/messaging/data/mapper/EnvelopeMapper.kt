package com.cbgm.sparrow.feature.messaging.data.mapper

import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.messaging.data.dto.DecodedEnvelopesDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement

internal inline fun <reified T> Json.decodeEnvelopes(elements: JsonArray): DecodedEnvelopesDto<T> {
    val envelopes = mutableListOf<T>()
    val unreadableEnvelopeIds = mutableListOf<String>()
    elements.forEach { element ->
        safeCall(logFailure = false) { decodeFromJsonElement<T>(element) }
            .onSuccess(envelopes::add)
            .onFailure { element.envelopeIdOrNull()?.let(unreadableEnvelopeIds::add) }
    }
    return DecodedEnvelopesDto(envelopes, unreadableEnvelopeIds)
}

/** The `envelopeId` of an envelope that could not be read, if it is still a non-blank string. */
internal fun JsonElement.envelopeIdOrNull(): String? =
    ((this as? JsonObject)?.get("envelopeId") as? JsonPrimitive)
        ?.takeIf(JsonPrimitive::isString)
        ?.content
        ?.takeIf(String::isNotBlank)
