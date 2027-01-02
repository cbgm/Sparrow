---
name: sparrow-architecture
description: Rules for every code change in the Sparrow app (Kotlin Multiplatform modules under core, data, feature, protocol, shared, startup, navigation). Use before writing or reviewing any Sparrow client code.
---

# Sparrow architecture

The rules below are the short form. The long form lives in `docs/architecture/` (start with `dependency-rules.md`,
`clean-architecture.md`, `module-types.md`) and `docs/development/coding-style.md`; read the page for the area you
touch. Part of this is enforced by the custom detekt rules in `quality/detekt-rules`.

## Modules

- Every behaviour has exactly one owning module. Look it up in `docs/architecture/module-types.md` before adding code.
- `core/*` only holds what really every module uses. Feature-specific components and helpers stay in their feature.
  Do not add files to `core` unless it is needed.
- `androidApp` stays thin; platform code goes into the owning module's `androidMain` / `iosMain` under `device/`.
- No dependency cycles; a lower module never reaches up for convenience. Feature-to-feature dependencies only where
  `docs/architecture/dependency-rules.md` allows them.
- Never work around a dependency direction with a slot or callback parameter (e.g. a `@Composable (X) -> Unit` passed
  in from navigation because the feature cannot import the module that owns `X`). Reverse the dependency instead:
  give the lower module the data it needs as plain values (or let it own that data), and let the feature that needs
  the UI depend on the other one directly; no `…Source` contract in a shared module. Example: `:feature:voice` plays the
  file at `VoiceUi.localFilePath` and owns the transcripts; chats and attachments download the file through
  attachments and pass the path in, so `:feature:attachments` can use `VoiceMessageListItem` itself.
- When what a feature does changes, move its code to the module that owns the new meaning and rename every class,
  file, string key and doc that still carries the old one. Example: when the identity-only backup became a full backup,
  restoring moved from `:feature:identity` to `:feature:backup` (`BackupRestoreViewModel`, `OpenBackupForRestoreUseCase`,
  `IdentityOnlyBackupCodec`), and `IdentityBackup` became `IdentityKeyMaterial`. Before delivering, search the whole
  repo for the old names and check that every one left is still accurate.
- Wire packets, `PacketCodec` and the signed payload encoders live in `:core:packet` for now. Sending happens in
  orchestration (`SendProtocolPacketUseCase` in delivery), so the packets move there once identity and membership
  no longer build packets themselves; don't add new packet use to features.
- Conversation writes go through `:feature:conversationorchestration:*` (commands and workflows); `:feature:chats`
  only presents and reads.
- Only `:feature:chats` may call the orchestration, through `ConversationOrchestrator` in
  `:feature:conversationorchestration:api`. No other feature depends on any orchestration module; `shared` only
  registers their Koin modules and starts their runtime.
- One way of integrating a feature into another (like polls through a composer repository), not a different trick
  each time.

## Packages inside a module

```text
domain/model         unsuffixed domain models
domain/repository    interfaces for data access (storage, network, platform data)
domain/port          interfaces for running processes (connections, background work)
domain/usecase       one job per use case
domain/rule          pure logic without IO
data/repository      …RepositoryImpl / port implementations
data/datasource      where data lives: Room, DataStore, files, server APIs (…LocalDataSource / …RemoteDataSource)
data/engine          what repositories and datasources use that is not storage: crypto, ML, schedulers, selectors
data/dto, data/entity, data/mapper
presentation         ViewModel, …UiState, …UiEvent, component/, mapper/, model/
device               platform implementations (androidMain / iosMain)
di                   Koin modules
```

- Orchestration modules also have `domain/command` and `domain/workflow`; orchestration and messaging also have
  `runtime` for the processes `shared` starts. Nothing else: no `domain/packet`, `domain/policy`, `domain/error`
  (exceptions are domain models), `domain/mapper` or `domain/dispatch`.
- These packages are flat: no topic folders (`data/group/repository`, `data/mailbox/…`) and no other packages next to
  them. Inside `data`, whatever converts between representations (encoders, codecs, parsers, packet factories) is a
  mapper in `data/mapper`; only storage is a datasource; everything else (crypto, ML, background loops, selection
  logic) keeps a name that says what it does and sits in `data/engine`.
- Only `domain` is public. Everything in `data`, `device` and `presentation` is `internal` unless another module
  truly needs it. `internal` is the boundary: don't add an api module per feature (`:feature:conversationorchestration:api`
  is the only one, because orchestration is split into several modules). For `data` detekt checks it
  (`InternalDataLayerRule`).

## Layers

- **Domain** imports no Compose, Room, Ktor, serialization annotations or platform APIs. Wire formats are `…Dto` in
  `data`, mapped to domain models.
- **Use cases** do one thing (`operator fun invoke`), may call other use cases, and return `Result` through
  `safeSuspendCall` / `safeCall`; only observing use cases return a `Flow`. Use cases hold no state of their own.
- **Repositories** return `Result` (or `Flow`), own their datasources and mappers, and never call other repositories
  (not even of their own feature) or use cases. Two repositories that need the same data share a datasource.
- **Datasources** only talk to storage, network or the platform; they never call repositories.
- **Data of another module** reaches a repository only through a use case that fetches the value and hands it
  over; the data layer never calls another module.
