# Persistence

The Android client uses Room. The current `SparrowDatabase` schema version is **66**.

## Encryption at rest

On Android the whole database file is encrypted with SQLCipher (`net.zetetic:sqlcipher-android`, AES-256, every page): `buildSparrowDatabase` takes the platform driver, and `androidDatabaseModule` passes `EncryptedDatabaseDriver`.

- **Key**: 32 random bytes, used as a SQLCipher raw key (no passphrase derivation, so opening costs nothing extra). `AndroidDatabaseKeyStorage` keeps it only wrapped with AES-256-GCM by a non-exportable Android Keystore key, in `noBackupFilesDir/sparrow.db.key`. Backups exclude every app file anyway.
- **Bound to the App Lock pattern**: while an unlock pattern is set, the content inside the Keystore layer is the key encrypted again with AES-256-GCM under a pattern key (Argon2id of the pattern with its own salt, `AppLockRepositoryImpl`). After a start the key stays locked: `AndroidDatabaseKeyStorage.awaitKey` blocks the first database open until the lock screen's unlock pattern opens it (`DatabaseKeyProtection.unlock`). Everything that uses the database (startup, the connection service, the check worker) simply waits; messages stay in the server mailboxes until then.
- **Changing the pattern**: unbind (Keystore only) → save the new verifier → bind to the new pattern. Removing it: unbind → remove the verifier. The key is never bound to a pattern the lock does not know; if a change stops half way, the next unlock binds it (`unlockProtectedData`). An existing lock from an older version is bound the same way at its first unlock.
- **First open per process** (on Room's background thread): `EncryptedDatabaseDriver` waits for the unlock when the key is bound, finishes a swap a crash interrupted, starts over with an empty database when an encrypted file is left whose key is gone for good (Keystore lost), and encrypts a plaintext database from an older app version.
- **Upgrading a plaintext database**: `sqlcipher_export` into `sparrow.db.encrypting`, verify it opens with the key and has the same `user_version`, then swap in two renames (`DatabaseFiles`: database → `sparrow.db.plaintext`, encrypted copy → database) and overwrite the old file with zeros before deleting it. A crash at any point either rolls back to the plaintext file or finishes the swap at the next start. Flash storage may still hold old blocks internally; only data written after the upgrade is reliably protected.
- **Wipe**: `DatabaseKeyProtection.erase` deletes the Keystore key and the wrapped key first, so the database is unreadable from that moment, even if its file survives on the flash storage.
- **Private files**: `EncryptedFileSystem` (an okio `FileSystem`, bound as `FileSystem` in Koin) encrypts everything written through it: attachments, saved conversation media, picked media (`pending-media`), profile pictures and group avatars. File key: HMAC-SHA256 of the database key, so files open exactly when the database does (after the unlock when bound to the pattern). Format: `SPRF`, version, 16-byte salt, then 64 KiB chunks with AES-256-GCM under a per-file key (HMAC of the file key and salt); the chunk number is the nonce and, with a last-chunk flag, the associated data, so changed, reordered or cut files fail. Chunks give random access for video and audio. Files without the header are read as they are; `EncryptStoredFilesStartupTask` converts those of older versions (`AndroidStoredFileEncryption`: copy, move aside, move in, overwrite with zeros, delete; interrupted runs are finished).
- **Plain on purpose or for a moment**: DataStore files (DataStore reads them itself; App Lock settings and keys in it are encrypted separately), camera and scanner output until it is read (seconds, then deleted), the payment image shared to another app, and copies opened in another app (`cache/opened-files`, deleted after ten minutes). Directory names of saved conversation media still contain the conversation's display name.
- **Limits**: once unlocked, the keys stay in memory until the process ends; locking the app again (timeout) does not close the database, because the connection service keeps receiving into it. iOS has no database yet (`IosDatabaseKeyProtection` has nothing to protect).
- Device tests (`EncryptedDatabaseDriverTest`) need a phone: they use the native SQLCipher library and the Android Keystore. `DatabaseFilesTest` covers the file swap on the host.

## Message storage

The current message schema separates message envelope/state, text, typed parts and blob metadata:

```mermaid
erDiagram
    ConversationEntity ||--o{ MessageEntity : contains
    MessageEntity ||--o{ MessagePartEntity : has
    MessagePartEntity ||--o| MessageTextEntity : text
    MessagePartEntity ||--o| MessageBlobEntity : blob
    MessageEntity ||--o{ MessageRecipientStateEntity : delivery
    MessageEntity ||--o{ MessageReactionEntity : reactions
    MessageEntity ||--o{ AttachmentMessageContextEntity : attachment_context
```

Key entities include `ConversationEntity`, `MessageEntity`, `MessagePartEntity`, `MessageTextEntity`, `MessageBlobEntity`, `MessageRecipientStateEntity`, `MessageReactionEntity`, `AttachmentMessageContextEntity`, `VoiceTranscriptEntity`, `GroupPinEntity`, membership/security tables, identity/recovery tables and the durable protocol outbox tables.

`MessagePartEntity` is the generic structural row:

```text
id
messageId
position
type
payload?
```

`MessageBlobEntity` owns blob-related fields such as MIME type, byte size, dimensions/duration, node/blob capabilities, AEAD key/nonce/hash, delete capability and `localFilePath`.

## Structured message-part payloads

Since schema 54, structured part JSON is stored directly in `MessagePartEntity.payload`. `MessagePartPayloadMigration53To54` copies legacy values from `message_structured.json` into that column and drops the legacy table.

`PollDto`, the expense parts (`ExpenseBoardDto`, `ExpenseDto`, `ExpenseBoardClosedDto`) and `PaymentTransferDto` use this mechanism. Poll nested images are persisted as separate image parts/blobs and are reattached by `MessagePartPersistenceMapper.withPersistedParts(...)`.

## Parked message operations

`ParkedMessageOperationEntity` (`parked_message_operations`, added in schema 56 by auto-migration) holds
incoming edits, deletes, reactions and poll operations whose message has not arrived yet: the target message
ID, conversation, sender, the operation as JSON and its sent and parked times. Rows are removed once the
message is stored and the operation was applied, and are purged after 7 days.

## Parked envelopes

`ParkedEnvelopeEntity` (`parked_envelopes`, added in schema 57 by auto-migration) holds incoming envelopes that
arrived too early and were acknowledged: a group packet before the welcome of its epoch, or a direct message or
operation of a contact whose invitation is still in flight. A row keeps the envelope as it arrived (envelope ID,
unique; sender routing ID; encoded transport payload), the key it waits for (`group-epoch:<groupId>:<epoch>` or
`contact-exchange:<contactId>`) and when it was parked. Parking the same envelope again only changes its key, so
it keeps its place in the arrival order. Rows are removed once the replayed envelope was handled, rejected or its
sender is unknown, and are purged after 7 days.

## Edit times

`MessageTextEntity.editedAtEpochMilliseconds` (schema 57) is the time of the last edit that replaced the text,
null for text that was never edited. A remote edit replaces the text only when its edit time is later than the
stored one (`ChatDao.replaceMessageTextIfNewer`), so edits that arrive out of order keep the newest text; a local
edit always replaces it and records the local time.

## Mailbox credentials

`LocalMailboxCredentialEntity` (`local_mailbox_credentials`) holds the one current mailbox per contact (primary key
`contactId`), `RemoteMailboxRouteEntity` (`remote_mailbox_routes`) the contact's route we deliver to.
`RetiringMailboxCredentialEntity` (`retiring_mailbox_credentials`, added in schema 58 by auto-migration) holds
mailboxes a renewal replaced, keyed by `routeId` with the same columns: they stay readable until they expire and
are revoked afterwards, so envelopes still in them are not lost (`MailboxRouteDao.retireLocal` moves the old
credential there and saves the replacement in one transaction). `revocationPending` marks a revocation of a blocked
contact or deleted chat that is still to be retried, as for current credentials. Rows cascade with their contact.

## Outbox

`ProtocolOutboxEntity` and `ProtocolOutboxFailureEventEntity` persist transport work independently of a screen. Feature code creates packets/operations; `:feature:messaging` runners process the durable outbox later. This is why outgoing work can survive temporary transport failure.

## Group state

Group persistence includes `GroupMembershipEntity`, `GroupSecurityStateEntity`, `GroupMemberKeyEntity`, `GroupVerificationPairEntity`, `GroupPinEntity` and `GroupMetadataEntity` (admin-owned title, description and avatar state with change timestamps). Since schema 59 (auto-migration, default `0`) `GroupMetadataEntity.titlePublishPending`, `descriptionPublishPending`, `avatarPublishPending` and `GroupPinEntity.publishPending` mark a local admin change that is saved and shown already but not yet queued for the members. The publish clears the mark only while the stored version is still the one it sent (`GroupMetadataDao.markTitlePublished` and the like, `GroupPinDao.markPublished`); a state received from another admin is stored without the mark, and clearing local state clears it too. `UnpublishedGroupStateRunner` publishes every marked state after a restart. Title, description and pin are saved with a compare-and-set in one transaction (`GroupMetadataDao.replaceTitleIfVersion`, `replaceDescriptionIfVersion`, `GroupPinDao.replaceIfVersion`: the row is written only while it still has the expected version); the avatar, whose image is a file, does the same under a mutex in `GroupAvatarDataSource`. A rotation welcome writes the title only while `titleChangedAtEpochMilliseconds` is 0 (`upsertTitleValueIfUnversioned`) and keeps the conversation's unseen count and visibility (`ChatDao.upsertConversationKeepingLocalState`). No schema change. `ContactProfilePictureEntity` records per contact whether a profile picture exists and when it changed. Since schema 61 (auto-migration) `GroupSecurityStateEntity.epochSignerSigningPublicKey` records the admin who signed the current epoch, so two admins' versions of the same epoch can be told apart. Delivery/read aggregation is per recipient through `MessageRecipientStateEntity`.

Since schema 63 (auto-migration) `GroupPinEntity` also stores who pinned the message: `pinnedBySigningPublicKey` (the admin's group signing key, sent on with the pin), `pinnedByContactId` and `isPinnedByMe` (see [Pinned messages](../features/pinned-messages.md#who-pinned)).

## Drafts

Since schema 64 (auto-migration) `ConversationDraftEntity` (`conversation_drafts`, one row per conversation: text, reply, change time) and `ConversationDraftMediaEntity` (`conversation_draft_media`, one row per attachment in order: kind, the private copy's path and preview path, size, type, file name, dimensions) keep what was typed in a chat and not sent yet. `ConversationDraftDao.replace` writes a draft and its attachments in one transaction. There is no foreign key; drafts of conversations that are gone are removed at startup (`deleteWithoutConversation`). The chats list reads the draft with the conversation summary (`draftText`, `draftMediaCount`, `draftFirstMediaKind`). See [Chats](../features/chats.md#drafts).

Since schema 65 (auto-migration) `PollDraftEntity` (`poll_drafts`, one row per group: question, description, settings, change time), `PollDraftOptionEntity` (`poll_draft_options`, options in order) and `PollDraftMediaEntity` (`poll_draft_media`, pictures in order) keep a poll being created; `PollDraftDao.replace` writes them in one transaction, and drafts of groups that are gone are removed at startup. The chats list reads the question with the conversation summary (`pollDraftQuestion`). See [Polls](../features/polls.md#poll-drafts).

## Identity and recovery

Identity/reconnection state is durable through `IdentityExchangeEntity`, `PendingRemoteIdentityChangeEntity`, `ApprovedIdentityReconnectionEntity`, contact public identity/routing tables and invitation state. Recovery is therefore not an in-memory navigation event.

Since schema 60 (auto-migration) `InvitationEntity` marks an invitation whose sender's name is only its own claim (`peerUnverified`: no known contact's keys match) and keeps the phone book contact with the claimed number (`phoneContactPeerId`, `phoneContactName`), which is linked to the peer only when the invitation is accepted. Since schema 62 (auto-migration) `IdentityExchangeEntity.acceptedAtEpochMilliseconds` keeps when the local user accepted an incoming invitation; resent acceptances keep this time.

## Local search/safety

`MessageSearchEmbeddingEntity` stores local search embeddings and `MessageSafetyAssessmentEntity` stores local safety-analysis output. These are client-side feature data and are not sent as message content.

## Schema source of truth

Use `data/database/src/commonMain/kotlin/com/cbgm/sparrow/data/database/SparrowDatabase.kt` and exported Room schemas under `data/database/schemas/` as the authoritative schema. Historical entity files can remain for migration code even when they are no longer registered in the current database.
