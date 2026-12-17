package com.cbgm.sparrow.feature.conversationorchestration.message.data.repository

import com.cbgm.sparrow.core.base.message.domain.model.MessageContentStatus
import com.cbgm.sparrow.core.base.message.domain.model.MessageDeliveryStatus
import com.cbgm.sparrow.core.base.message.domain.model.MessageTransportMode
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.MessageEntity
import com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource.PhoneNumberChangeDataSource
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PhoneNumberChangeRepository

internal class PhoneNumberChangeRepositoryImpl(
    private val dataSource: PhoneNumberChangeDataSource
) : PhoneNumberChangeRepository {
    override suspend fun findDirectChatContactIds(): Result<List<String>> =
        safeSuspendCall { dataSource.findDirectChatContactIds() }

    // Counted as read at once: the line neither shows as unread nor is answered with a read receipt.
    override suspend fun recordContactChange(
        conversationId: String,
        contactId: String,
        eventId: String,
        phoneNumber: String,
        atEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall {
            dataSource.saveLine(
                message =
                    MessageEntity(
                        id = "contact-phone-number-changed-$eventId",
                        conversationId = conversationId,
                        packetId = null,
                        transportPayload = null,
                        transportMode = MessageTransportMode.CONTACT_PHONE_NUMBER_CHANGED,
                        contentStatus = MessageContentStatus.READABLE.name,
                        deliveryStatus = MessageDeliveryStatus.NOT_APPLICABLE.name,
                        senderContactId = contactId,
                        readReceiptSent = true,
                        isMine = false,
                        createdAtEpochMilliseconds = atEpochMilliseconds
                    ),
                phoneNumber = phoneNumber
            )
        }
}
