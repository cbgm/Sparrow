# App lock

`:feature:applock` provides a local pattern lock and an optional wipe pattern that erases the app data. The lock is on exactly when an unlock pattern is set; there is no separate switch. Its settings screen is part of `:feature:settings` (`AppLockSettingsRoute`); lock behavior, use cases, storage and the platform data wipe stay in `:feature:applock`.

## Setup and settings

Settings → App lock sets an unlock pattern, an optional wipe pattern, the background timeout and an optional limit of wrong patterns.

- A pattern uses at least four of the nine dots (`AppLockPattern.MIN_LENGTH`), each dot once, and is drawn twice before it is saved.
- The wipe pattern must differ from the unlock pattern (`WipePatternMustDifferException`).
- Timeout, wipe pattern and the limit stay disabled until an unlock pattern is set.
- Tapping a set pattern asks to draw it once; it is removed only when the drawn pattern matches. To change a pattern, remove it and set the new one.
- Removing the unlock pattern removes the wipe pattern, the limit and the attempt count with it, in one write, and turns the lock off. Removing only the wipe pattern keeps the rest.
- The limit (`AppLockFailedAttemptLimit`) is off by default and can be 3, 5 or 10 wrong patterns.

## Lock screen

`AppLockViewModel` hands a drawn pattern to `UnlockWithPatternUseCase`:

1. The attempt is counted first (`AppLockRepository.recordAttempt`, stored encrypted), so ending the app while the pattern is checked cannot skip the count.
2. The pattern is checked (`verifyPattern`). The unlock and the wipe verifier are always both computed (a stand-in when no wipe pattern is set), so the time taken does not reveal whether a wipe pattern exists.
3. The unlock pattern opens the database key bound to it (`unlockProtectedData`, see [Persistence](../architecture/persistence.md#encryption-at-rest)), then unlocks and resets the count (`UNLOCKED`), the wipe pattern asks for the wipe (`WIPE`), a wrong pattern stays locked (`NO_MATCH`) or, once the count reached the limit, asks for the wipe (`LIMIT_REACHED`).

Back on the lock screen sends the app to the background instead of revealing the screen below (`AppLockBackHandler`). A failed wipe shows a neutral message that does not mention the wipe pattern.

## Pattern storage

`AppLockSettingsLocalDataSource` stores verifiers, never the drawn dots. The repository encodes a pattern as its length followed by the dot indices, generates a 16-byte salt and derives a 32-byte verifier with libsodium Argon2id at the interactive limits (`Argon2idAppLockPatternHashDataSource`); a check derives the candidate with the stored salt and compares in constant time. Argon2id makes guessing offline costly, but a short pattern still has few possibilities.

Every setting is encrypted with authenticated encryption and bound to its key: Android uses AES-256-GCM with a non-exportable Android Keystore key (`AndroidAppLockSettingsCipherDataSource`), iOS XChaCha20-Poly1305 with a random key in the device-only, non-synchronizing Keychain (`IosAppLockSettingsCipherDataSource`). An encrypted manifest names the settings that exist, so a removed, added or altered setting is detected (`AppLockSettingsTamperedException`). The ciphers and the data wipe come from `platformAppLockModule`.

Versions before the pattern lock stored only the timeout in plain text; it is taken over encrypted on the first read. Anything else without a manifest counts as tampering. Their lock used the device unlock and cannot become a pattern: after the update the lock is off, and the app says once that a pattern has to be set (`TakeReplacedDeviceLockNoticeUseCase`, shown by `AppViewModel`).

## Tampering

Settings that were altered, added, removed or can no longer be read erase the app data at once, without asking, as soon as the lock screen or the next start notices it. A lost Keystore key counts the same: it cannot be told apart from tampering, and the verifier is unreadable either way. This is a deliberate choice for the strongest protection; on the rare device that loses its Keystore key after an update, the chats on the phone are erased too.

The wipe only happens when Sparrow itself runs. A forensic copy of the phone's files is read without starting the app, so it is not stopped by this; but the message database is encrypted with SQLCipher under a key that needs both this phone's Keystore and the unlock pattern (see [Persistence](../architecture/persistence.md#encryption-at-rest)). After a restart Sparrow fetches no messages until the pattern is drawn. Attachments, avatars and picked media are encrypted with a key derived from the database key.

## Erasing app data

`WipeAppDataUseCase` → `AppDataWipeRepository` → the platform `AppDataWipeDataSource`:

- **Android** (`AndroidAppDataWipeDataSource`) first destroys the database key (`DatabaseKeyProtection.erase`), so the encrypted database is unreadable at once, then deletes the App Lock key and calls `ActivityManager.clearApplicationUserData()`, which clears databases, files, settings and the app's Keystore keys and ends the process.
- **iOS** (`IosAppDataWipeDataSource`) deletes every Keychain item of the app first (the generic passwords must go, the rest is best effort), then the files in its container and its user defaults, and ends the process; the next start is a fresh install. A small install marker lets a new installation discard a Keychain key left behind by uninstalling.

## Limits

- It protects the app on an unlocked phone against casual access and DataStore editing, not against a rooted or compromised system, runtime instrumentation or a replaced app. The message database key needs the pattern after every restart; while Sparrow runs and was unlocked once, the key is in memory, so a compromised running phone can still read it. A short pattern has few possibilities: someone who can use this phone's Keystore and copies the files can try them all offline.
- Media the user saved to the gallery or exported elsewhere is outside the app and stays after a wipe.
- The wipe does not reach servers: contacts can still send messages, which wait in mailboxes until they expire.
- Drawing a pattern needs touch; there is no screen-reader alternative and no fingerprint unlock yet.
- Android release builds are not debuggable and run R8 optimization.

## Runtime

`AppLockSession` tracks in memory whether this process is unlocked, so every new process starts locked when an unlock pattern exists. It also keeps the lock state and timeout (`KeepAppLockSettingsCurrentUseCase`, followed by `AppViewModel`), so `RecordAppHiddenUseCase` and `RecordAppVisibleUseCase` decide at once without reading the encrypted settings; before they are known, the strictest timeout applies. Earlier the time was noted only after an asynchronous read, which coming back quickly could cancel, so the lock did not return. `ObserveAppLockRequiredUseCase` shows the lock screen; `ON_RESTART` locks only on a new start. Closing the app's screen for good (swiping it away from the recent apps, back from the last screen) locks at once whatever the timeout (`LockAppUseCase`, called when `AppViewModel` is cleared): Sparrow's connection service keeps the process alive then, so it would otherwise reopen straight into the chats. While the lock is on, the app is hidden in the recent-apps preview.

## Main classes

- `AppLockRepository` / `AppLockRepositoryImpl`: patterns, verification, attempt count, timeout and limit.
- `AppLockSettingsLocalDataSource` / `AppLockSettingsCipherDataSource`: encrypted settings with the manifest.
- `UnlockWithPatternUseCase`, `VerifyAppLockPatternUseCase` (settings, without counting), `ObserveAppLockIntegrityUseCase`, `WipeAppDataUseCase`.
- `AppLockViewModel` / `AppLockRoute` / `AppLockScreen` / `AppLockPatternGrid`: lock screen.
- `AppLockSettingsViewModel` / `AppLockSettingsScreen` / `AppLockSettingsRoute`: settings in `:feature:settings`.
- `AppLockTimeout`: immediately (with a 2-second grace for configuration changes), 1, 5 (default) or 30 minutes, or only on restart.
