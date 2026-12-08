# Identity backup, recovery and reconnection

This page documents the current identity recovery implementation, including encrypted backup/restore, remote key replacement review, persistent approved reconnection, and retry after process/network interruptions.

## Four different concepts

Do not collapse these into one “recovery” action:

1. **Identity backup/export** — copy the current public identity plus both private keys into an encrypted backup document.
2. **Identity restore** — restore those exact cryptographic keys on a fresh local installation that has no identity yet.
3. **Remote identity replacement** — a contact now presents different keys; the old trust binding must not be silently overwritten.
4. **Conversation reconnection** — explicitly resume/re-authorize an existing peer relationship after an approved change or missing authorization.

## Identity backup

Production classes:

- `PrepareIdentityBackupUseCase`
- `MarkIdentityBackupExportedUseCase`
- `GetIdentityBackupStatusUseCase`
- `ReadIdentityRestoreDocumentUseCase`, `ReadIdentityBackupUseCase`, `SaveRestoredIdentityUseCase`
- `IdentityBackupRepository`
- `IdentityBackupRepositoryImpl`
- `IdentityBackupCodec`
- `AndroidIdentityBackupCodec`
- `IdentityBackupStatusDataSource`
- `IdentityBackupDocumentLauncher`
- `IdentityBackupSection`
- `IdentityBackupPasswordDialog`
- `IdentityBackupViewModel` (export)
- `IdentityRestoreViewModel`, `IdentityRestoreDialog` (restore during onboarding)

`IdentityBackup` contains `PublicIdentity`, the encryption private key and the signing private key. The model is explicitly documented in code as short-lived sensitive data and must never be logged or persisted unencrypted.

`PrepareIdentityBackupUseCase` requires a password of at least 12 characters, verifies the identity is `READY`, loads both private keys, encrypts through `IdentityBackupRepository`, and zeroes the in-memory private-key arrays in a `finally` block.

```mermaid
sequenceDiagram
    participant UI as IdentityBackupViewModel
    participant PREP as PrepareIdentityBackupUseCase
    participant ID as IdentityRepository
    participant CODEC as AndroidIdentityBackupCodec
    participant SAF as IdentityBackupDocumentLauncher
    participant MARK as MarkIdentityBackupExportedUseCase

    UI->>PREP: password
    PREP->>ID: public identity + private keys
    PREP->>CODEC: encrypt IdentityBackup
    CODEC-->>UI: encrypted document bytes
    UI->>SAF: write document
    SAF-->>UI: document closed successfully
    UI->>MARK: expected public keys
    MARK->>ID: verify identity did not change during export
```

The backup status is keyed to the current signing+encryption public keys and is represented by `IdentityBackupState` (`NOT_BACKED_UP`, `EXPORTED`, `IMPORTED`).

## Restore after reinstall

Restore is part of onboarding: on the phone page the user enters phone number and name and taps
*Restore*. `IdentityRestoreViewModel` then runs three stages, and nothing is stored before the
phone number has been verified:

1. **Read** — the user selects the backup file; `ReadIdentityRestoreDocumentUseCase` reads it
   (at most 16 KiB) and deletes the temporary copy.
2. **Decrypt and check** — after the password is entered, `ReadIdentityBackupUseCase` refuses to
   continue if a local identity already exists, decrypts/authenticates the backup and validates
   the key pairs (`IdentityRepository.validateIdentityKeys(...)`), all in memory.
