# Group membership and group security

`:feature:membership` owns Group membership lifecycle, member roles, epoch/security state, welcome/activation protocol and the membership result stream. It is intentionally separate from both `:feature:invite` and `:feature:chats`.

## Boundary

- Invite owns generic pending/declined/expired/failed invitation records.
- Membership owns whether a peer is an active/pending/removed Group member and the cryptographic epoch/member-key state.
- Chats owns conversation/message presentation and submits group commands.
- The workflows in `:feature:conversationorchestration:*` coordinate the three: group administration in `membership` (`CreateGroupWorkflow`, `AddGroupMembersWorkflow`, `RemoveGroupMemberWorkflow`, `PromoteGroupMemberWorkflow`, `TransferGroupAdminAndLeaveWorkflow`, `LeaveGroupWorkflow`, `DeleteGroupWorkflow`), invitation results in `invite`, incoming membership packets in `incoming`.

## Main implementation classes

State/protocol/security:

- `GroupMembershipStatusMapper`
- `GroupMembershipLockDataSource`
- `GroupMembershipPacketDataSource`
- `GroupMembershipPayloadMapper`
- `GroupSecurityRepositoryImpl`
- `GroupWelcomeSecurityDataSource`

Repositories/datasources:

- `MembershipRepository` / `MembershipRepositoryImpl`
- `GroupMembershipRepository` / `GroupMembershipRepositoryImpl`
- `GroupSecurityRepository`
- `GroupMembershipStoreDataSource`
- `GroupSecurityStoreDataSource`
- `GroupEpochDataSource`
- `GroupEpochSecurityDataSource`
- `GroupMembershipLifecycleDataSource`
- `GroupOwnerWelcomeDataSource`
- `GroupIncomingWelcomeDataSource`
- `GroupMembershipActivationDataSource`
- `GroupIncomingActivationDataSource`
- `GroupReadyAcknowledgementDataSource`
- `GroupMembershipAdministrationDataSource`
- `GroupMemberPromotionDataSource`
- `GroupMemberRemovalDataSource`
- `GroupLeaveDataSource`
- `GroupMembershipDeletionDataSource`
- `GroupIncomingRemovalDataSource`
- `GroupIncomingDeletionDataSource`

## Group creation/invitation to activation

```mermaid
sequenceDiagram
    participant CHAT as Chats / group creation
    participant FLOW as CreateGroupWorkflow / AddGroupMembersWorkflow
    participant IN as Receive*Workflow (incoming)
    participant INV as feature:invite
    participant MEM as feature:membership
    participant PEER as remote member

    CHAT->>FLOW: GroupAdministrationCommand.CreateGroup / AddMembers
    FLOW->>MEM: StartGroupMembershipUseCase
    FLOW->>INV: record GROUP invitation
    MEM-->>PEER: GroupInvitePacket
    PEER-->>IN: GroupJoinRequestPacket
    IN->>MEM: ReceiveGroupJoinRequestWorkflow (receive join, confirm identity)
    MEM-->>PEER: welcome/security material
    PEER-->>IN: GroupReadyAcknowledgementPacket
    IN->>MEM: ReceiveGroupReadyAcknowledgementWorkflow
    MEM-->>PEER: GroupMemberActivatedPacket
    PEER-->>IN: GroupMemberActivationAcknowledgementPacket
    IN->>MEM: ReceiveGroupActivationAcknowledgementWorkflow
```

`CreateGroupWorkflow` (`CreateConversation -> InitializeSecurity -> InitializeVerification -> InviteMember` for every contact) invites each contact with its own `AddMembers`. Once the group, its epoch and its group key exist, a failing invitation does not fail the creation: it is logged, the other contacts are still invited, and the result is `GroupCreated(groupId, failedContactIds)`, so a retry does not create a second group; the admin can add the failed contacts again.

A member whose new keys (for example after installing Sparrow anew) wait for the user's confirmation shows a red shield on its avatar in the group details and "New keys – tap to confirm"; tapping the row opens Invitations, where the review is (`GroupDetailsUiEvent.IdentityReviewClicked`).

Swiping an active member offers the same button for the group details (`GroupAdministrationCommand.ResendGroupDetails`, `ResendGroupDetailsWorkflow`): name, description, picture and pinned message go to that member again, as when it joined, without entering the chat history.

A pinned message travels as a snapshot of its parts, because a member who joined later never received the message itself. When the pin packet is created (`GroupPinPacketRepositoryImpl`), the snapshot is completed from the stored message: `LoadPinnableMessagePartsUseCase` reads its parts and the content of its contact cards and locations through attachments' use cases and passes them to the codec (`completePinnedContent`): pictures, videos, files and voice messages carry their blob reference, contact cards and locations their content itself (`ContactDto.displayName`/`phoneNumber`, `LocationDto.latitude`/`longitude`), even when a blob reference exists, since the blob may be gone at its node by the time a member joins. A card or location that still cannot be loaded says so instead of loading forever. A member without the message downloads a pinned blob with that reference, which the pinned part's UI source carries (`MessagePartSourceUi.GroupPin.blob`, `MessageAttachmentDataSource`).

