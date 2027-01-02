# Identity and key storage

## Key generation

`SodiumIdentityKeyDataSource` creates two separate key pairs:

```mermaid
classDiagram
    class SodiumIdentityKeyDataSource {
      +generate() Result~IdentityKeyPairDto~
    }
    class IdentityKeyPairDto {
      +encryptionPublicKey
      +encryptionPrivateKey
      +signingPublicKey
      +signingPrivateKey
    }
    SodiumIdentityKeyDataSource --> IdentityKeyPairDto
```

- encryption pair: libsodium `Box.keypair()`;
- signing pair: libsodium `Signature.keypair()`.

The public keys form the public identity used for encryption/verification. Private keys stay on the device.

## Android private-key storage

`AndroidPrivateKeyStorage` does not store the X25519/box and signing private-key bytes directly as plaintext preferences.

```mermaid
flowchart TD
    PK[libsodium private key bytes]
    K[AES-256 wrapping key<br/>Android Keystore]
    GCM[AES/GCM/NoPadding]
    CT[ciphertext + IV]
    SP[app-private DataStore]

    K --> GCM
    PK --> GCM --> CT --> SP
```

A separate AES-GCM operation/IV is used for encryption and signing private-key values. The Android Keystore holds the wrapping key.

## Phone number verification at sign-up

The phone number is the user's contact/routing alias. It is verified by SMS once, when the
identity is created or restored; the keys are created, or the restored keys saved, only after the
verification succeeded. On Android this uses Firebase phone authentication: the app signs in only
to obtain a one-time Firebase ID token and signs out again immediately, so no Firebase session
remains.

The token is kept in memory only (at most 50 minutes) and sent once to the phone verifier next to
the Control Plane Directory, which answers with a signed attestation for the phone alias and the
device. The presence directory binds a free phone alias, or moves one held by another device, only
with such an attestation (operator test numbers excepted). Verification proves control of the number at sign-up time only; it
is not a continuing login. Debug builds can skip the verification. See [Identity](../features/identity.md#phone-verification-at-sign-up).

## Identity changes

Identity replacement is security-sensitive. Contact/group flows pin/compare identity material and surface verification/security state instead of silently treating a new identity as the old one. Mailbox capabilities and authorization state can be revoked/re-established when identity relationships change.
