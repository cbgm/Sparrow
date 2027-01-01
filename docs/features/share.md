# Sharing into Sparrow

`:feature:share` lets the user share photos, videos, files and text from other apps into a Sparrow
chat, on Android and iOS. Nothing is sent automatically: the shared content lands in the chat's composer and
the user sends it like any other message.

## How the user uses it

1. In another app the user picks *Share* and then Sparrow. One or several items can be shared at
   once: photos, videos, any file, plain text or links.
2. Sparrow opens (after the app lock, if it is on) with *Send to* right away: the shared
   attachments appear one by one while they are copied (Notes is the first target) (*Preparing … attachments…*), each can be
   removed; then the number of attachments, the start of the text, and the chats and contacts with
   search, as in *Forward to*.
3. Picking a chat or a contact opens that chat, also while attachments are still being copied.
   Once they are ready, the attachments are added to the composer and the text goes after the text
   already typed there. The composer keeps it as the chat's draft.
4. Closing *Send to* (✕ or back) drops the share and deletes its copies.

## Limits

- The usual attachment limits apply (`MessageAttachmentPolicy`): at most 8 attachments, images
  normalized like gallery picks, videos up to 64 MB, files up to 96 MB, 96 MB in total. Items that
  cannot be read or do not fit are left out and the chat says how many.
- If nothing at all could be read, Sparrow says so and *Send to* closes.
- A blocked contact cannot be picked; the user is told and can pick another chat.
- Only `content://` items another app grants are accepted, never plain file paths or Sparrow's own
  files. Sparrow does not offer itself when the user shares out of Sparrow.
- The waiting share lives in memory only: if the app is closed before a chat is picked, it is gone
  (its copies are removed with the other unused composer copies at the next start).
- iOS without an App Group (see below) hands items over through the clipboard, which holds them in memory: at most
  50 MB in total, larger items are left out. iOS also asks once whether Sparrow may paste from the share extension.

## Model

- `AndroidShareIntentHandler` (androidMain) reads `ACTION_SEND` / `ACTION_SEND_MULTIPLE`
  (`EXTRA_STREAM`, clip data, `EXTRA_TEXT`) and calls `ReceiveSharedContentUseCase` right away,
  while the sharing app's read grant is valid. `MainActivity` is `singleTask`, so a share always
  reaches the running app.
- `ReceiveSharedContentUseCase` starts the in-memory `PendingShare` at once (text, number of items
  still to copy), then copies photos and videos with media's `ReadGalleryMediaUseCase` (same
  normalization as the gallery picker) and other files with `ReadPickedFileUseCase`, then
  `PrepareMediaSelectionUseCase`, adding each to the share. A share closed or replaced meanwhile
  stops the copying and its copies are deleted.
- `ObservePendingShareUseCase` drives navigation: while a share waits and the app is unlocked,
  `AppNavigation` opens `AppRoute.ShareTarget` (chats' `ShareTargetRoute`). When the share started
  the app, `StartupViewModel` opens *Send to* directly with the chats overview only put below it
  (`AppNavigator.navigateTo(..., below = ...)`), so the overview is not built first; unlocking a
  locked app with a waiting share also goes straight to *Send to*.
- `ShareTargetViewModel` resolves the picked target (a contact's chat is opened through
  orchestration), calls `AssignPendingShareUseCase(conversationId)` and opens the chat.
- On iOS the share extension `SparrowShare` (`iosApp/ShareExtension/ShareViewController.swift`) copies the items into
  the App Group folder `share/` (`group.com.cbgm.sparrow`; the name is read from the install's provisioning profile,
  because Sideloadly may register its own) and opens Sparrow through `sparrow-share://receive`. A free Apple ID gets no
  App Group: then the items go on the clipboard instead, behind a marker item, local to the device and expiring after
  five minutes. `ShareHandoff.swift` picks them up from either place, checks the clipboard only for that marker, moves
  the files to the app's temporary folder and calls `handleSharedContent`, which starts `ReceiveSharedContentUseCase`.
  iOS lets the app read the clipboard only once it is in front, so an expected share is looked for again up to four
  times, half a second apart, before it counts as missing. "Open in Sparrow" from Files goes through
  `ShareHandoff.receiveOpened`.
- `ConversationComposerController` takes the share for its chat (`TakePendingShareUseCase`, which
  waits until all attachments are copied) after restoring the draft and saves the draft at once.
- `DiscardPendingShareUseCase` and `RemovePendingShareMediaUseCase` delete the copies that are
  dropped.
