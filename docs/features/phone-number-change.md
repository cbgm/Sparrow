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
- **A contact's side:** its contact entry gets the new number, and the direct chat shows the line
  *"Name changed their number to +49 ..."*. A contact from the phone book keeps the phone book's numbers (every contact
  sync sets them again); its line has *Update in phone book*: Sparrow puts the new number in place of the old one in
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
  waits (at most 10 s) until the network uses that number before it asks `AliasClaimRegistrar` for a claim, so the
  attestation is never spent on the old alias. The old alias is no longer claimed: its binding at the presence
  directories expires 30 days after the last claim (`ALIAS_BINDING_LIFETIME_MILLISECONDS`), or earlier when someone
  else proves that number. No server change.
- **Telling contacts:** `PhoneNumberAnnouncementObserver` (started after the identity is ready) runs
  `LifecycleCommand.AnnouncePhoneNumber` -> `AnnouncePhoneNumberWorkflow`: every contact with a direct chat and an
  established exchange gets a `PhoneNumberChangedPacket` (`phone_number_changed`) in the outbox, encrypted like a direct
  message. Its packet ID is made of the change time and the contact, so an announcement repeated after a restart queues
  nothing twice. An announcement that failed is tried again with backoff.
- **Receiving:** the router treats the packet like a direct message (authorized chat, encrypted transport, deferred
  while the invitation is in flight). `ReceivePhoneNumberChangeWorkflow` stores the number
  (`ChangeContactPhoneNumberUseCase` -> `ContactMergeRepository.changePhoneNumber`) and adds the line
  (`RecordContactPhoneNumberChangeUseCase`: a message row with transport mode `SYSTEM_CONTACT_PHONE_NUMBER_CHANGED`,
  the number as its text, already read). Chats maps it to `ChatMessageType.CONTACT_PHONE_NUMBER_CHANGED` and shows it
  with the other history lines (`MembershipSystemMessage`).
- **Not covered:** group members who are not direct contacts keep the number they got with the group invitation.