Pins sent before this lacked that content. At every start an admin's device completes such pins (`CompletePinnedContentUseCase`, `GroupPinRepository.completeParts`) and sends them again under the same version; a member replaces its stored snapshot with the same version of the same message (`PinnedPartContentPolicy.refreshes`). Nobody has to do anything.

An admin can send a pending invitation again from the group details: swiping a pending member offers **Send again** (`GroupDetailsUiEvent.ResendInvitationClicked`). It runs `AddMembers` for that contact, which sends the queued invitation again, or a new one once it expired, without removing and adding the contact.

The handshake packets (`GroupInvitePacket`, `GroupInviteReceivedPacket`, `GroupJoinRequestPacket`, `GroupInviteDeclinedPacket`) go to the phone alias, into the invitation mailbox of the device that holds the number now, inside a letter sealed to that device's key. They are not encrypted to the key stored for the contact: after a reinstall that key belongs to the old installation, which would leave the invitation unreadable. A changed key becomes an identity review when the member joins.

A rotation welcome (any welcome after the first) keeps the conversation's unseen count and visibility, so a group the user hid stays hidden, and sets the title only while no admin title version is stored (`GroupMetadataDao.upsertTitleValueIfUnversioned`): the welcome title carries no version and must not roll back a newer title. The first welcome shows the conversation and sets the title as before.

A member may verify every admin of the current epoch (`ResolveGroupVerificationRoleUseCase` collects the admin member keys), also one promoted after the member's last welcome, consistent with the receipt (`requireCurrentRemoteAdmin`) and the verification snapshot.

In the group details the local user's own row shows the verified ring only when the user is an admin **and** created the group (`GroupVerificationContext.isLocalCreator`: local admin and `MembershipVerificationSnapshot.isSecurityOwner`, the security owner role); an admin who was promoted later shows the pending ring for themselves. Other members show the verified ring once verification is mutual.

The detailed steps depend on which side is owner/member and whether identity review is required, but Group cryptographic activation always remains a Membership concern.

## Key use cases

Invitation/handshake:

- `StartGroupMembershipUseCase`
- `ReceiveIncomingGroupMembershipUseCase`
- `InspectIncomingGroupMembershipUseCase`
- `GetMembershipHandshakeUseCase`
- `AcceptGroupMembershipUseCase`
- `DeclineGroupMembershipUseCase`
- `ClearMembershipHandshakeUseCase`

Welcome/activation:

- `AuthorizeIncomingGroupWelcomeUseCase`
- `OpenIncomingGroupWelcomeUseCase`
- `PersistIncomingGroupWelcomeUseCase`
- `CompleteIncomingGroupWelcomeUseCase`
- `SendGroupReadyAcknowledgementUseCase`
- `ReceiveGroupReadyAcknowledgementUseCase`
- `AuthorizeIncomingGroupActivationUseCase`
- `ApplyIncomingGroupActivationUseCase`
- `ReceiveGroupActivationAcknowledgementUseCase`
- `ConfirmGroupMembershipIdentityUseCase`

Administration:

- `ObserveGroupAdministrationUseCase`
- `PromoteGroupMemberUseCase`
- `RemoveGroupMemberUseCase`
- `TransferGroupAdminAndLeaveUseCase`
- `LeaveGroupUseCase`
- `GetGroupLeaveRequirementUseCase`
- `DeleteGroupMembershipUseCase`
- `MarkMembershipRemovedUseCase`

Message/metadata authorization:

- `GetGroupMessageMembershipAccessUseCase`
- `GetGroupTransportRoutingMembersUseCase`
- `ResolveGroupTransportEncryptionPublicKeyUseCase`
- `AuthorizeGroupMetadataUseCase`
- `GetGroupPinSenderSigningKeyUseCase`
- `GetGroupCurrentEpochUseCase`

## Pending group packets

Membership never queues into messaging's outbox itself. Every packet it signs (handshakes, acknowledgements,
welcomes, leave requests, removals, phone number changes, deletions) is saved in `pending_group_packets` by
`PendingGroupPacketLocalDataSource`, in the same step (for a key rotation: the same database transaction) as the
state change it belongs to. `PendingGroupPacketForwarder` in `:feature:conversationorchestration:membership`
moves each one into the outbox and deletes it afterwards; a stop in between only queues it again, which the outbox
ignores because the packet ID is already there.

Membership does not know packets. Every group message it sends is its own `OutgoingGroupMessage`: the handshake
(`GroupInvite`, `GroupInviteReceipt`, `GroupJoinRequest`, `GroupInviteDecline`), the epoch (`GroupWelcome`,
`GroupMemberActivation`, `GroupMemberActivationAcknowledgement`, `GroupReadyAcknowledgement`) and the lifecycle
(`GroupLeaveRequest`, `GroupMemberRemoval`, `GroupMemberPhoneNumberChange`, `GroupConversationDeletion`). It is saved
in the row's `message` column and signed with `GroupMembershipPayloadMapper`, which also builds the associated data
and signature payload of encrypted group messages (`EncryptedGroupMessage`). The forwarder turns each message into its
packet; incoming packets are turned into the same models in `:feature:conversationorchestration:incoming` before
Membership sees them. `encodedPacket` is only read for rows saved by an older version.

