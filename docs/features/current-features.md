# Current feature status

This page describes the implemented behavior in the current source tree. Roadmap-only ideas are not listed as working features.

## Platform status

| Area | Status |
|---|---|
| Android client | First public beta (`1.0.0-beta.1`) |
| iOS client | KMP/Xcode/source-set structure exists, but important runtime/platform functionality is incomplete |
| Control Plane | Implemented as Docker/Ktor services + operator tooling |
| Community Node | Implemented as Docker/Ktor services + operator tooling |

## Identity, onboarding and trust

- onboarding pages (welcome, how relays hide who you talk to, permissions, receiving while closed, theme, phone) and identity creation, followed by an optional six-step tour on a sample chat;
- SMS phone verification at sign-up (create and restore) and when the number is changed (Me → Phone number), Firebase-based on Android; contacts with a direct chat are told a changed number ([Changing the phone number](phone-number-change.md));
- local signing/encryption identity and an encrypted backup of keys, contacts, groups and messages;
- public identity exchange, acknowledgement and manual/QR import;
- durable pending remote-identity-change review and approved reconnection retry;
- safety-number/QR verification;
- device-contact import, contact merge/routing projection and blocking;
- invitation inbox for Direct/Group flows;
- explicit conversation orchestration in the `:feature:conversationorchestration:*` workflow modules.

## Direct chats

- persistent conversations/messages;
- encrypted direct transport and authorization gates;
- durable outbox/retry and queued-until-authorized messages;
- sent/delivered/read state and typing indicators;
- edit/delete/reaction operations through `OperationMessage`;
- text, image, video, file, voice, location and contact message parts;
- poll operations are explicitly rejected in Direct chats.

## Group chats

- group creation/invitation/join/welcome/activation flows;
- epoch/group security state and member key distribution;
- multiple admins, promotion/removal/leave/admin transfer;
- per-recipient delivery/read aggregation;
- typing indicators;
- edit/delete/reaction operations;
- one current pinned message;
- group polls including images, voting, anonymity, optional expiry and manual creator/admin close;
- group expenses with balances, settlement suggestions, receipt scanning and SEPA settle-up.

## Polls

`:feature:polls` is implemented and wired as a group message-part feature:

- 2–6 options;
- optional description;
- images from gallery only;
- optional multiple selection;
- optional vote changes;
- anonymous/non-anonymous voter presentation;
- duration entered as minutes and converted to an absolute expiry timestamp;
- live `Open for …` countdown while visible with lifecycle resync on resume;
- one effective `isClosed` state derived by `PollPolicy.isClosedAt(...)`;
- option tap submits a vote immediately;
- creator/admin manual close sends `MessageOperation.PollClose`;
- elapsed expiry does not broadcast an automatic close operation;
- voter detail overlay grouped by option;
- polls can be pinned and remain interactive.

See [Polls](polls.md).

## Group expenses and payment

`:feature:expenses`, `:feature:ocr` and `:feature:payment` are implemented and wired as Group
message-part features:

- an admin activates an expense board with a group currency; the board occupies the pin slot and
  is closed by an admin;
- any member adds expenses with category, payer, equal or custom split and optional receipt;
  several expenses can be sent at once;
- expenses in other currencies are converted with cached daily exchange rates and keep the
  original amount and rate;
- creator or admin can edit/delete an expense through revisions;
- per-member balances and suggested transfers;
- on-device receipt OCR (ML Kit on Android) fills amount and merchant;
- EUR boards: SEPA transfer preparation with EPC QR image or copyable fields, locally encrypted
  bank details, payer "sent" and recipient "received" status events; only confirmed transfers
  change balances.

See [Group expenses](expenses.md) and [Settle up and payment](payment.md).

## Attachments/media/voice

The shared `:core:base` message-part hierarchy supports `Text`, `Image`, `Video`, `File`, `Voice`, `Location`, `Contact`, `Poll`, `ExpenseBoard`, `ExpenseBoardClosed`, `Expense` and `PaymentTransfer`.

`:feature:attachments` owns encrypted blob transfer/cache/storage; `:feature:media` owns selection/viewers/export; `:feature:voice` owns recording/playback/transcription.

- media/file management screens and per-conversation storage summaries;
- image/video bubble previews and media viewer;
- saved file opening/export;
- local voice transcription with persisted transcripts;
- receiver-side cache paths are persisted in `MessageBlobEntity.localFilePath` and mapped back into UI models;
- sharing from other apps (Android): photos, videos, files and text open *Send to*, and the picked chat gets them in its composer (`:feature:share`).

See [Attachments](attachments.md), [Voice](voice.md) and [Sharing into Sparrow](share.md).

Notes, a chat with yourself that stays on this phone, is always the first chat; see [Notes](notes.md).

## App lock

`:feature:applock` is wired into Settings and application navigation. A persisted unlock pattern gates the app; an optional distinct wipe pattern and an optional limit of wrong patterns erase the app data. Altered or unreadable settings erase the app data at once.

See [App lock](app-lock.md).

## Startup/runtime

Application startup is task-based through `ApplicationStartupRunner` and concrete `StartupTask` instances. Only waiting tasks block navigation. Non-waiting observers/runtime work starts after `AppRoute.Main` through `startPostNavigationRuntime()` and `ForegroundRuntime`.

See [Startup architecture](../architecture/startup.md).

## Search, safety, links, auto reply and avatars

- exact local message search and optional local semantic search;
- local message-safety analysis;
- cached/prefetched link previews plus server link-preview service;
- persisted auto-reply rules/recipient claims;
- reusable avatar observation/editing/cropping pipeline.

