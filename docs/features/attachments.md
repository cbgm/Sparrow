# Attachments and message parts

Sparrow now uses one shared message-part hierarchy in `:core:base`. Attachment transfer/storage lives in `:feature:attachments`, media selection/viewing lives in `:feature:media`, and chat messages carry `MessagePart` values rather than a second chat-specific attachment model.

## Shared hierarchy

`core/base/.../messagepart` defines aligned representations:

```text
MessagePartDto   data/protocol representation
MessagePart      domain representation
MessagePartUi    presentation representation
```

Current concrete parts are:

- `Text` / `TextDto` / `TextUi`
- `Image` / `ImageDto` / `ImageUi`
- `Video` / `VideoDto` / `VideoUi`
- `File` / `FileDto` / `FileUi`
- `Voice` / `VoiceDto` / `VoiceUi`
- `Location` / `LocationDto` / `LocationUi`
- `Contact` / `ContactDto` / `ContactUi`
- `Poll` / `PollDto` / `PollUi`

Image and video are distinct concrete types. The older combined `ImageVideo` chat model is no longer the source of truth.

## Ownership

`:feature:attachments` owns:

- `BlobCipherDataSource` — encrypts blobs for upload and verifies/decrypts downloaded ones;
- `AttachmentBlobRepository` — what has to be downloaded, sent or deleted, and storing the result. The transfer itself is messaging's (`UploadBlobUseCase`, `DownloadBlobUseCase`, `DeleteBlobUseCase`); attachments' use cases (`DownloadAttachmentUseCase`, `PrepareOutgoingAttachmentsUseCase`, `CacheIncomingAttachmentsUseCase`, `DeleteMessageAttachmentsUseCase`) call it between the two steps, so no attachments data class touches the network;
- `MessageAttachmentDataSource` — the one attachments data source: message parts and their blobs (persist, cache), part content for presentation including group pins, the copies saved on this device (Media & files, storage summary, deletion), and voice audio/transcripts for `:feature:voice` (`VoiceAttachmentSource`);
- `MessageAttachmentFileDataSource` — local cache and saved-copy filesystem access;
- `MessageAttachmentOperationsRepository` — persistence/update/delete operations used by chats;
- `MessageAttachmentRepository` — loading content and managing what is saved on this device;
- storage/management screens and `AttachmentViewModel`.