3. **Verify and save** — the phone verification dialog runs (see
   [Onboarding](onboarding.md#phone-verification)). Only after it succeeds does
   `SaveRestoredIdentityUseCase` save the local phone/name profile, call
   `IdentityRepository.restoreIdentity(...)` with the original public identity and private keys,
   and mark the backup as imported.

Cancelling the verification discards the decrypted backup. Private-key byte arrays, the document
bytes and the password are wiped after use.

```mermaid
sequenceDiagram
    participant UI as IdentityRestoreViewModel
    participant READ as ReadIdentityBackupUseCase
    participant VER as PhoneVerificationDialog
    participant SAVE as SaveRestoredIdentityUseCase
    participant ID as IdentityRepository
    participant CODEC as IdentityBackupRepository

    UI->>READ: backup bytes + password
    READ->>ID: require NOT_CREATED
    READ->>CODEC: decrypt/authenticate
    READ->>ID: validateIdentityKeys(...)
    READ-->>UI: IdentityBackup (in memory)
    UI->>VER: phone number
    VER-->>UI: Verified
    UI->>SAVE: backup + phone + name
    SAVE->>ID: restoreIdentity(public, private encryption, private signing)
    SAVE->>CODEC: markImported(restored identity)
```

The backup restores identity key material; it is not a database backup of conversations/messages/membership rows.

## Incomplete identity recovery

`ResolveIdentityStatusUseCase` decides at startup what happens with the local identity; nothing is deleted on a read error:

- `PrivateKeyStorage.privateKeyState()` reports `ABSENT`, `PARTIAL`, `AVAILABLE` or `UNUSABLE`. `UNUSABLE` is only reported when the keys can never be decrypted again: the key-store wrapping key is gone or invalidated (`KeyPermanentlyInvalidatedException`), or the stored data is damaged (`AEADBadTagException`, unrecoverable entry, bad Base64). Any other error is thrown.
- A thrown error is retried (3 attempts with growing delay; for example the key store right after a reboot). If it lasts, startup shows the error screen with **Try again**; nothing is deleted.
- `INCOMPLETE` (public identity or keys positively missing or unusable, or keys that do not match) is reset silently with `RecoverIncompleteIdentityUseCase` only when there are no chats (`LocalIdentityChangeHandler.hasConversations()`), as after an interrupted setup.
- With chats, startup shows `IdentityRepairRoute`: **Restore from backup** (`RepairIdentityFromBackupUseCase` / `IdentityRepository.repairIdentityKeys`) puts the private keys of a backup of the *same* identity back under a new key-store key and keeps chats and contacts; a backup of another identity fails with `IdentityBackupMismatchException`. **Reset** deletes chats, contacts and keys after a confirmation and goes to onboarding.

Missing private keys are a state, not an error: key access fails with `LocalIdentityUnavailableException` without an error log. Background work stops quietly (pending-message sync; envelopes wait until the keys are back). When the keys of the stored identity turn out to be gone while the app runs (`IdentityRepository.observeKeysUsable()`, also the developer button "Simulate lost identity key"), the foreground runtime pauses and `AppNavigation` runs startup again, which shows the restore-or-reset screen; restoring resumes the runtime.

`RecoverManualIdentityExchangeUseCase` recovers interrupted identity exchange state. `IdentityExchangeDataSource` persists the exchange state machine and contains replay helpers such as `recoverIncomingInviteReplay()`, `queueAcceptanceReplay()` and `queueReadyReplay()`.

## Detecting a changed remote identity

Relevant types:

- `PendingRemoteIdentityChange`
- `PendingRemoteIdentityChangeEntity`
- `PendingRemoteIdentityChangeDao`
- `PendingRemoteIdentityChangeDataSource`
- `PendingRemoteIdentityChangeRepository`
- `StagePendingRemoteIdentityChangeUseCase`
- `ApprovePendingRemoteIdentityChangeUseCase`
- `DeclinePendingRemoteIdentityChangeUseCase`
- `DismissPendingRemoteIdentityChangeUseCase`
- `ObservePendingRemoteIdentityChangesUseCase`
- `RemoteIdentityReplacementRequiredException`

When a packet would replace the key material bound to an existing peer, the incoming workflows (for example `ReceiveContactInviteWorkflow`, `ReceiveGroupInviteWorkflow`, `ReceiveGroupJoinRequestWorkflow`) stage a `PendingRemoteIdentityChange` instead of silently accepting the replacement. This creates an explicit review point.

### Envelopes from the new installation

A partner who installed Sparrow anew sends from a new device routing ID (it derives from the new signing key). Until the
user approves the review, no contact has that key, so `ParkingIncomingEnvelopeProcessor` parks such an envelope
(`DeferredPacketWait.KnownSender`) and acknowledges it instead of leaving it in the mailbox, where every wait would
answer at once and the envelope would expire unread. Once a contact has the key, the parked envelopes are processed
in the order they arrived; unapproved ones expire after the parking retention.

### Nameless invitation senders

A sender known only by its phone alias is stored as a nameless contact so its invitation can be answered. Contact
lists (`ObserveContactsUseCase.listed()`: contacts, new group, forwarding) leave such a contact out until it has a name,
a phone book entry or a completed key exchange, so no "Unknown" contact appears before an invitation was accepted.

## Recovery inbox

`navigation.presentation.inbox.RecoveryInboxViewModel` observes pending identity changes and exposes the review actions in the application mailbox/inbox experience. `InvitationViewModel` receives the current recovery-request count so the inbox is not automatically closed while identity-review work remains.

This is intentionally adjacent to invitations in the UI but is a different persisted domain object.

## Approval becomes persistent reconnection work

Approving a pending key change creates an `ApprovedIdentityReconnection` persisted through:

- `ApprovedIdentityReconnectionEntity`
- `ApprovedIdentityReconnectionDao`
- `ApprovedIdentityReconnectionDataSource`
- `ApprovedIdentityReconnectionRepositoryImpl`
- `ObserveApprovedIdentityReconnectionsUseCase`
- `GetApprovedIdentityReconnectionUseCase`
- `AcknowledgeQueuedRecoveryInvitationUseCase`

Database migrations `PendingRemoteIdentityChangeMigration49To50`, `PendingRemoteIdentityChangeMigration50To51`, `ApprovedIdentityReconnectionMigration51To52` and `ApprovedIdentityOfferMigration52To53` show that this is durable state, not an in-memory UI event.

## App-lifetime retry

`StartApprovedIdentityReconnectionObserverStartupTask` starts `ApprovedIdentityReconnectionObserver` after local identity readiness as part of the task-based application runtime. The observer keeps one worker per approved peer and starts `ApprovedReconnectionRetryWorker`.

```mermaid
sequenceDiagram
    participant APP as Startup runtime
    participant OBS as ApprovedIdentityReconnectionObserver
    participant DB as approved reconnection repository
    participant WORK as ApprovedReconnectionRetryWorker
    participant START as StartRecoveryInvitationWorkflow
    participant FLOW as AcceptApprovedIdentityChangeWorkflow / RequestReauthorizationWorkflow / ResumeApprovedGroupJoinWorkflow

    APP->>OBS: run()
    OBS->>DB: observe approvals
    DB-->>OBS: ApprovedIdentityReconnection
    OBS->>WORK: run(approval)
    loop until completed / superseded
        WORK->>DB: approval still current?
        WORK->>START: enqueue/resume recovery (WorkflowEngine)
        START->>FLOW: original approval or reauthorization path
        WORK->>DB: acknowledge when fresh authorization exists
    end
```

A transient Room observation failure is retried with capped exponential delay. The approved row remains until the recovery invitation has been queued/authorization becomes fresh, allowing recovery to survive process restart.

## `StartRecoveryInvitationWorkflow`

This workflow (`:feature:conversationorchestration:lifecycle`, step chain `FindGroupMembership -> ResumeGroupJoin | EnsureConversation -> AcceptOriginalInvitation | RequestReauthorization`) carefully distinguishes Direct recovery from Group membership recovery:

- If the approval maps to a `MembershipHandshake`, it resumes the Group path.
- A member-side Group offer remains in the mailbox for normal Group acceptance; it does not create a Direct invitation.
- An owner-side changed-key Group JOIN resumes through `ResumeApprovedGroupJoinWorkflow`.
- IDs with the `group-membership-` prefix are never converted into Direct recovery merely because the handshake disappeared.
- Direct recovery can create a conversation shell via `DirectConversationRepository.getOrCreate(peerId)` (`EnsureConversation` step), but that shell alone does **not** grant transport authorization or flush queued messages.
- If the original invitation challenge/keys/timestamps are still complete and unexpired, `AcceptApprovedIdentityChangeWorkflow` resumes that exact flow.
- Otherwise `RequestReauthorizationWorkflow` starts a fresh authorization request.

## Automatic reconnection of an existing conversation

There is no reconnect button. Before an authorized Direct message goes out, `SendDirectMessageWorkflow` runs its `CheckPeerDevice` step: `PeerDevicePort` (`WorkflowPeerDeviceCheck` in `:feature:conversationorchestration:lifecycle`) asks the user's Control Planes which device holds the contact's phone alias now (`PhoneAliasOwnerSource` in `:protocol`, implemented by `PhoneAliasOwnerDataSource` in `:feature:transport` with the invitation-route lookup). When it is another device than the contact's known device routing ID (the contact installed Sparrow anew), it runs `DirectConversationCommand.ReconnectConversation(contactId)` (`ReconnectDirectConversationWorkflow`: `CheckReconnectable -> PreflightRouting -> LoadAuthorization -> [RevokeExchange] -> StartInvitation`), and the message waits as `WAITING_FOR_AUTHORIZATION`. Each contact is checked at most every 10 minutes (in memory), because the lookup costs a proof of work and a trip through the relays; a failed lookup sends the message as before. The chat and its history stay.

The new device answers with new keys, so the acceptance becomes an identity review (see below); approving it completes this invitation and releases the waiting message.

## Outgoing safety gate

Recovery approval does not bypass normal encryption requirements. The outgoing identity-review gate in `OutgoingPacketSender` (`blocksDirectPacketDuringIdentityReview`) and `RequireDirectChatAuthorizationUseCase` prevent Direct application messages from being released until the required established identity/authorization state exists. `SendDirectMessageWorkflow` keeps messages persisted as `WAITING_FOR_AUTHORIZATION` while an identity change is pending or authorization is missing; `ReleaseWaitingDirectMessagesWorkflow` releases them once authorization is valid.

## Why a second normal invitation is a bug

An approved key replacement is supposed to resume the approved original identity/reconnection workflow. It is **not** supposed to generate an unrelated ordinary invitation after the conversation has already been established. The code therefore carries original invitation challenge/timestamps/key material in `ApprovedIdentityReconnection` and has explicit Group-vs-Direct guards in `StartRecoveryInvitationWorkflow`.

The same holds when the contact **accepted our** invitation with new keys (`ReceiveContactInviteAcceptedWorkflow` → identity review): the review keeps the signed acceptance (`AcceptedOwnInvitation`: invite and response challenge, acceptance time, automatic sharing), and approval copies it into `ApprovedIdentityReconnection`. `replaceConfirmedIdentity` then keeps that one outgoing exchange open (all others are revoked) and sets its expected remote keys to the approved ones. `StartRecoveryInvitationWorkflow` takes `CompleteAcceptance` → `CompleteApprovedAcceptanceWorkflow` (`BuildAcceptance -> ReceiveAcceptance -> ActivateConversation -> MarkInvitationAccepted`), which completes our invitation exactly like an acceptance with the expected keys. Only when that invitation expired before the approval does recovery fall back to `RequestReauthorization`. Schema 66 added the four `accepted…` columns to `pending_remote_identity_changes` and `approved_identity_reconnections` (automatic migration).

## Local phone number

The current snapshot has `LocalIdentityProfileDataSource`, `GetLocalPhoneNumberUseCase`, `NormalizeLocalPhoneNumberUseCase`, `SaveLocalPhoneNameUseCase` and the initial identity/onboarding phone editor. The number is verified by SMS once, when the identity is created or restored (see [Identity](identity.md#phone-verification-at-sign-up)). It does **not** contain a completed post-creation phone-number migration/broadcast workflow that rewrites existing peer relationships. Documentation should not claim that such migration is implemented until dedicated production classes exist for it.
