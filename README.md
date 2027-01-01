<div align="center">

# Sparrow

**End-to-end encrypted messaging built with Kotlin Multiplatform and a federated Kotlin server stack.**

[![Documentation](https://github.com/cbgm/Sparrow/actions/workflows/docs.yml/badge.svg?branch=master&event=push)](https://cbgm.github.io/Sparrow/)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.20-7F52FF?logo=kotlin&logoColor=white)
![Compose Multiplatform](https://img.shields.io/badge/Compose-Multiplatform-4285F4)
![Release](https://img.shields.io/github/v/release/cbgm/Sparrow?include_prereleases&label=Release&color=orange)
![Android](https://img.shields.io/badge/Android-API%2029+-3DDC84?logo=android&logoColor=white)
![iOS](https://img.shields.io/badge/iOS-Sideload%20(Beta)-lightgrey?logo=apple)
![Server](https://img.shields.io/badge/Server-Ktor%20%2B%20Docker-blue)
![Architecture](https://img.shields.io/badge/Architecture-Clean-success)
![Compose UI](https://img.shields.io/badge/UI-Compose_Multiplatform-blue)
![Detekt](https://img.shields.io/badge/Quality-Detekt-success)
</div>

## Project status

**Sparrow 1.0 is in beta.** It runs on Android and iOS.

- **Android:** the latest beta is on the [Releases page](https://github.com/cbgm/Sparrow/releases). It is a beta: expect
  bugs and changes before 1.0, and keep a backup so you can restore your keys and chats.
- **iOS:** the unsigned iPhone app (`.ipa`) is built by GitHub Actions and installed with Sideloadly; it is not on the
  App Store or TestFlight. With a free Apple ID it runs for 7 days before it has to be installed again, and sharing into
  Sparrow goes through the clipboard (see [First build](docs/getting-started/first-build.md#ios-note)).
- **Servers:** the beta network starts with one Control Plane Directory, one Control Plane and two Community Nodes.
  Until more people run Community Nodes, onion circuits have fewer hops than chosen and the app says so in
  Settings → Network → Onion routing. You can run your own node with the [server bundle](docs/server/runtime-build-deployment.md); all ways to install the servers (installer window, terminal, Coolify) are in [Installing the servers](docs/server/installation.md).
- **Feedback:** please report bugs and questions as [GitHub issues](https://github.com/cbgm/Sparrow/issues). See [Contributing](CONTRIBUTING.md) for pull requests and [Security](SECURITY.md) for private vulnerability reports.

## Product video

https://github.com/user-attachments/assets/564da25f-26e5-43cc-a8aa-f21ba2b25a31

## What makes Sparrow different?

Sparrow combines client-side end-to-end encryption with a **federated, independently hostable transport
network**. Multiple Control Planes can advertise authorized Community Nodes, and clients can fail over between
nodes instead of depending permanently on one mandatory messaging server.

Messages travel through **onion circuits of community relays**: the app wraps every mailbox request in layers and
sends it through 1 to 5 relays of different operators (default 2), optionally together with decoy envelopes. The
mailbox node does not see the app's network address, and the first relay does not see where the request goes. That
borrows Tor's layered-relay idea, but Sparrow is **not a hardened anonymity network** like Tor: the relay set is
small, operators declare themselves, circuits get fewer hops when few operators run relaying nodes, and
infrastructure can still observe timing and sizes.

This also does **not** justify a blanket claim that Sparrow is cryptographically safer than Signal. Signal is a
much more mature and heavily scrutinized secure messenger. Sparrow's potential advantage is narrower: it can
reduce risks around **centralized routing infrastructure, single-operator outages, blocking, and mandatory trust in
one transport provider** while keeping normal message content encrypted end to end. WhatsApp also uses strong
end-to-end encryption; Sparrow's differentiator is the independently hostable/federated infrastructure model.

Read [What makes Sparrow different?](docs/why-sparrow.md) for the Tor/Signal/WhatsApp comparison, threat
boundaries, and the exact classes implementing discovery, failover, federation and encryption.

## What currently works

The current source tree includes:

- local identity creation, one-time SMS phone verification at sign-up (create and restore), and one password-protected backup file of keys, contacts, groups and optionally messages and attachments, restored on a fresh install;
- explicit remote-identity replacement review, persistent approved reconnection state and retryable recovery after process/network interruption;
- contacts/device-contact import, verification, blocking and identity-peer/routing resolution;
- the generic `:feature:invite` lifecycle for Direct and Group invitations, separated from identity and membership state;
- Direct conversations with encryption/authorization gates, durable queued-until-authorized messages, retry, edit/delete/reactions, typing and delivery/read state;
- Group conversations with dedicated `:feature:membership` handshakes, welcome/activation, epoch security, admin promotion/removal/transfer/leave/delete and member routing;
- `:feature:conversationorchestration:*` (`api`, `engine`, `delivery`, `message`, `groupstate`, `membership`, `lifecycle`, `incoming`) as the explicit workflow boundary: every conversation write and incoming packet runs as a state machine, plus result observers and recovery workers; Chats only reads data and submits commands;
- `:feature:messaging` as generic durable protocol-outbox/incoming-envelope execution rather than business-feature orchestration;
- the shared `:core:base` `MessagePartDto` / `MessagePart` / `MessagePartUi` hierarchy for text, image, video, file, voice, location, contact, poll, expense and payment-status content;
- encrypted attachments for images, video, files, location, contacts and voice; attachment management/viewers and media/file export;
- Group polls in `:feature:polls` with 2–6 options, optional images/anonymity/multi-select/vote changes, minute-based expiry countdown, manual close, voter details and pinned-message rendering;
- Group expenses in `:feature:expenses` with admin-activated boards, equal/custom splits, currency conversion, balances and settlement suggestions, on-device receipt OCR in `:feature:ocr`, and EUR settle-up in `:feature:payment` (SEPA/EPC QR preparation, locally encrypted bank details, sent/received confirmation);
- unified `OperationMessage` transport for edit/delete/reaction and Group poll vote/close operations;
- voice recording/playback plus local Whisper-backed transcription and persisted attachment transcripts;
- link previews with client DB caching/prefetch and the `:server:link-preview` fetch/parse/validation service;
- exchange rates for group expenses fetched and cached by the Community Node (`:server:exchange-rates`), so the rate provider never sees the app;
- one pinned Group message with admin-controlled pin/unpin and attachment-aware pinned-message rendering;
- auto-reply rules with active-rule and recipient-claim persistence;
- target-aware avatar observation plus reusable profile-picture selection/cropping in `:feature:avatar`;
- exact/optional on-device semantic message search and local message-safety analysis;
- a pattern app lock in `:feature:applock` with an optional wipe pattern and a database key bound to the pattern;
- sharing photos, videos, files and text from other apps into a chat (`:feature:share`, Android and iOS);
- task-based application startup through `ApplicationStartupRunner` / `StartupTask`, with post-navigation runtime observers separated from the startup gate;
- signed Control Plane discovery, multiple Control Planes, node failover and an optional preferred node;
- onion circuits through 1–5 community relays of different operators, 1–3 parallel circuits with contacts spread over them, optional decoy envelopes, and an optional mode that never sends without a protecting route;
- mailbox delivery for every packet without any push service: always connected, only while the app is open, or periodic checks;
- guided onboarding with an interactive six-step tour on a sample chat (skipped after restoring a backup);
- unified server management for Control Plane + one or more Community Nodes, with a separately operated signed Control Plane Directory;
- Docker/Ktor server services, persistent registry/mailbox state, observability and deployment tooling.

See [Current feature status](docs/features/current-features.md), [Polls](docs/features/polls.md), [Group expenses](docs/features/expenses.md), [Settle up and payment](docs/features/payment.md), [App lock](docs/features/app-lock.md), [Startup architecture](docs/architecture/startup.md), [Runtime flows](docs/architecture/runtime-flows.md), [Identity recovery](docs/features/identity-recovery.md), [Invitations](docs/features/invitations.md), [Group membership](docs/features/group-membership.md), and the [current-code inventory](docs/reference/current-code-inventory.md).

## The system in one picture

```mermaid
flowchart LR
    A[Android app] -->|directory JSON| D[Control Plane directory]
    A -->|HTTPS| CP[Control Plane]
    A -->|circuit /v1/circuit| N1[Community Node]
    N1 -->|relayed alias claims / invitation routes| CP
    N1 -->|signed registration| CP
    N1 -->|circuit| N2[Community Node]

    subgraph Control Plane
        CP --> R[Node Registry]
        CP --> P[Presence Directory / Redis]
    end

    subgraph Community Node
        N1 --> G[Gateway relays and circuits]
        G --> B[Encrypted attachment blobs]
        N1 --> M[Mailbox / PostgreSQL]
    end
```

The Control Plane is **discovery/control infrastructure**. Community Nodes relay the apps' circuits and
host recipient-selected mailboxes. Caddy is the public HTTP edge for both
packages.

## Fastest way to bring it to life

### 1. Install prerequisites

Windows:

- Android Studio with Android SDK;
- JDK 17 for normal local development;
- Docker Desktop with Docker Compose 2.24.4+;
- Git.

macOS:

- Android Studio with Android SDK;
- JDK 17;
- Docker Desktop;
- Git;
- no Xcode: the iOS app is built by GitHub Actions (`.github/workflows/ios.yml`).

### 2. Configure the Control Plane directory

Create or edit the repository-root `local.properties`:

```properties
CONTROL_PLANE_DIRECTORY_URL=https://gist.githubusercontent.com/cbgm/26bb9651e7d2d3fd464df02e8808387f/raw/522436a432e48b9f53f3210b76278e2217f126f8/gistfile1.txt
CONTROL_PLANE_RELEASE_DIRECTORY_URL=https://gist.githubusercontent.com/cbgm/26bb9651e7d2d3fd464df02e8808387f/raw/522436a432e48b9f53f3210b76278e2217f126f8/gistfile1.txt
```

The response may be served as `text/plain` or `application/json`; Sparrow reads the body as text and parses
its JSON content. The document format is:

```json
{
  "controlPlanes": [
    "https://plane-a.example.com",
    "https://plane-b.example.com"
  ]
}
```

The value is compiled into common KMP code as `BuildKonfig.CONTROL_PLANE_DIRECTORY_URL`, so Android and iOS builds use
the same build-time configuration.

### 3. Build the Android app

Windows CMD/PowerShell:

```text
gradlew.bat :androidApp:assembleWebsiteDebug
```

macOS/Linux:

```bash
./gradlew :androidApp:assembleWebsiteDebug
```

Or open the project in Android Studio and run `androidApp`.

### 4. Start the server runtime

The current public operator package is the **unified Sparrow server bundle**. From a Windows source checkout build it with:

```text
python3 server/installer/build.py
```

This produces `dist/sparrow-server.zip`; published releases contain the same bundle. Extract it into its own runtime directory and run `Start-SparrowServer.cmd`. Later updates (latest GitHub release or a local source build) are done from the manager's **Updates** card. The manager can install/start a **Control Plane**, **Community Node**, or **Combined** deployment. Node-only mode can manage multiple independent Community Node instances.

On macOS/Linux use the bundled `Start-SparrowServer.sh` / `Start-SparrowServer.command`, or run `server/control-plane/docker-compose.yml` and `server/community-node/docker-compose.yml` directly for source-level development.

`server/control-plane-directory` contains the source for the separate, operator-managed signed directory service. It is included in this repository, but its service and installer are deliberately **not** included in the unified `sparrow-server.zip` runtime bundle.

On a VPS the servers can also run on Coolify (`docker-compose.coolify.yml` per server), with a development environment deployed from `develop` and a production environment deployed from version tags. See [Installing the servers](docs/server/installation.md), [Coolify deployment](docs/server/coolify-deployment.md), [Local development](docs/development/local-development.md) and [Server runtime, build and deployment](docs/server/runtime-build-deployment.md).

### 5. Verify the server

A LAN Control Plane normally exposes `/index` on port `8390`; a LAN Community Node normally exposes `/index` on port `8490`. These pages link to the relevant registry/presence and gateway/federation/mailbox diagnostics.

### 6. Run the app

Use an Android emulator/device. `ApplicationStartupRunner` executes the registered startup tasks, restores and
verifies the signed Control Plane directory, resolves identity readiness, and starts the post-navigation runtime.
Transport discovery then selects a compatible home node, builds a circuit through it, and automatically fails over when
the current node becomes unavailable.

## Project structure

```text
androidApp/                       Android application entry point/release config
iosApp/                           iOS app (SwiftUI host, share extension, Firebase bridge), built by ios.yml
shared/                           Compose app shell, AppViewModel and common DI
startup/                          startup UI/model
navigation/                       navigation graphs, app-wide messages, inbox/recovery routing
resources/                        strings (English and German) and drawables
core/base/                        shared base/message-part domain + data/UI models
core/util/                        cross-cutting utilities and logging
core/crypto/                      libsodium crypto implementations
core/ui/                          reusable Compose UI/navigation primitives
protocol/                         packets/codecs/operation-message contracts
data/database/                    Room DB (SQLCipher), DAOs/entities, protocol outbox
data/datastore/                   settings/key-value persistence
feature/identity/                 identity lifecycle/exchange, phone verification, recovery state
feature/backup/                   password-protected backup file, restore on a fresh install
feature/invite/                   generic Direct/Group invitation lifecycle
feature/contacts/                 contact records, peer/routing resolution, blocking
feature/contactimport/            device/QR contact and identity import
feature/autoreply/                auto-reply rules and recipient claims
feature/avatar/                   avatar observation/cache and picture editing
feature/linkpreview/              link extraction/cache/prefetch/UI
feature/chats/                    Direct + Group chat UI and read-only conversation data
feature/conversationorchestration/ api/engine/delivery/message/membership/groupstate/lifecycle/incoming workflows
feature/membership/               Group membership, welcome/activation, roles/security
feature/attachments/              encrypted attachment transfer/cache/storage/UI models
feature/media/                    gallery/camera/file access, media viewers/export
feature/media/filebrowser/        own file browser (website build only)
feature/share/                    content shared into Sparrow from other apps
feature/voice/                    recording/playback/transcription
feature/polls/                    poll creation/message presentation
feature/expenses/                 group expenses, balances, currency conversion
feature/ocr/                      on-device receipt text recognition
feature/payment/                  SEPA settle-up and payment status
feature/applock/                  pattern app lock and data wipe
feature/messaging/                discovery, circuits, alias claims, mailbox gateways and the durable outbox runner
feature/onboarding/               onboarding flows
feature/settings/                 settings/network/diagnostics UI
feature/search/                   exact + local semantic search
feature/safety/                   local message-safety analysis/UI
feature/embedding/                local embedding runtime/model lifecycle
feature/notification/             notifications/background integration
server/                           Ktor server modules + Compose/operator tooling
server/control-plane-directory/   separate operator-managed signed directory service
quality/detekt-rules/             project-specific Detekt rules
```

Direct and Group chat behavior is intentionally separated. Start with
[Chats architecture](docs/architecture/chats.md) before changing chat behavior.

## Technology stack in plain English

- **Kotlin Multiplatform:** shares domain/application/UI code across platform targets.
- **Compose Multiplatform + Material 3:** declarative UI.
- **Koin:** dependency injection.
- **Room + SQLite:** durable client storage and outbox state.
- **Ktor:** HTTP/WebSocket client and Kotlin server framework.
- **libsodium:** identity keys, sealed-box transport encryption, Ed25519 signatures, and group AEAD.
- **Docker + Docker Compose:** packages and runs the server services and their dependencies.
- **Caddy:** public reverse proxy/edge; exposes one operator-friendly address and routes requests internally.
- **PostgreSQL:** durable server data (registry, mailbox).
- **Redis:** phone alias bindings and invitation routes, rebuilt from the apps' regular claims.
- **Firebase Authentication:** SMS phone verification at sign-up.
- **Micrometer/Prometheus:** server metrics.
- **Detekt + ktlint:** static analysis and formatting/quality checks.
- **MediaPipe Text Embedder:** on-device embeddings for optional semantic message search and message-safety analysis.
- **BuildKonfig:** exposes the build-time Control Plane directory value to common KMP code.

Read [Technology stack](docs/technology-stack.md) for a beginner-friendly explanation.

## Build, quality and tests

```bash
./gradlew build
./gradlew qualityCheck
./gradlew allTests
```

Android device tests:

```bash
./gradlew connectedCheck
```

Generated architecture reference:

```bash
./gradlew architectureReport
./gradlew verifyArchitectureReport
```

Do not manually edit `docs/generated/`.

## Releases

The Git branch flow is `develop -> master -> release/x.y.z -> tag` (for the beta: `release/1.0.0`). The workflows in `.github/workflows` build pull requests, the server bundle and the documentation site; a `v*` tag (for the beta: `v1.0.0-beta.1`) triggers the complete release build. The iPhone app is built next to it (`ios.yml`) and added to the same GitHub release once that is published, so the Mac build never holds up the release.

The current **verifiable server packaging path** is `server/installer/build.py`, which creates the single public `dist/sparrow-server.zip`. The independent Control Plane Directory service is maintained in this repository but is not part of that runtime bundle; generated deployment state and credentials must never be included in release assets.

See [Release process](docs/development/release-process.md) for the source-verified packaging rules and release checklist.

## Documentation map

Start here:

- [Documentation home](docs/index.md)
- [Installation](docs/getting-started/installation.md)
- [First build](docs/getting-started/first-build.md)
- [Using the app](docs/getting-started/using-app.md)
- [Local development: Windows + macOS](docs/development/local-development.md)
- [Contributing](CONTRIBUTING.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)
- [Security vulnerability reporting](SECURITY.md)
- [Architecture](docs/architecture/overview.md)
- [How to extend the project](docs/development/extending.md)
- [Detailed messaging flow + UML](docs/features/message-transport-flow.md)
- [Current feature status](docs/features/current-features.md)
- [Attachments](docs/features/attachments.md)
- [Message search](docs/features/search.md)
- [Message safety](docs/features/message-safety.md)
- [Settings and diagnostics](docs/features/settings.md)
- [Security](docs/security/overview.md)
- [Server overview](docs/server/overview.md)
- [Release process](docs/development/release-process.md)
- [FAQ](docs/faq.md)

## License

Unless otherwise noted, Sparrow's original source code and documentation are licensed under the [Apache License 2.0](LICENSE). Third-party dependencies and materials retain their own licenses and notices.

Copyright © 2026 Christian Bergmann.
