# Chats

`:feature:chats` owns Direct and Group conversation presentation and read-only data access (read repositories, observe use cases). Every write is submitted as a `ConversationCommand` through `ConversationOrchestrator` (`orchestrator.awaitResult(command)`) and executed by a workflow in `:feature:conversationorchestration:*`; see [Conversation orchestration](../architecture/conversation-orchestration.md). Shared message content is represented by the `:core:base` `MessagePart` hierarchy; encrypted blob transport/storage is delegated to `:feature:attachments`.

## Shared message content

Current user-message parts are `Text`, `Image`, `Video`, `File`, `Voice`, `Location`, `Contact` and `Poll`. Direct and Group messages consume the same shared types, but business rules remain separate.

## Direct

`DirectConversationViewModel` and `DirectConversationActionsController` present one-to-one chats and submit `DirectConversationCommand`s. The Direct workflows in `:feature:conversationorchestration:message` (backed by `DirectMessageRepositoryImpl`) own one-to-one write semantics. Edit/delete/reaction are sent through `OperationMessage`. Incoming operations run through `ApplyRemoteMessageOperationWorkflow`, which validates sender/conversation ownership and rejects `PollVote` / `PollClose` because polls are group-only.

Read side: `ObserveDirectChatContextUseCase`, `ObserveDirectConversationUseCase`, `ObserveConversationQueueAvailabilityUseCase`. Write workflows: `SendDirectMessageWorkflow` (send or queue until authorized), `DeliverDirectMessageWorkflow`, `RetryDirectMessageWorkflow`, `EditDirectMessageWorkflow`, `DeleteDirectMessageWorkflow`, `ToggleDirectReactionWorkflow` and `MarkDirectConversationReadWorkflow`.

## Group

`GroupConversationViewModel` and its controllers (`GroupConversationActionsController`, `GroupPollController`, `GroupPinController`) present group chats and submit `GroupMessageCommand`s / `GroupAdministrationCommand`s. The Group workflows in `:feature:conversationorchestration:message` (backed by `GroupMessageRepositoryImpl`) own group write semantics; incoming group packets run through `ReceiveGroupMessageWorkflow` and the other `ReceiveGroup*` workflows. Membership/security comes from `:feature:membership`.

Read side: `ObserveGroupChatContextUseCase`, `ObserveGroupConversationUseCase`, `ObserveGroupDetailsContextUseCase`. Write workflows: `SendGroupMessageWorkflow`, `RetryGroupMessageWorkflow`, `EditGroupMessageWorkflow`, `DeleteGroupMessageWorkflow`, `ToggleGroupReactionWorkflow`, `VoteGroupPollWorkflow`, `CloseGroupPollWorkflow`, `PinGroupMessageWorkflow`, `UnpinGroupMessageWorkflow`, `MarkGroupConversationReadWorkflow` and `SendGroupIndicatorWorkflow`.

## General operations

```text
OperationMessage
└── MessageOperation
    ├── Edit(messageId, text, editedAt)
    ├── Delete(messageId, deletedAt)
    ├── Reaction(messageId, emoji, removed)
    ├── PollVote(messageId, pollId, selectedOptionIds)
    └── PollClose(messageId, pollId, closedAt)
```

Operations mutate an existing message; they are not user-message content and do not need their own domain message ID beyond the packet/envelope transport ID.

## Poll sending

`CreatePollViewModel` (opened for one group, `AppRoute.CreatePoll(groupId)`, and keeping the group's [poll draft](polls.md#poll-drafts)) publishes a finished `Poll` through `PollComposerRepository`. `GroupPollController` collects `ObserveFinishedPollUseCase`, sends the poll through the normal attachment-only group send path (`GroupMessageCommand.SendMessage`), cleans temporary media after success and calls `ClearFinishedPollUseCase`.

Voting and manual closing are group operations. Expiry is evaluated by `PollPolicy.isClosedAt(now)` and does not create a background close operation.

## Pinned messages

One current group pin is synchronized by `PinGroupMessageWorkflow` / `UnpinGroupMessageWorkflow` (outgoing) and `ReceiveGroupPinWorkflow` (incoming); Chats reads it through `GroupPinReadRepository`. `GroupPinnedMessage` shows the pin bar and the pin sheet (`PinnedMessageSheet`), which renders every part directly, polls interactive. Detached pinned images reuse the generic attachment/blob loading path.

## Drafts

What is typed in a chat and not sent is kept as the chat's draft, in the database, and survives closing the chat and the app. `ConversationComposerController` opens it with the chat (`GetConversationDraftUseCase`), saves it about a second after the last change and at once when the app goes to the background (`ON_STOP`) or the chat is closed (`SaveConversationDraftUseCase`); saves run one after the other in the application scope, so leaving the chat does not cut the last one off.

- **Content:** the text, the message replied to and the attachments. A reply alone is no draft; an empty composer removes the draft.
- **Attachments:** a picked picture, video or file is copied into Sparrow's private storage when it is attached (`MediaSelectionFileRepository`), so deleting the original in the gallery or Downloads changes nothing. The draft keeps these copies (`ConversationDraftMediaEntity`). Only if a copy is gone too (app storage cleared) is that attachment left out, for good, and the chat says how many were left out; a missing preview only drops the preview.
- **Sending** empties the composer and removes the draft at once, so a crash right after sending cannot bring it back.
- **Editing** a message saves the draft and parks it; it comes back when the edit is saved or cancelled. While editing, the draft is not overwritten.
- **Chats list:** a chat with a draft shows "Draft:" with what is attached ("File", "3 attachments") and the text instead of the last message (`ConversationOverviewDraft`); the chat keeps its place and time. A group with only a poll draft shows "Draft: Poll · question" ([Poll drafts](polls.md#poll-drafts)).
- **Deleting or leaving** a chat removes its drafts, the poll draft included, and the copies (`DeleteConversationDraftUseCase`). The draft is discarded before the chat screen behind closes, and that screen cannot save it again until the chat is opened again.
- **Clean-up:** once per app start `DeleteUnusedComposerMediaStartupTask` removes drafts of conversations that are gone and the attachment copies nothing uses any more that are older than a week (left after the app was closed while picking or sending). Copies a draft uses always stay.

## History/forwarding

Forwarding is the `ForwardMessage` command (target: Direct conversation, group conversation or contact), executed by `ForwardMessageWorkflow`, which reuses the Direct/Group send workflows. History pagination (`LoadOlderMessagesUseCase`) is a separate read path, independent from transport delivery.

See [Chats architecture](../architecture/chats.md), [Polls](polls.md), [Pinned messages](pinned-messages.md) and [Group membership](group-membership.md).
