# FAQ

## Is there an official downloadable release?

Yes: Sparrow 1.0 beta (`1.0.0-beta.1`) is the first public release, on the [GitHub Releases page](https://github.com/cbgm/Sparrow/releases). The `v*` tag builds the individual assets plus a combined `sparrow-<version>-full.zip`. It is a beta: keep a backup so you can restore your keys and chats.

## Which client is usable?

Android and iOS. The iPhone app is built by GitHub Actions and installed with Sideloadly; it is not on the App Store (see [First build](getting-started/first-build.md#ios-note)).

## How do I know whether a server is healthy?

Open `/index` on it. Control Plane `/index` links registry/presence/node-directory status; Community Node `/index` links gateway, control-plane list, federation and mailbox status.

## Why does the app use a Control Plane directory URL?

To avoid hardcoding deployment plane addresses. The directory returns a JSON `controlPlanes` array. Its HTTP content type may be `text/plain` or `application/json` because the body is parsed explicitly as JSON.

## Can Settings add both a single plane and a directory?

Yes. The Add field attempts to parse the entered URL as a Control Plane directory; if it is not a valid directory document it is treated as a single manual plane URL.

## What happens if a Community Node starts while Control Planes are offline?

An already-configured node can start with cached plane addresses and keeps retrying. A fresh node without cached addresses keeps retrying the configured directory instead of exiting.

## Why is a dead node shown as COOLDOWN?

So Developer Settings shows the recent failure instead of making the row disappear immediately. Dead/cooldown nodes are excluded from routing and show `0` connections.

## Does the server read chat plaintext?

Normal encrypted Direct/Group delivery is designed so gateway/federation/mailbox route or store opaque encrypted data. Client code owns packet decryption/meaning. Infrastructure still observes some metadata; see [Threat model](security/threat-model.md).

## Are Direct and Group chats implemented by the same repository?

No. This is intentional. They have different repositories, outgoing/incoming paths, delivery state machines and typing/membership logic.

## Are attachments implemented?

Yes. Direct and Group messages support image, video, file, current-location and contact attachments through the encrypted blob attachment pipeline. Media/file storage management is available in Settings. See [Attachments](features/attachments.md).

## Does semantic search or message safety send messages to a cloud AI service?

No. The current semantic-search and message-safety embedding path uses a local Android MediaPipe text-embedding model. The model is downloaded/prepared and integrity-checked locally; message search/safety analysis then runs on-device.

## How are releases built?

For the 1.0.0 cycle, one `release/1.0.0` branch is created from the updated `master`, `develop` is merged into it, and a new `v1.0.0-*` tag is pushed for each beta or RC (`v1.0.0-beta.1`, …). The `v*` tag triggers the complete GitHub release from that exact commit. Stable patch-release tags can be made from `master`. See [Release process](development/release-process.md).

## Where are generated architecture docs?

`docs/generated/`. Regenerate with `./gradlew architectureReport`; do not edit those pages manually.