`:feature:media` owns gallery/camera/file selection, `MediaItemUi`, viewers and export. How files are chosen depends on the app build (see [Release process](../development/release-process.md#android-release-apk)): the website APK includes `:feature:media:filebrowser`, Sparrow's own file browser (`FileBrowserRoute`, `FileBrowserViewModel`, `FileBrowserDataSource`), which needs "All files access"; the Play AAB leaves it out and uses the system file picker (`SystemFilePickerRoute`, `rememberSystemFilePickerLauncher`: the Storage Access Framework on Android, the document picker on iOS), which grants access to exactly the chosen files and needs no permission. `FilePickerRoute` shows the browser when a `FileBrowserProvider` is registered. `SystemFilePickerViewModel` reads the chosen files (`ReadPickedFileUseCase`, `PickedFileDataSource`, at most the session's size limit) and hands them to the caller's file picker session; the session belongs to the ViewModel, so an app lock that covers the screen after the picker returned loses nothing. Both deliver `PickedFile`s, prepared by `PrepareMediaSelectionUseCase.fromPickedFile`. `:feature:voice` owns recording/playback/transcription while reusing the shared `Voice` part and attachment persistence.

## Persistence

Message-part metadata is split by concern:

```mermaid
flowchart LR
    M[MessageEntity] --> P[MessagePartEntity]
    P -->|text linkage| T[MessageTextEntity]
    P -->|blob-backed part| B[MessageBlobEntity]
    P -->|structured payload| PAYLOAD[MessagePartEntity.payload]
    P -->|voice transcript| VT[VoiceTranscriptEntity]
    P --> CTX[AttachmentMessageContextEntity]
```

`MessagePartEntity` stores `id`, `messageId`, `position`, `type` and optional `payload`. `MessageBlobEntity` stores blob capabilities, crypto material, media metadata and `localFilePath`. Database schema version is **54**.

Migration `MessagePartPayloadMigration53To54` moved legacy `message_structured.json` into `message_parts.payload` and drops the `message_structured` table. The old entity source file remains only as historical/migration source; it is not registered in `SparrowDatabase` v54.

Poll persistence is special only in composition: `MessagePartPersistenceMapper.flattenForPersistence()` stores the `PollDto` plus each nested image as individual persisted parts. The poll JSON goes into `MessagePartEntity.payload`; nested image binary metadata goes through `MessageBlobEntity`.

## Cache and receiver refresh

Incoming blob data is cached locally and the DB stores the resolved local path in `MessageBlobEntity.localFilePath`. Presentation mapping must carry `localFilePath` / `thumbnailFilePath` forward into `ImageUi`, `VideoUi` and `MediaItemUi`; the renderer should not invent a second cache.

On Android every one of these files is stored encrypted: the data sources write and read through the app's `EncryptedFileSystem` (see [Persistence](../architecture/persistence.md#encryption-at-rest)). Anything that reads a stored file must go through that file system: Coil (`installEncryptedImageLoader`), video playback (`EncryptedVideoView`), export to the gallery, OCR and opening a file in another app (a decrypted copy in `cache/opened-files`, deleted after ten minutes). A plain `java.io.File` read returns ciphertext.

Room observations that render media must react to blob-path updates as well as part-row updates. This matters on the receiving side: the message can exist before the blob cache finishes, so a later `localFilePath` update must cause the mapped UI to refresh.

## Limits

`MessageAttachmentPolicy` is the domain source for size/count validation. Creation flows validate both per-part and total payload constraints before sending. Normal composer selection supports up to the configured attachment maximum; poll media is images-only and is validated against the same image/total limits.

## Location and contact

Location and contact are typed message parts. Their detailed payloads use attachment content encoding/loading, while presentation receives `LocationUi` / `ContactUi`. They are not modeled as generic nullable file fields.

## Saved media/files screens

`AttachmentStorageViewModel` exposes per-conversation storage summaries (media, files and voice messages counted separately). `AttachmentManagementViewModel` drives the Media/Files/Voice management tabs using `ObserveLocalAttachmentsUseCase` and `DeleteLocalAttachmentsUseCase`.

- `ObserveLocalAttachmentsUseCase` returns `LocalAttachment` (the part plus the time its message was written, from `attachment_message_contexts`).
- A filter icon in the top bar opens a menu of periods: all time, the last 7 days, 30 days, 12 months, or dates chosen in `SparrowDateRangeDialog` (`core:ui`, one month at a time, nothing after today; `AttachmentTimeSpan`, `isInTimeSpan`). While a period is active the icon has a dot, and one line above the list names the period with a *Show all* link. A custom range compares local calendar days, so it matches the days picked in the user's time zone. Selections outside the period are dropped.
- In selection mode, the select-all button selects everything the current tab shows in the current period, and clears it again when all of it is already selected. Delete removes all selected items.
- The Voice tab shows each voice message with its date and a working player. Each row is a compact `VoiceMessageListItem` (play button, date and time, duration; no waveform or transcript). It comes from `:feature:voice`, which `:feature:attachments` depends on. The voice feature itself reads audio and transcripts only through `VoiceAttachmentSource` in `:protocol`, which `VoiceAttachmentDataSource` implements here, so the two modules do not depend on each other. In selection mode a tap selects the row instead of playing it. Only pictures and videos open the media viewer.

The Media branch maps image/video parts to `MediaItemUi`; cache paths must be preserved by `MessagePartMediaMapper` so thumbnails do not remain in a permanent loading state.