- **ViewModels** only use use cases: no repository, datasource, DAO or port directly.
- **Another feature's data is used through that feature's use cases**, never its repository. Logic that only works on
  that feature's data (filtering, finding, deleting what belongs to it) is a use case *in that feature*, one job per use
  case, and the consumer calls it directly. No thin wrapper use case in the consumer around another feature's call, and
  no multi-purpose "facade" use case that only forwards several repository methods. Before handing over, check every
  changed consumer for this, not only the one example someone pointed out.
- Cross-feature sequences belong in a workflow, not in a repository or datasource.
- **Packets a data layer creates** are saved in that feature's own pending table in the same transaction as the
  state change they belong to (membership: `pending_group_packets`, identity: `pending_identity_packets`); an
  orchestration runtime forwards them to messaging's outbox and deletes them. A data layer never calls messaging
  itself.
- **The network is `:feature:messaging`** (transport merged into it): it moves opaque envelopes, depends on no
  feature and never reads keys, the phone number or other identity data itself; what it needs about the local device is
  handed to it from above. Features use messaging's use cases; no pass-through use cases in front of it.
- **Device identity is identity's.** Keys, phone number and phone verification state come from identity's use cases. A
  data layer that needs them gets them passed in by its use case (e.g. `LocalGroupIdentity` in membership); no
  interface for them in a core module.
- **Only chats calls orchestration** (through its api module); `:shared` only wires it up. Every other feature reaches
  the network through messaging.
- **No Gradle `api(...)` between orchestration modules.** Each one declares with `implementation` exactly the
  orchestration modules it imports; nothing comes in transitively.
- **Commit names** start with Add, Fix, Refactor or Remove.

## Naming

- Suffixes by layer: `…Entity` for database (Room) models, `…Dto` for every other model in the data layer (network,
  wire, DataStore, files), `…Ui` for presentation models; domain models carry just the name (`Contact`, `Message`).
- Mappers name their target: `toX()`, `toXDto()`, `toXUi()`.
- Every file in `data/mapper` is named `…Mapper.kt`, and a mapper class or object is named `…Mapper` (no `…Codec`,
  `…Encoder`, `…Parser`, `…Factory`). Models never sit in `data/mapper`: they go to `data/dto`.
- Interfaces: `…Repository` for data, `…Port` for running processes. Implementations: `…RepositoryImpl`;
  datasources say how they reach the data (`…RemoteDataSource`, `…LocalDataSource`, `DataStore…`).
- Forbidden class names and suffixes: `Coordinator`, `Provider`, `Settings`, `Manager`, `Default…`, `…Impl` outside
  repositories.
- No wrappers (a route or class that only wraps another one) and no no-op handlers.
- No duplicate structures: reuse existing models (`Image` / `ImageDto` and the like) instead of creating look-alikes.

## Persistence

- Per-contact and per-group data goes into Room tables, not DataStore. DataStore is for single app-wide values.
- The app is not live yet: no database migrations.
- Secrets that only matter for a moment (for example a verification token) stay in memory and are never stored.

## Code style

- No `if` directly inside a `when` branch: the branch calls its own function, which does the check.
- No `!!`.
- No `runCatching` in app code: `safeCall` / `safeSuspendCall` (they rethrow cancellation; pass `logFailure = false`
  where a failure is expected). detekt checks it (`NoRunCatchingRule`).
- No comments that repeat the code. KDoc explains why something is the way it is.
- Imports sorted alphabetically, no unused imports (ktlint does not remove them: check by hand, but keep
  `getValue` / `setValue` delegate imports).
- A Compose `Modifier` parameter is called `modifier`, has a default and is the first optional parameter.
- Previews live in the same file as their composable.
- Keep changes minimal and in the style of the code around them.
- Never touch `local.properties`.

## UI

- One design for the whole app: fields, buttons, top bars, dialogs and lists come from `core:ui` and look the same
  everywhere (onboarding may differ). Design changes go through the existing core components.
- Before writing a component, helper or model, search `core:ui` (`component/`, `theme/`, `helper/`, `animation/`),
  `core:util` and `core:base` for one that already does it, and use or extend that. Only if nothing fits: a component
  used by one feature stays in that feature; one that several features need goes into core.
- Every screen has 16dp padding before the content starts.
- Show a mockup before any design change. A redesign changes only the design, never the behaviour.
- Strings live in `resources/src/commonMain/composeResources/values*/strings_<feature>.xml`, named after the key
  prefix (`feature_chats_…` → `strings_chats.xml`, shared ones in `strings_base.xml`). Always English and German
  together.

## Privacy and security

- Never expose the user's IP address; requests that leave the device go through the user's route protection.
- Servers must not learn more about users than the request needs.
- Never claim in the UI that messages are always encrypted.

## Before handing over

1. Compile every module that depends on what changed.
2. Run `ktlintFormat` on the changed modules and check for unused imports by hand.
3. Run the tests of the changed modules (`./gradlew allTests`); `./gradlew qualityCheck` runs detekt and the rest.
4. After module dependency changes: `./gradlew architectureReport verifyArchitectureReport`.
5. Never commit for the user and never push: he commits himself. Suggest a commit name.
6. Explain the change with every detail up front: what changed, why, what was left and why, what he must check.