## Settings and diagnostics

- app lock with an unlock pattern, an optional wipe pattern and an optional limit of wrong patterns;
- semantic search and message-safety settings;
- attachment storage/management;
- privacy policy and data disclaimer (Privacy & data), in English and German;
- theme (like the phone, light or dark), language, auto reply, block unknown invites and automatic secure setup;
- onion routing (hops, circuits, decoy envelopes, send directly without a route) and a preferred node;
- network/developer diagnostics and persisted error log;
- Control Plane/node state and connection diagnostics.

## Offline/background transport

- circuits through 1–5 relays of different operators (1–3 circuits, contacts spread over them) starting at a home node;
- optional decoy envelopes and an optional mode that never sends without a protecting route;
- durable protocol outbox;
- recipient mailbox delivery;
- receiving while closed (always connected, while open, or checking every 15 minutes);
- synchronization workers and conversation notifications/deep links.

## Server

### Control Plane

- signed Community Node registration/directory;
- node heartbeat/health expiry;
- Redis-backed phone alias bindings (claimed through two relays, phone attestation of the Directory's verifier) and invitation routes;
- Caddy reverse proxy and `/index` operator page;
- LAN/Public deployment through the unified server manager.

### Community Node

- onion relay (`/v1/relay`) and circuits (`/v1/circuit`);
- recipient mailbox persistence/capabilities, invitation mailboxes with paid deposits;
- encrypted blob upload/download used by message attachments;
- Control Plane directory parsing/caching/retry;
- continuous registration/heartbeat;
- Caddy edge and `/index` operator page;
- Windows and macOS/Linux lifecycle through the unified server manager.

## Release/build automation

- Android debug/release builds and signing configuration are present in the source tree.
- Current server packaging is the single unified `dist/sparrow-server.zip` built from `server/installer`.
- `server/control-plane-directory` is the public source for a separate operator-managed service and is deliberately excluded from the unified runtime bundle.
- The CI and release workflows are checked in under `.github/workflows` (see [Release process](../development/release-process.md#release-automation-present-in-this-source-snapshot)); a `v*` tag builds the release.

## Not currently advertised as working

- usable iOS client;
- multi-device identity synchronization;
- desktop client release;
- voice/video calling;
- a completed independent security audit.

## Additional implemented modules present in the current source snapshot

### Backup and identity recovery

The current code includes a full encrypted backup of keys, contacts, groups and optionally messages and attachments with restore on a fresh install, also of older identity-only backups (`:feature:backup`, see [Backup](backup.md)), plus durable remote-key replacement review and reconnection (`PendingRemoteIdentityChange`, `ApprovedIdentityReconnection`, `ApprovedIdentityReconnectionObserver`, `ApprovedReconnectionRetryWorker`, `StartRecoveryInvitationWorkflow`). See [Identity recovery and reconnection](identity-recovery.md).

### Generic invitations and orchestration

Invitation lifecycle is now a dedicated `:feature:invite` concern, while the `:feature:conversationorchestration:*` modules contain the workflow state machines (for example `StartDirectInvitationWorkflow`, `HandleIdentityResultWorkflow`, `HandleGroupInvitationResultWorkflow`) and result observers that coordinate Invite, Identity, Membership and messages. Chats submits commands through `ConversationOrchestrator`. See [Invitations](invitations.md), [Conversation orchestration](../architecture/conversation-orchestration.md) and [Runtime orchestration](../architecture/runtime-flows.md).

### Group membership module

Group membership/security is implemented in `:feature:membership` rather than inside Chats. This includes `GroupMembershipStateMachine`, `GroupSecurityRepositoryImpl`, Group welcome/activation datasources, admin promotion/removal/leave, current epoch/member routing, and the membership result stream. See [Group membership and group security](group-membership.md).

### Voice and transcription

`:feature:voice` implements attachment-backed recording/playback plus optional local Whisper transcription using `AndroidVoiceTranscriptionRepository`, `AndroidWhisperModelStore` and `WhisperNative`. See [Voice messages and local transcription](voice.md).

### Link previews

`:feature:linkpreview` implements client cache/fetch/rendering and `:server:link-preview` implements URL validation, HTML parsing, metadata caching and proxied preview images. See [Link previews](link-previews.md).

### Auto reply

`:feature:autoreply` persists configured replies and recipient claims with `AutoReplyEntity`/`AutoReplyRecipientEntity`, and exposes create/update/activate/deactivate/claim/release use cases. See [Auto reply](auto-reply.md).

### Group pinned messages

Group admins can synchronize current pin state through `PinGroupMessageWorkflow`, `UnpinGroupMessageWorkflow`, `SendCurrentGroupPinWorkflow`, `GroupPinUpdatedPacket` and `ReceiveGroupPinWorkflow`. See [Group pinned messages](pinned-messages.md).

### Persistence

The current Room database is schema **65** and includes durable recovery, chat drafts, parked early message operations, invitation, membership, pin, link-preview, auto-reply, mailbox-route and protocol-outbox failure state. See [Persistence model](../architecture/persistence.md).


## Avatars and profile-picture editing

The active `:feature:avatar` module owns target-aware avatar observation and the reusable profile-picture editing pipeline. `AvatarRepositoryImpl`, `AvatarViewModel` and `SparrowAvatar` keep image loading out of broad chat UI state, while `AvatarEditorViewModel`, `ImagePicker` and `ProfilePictureCropper` implement selection and cropping. See [Avatars](avatar.md).
