# Module types

The current `settings.gradle.kts` declares 58 modules.

## Application shell

- `:androidApp` — Android packaging/host/version/signing.
- `:shared` — app shell, shared DI and application runtime/startup tasks.
- `:startup` — startup contract/presentation gate.
- `:navigation` — typed navigation graphs.
- `:resources` — shared Compose resources.

## Core/shared

- `:core:base` — shared base/domain primitives including `MessagePartDto` / `MessagePart` / `MessagePartUi`.
- `:core:util` — cross-cutting utilities.
- `:core:crypto` — crypto implementations/providers.
- `:core:ui` — reusable UI/theme/navigation primitives.
- `:core:packet` — the wire base every packet module shares: `SparrowPacket`, `ProtocolVersion`,
  `IncomingPacketContext`, `PacketCodec` and the packet JSON. Each module that owns packets registers them
  through `PacketSerializers`.
- `:protocol` — the packets and contracts not yet moved to their owning modules (being broken up).

## Data

- `:data:database` — Room schema v56, DAOs/entities/migrations/outbox persistence.
- `:data:datastore` — settings/key-value persistence.

## Feature modules

- `:feature:embedding` — local embedding model/runtime.
- `:feature:identity` — identity lifecycle/trust/backup/recovery.
- `:feature:applock` — device-owner app lock.
- `:feature:invite` — Direct/Group invitation lifecycle/inbox.
- `:feature:contacts` — contacts/blocking/routing projection.
- `:feature:contactimport` — device/shared contact import.
- `:feature:autoreply` — auto-reply rules/claims.
- `:feature:backup` — the password-protected backup file: the Backup screen and restoring on a fresh install (reads other modules through `…Source` contracts and `LocalDataSnapshot`, uses `:feature:identity` for the identity part).
- `:feature:avatar` — avatar observation/editing/cache.
- `:feature:linkpreview` — link-preview client cache/rendering.
- `:feature:chats` — Direct/Group conversation presentation and read-only data; submits writes as commands.
- `:feature:conversationorchestration:api` — public `ConversationOrchestrator`, commands, states and results.
- `:feature:conversationorchestration:engine` — workflow state-machine runtime, locks and command routing.
- `:feature:conversationorchestration:delivery` — delivery state, outgoing transport policy, mailbox and routing.
- `:feature:conversationorchestration:message` — Direct/Group message, operation, poll and forwarding workflows.
- `:feature:conversationorchestration:groupstate` — admin-owned group state: title, description, avatar, pin and expense board workflows.
- `:feature:conversationorchestration:membership` — group administration, group join and verification workflows.
- `:feature:conversationorchestration:lifecycle` — direct chat lifecycle workflows (`direct/`, `result/`, `recovery/`) plus result observers.
- `:feature:conversationorchestration:incoming` — incoming packet routing and `Receive*` workflows.
- `:feature:membership` — group membership/security/admin lifecycle.
- `:feature:attachments` — encrypted attachment/blob transfer/cache/storage.
- `:feature:media` — gallery/camera/file selection/viewers/export.
- `:feature:media:filebrowser` — Sparrow's own file browser ("All files access"); only the website build of the app includes it, the Play build uses the system file picker.
- `:feature:ocr` — on-device text recognition and receipt parsing for expense scanning.
- `:feature:voice` — voice record/playback/transcription.
- `:feature:polls` — poll creation and presentation.
- `:feature:expenses` — group expense creation, splits, balances, settlements and exchange rates.
- `:feature:payment` — settle-up payments: stored bank details and SEPA payment QR codes.
- `:feature:share` — receives what other apps share to Sparrow and keeps it until a chat is picked.
- `:feature:messaging` — durable outbox/incoming-envelope execution.
- `:feature:messaging` — discovery, circuits, alias claims and mailbox transport.
- `:feature:onboarding` — onboarding.
- `:feature:notification` — notification/background runtime.
- `:feature:settings` — user/developer/network/AI/app-lock settings.
- `:feature:search` — exact/semantic search.
- `:feature:safety` — local message-safety analysis.

## Server modules

`:server:protocol`, `:server:security`, `:server:persistence`, `:server:observability`, `:server:node-registry`, `:server:presence-directory`, `:server:gateway`, `:server:federation`, `:server:mailbox`, `:server:link-preview`, `:server:exchange-rates`.

## Quality

- `:quality:detekt-rules` — project-specific Detekt checks.
- `build-logic/` — Gradle convention plugins.
