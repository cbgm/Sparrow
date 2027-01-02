# Changing the phone number

The own number can be changed on the Me tab. Chats, contacts and groups stay: they belong to the keys, not to the
number. Parts: `:feature:identity` (screen, storing the number), `:feature:messaging` (alias claim),
`:feature:conversationorchestration` (telling contacts, receiving a contact's change), `:feature:contacts` and
`:feature:chats` (the contact's new number and the line in the chat).

## How the user uses it

- **Me tab → Phone number** opens *Change number*: the new number, then the usual SMS verification dialog. Continue
  is refused for an invalid number and for the current one.
- After the verification the number is replaced, the Me tab shows it, and a message says that the contacts are being
  told.
- **Who is told:** every contact with a direct chat, and every group. In a group the members' numbers are part of the
  admins' signed member list, so a member cannot change its entry itself: it asks every admin of the group, and the
  first admin's app that gets the request signs a new member list on its own. In a group the user administers, its
  app signs the new list itself. All members then see the new number.
- **A group's side:** the member's entry has the new number, and the group chat shows the same line
  *"Name changed their number to +49 ..."* (without *Update in phone book*).
- **A contact's side:** its contact entry gets the new number, and the direct chat shows the line
  *"Name changed their number to +49 ..."*. A contact from the phone book keeps the phone book's numbers (every contact
  sync sets them again); its line has *Update in phone book* while the phone book entry does not have the new number yet: Sparrow puts the new number in place of the old one in
  that phone book entry (`ReplacePhoneBookNumberUseCase` -> `DeviceContactWriterRepository.replacePhoneNumber`; the old
  number is removed when the new one is there already) and reads the phone book again (`ImportDeviceContactsUseCase`).
  Without permission to write the phone book, the system contact editor opens with the new number added instead
  (`rememberDeviceContactEditLauncher`, Android). The line is not unread, raises no notification, is not the chat's preview
  and does not move the chat up.

## Why a verification is needed

The phone alias (`scrouting1_...`, derived from the number) is how strangers find the device. A presence directory
moves an alias only for a verifier's attestation, so changing the number without an SMS would let anyone take over
any number. Renewing an already proven number needs no SMS.

## Model

- **Identity:** `ChangeLocalPhoneNumberUseCase` stores the number and remembers it as to be announced
  (`identity.profile.phone_number_to_announce` and `phone_number_changed_at` in the identity DataStore;
  `ObservePhoneNumberToAnnounceUseCase` -> `PhoneNumberAnnouncement`, `MarkPhoneNumberAnnouncedUseCase`). Reset removes both.
- **Alias claim:** `LocalDeviceIdentityRelay` hands the changed number to the network. `ClaimPhoneNumberUseCase(phoneNumber)`
  waits (at most 10 s) until the network uses that number before it asks `AliasClaimRemoteDataSource` for a claim, so the
  attestation is never spent on the old alias. The old alias is no longer claimed: its binding at the presence
  directories expires 30 days after the last claim (`ALIAS_BINDING_LIFETIME_MILLISECONDS`), or earlier when someone
  else proves that number. No server change.
- **Telling contacts:** `PhoneNumberAnnouncementObserver` (started after the identity is ready) runs
  `LifecycleCommand.AnnouncePhoneNumber` -> `AnnouncePhoneNumberWorkflow`: every contact with a direct chat and an
  established exchange gets a `PhoneNumberChangedPacket` (`phone_number_changed`) in the outbox, encrypted like a direct
  message. Its packet ID is made of the change time and the contact, so an announcement repeated after a restart queues
  nothing twice. An announcement that failed is tried again with backoff.
- **Telling groups:** `AnnouncePhoneNumberWorkflow` then runs `LifecycleCommand.AnnounceGroupPhoneNumber` ->
  `AnnounceGroupPhoneNumberWorkflow` (failures are logged; the direct contacts are still marked as told).
  `AnnounceGroupPhoneNumberUseCase` sends, for every group where the user is a member, one
  `GroupMemberPhoneNumberChangedPacket` (`group_member_phone_number_changed`) to every admin, signed with the user's
  member key; its packet ID is made of the group, the change time and the admin. For the groups the user administers,
  `UpdateOwnGroupPhoneNumberUseCase` rotates the epoch with the new own number and the group verification is refreshed.
- **An admin receiving it:** `ReceiveGroupMemberPhoneNumberWorkflow` -> `ReceiveGroupMemberPhoneNumberUseCase`
  (`GroupMemberPhoneNumberDataSource`): the packet must be signed with the member's current key and may not name a
  future epoch (`GroupPacketEpochPolicy` defers it until that epoch is installed). When the current list already has
  the number (another admin was faster), nothing happens. Otherwise the admin rotates the epoch with the new number
  (automatic, no confirmation), records the line and refreshes the verification. Concurrent rotations of two admins are
  resolved like any other concurrent epoch.
- **Members receiving the new epoch:** `GroupIncomingWelcomeAuthorization.previousPhoneNumbersByContactId` holds the
  numbers of the previous epoch; `GroupIncomingConversationRepositoryImpl` adds the line
  (`GroupSystemMessageMapper.memberPhoneNumberChanged`, same transport mode) for every member that stays with another
  number.
- **Receiving:** the router treats the packet like a direct message (authorized chat, encrypted transport, deferred
  while the invitation is in flight). `ReceivePhoneNumberChangeWorkflow` stores the number
  (`ChangeContactPhoneNumberUseCase` -> `ContactMergeRepository.changePhoneNumber`) and adds the line
  (`RecordContactPhoneNumberChangeUseCase`: a message row with transport mode `SYSTEM_CONTACT_PHONE_NUMBER_CHANGED`,
  the number as its text, already read). Chats maps it to `ChatMessageType.CONTACT_PHONE_NUMBER_CHANGED` and shows it
  with the other history lines (`MembershipSystemMessage`).