## Membership result stream

`ObserveMembershipResultsUseCase` exposes durable domain results. `MembershipResultObserver` in `:feature:conversationorchestration:membership` consumes them and runs `HandleMembershipResultWorkflow` (for `ACTIVE`: `ResolveMemberName -> LoadEpoch -> AddParticipant -> FlushQueuedMessages`). This replaces cross-feature repository calls/coordinators.

## Incoming invitations

`ReceiveGroupInviteWorkflow` stages the group conversation before the invitation is accepted, and the offer's signature proves only the inviter's keys, not that the group ID is theirs. `CheckGroupInvitationTargetUseCase` (`GroupInvitationTargetPolicy`, with `InspectGroupInvitationTargetUseCase`) therefore rejects the offer, so its envelope is dropped, when the group ID names a non-group conversation, a group the local user is a live member, admin or owner of, or a group with a pending invitation from another inviter. A new invitation from the same inviter still re-stages the pending one, and an invitation after leaving or removal (no live security state) still starts a new membership.

## Removing and promoting members

Membership commits the epoch rotation, the removal packet and the REMOVED status in one step; `RemoveGroupMemberWorkflow` projects the participant change and refreshes the verification afterwards. Its `FindRemovalProgress` step (`FindGroupMemberRemovalProgressUseCase`, `FindCommittedGroupMemberRemovalUseCase`, `GroupMemberRemovalProgress`) lets a retry after a crash or a failed later step continue: a committed removal still shown as participant is projected, an already projected one only refreshes the verification. A promotion is already safe to repeat: Membership returns the promotion of a member who is an admin already without rotating again.

## Group state and the epoch

Publishing title, description, avatar, pin and unpin, closing expenses and the replay of the current metadata to a new member run under the same `group-administration` lock as the membership changes, so they are signed for the epoch and recipients current when they are queued.

A title, description, avatar, pin or unpin is saved locally first, marked as not yet published, so the admin sees it at once even while a membership change holds the lock. Only the publish step (`PublishGroupTitle`, `PublishGroupDescription`, `PublishGroupAvatar`, `PublishGroupPin`) waits for the lock; it queues the packets with the current epoch and then marks the state published, but only while it is still the stored version. If the publish fails or the app stops before it, the state stays unpublished: the same change again is not skipped as "unchanged", and `UnpublishedGroupStateRunner` (startup task "publish unpublished group state") publishes it after the next start. A newer state from another admin replaces an unpublished local one and counts as published, so it is never overwritten or published again (last-writer-wins, `GroupStateVersionPolicy`). Every save, local or received, is a compare-and-set on the version it checked, so a received older state cannot overwrite a local change saved at the same moment, and vice versa. Closing expenses still queues its packets before saving. See [Locking](../architecture/conversation-orchestration.md#locking).

## Admin leave

`GetGroupLeaveRequirementUseCase` decides whether a normal leave is possible or whether the last/required admin must transfer responsibility first. `TransferGroupAdminAndLeaveUseCase` performs the explicit transfer+leave path; Chats triggers it with `GroupAdministrationCommand.TransferAdminAndLeave` (`TransferGroupAdminAndLeaveWorkflow`).

## Security epoch

`GroupSecurityRepositoryImpl` and the epoch datasources own current Group encryption state. Group message sending (`SendGroupMessageWorkflow`) asks Membership for the currently authorized recipients/encryption keys instead of embedding membership ownership inside Chats.

- **Rotation and welcomes commit together.** `GroupEpochSecurityDataSource.rotateOwnedGroup` stores the new epoch and queues its welcomes in one database transaction (`DatabaseTransactionRunner`), so no member is left without the new key after a crash or a failed enqueue.
- **Welcomes install one epoch at a time.** A welcome that skips an epoch waits (`GroupPacketEpochPolicy`) until the welcome before it is installed, the same way early group messages wait for their epoch.
- **The previous epoch stays readable.** The previous epoch's key is kept, and a message of that epoch is accepted from a sender who is still a member of the current epoch. A removed member cannot use the old key.
- **No key outlives the membership.** Leaving or deleting a group deletes its keys from `GroupKeyLocalDataSource`. An admin who leaves generates the epoch it leaves with, so the first admin named in that welcome rotates once more right away (`RotateGroupKeyAfterAdminLeftUseCase`).
- **Two admins at the same moment.** If two admins change the group at once, both sign their own version of the next epoch. Every device keeps the version signed with the lower signing key (`ConcurrentGroupEpochPolicy`); `group_security_states.epochSignerSigningPublicKey` records who signed the installed epoch. The losing version is refused and dropped; a device on it switches to the winning one, which is checked against the epoch both started from. The losing change is not applied again: its admin sees "Your change could not be applied because another admin changed the group at the same time" in the chat (`LOCAL_GROUP_CHANGE_DROPPED`) and can repeat it. Messages encrypted with the losing key in that moment cannot be read by members on the winning key.
