# Contacts

`:feature:contacts` owns contact records, phone numbers, contact-to-routing mappings, blocking, device-contact integration and peer/contact identity projections. **Generic invitation lifecycle is no longer owned here**; it lives in `:feature:invite`. Identity exchange/trust lives in `:feature:identity`.

## Main repositories and datasources

- `ContactRepository` / `ContactRepositoryImpl`
- `ContactTransportRepository` / `ContactTransportRepositoryImpl`
- `ContactMergeRepository` / `ContactMergeRepositoryImpl`
- `ContactBlocklistRepository`
- `ContactLocalDataSource`
- `ContactRoutingDataSource`
- `ContactRoutingIdDataSource`
- `ContactRoutingReconciliationDataSource`
- `ContactByRoutingIdDataSource`
- `MailboxContactDataSource`

## Important models

- `Contact`
- `ContactPhoneNumber`, `ContactPhoneNumberType`
- `IncomingPeerContactCandidate`
- `IdentityImportTrust`
- `SparrowIdentity`
- `IncomingContactResolution`
- `MailboxContactState`
- `DeviceContact`, `DevicePhoneNumber`

## Contact/peer resolution

Conversation orchestration workflows use contact domain use cases such as:

- `ResolveIncomingPeerContactsUseCase`
- `ResolveContactInvitationRoutingIdUseCase`
- `ResolveContactTransportRoutingIdUseCase`
- `ResolveContactIdByRoutingIdUseCase`
- `ResolveContactBootstrapRoutingIdUseCase`
- `MergeDuplicateContactsUseCase`
- `UpdateIncomingContactPhoneNumberUseCase`
- `GetContactDisplayNameUseCase`

This keeps contact merging/routing ownership inside Contacts while the workflows in `:feature:conversationorchestration:*` (for example `ReceiveContactInviteWorkflow`, `ReconnectDirectConversationWorkflow`) decide *when* those operations are part of an invite/identity/membership workflow.

## Device contacts

Device-contact reading/writing is exposed through repository/use-case boundaries including `ImportDeviceContactsUseCase`, `AddDeviceContactUseCase`, `DeviceContactsRepository`, `DeviceContactWriterRepository` and permission repositories/adapters.

`SynchronizeDeviceContactsStartupTask` performs device-contact synchronization after local identity readiness when read-contact permission is available. The synchronization is registered with the application startup/runtime task set rather than being owned by `AppViewModel`.

Adding a contact to the phone book: contact details (the "Device contact" row) a left swipe in the contacts overview and a left swipe on a group member in group details (for every contact not linked to the phone book) open the system's new-contact screen with the number pre-filled (`rememberDeviceContactInsertLauncher`). When it closes, `LinkAddedPhoneBookContactUseCase` syncs the phone book and moves the new entry onto the contact (`LinkPhoneContactUseCase`), so its phone book name shows everywhere without a restart.

Removing a contact: the overview's left swipe offers Remove on every contact and asks with `RemoveContactDialog`; `DeleteContactUseCase` deletes the contact row. The database cascades that delete into the contact's direct chat with its messages, group memberships, group member keys and mailbox routes.

Importing a shared identity (`ImportSharedIdentityUseCase` in `:feature:contactimport`) creates the contact unlinked, adds it to the phone book if it isn't there yet, and then runs `ImportDeviceContactsUseCase` once, so the contact is linked to its phone book entry straight away. Without that, it would stay "not in your contacts" until the next app start, and group chats would show its phone number instead of its name. If that sync fails, the import still succeeds and the next startup sync links it.

## Blocking

- `BlockContactUseCase`
- `UnblockContactUseCase`
- `ObserveContactBlocklistUseCase`
- `ObserveBlockedContactsContextUseCase`
- `BlockedContactsViewModel`

`ContactBlockObserver` in `:feature:conversationorchestration:lifecycle` reacts to persisted block state and runs `HandleContactBlockedWorkflow` (`CheckStillBlocked -> RevokeExchange`, via `RevokePeerExchangeWorkflow`) to revoke the peer exchange as needed. Contacts does not call Identity repositories directly to perform the cross-feature revocation workflow.

## Invitation relationship

Contact selection can initiate an invitation, but the invitation row/result lifecycle is owned by `:feature:invite`. See [Invitations](invitations.md).

## Identity relationship

Contacts stores contact-facing peer metadata/public identity linkage; the identity-exchange state machine and remote replacement/recovery lifecycle are owned by `:feature:identity`. See [Identity](identity.md) and [Identity recovery](identity-recovery.md).
