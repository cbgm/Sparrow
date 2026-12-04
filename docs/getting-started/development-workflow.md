# Development workflow

## Branch model

The release branch flow is:

```text
feature/* -> PR -> develop -> merge into release/1.0.0
                                  │
                                  ├─ beta / RC tags
                                  └─ v1.0.0 final tag
                                         │
                                         └─ merge into master and develop
```

Keep `master` stable for published releases, and use `develop` for ongoing feature work and integration. Feature work normally targets `develop`. The Android PR workflow runs for PRs into `develop` and builds a debug APK plus quality/tests/device tests.

For 1.0.0, use one `release/1.0.0` branch throughout beta, RC and final preparation. Start it from
the updated `master`, merge `develop` into it, and merge release-specific fixes back into
`develop`. Stable releases and post-release hotfixes update `master`; see the complete
[Release process](../development/release-process.md).

## Day-to-day loop

1. Branch from the appropriate integration point.
2. Implement one cohesive change.
3. Run focused tests while working.
4. Before opening/updating the PR, run:

```bash
./gradlew qualityCheck
./gradlew allTests
```

5. If module dependencies changed:

```bash
./gradlew architectureReport
./gradlew verifyArchitectureReport
```

6. Open a PR into `develop`.

## Chat changes

Before changing chat behavior, read [Chats architecture](../architecture/chats.md). Direct and Group behavior must remain
separate. A similarly named operation is not enough reason to introduce a generic abstraction.

## Server changes

Server services are independent Gradle modules and Docker images. Test the affected service and then run the
appropriate smoke test. See [Testing](../development/testing.md).

When Coolify is set up (see [Coolify deployment](../server/coolify-deployment.md)), a push to `develop` or a feature
branch moves the `development-*` branch of every server it changes, so Coolify redeploys only those servers in the
**develop** environment; the push moved last is the one running. A version tag moves the `production-*` branch of every server it changes, which deploys only those servers to **production**.

## Release lines

Pushes to `release/**` start no release build. A `v*` tag runs the release workflow, which makes a complete
reproducible release build and moves the `production-*` branches of the changed servers. See
[Release process](../development/release-process.md).
