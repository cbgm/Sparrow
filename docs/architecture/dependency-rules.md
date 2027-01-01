# Dependency rules

The current architecture is enforced primarily through Gradle module boundaries and the repository/datasource/use-case conventions below.

## Module families

```text
androidApp
shared
startup
navigation
notification
resources
core/*
data/*
feature/*
server/*
quality/*
```

## Current rules

1. **Keep `androidApp` thin.** Platform implementations belong in the owning feature/core module's platform source set.
2. **Presentation calls domain use cases.** ViewModels should not reach directly into DAOs, datasources or repository implementations.
3. **Workflows compose use cases.** Cross-feature sequencing belongs in a workflow state machine in `:feature:conversationorchestration:*`; its `perform(step)` calls one use case/repository/nested workflow per step, and its pure `transition` decides the next step.
4. **Repositories do not call other repositories or use cases**, not even of their own feature. Repository implementations own their datasources/mappers and share a datasource when two repositories need the same data; cross-feature workflows belong above repositories.
5. **Datasources do not call repositories.** Datasources face storage/network/platform primitives. Data of another module comes through a `…Source` contract in `:protocol`, implemented by a datasource of the owning module (never by a repository).
6. **Feature ownership remains strict.** `:feature:invite` owns invitation lifecycle, `:feature:identity` identity/trust/recovery, `:feature:membership` Group membership/security, `:feature:chats` conversation presentation and read-only data access.
7. **Conversation writes belong in `:feature:conversationorchestration:*`.** Chats depends only on `:feature:conversationorchestration:api` and submits commands through `ConversationOrchestrator`. The orchestration modules are layered `delivery → message → groupstate → membership → lifecycle → incoming`; a lower layer never depends on a higher one and uses a port instead (e.g. `DirectReauthorizationPort`). Do not move membership logic back into Chats or identity logic into Invite.
8. **`:feature:messaging` stays generic.** It executes the persisted outbox/incoming queue and must not decide Direct-vs-Group business rules.
9. **Domain is implementation-independent.** No Compose/Room/Ktor implementation/platform framework imports in common domain code.
10. **Representation suffixes are meaningful.** `...Entity` = persistence, `...Dto` = data representation, unsuffixed = domain, `...Ui` = presentation.
11. **Mapper names identify their destination** (`toXDto()`, `toX()`, `toXUi()`).
12. **Direct and Group paths stay separate** where their semantics differ.
13. **Attachment ownership stays explicit.** Attachments own blob/source/cache/transcript concerns; Chats maps them into message content representations.
14. **Server applications are independent.** Server services communicate through HTTP/protocol boundaries and shared low-level server modules, not by importing each other's application internals.
15. **No dependency cycles.** A lower-level module must not reach upward for convenience.
16. **No slot or callback parameters to get around a dependency direction.** When a feature needs UI from a module that already depends on it, reverse that dependency: the lower module reads the other feature's data through a `…Source` in `:protocol`, implemented there by a datasource, and the feature that shows the UI depends on it directly (example: `VoiceAttachmentSource` lets `:feature:attachments` depend on `:feature:voice`).
17. **Code moves with its meaning.** When what a feature does changes, its code moves to the module that owns the new meaning, and every class, file, string key and doc that still carries the old meaning is renamed. Example: restoring backups moved from `:feature:identity` to `:feature:backup` when the identity-only backup became a full backup.
18. **Another feature's data goes through that feature's use cases.** A consumer never injects another feature's repository. Logic that only works on that feature's data is a single-purpose use case in that feature, called directly; the consumer keeps only the logic that combines several features. Example: `FindExpenseBoardClosureUseCase` and `DeleteLocalExpenseReceiptsUseCase` live in `:feature:attachments`, and the group-state workflows call them.
19. **The network is `:feature:messaging`.** It holds the whole transport (relays, circuits, mailboxes, Control Planes, the outbox runner) and moves opaque envelopes between routing IDs. It depends on no feature and knows nothing about identity, contacts, chats or the message format: what it needs about the local device is handed to it from above. Features reach the network only through messaging's use cases or, for chats, through orchestration.
20. **Device identity belongs to identity.** Keys, the phone number and the phone verification state are read through identity's use cases (`GetLocalSigningKeyPairUseCase`, `RequireLocalPhoneNumberUseCase`, ...). A data layer that needs them gets the value passed in by its use case (`LocalGroupIdentity` in membership), never through an interface in `:protocol` or `:core:util`.
21. **Only chats calls orchestration.** `:feature:chats` is the only feature that depends on orchestration (through `:feature:conversationorchestration:api`); `:shared` wires it up as the composition root. Every other feature reaches the network through messaging's use cases.
22. **Only a feature's `domain` is public.** `data`, `device` and `presentation` are `internal` unless another module truly needs them; `internal` is the boundary; no api module per feature (`:feature:conversationorchestration:api` is the only one, because orchestration is split into several modules). detekt's `InternalDataLayerRule` fails any public top-level declaration in a feature's `data` package.

## Correct orchestration example

```mermaid
flowchart LR
    UI[Chats ViewModel] --> ORCH[ConversationOrchestrator]
    ORCH --> ENG[WorkflowEngine]
    ENG --> FLOW[ConversationWorkflow state machine]
    FLOW --> IUC[Invite use case]
    FLOW --> IDUC[Identity use case]
    FLOW --> MUC[Membership use case]
    FLOW --> REPO[orchestration repository]
```

Workflows may compose use cases because that is precisely their responsibility. See [Conversation orchestration](conversation-orchestration.md). What remains forbidden is hiding that coordination inside `InvitationRepositoryImpl`, `GroupMembershipRepositoryImpl`, a datasource, or a Room DAO.

## Generated reference

The generated module catalog is derived from the current Gradle/source tree. If the normal Gradle report is available, regenerate with:

```bash
./gradlew architectureReport
./gradlew verifyArchitectureReport
```
