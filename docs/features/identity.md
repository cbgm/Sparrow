# Identity

`:feature:identity` owns local cryptographic identity, identity exchange/trust state, checking and storing keys restored from a backup, remote identity-change review and approved reconnection persistence.

## Core identity

Key types include:

- `IdentityRepository` / `IdentityRepositoryImpl`
- `DirectIdentitySetupModeRepository` / `DirectIdentitySetupModeRepositoryImpl` with `DirectIdentitySetupModeLocalDataSource`: whether a new direct contact gets the identity with the invitation or by hand; Settings only shows and changes it
- `LocalIdentityKeyDataSource` behind `LocalIdentityKeyRepository`: the device's keys. Other modules get them only through `GetLocalPublicIdentityUseCase`, `GetLocalSigningKeyPairUseCase` and `GetLocalEncryptionKeyPairUseCase`; the phone number through `RequireLocalPhoneNumberUseCase`
- `ObserveLocalDeviceIdentityUseCase`: keys and phone number on every change; orchestration's `LocalDeviceIdentityRelay` hands them to the network (`SetLocalTransportIdentityUseCase` in `:feature:messaging`), which never reads identity data itself
- `PublicIdentity`
- `CreateIdentityUseCase`
- `SodiumIdentityKeyDataSource` in `:core:crypto`
- `PrivateKeyStorage` / Android private-key storage
- `LocalIdentityProfileDataSource`
- `GetLocalPhoneNumberUseCase`, `NormalizeLocalPhoneNumberUseCase`, `SaveLocalPhoneNameUseCase`
- `IdentityCreateViewModel` (create from the onboarding phone page)

The public identity contains the public encryption/signing keys plus public profile metadata needed by the protocol. Private keys stay local except inside a password-protected backup the user creates ([Backup](backup.md)).

## Phone verification at sign-up

