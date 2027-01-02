package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.rule

import com.cbgm.sparrow.core.packet.GroupChatMessagePacket
import com.cbgm.sparrow.feature.membership.domain.model.EncryptedGroupMessage

internal fun GroupChatMessagePacket.toEncryptedGroupMessage(): EncryptedGroupMessage =
    EncryptedGroupMessage(
        version = version,
        groupId = groupId,
        epoch = epoch,
        messageId = messageId,
        sentAtEpochMilliseconds = sentAtEpochMilliseconds,
        profilePicture = profilePicture,
        nonce = nonce,
        ciphertext = ciphertext,
        senderSignature = senderSignature
    )
