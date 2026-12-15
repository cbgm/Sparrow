# Avatars and profile-picture editing

Sparrow keeps avatar loading and editing in the dedicated `:feature:avatar` module. Chat, contacts and group UI consume avatar presentation state instead of passing image `ByteArray` values through large composable trees.

## Module boundary

The active production module is `:feature:avatar`.

Important types:

- `AvatarTarget` identifies what is being rendered: the local user, another user, or a group.
- `AvatarRepository` / `AvatarRepositoryImpl` expose observable avatar state.
- `AvatarEditorRepository` / `AvatarEditorRepositoryImpl` own editor input/output state.
- `AvatarDataSource` and `LocalAvatarEditorDataSource` implement local data access. The domain carries pictures as encoded bytes (`AvatarImage`).

## The pictures

Avatar owns every picture: this device's profile picture (`LocalProfilePictureDataSource`, file plus its version in the data store), the pictures contacts sent (`ContactProfilePictureDataSource`, files plus `ContactProfilePictureDao`) and group avatars (`GroupAvatarDataSource`, `GroupAvatarFileStore` plus the avatar columns of `GroupMetadataDao`). `ProfilePictureFileDataSource` keeps the profile picture files. The storage is the same as when identity and chats held it, so nothing is migrated.

- `ProfilePictureRepository`: `ObserveLocalProfilePictureUseCase`, `GetLocalProfilePictureUseCase`, `SetLocalProfilePictureUseCase`, `RemoveLocalProfilePictureUseCase`, `ApplyContactProfilePictureUseCase`.
- `GroupAvatarRepository`: `ObserveGroupAvatarUseCase`, `ObserveGroupAvatarMetadataUseCase`, `GetGroupAvatarUseCase`, `SaveGroupAvatarIfVersionUseCase`, `MarkGroupAvatarPublishedUseCase`, `FindPublishPendingGroupAvatarsUseCase`, `DeleteLocalGroupAvatarUseCase`.

Identity keeps the rules for what packets say about the picture (`GetInviteProfilePictureMetadataUseCase`: always with the image; `GetMessageProfilePictureMetadataUseCase`: the image only for a week after it changed; `ApplyPeerProfilePictureUseCase` stores what a contact sent). Identity's exchange use cases and membership's `GetLocalGroupIdentityUseCase` pass that metadata into their data layers. Chats shows group avatars and groupstate saves and publishes them through the group avatar use cases.
- `ObserveAvatarUseCase` is the read-side domain entry point.
- `PrepareAvatarEditorSourceUseCase`, `CropAvatarEditorSourceUseCase`, `ConsumeAvatarEditResultUseCase` and `ClearAvatarEditorUseCase` implement the editor flow.
- `AvatarViewModel` maps repository state to `AvatarUiState`; it decodes the bytes through `DecodedAvatarCache`, a Koin singleton that keeps one decoded picture per target for the whole app.
- `AvatarEditorViewModel` maps the edit workflow to `AvatarEditorUiState` and decodes the chosen picture for the crop screen.
- `SparrowAvatar` is the reusable presentation component.
- `ImagePicker` is the multiplatform picker abstraction; `cropAndEncodeProfilePicture()` (declared in `ProfilePictureCropper.kt`) is the expect/actual crop/encode boundary with Android/iOS implementations.

## Read flow

```mermaid
sequenceDiagram
    participant UI as SparrowAvatar / screen
    participant VM as AvatarViewModel
    participant UC as ObserveAvatarUseCase
    participant Repo as AvatarRepositoryImpl
    participant DS as AvatarDataSource

    UI->>VM: observe AvatarTarget
    VM->>UC: observe(target)
    UC->>Repo: observeAvatar(target)
    Repo->>DS: observe persisted avatar metadata/image
    DS-->>Repo: avatar changes
    Repo-->>VM: Avatar
    VM-->>UI: AvatarUiState
```

`AvatarRepositoryImpl` keeps target-scoped observable state and image caching so a timestamp or image change can update the relevant avatar without forcing callers to carry raw image bytes throughout higher-level UI state.

## Edit flow

```mermaid
sequenceDiagram
    participant Screen as AvatarEditor
    participant VM as AvatarEditorViewModel
    participant Pick as ImagePicker
    participant Prep as PrepareAvatarEditorSourceUseCase
    participant Crop as CropAvatarEditorSourceUseCase
    participant Device as cropAndEncodeProfilePicture()
    participant Repo as AvatarEditorRepositoryImpl

    Screen->>Pick: choose image
    Pick-->>VM: selected platform image
    VM->>Prep: prepare editor source
    Prep->>Repo: persist editor source/state
    Screen->>VM: confirm crop region
    VM->>Crop: crop(source, region)
    Crop->>Device: crop platform image
    Device-->>Crop: cropped ProfilePictureData
    Crop->>Repo: publish AvatarEditResult
    Repo-->>Screen: completed edit result
```

The editor itself does not decide whether the resulting avatar belongs to identity, contact or group persistence. Its output is consumed by the owning feature, preserving the avatar module as a reusable image/editing boundary.

## Platform code

The common module declares `ImagePicker` and the expect function `cropAndEncodeProfilePicture()`. Platform implementations live in `androidMain` and `iosMain`, keeping picker/bitmap APIs out of common presentation/domain code.

## Why this module exists

The dedicated module prevents chat screens from owning avatar decoding/caching and keeps image selection/cropping separate from identity, contact and group business rules. This is especially important for recomposition: conversation list rows and message screens should observe only the avatar target they render rather than rebuilding broad screen state whenever one image changes.