The phone number is verified by SMS when the identity is created or restored during
onboarding (see [Onboarding](onboarding.md#phone-verification)), when it is verified again on another
network (Me tab), and when the user changes it ([Changing the phone number](phone-number-change.md)).
There is no lasting login.

Key types:

- `PhoneVerificationViewModel`, `PhoneVerificationDialog`, `PhoneVerificationHost`
- `ReservePhoneVerificationSlotUseCase` and `PhoneVerificationSlotStatus` (`Reserved(resends)`,
  `DayFull(retryAt)`) in `:feature:messaging` (`PhoneAttestationRepository`)
- `KeepPhoneVerificationTokenUseCase` (`:feature:messaging`): the send and confirm use cases hand the verified number's
  token to the network for the next alias claim
- `SendPhoneVerificationCodeUseCase`, `ConfirmPhoneVerificationCodeUseCase`
- `PhoneVerificationRepository` and `PhoneVerificationStep` (`CodeSent`, `CodeReceived`,
  `Verified(token)`)
- `FirebasePhoneVerificationRepository` (Android), `IosPhoneVerificationRepository` (iOS, through the Firebase iOS SDK
  in `iosApp/iosApp/FirebasePhoneSignIn.swift`; the first request is tried once more after 1.5 seconds, because
  Firebase often fails it right after start)

`PhoneVerificationRepository.sendCode(...)` returns a `Flow<Result<PhoneVerificationStep>>`; the
Android implementation wraps Firebase phone authentication in a `callbackFlow`. After the code is
confirmed (or the platform verified the number by itself), the app signs in with the phone
credential only to obtain a one-time Firebase ID token and signs out again immediately.

Before the first SMS the dialog reserves a sign-up slot at the phone verifier
(messaging's `ReservePhoneVerificationSlotUseCase` over `PhoneAttestationRemoteDataSource`).
The request carries only a small proof of work (`MailboxCreationWorkDataSource`, 18 bits) and a reply key, sealed
for the verifier's request key and sent through the relays like the attestation; during onboarding the signed
node directory is loaded first (`NodeDirectoryRelayDataSource`), so the verifier never sees the app's address. The
answer is a random slot token (valid for an hour) and how often the code may be sent again, or `429` with the
start of the next UTC day: then no SMS is sent. A Directory without phone verification offers no slot
(`NotOffered`): the SMS is sent and the number stays unverified. The slot is kept in memory with the token
(`LocalIdentityProfileDataSource.keepPhoneVerificationSlot`) and the attestation uses it up.

Firebase test numbers never count: they get no SMS. In Firebase test mode (debug builds with `DEBUG_SMS_CODE`) the app
reserves no slot (`ReservePhoneSignUpUseCase`) and attests without one. The verifier reads the project's test numbers
from its Authentication settings with its service account file (`FirebaseTestNumbers`, every 10 minutes); for those it
needs no slot, frees one that comes along and counts nothing.

The dialog only verifies. `IdentityCreateViewModel` creates the keys, and
`BackupRestoreViewModel` (`:feature:backup`) saves a restored identity, only after the result is `Verified`.

The token is kept **in memory only** (`LocalIdentityProfileDataSource.keepPhoneVerificationToken`,
lifetime 50 minutes) and is never persisted. `AliasClaimRemoteDataSource` in `:feature:messaging` sends it
once, sealed and through two relays, to the phone verifier next to the Control Plane Directory
(`PhoneAttestationRemoteDataSource`), which checks it with Firebase and answers with an attestation
signed under the pinned Directory key: this phone alias belongs to this device. The attestation goes
into the alias claims (`AliasClaim.phoneAttestation`), stays in memory only, and the token is cleared
once a Control Plane answered. Every presence directory checks the attestation; none sees the token
or the number. The verification is part of sign-up, not of every connection.

Debug builds: `DEBUG_SMS_CODE` in `local.properties` switches Firebase to test mode for the
number. There is no way to skip the verification, in debug builds neither; testers use Firebase test numbers. See
[Local development](../development/local-development.md).


## Identity exchange

The persisted exchange state machine is implemented by `IdentityExchangeDataSource` and exposed through focused use cases including:

- `StartIdentityExchangeUseCase`
- `StartManualIdentityExchangeUseCase`
- `ReceiveIdentityExchangeUseCase`
- `AcceptIdentityExchangeUseCase`
- `ReceiveIdentityExchangeAcceptedUseCase`
- `ReceiveIdentityReadyUseCase`
- `ReceiveIdentityAcknowledgementUseCase`
- `EstablishMutualIdentityUseCase`
- `CloseIdentityExchangeUseCase`
- `InvalidateIdentityExchangeUseCase`
- `RecoverIncompleteIdentityUseCase`
- `RecoverManualIdentityExchangeUseCase`

Cross-feature decisions around invitations/conversations are made by the workflows in `:feature:conversationorchestration:lifecycle` / `incoming` (for example `HandleIdentityResultWorkflow`, `ReceiveContactInviteWorkflow`, `CompleteManualIdentityWorkflow`), not inside the identity repository.

### Pending identity packets

Identity never queues into messaging's outbox itself. Every packet its data layer signs (invitation, acceptance, ready,
decline, verification receipt, manual identity) is saved in `pending_identity_packets` by
`PendingIdentityPacketLocalDataSource`, together with the exchange state it belongs to. Acceptance, ready and decline
replays are saved with `resendIfQueued`, so a packet the outbox already has is sent again; a repeated decline of a
closed exchange saves only that flag. `PendingIdentityPacketForwarder` in `:feature:conversationorchestration:lifecycle`
queues or resends each one and deletes it afterwards. `StartIdentityExchangeUseCase` reads the outbox state of a
still waiting invite and hands it to the repository, which decides whether to keep it or send a fresh one.

## Backup, restore and key replacement

Backups are created and restored by `:feature:backup` ([Backup](backup.md)); identity only checks and stores restored keys and puts back repaired keys (`RepairIdentityKeysUseCase`); the repair screen is backup's. Remote-key replacement has its own review/reconnection path. These are documented in detail in [Identity recovery and reconnection](identity-recovery.md).

Important classes include:

- `CheckRestorableIdentityUseCase`, `SaveRestoredIdentityUseCase`, `RepairIdentityKeysUseCase`, `IdentityKeyMaterial`
- `PendingRemoteIdentityChange`
- `StagePendingRemoteIdentityChangeUseCase`
- `ApprovePendingRemoteIdentityChangeUseCase`
- `ApprovedIdentityReconnection`
- `ApprovedIdentityReconnectionRepositoryImpl`
- `ApprovedIdentityReconnectionObserver`
- `ApprovedReconnectionRetryWorker`
- `StartRecoveryInvitationWorkflow` (in `:feature:conversationorchestration:lifecycle`)

## Sharing/import

`CreateSharedIdentityUseCase`/sharing UI create the shareable representation. Scanning/import lives in `:feature:contactimport`. Importing a public identity does not itself mean the peer is verified or authorized for Direct messaging.

## Platform status

Keys, backups and phone verification work on Android and iOS: private keys in the Android Keystore or the iOS Keychain, phone verification through Firebase on both.
