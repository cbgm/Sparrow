package com.cbgm.sparrow.core.packet.message

import com.cbgm.sparrow.core.base.messagepart.data.dto.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.TextDto
import com.cbgm.sparrow.core.packet.messagepart.requireValidWireMessageParts
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class GroupMessageContent(
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val parts: List<MessagePartDto> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val replyToMessageId: String? = null
) {
    init {
        parts.requireValidWireMessageParts(allowPolls = true, allowExpenses = true)
        require(replyToMessageId == null || replyToMessageId.isNotBlank()) {
            "Reply message ID must not be blank"
        }
    }
}

class GroupMessageContentCodec(
    private val json: Json
) {
    fun encode(content: GroupMessageContent): String =
        FORMAT_PREFIX + json.encodeToString(content)

    fun decode(plaintext: String): GroupMessageContent =
        if (plaintext.startsWith(FORMAT_PREFIX)) {
            json.decodeFromString<GroupMessageContent>(plaintext.removePrefix(FORMAT_PREFIX))
        } else {
            GroupMessageContent(
                parts = listOf(
                    TextDto(
                        id = LEGACY_TEXT_PART_ID,
                        text = plaintext
                    )
                )
            )
        }

    private companion object {
        const val FORMAT_PREFIX = "sparrow-group-message-v2:"
        const val LEGACY_TEXT_PART_ID = "legacy-text"
    }
}
