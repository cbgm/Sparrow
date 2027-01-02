# Backup

`:feature:backup` creates one password-protected file with everything needed to continue on a new phone. It replaces the
earlier identity-only backup. It is restored on a fresh install, on the welcome page under **Restore**.

## Where it is

- **Identity tab → Backup**;
- **Settings → Storage → Backup** (the row shows the last backup, or "No backup yet" in red).

Both open `AppRoute.Backup` (`BackupRoute`). The last backup comes from `BackupStatusDataSource`; settings reads it through
`ObserveLastBackupUseCase`. Identity can't depend on backup (backup depends on identity), so the Identity tab's row shows
no date.

## What is in the file

The screen has one checkbox per part:

| Part | Choice | Content |
|---|---|---|
| Your identity, contacts and groups | always | own keys, the database without messages: contacts and their keys and verification, mailbox access, conversations, group membership and group keys, settings |
| Messages | on by default | all messages, reactions, polls, expenses, pins, drafts, transcripts |
| Attachments | off by default, needs Messages | the cached picture/video/file/voice files |

Not in the file: App Lock and other settings locked to this phone's key store (`DeviceBoundPreferenceKeys` in `:data:datastore`), and the
saved copies under "Sparrow" (they are made again from the cache). Without attachments the copy forgets the local file
paths, so attachments are downloaded again where the network still has them. Profile pictures and group avatars are
always included.

## How it is made

```mermaid
sequenceDiagram
    participant UI as BackupViewModel
    participant UC as CreateBackupUseCase
    participant R as BackupRepositoryImpl
    participant DB as LocalDataSnapshot
    participant C as BackupArchiveCipher
    participant F as BackupDocumentDataSource

    UI->>UI: password (twice, at least 12 characters)
    UI->>UI: system "save as" picker (BackupDocumentLauncher)
    UI->>UC: content, password, picked document
    UC->>R: create
    R->>F: open the document
    R->>C: encrypting stream (Argon2id + secret stream)
    R->>DB: export the database (new random key), list the files
    R->>C: manifest, identity keys, group keys, settings, database key, database, files
    R->>R: remember the last backup
```

- `LocalDataSnapshot` (`:data:database`) copies the SQLCipher database through a second connection with
  `sqlcipher_export` into a temporary file encrypted with a fresh random key, and reads the stored files decrypted through
  `EncryptedFileSystem`. Without messages it empties the message tables in the copy.
- Identity keys come from identity's `GetLocalEncryptionKeyPairUseCase` / `GetLocalSigningKeyPairUseCase`, which `CreateBackupUseCase` passes into the repository; group keys from
  membership's `ExportGroupKeysUseCase`, also passed in; both are locked to the device key store otherwise.
- `SodiumBackupArchiveCipher` (`:core:crypto`) derives the key with Argon2id (64 MiB, 3 passes) and encrypts with
  libsodium's XChaCha20-Poly1305 secret stream in 64 KiB frames; a wrong password and a cut-off or changed file are told
  apart (`BackupPasswordException`, `BackupCorruptedException`).
- Inside, `BackupArchiveDataSource` writes named entries in chunks, so nothing has to be held in memory as a whole.
- If anything fails, the half-written document is deleted.

## Restoring

Restoring belongs to this module as well. It only runs on a fresh install, so nothing has to be merged. On the welcome
page the user taps **Restore** and picks the file with the system file picker (`OpenDocumentLauncher` in `:core:ui`,
Android's "open document", the document picker on iOS). The file is read in place, never copied; backups saved in cloud
storage work too. A full backup carries the phone number and name of its owner (`BackupOwner` in the manifest), so
nothing has to be typed; for an older backup without them the number and name typed on the page are used, and without
a number the restore stops and asks for it. `OnboardingRoute` shows `BackupRestoreDialogs` (picker, password,
progress) and the phone verification it shares with creating a new identity. A restored identity skips the key-feature
tour (`OnboardingUiEvent.IdentityRestored`).

```mermaid
sequenceDiagram
    participant UI as BackupRestoreViewModel
    participant OPEN as OpenBackupForRestoreUseCase
    participant R as BackupRepository
    participant ID as CheckRestorableIdentityUseCase (identity)
    participant VER as PhoneVerificationDialog
    participant SAVE as SaveRestoredIdentityUseCase (identity)
    participant DATA as RestoreBackupDataUseCase

    UI->>UI: system file picker, then password
    UI->>OPEN: document + password
    OPEN->>R: open (overview + identity keys)
    OPEN->>ID: no identity yet, key pairs belong together
    OPEN-->>UI: OpenedBackup.Full (in memory)
    UI->>VER: phone number
    VER-->>UI: Verified
    UI->>SAVE: identity keys + phone + name
    UI->>DATA: document + password
    DATA->>R: restoreData (group keys, settings, files, database)
    DATA->>DATA: AwaitPhoneVerificationTokenUsedUseCase (messaging, at most 20 s)
    DATA->>R: restartApp
```

- The phone verification token lives in memory only, so it would not survive the restart. `RestoreBackupDataUseCase`
  therefore waits up to 20 seconds until the first alias claim has used it (`AwaitPhoneVerificationTokenUsedUseCase`)
  and only then restarts. If no Control Plane answers in time, the app restarts anyway and the number has to be
  verified again in Settings → Profile.

- `:feature:backup` depends on `:feature:identity` for the identity part (`CheckRestorableIdentityUseCase`,
  `SaveRestoredIdentityUseCase`, `IdentityKeyMaterial`, the phone verification); identity knows nothing about backup
  files.
- **Before the verification** only the overview and the identity keys are read, in memory. A wrong password, a backup
  from a newer Sparrow (`BackupFromNewerAppException`) or one from an older Sparrow (`BackupFromOlderAppException`: the
  app has no database migrations, so only the current schema can be put back) stops here. Nothing is stored until the
  phone is verified.
- **After it**, the file is read a second time (`BackupRestoreDataSource`): its group keys are handed back to
  `RestoreBackupDataUseCase`, which stores them with membership's `RestoreGroupKeysUseCase`; settings are added where this device has none yet (`SparrowDataStore.putMissing`), files are written encrypted
  through `LocalDataSnapshot`, and the database is re-encrypted with this device's key into `sparrow.db.restored`.
  Meanwhile `BackupRestoreProgressScreen` covers the whole screen: the Sparrow mark (`SparrowMarkProgress`) fills from
  the bottom with the bytes read, with the number of chats and the percentage below.
- `restartApp()` (`AppRestarter`) starts the app again: in a new process on Android; iOS lets no app start itself, so
  `IosAppRestarter` reloads it in place (`AppReload.kt`: Koin stopped, the application scope cancelled, the database
  closed, the screen built anew). On the way up, `EncryptedDatabaseDriver` moves
  `sparrow.db.restored` in place (`DatabaseFiles.swapInRestored`) before Room opens it.
- If putting back the data fails, the identity stays restored and the user continues without the chats.
- Older identity-only backups are recognized by their missing header and opened by `IdentityOnlyBackupCodec`; they
  restore just the keys.
- **Restore from backup** on the repair screen (keys lost, chats kept): `IdentityRepairRoute` lives in this module.
  `RepairIdentityFromBackupUseCase` reads the keys of either kind with `BackupRepository.readIdentityKeys` and stores them
  with identity's `RepairIdentityKeysUseCase`; **Reset** uses identity's `RecoverIncompleteIdentityUseCase`.

Backups work on Android and iOS. On iOS a backup saved into a folder picked in Files is written to a temporary file
first and moved into place with `NSFileCoordinator` (`IosBackupDocumentDataSource`).
