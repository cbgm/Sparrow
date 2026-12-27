# Notes

Notes is a chat with yourself: whatever you write there stays on this phone and is never sent. It is
part of `:feature:chats` (screen, chat list) and `:feature:conversationorchestration` (saving).

## How the user uses it

- **Chats:** *Notes* is always the first row of the chat list, also before the first note (preview
  *Only on this phone*). It has a bookmark instead of a picture and cannot be deleted by swiping; single
  notes are deleted inside it.
- **The Notes chat:** the usual chat screen. Text, photos, videos, files, voice, location and contacts
  can be noted; a note can be answered, edited (text only, as in chats), copied, deleted and forwarded
  to other chats. There are no reactions, no delivery dots, no verification shield and no typing state.
  The header says *Only on this phone*; the empty chat explains that notes are never sent and are part of
  the backup.
- **Drafts and sharing:** the composer keeps a draft like in any chat.
- **Saving to Notes from elsewhere:** *Notes* is the first entry in new chat (✎), the first target in
  *Forward to* and in *Send to* (sharing from other apps).
- **Search:** notes are found in the chat-list search and in the search inside Notes (🔍 in its header);
  a result opens Notes at that note.

## Model

- **Storage:** a conversation of type `NOTES` with the fixed ID `notes` (`NotesConversation.ID`) and
  no contact. Notes are own messages with delivery state `NOT_APPLICABLE`; their attachments are
  local copies only. No database migration: the conversation type is a string.
- **Orchestration** (`NotesCommand`): `OpenNotes` creates the chat when it does not exist yet (so its
  draft can be kept), `SaveNote` stores a note like an outgoing message
  (`StoreOutgoingDirectMessageUseCase`) without creating a packet, so nothing is uploaded or queued,
  `EditNote` and `DeleteNote` change it locally. Forwarding to `ForwardTarget.Notes` saves a note.
- **Chats:** `ObserveNotesUseCase` reads the notes (the same read path as a direct chat,
  `DirectConversationReadRepository.observeNotes`); `NotesViewModel`/`NotesScreen` reuse the history,
  composer, media, voice and message-menu components. The chat list always puts the notes row first
  (`toChatList`).
- **Backup:** notes are in the database and the attachment store, so they are part of every backup.
- **Storage:** a note's attachments are the only copy, so they are not listed in Settings → Storage
  and cannot be freed there (`MessageAttachmentDataSource` skips the `NOTES` conversation); they go
  when the note is deleted.
