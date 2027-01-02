# Application protocol

`:protocol` defines client application packets/codecs. Server infrastructure contracts remain in `:server:protocol`.

## User-message content

`GroupMessageContent` carries:

```kotlin
val parts: List<MessagePartDto>
val replyToMessageId: String?
```

It validates wire message parts with polls and expense/payment parts allowed (each as a standalone part) and is encoded with `sparrow-group-message-v2:`. Legacy group plaintext is decoded as a text part for compatibility.

The shared serialized part hierarchy includes `TEXT`, `IMAGE`, `VIDEO`, `FILE`, `VOICE`, `LOCATION`, `CONTACT`, `POLL`, the group-expense parts `EXPENSE_BOARD`, `EXPENSE`, `EXPENSE_BOARD_CLOSED` and the settle-up part `PAYMENT_TRANSFER`. Binary parts carry `EncryptedBlobReferenceDto`; raw bytes are transferred through the blob service rather than embedded in packets. Poll structured fields are serialized in `PollDto`, including nested image descriptors.

## Operations on existing messages

`OperationMessage` wraps one sealed `MessageOperation` and is encoded with `sparrow-operation-message-v1:`.

- `EDIT` — message ID, replacement text, edit timestamp
- `DELETE` — message ID, deletion timestamp
- `REACTION` — message ID, emoji, removed flag
- `POLL_VOTE` — message ID, poll ID, selected option IDs
- `POLL_CLOSE` — message ID, poll ID, close timestamp

Direct incoming processing accepts Edit/Delete/Reaction and rejects poll operations. Group processing supports the full set.

## Packet boundary

`OperationMessagePacket` carries the encoded operation message. User-message packets and operation packets remain distinct because operations mutate existing persisted messages rather than adding content to history.

`PacketCodec` (in `:core:packet`) is independent from transport encryption. The durable outbox in `:feature:messaging` can therefore persist encoded packets before final recipient routing/encryption/transmission; `EnqueueProtocolPacketUseCase(contactId, packet)` from `:protocol` encodes a packet and queues its bytes. The codec knows every packet that a module registered through `PacketSerializers`; the wire format (discriminator `packetType`, each packet's `@SerialName`) is unchanged.

## Other packet families

Identity/invitation/direct/group membership, delivery/read receipts, group pin updates, verification and mailbox-route packet families remain part of the same application protocol. See the generated [`:protocol` module reference](../generated/modules/protocol.md) for the current declaration inventory.
