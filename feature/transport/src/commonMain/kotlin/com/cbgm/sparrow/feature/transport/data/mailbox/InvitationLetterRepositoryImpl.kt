package com.cbgm.sparrow.feature.transport.data.mailbox

import com.cbgm.sparrow.feature.transport.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.transport.domain.model.InvitationLetterContent
import com.cbgm.sparrow.feature.transport.domain.repository.InvitationLetterRepository

internal class InvitationLetterRepositoryImpl(
    private val dataSource: InvitationLetterDataSource
) : InvitationLetterRepository {
    override suspend fun send(
        senderRoutingId: String,
        recipientRoutingId: String,
        payload: String,
        envelopeId: String,
        createdAtEpochMilliseconds: Long
    ): Result<Long> = dataSource.send(senderRoutingId, recipientRoutingId, payload, envelopeId, createdAtEpochMilliseconds)

    override suspend fun open(envelope: FederatedEnvelope): Result<InvitationLetterContent> = dataSource.open(envelope)
}
