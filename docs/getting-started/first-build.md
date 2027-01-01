# First build

## 1. Make sure `local.properties` contains the directory URL

```properties
CONTROL_PLANE_DIRECTORY_URL=https://example.com/control-planes.json
```

The URL must return JSON containing `controlPlanes`. It can be served as `text/plain`.

## 2. Build Android

Windows:

```text
gradlew.bat :androidApp:assembleWebsiteDebug
```

macOS/Linux:

```bash
./gradlew :androidApp:assembleWebsiteDebug
```

The APK is written below:

```text
androidApp/build/outputs/apk/website/debug/
```

The Android application ID is `com.cbgm.sparrow`. Firebase is used only for phone verification by SMS at sign-up; there is no `google-services.json`. The app takes its Firebase project from `FIREBASE_APP_ID`, `FIREBASE_API_KEY` and `FIREBASE_PROJECT_ID` in `local.properties` (see [Local development](../development/local-development.md)); without them it still builds, but sign-up cannot verify a phone number.

## 3. Run checks

```bash
./gradlew qualityCheck
./gradlew allTests
```

On Windows use `gradlew.bat` if your shell does not execute `./gradlew`.

## 4. Android device tests

Start an emulator/device, then:

```bash
./gradlew connectedCheck
```

## 5. Start servers

For a realistic local setup, run one Control Plane and at least one Community Node. See
[Local development](../development/local-development.md).

## 6. Run the Android app

Run `androidApp` from Android Studio. On startup:

1. `SparrowApplication` starts Android Koin wiring and the shared `App()` shell.
2. `StartupRoute` / `StartupViewModel` invokes `ApplicationStartupRunner.run()`.
3. registered waiting `StartupTask`s initialize language/crypto, load Control Plane configuration, resolve identity status and complete the other startup gates concurrently.
4. `StartupViewModel.completeStartup()` navigates to `AppRoute.Main` and calls `ApplicationStartupRunner.startPostNavigationRuntime()`.
5. non-waiting startup tasks, `ForegroundRuntime` and the transport/runtime observers continue after navigation; a compatible Community Node becomes the home node and the app builds its circuit through the relays (`/v1/relay`, `/v1/circuit`).

## iOS note

Nobody on the team has a Mac, so the iOS app is built by GitHub Actions (`.github/workflows/ios.yml`) on a Mac runner:
a debug build on pushes to `feature/xcode_check`, release builds on `release/*` branches and `v*` tags. It produces an
unsigned `.ipa`, which Sideloadly (Windows) signs with an Apple ID and installs over USB. A free Apple ID gives no App
Group, so sharing into Sparrow then uses the clipboard (see [Sharing](../features/share.md)). Debug builds show
diagnostics on screen and write crashes to `Documents/last-crash.txt`, which the app offers to copy at the next start.
The app runs in portrait only, on iPhone and iPad.

## Build cache and generated architecture docs

Normal code builds use Gradle's caches. If module dependencies change, regenerate architecture reference:

```bash
./gradlew architectureReport
./gradlew verifyArchitectureReport
```

`docs/generated/` is generated output; do not edit it manually.
