# Logging and diagnostics

## Client

Use the project's logging abstraction instead of scattered `println`. For network failures, the most useful path is usually:

1. Developer Settings network diagnostics;
2. selected/current node and cooldown state;
3. Control Plane status;
4. Android logcat around `HomeNodeConnection`, `CircuitRunner` and the mailbox classes;
5. corresponding node `/index` and Docker logs.

### What the user sees

The user never reads an exception message, a class name or a log tag.

- `SparrowLog.error` / `logger.error`: Logcat and the developer error log (Settings → Developer) only.
- `SparrowLog.showError(text)`: the only way an error reaches the user, always a translated string resource (EN and DE).
  It stays until the user dismisses it; the same text is not shown again for a minute after that.
- `SparrowLog.hint(text)`: information that is not an error ("Settings reset…", "Back online"); it goes away by itself.
- `SparrowLog.confirm(text)`: a one-word confirmation such as "Copied", shown for one second.
- In a ViewModel, `BaseViewModel.showError`, `showHint` and `showConfirmation` take the string resource. The text is
  read in `SparrowLog`'s own scope, so a message sent right before the screen closes still shows. A copy in Compose calls
  the screen's `onTextCopied`, which the route wires to `viewModel.showConfirmation(Res.string.common_copied)`; Compose
  code never calls `SparrowLog` itself.
- `userFacingError(tag, failure, Res.string.…)` logs the failure for developers and returns the translated sentence for
  the screen. Conversations use `ConversationErrors.report(Res.string.…, failure)`.

`GlobalFeedback.kt` (`:navigation`) shows all three for the whole app. Errors and hints use one bar along the bottom
edge: full width, the top edge curving up, a line along the curve, and the Sparrow mark flying in with two speed lines.
It is the theme's inverse surface (dark in the light theme, light in the dark theme); the line and the sparrow are the
inverse primary colour for a hint and `inverseError` for an error, which also has a close button. A confirmation is a
small pill of the same colours above the navigation bar. App-wide hints that no screen owns (offline, back online, a
number to verify on a new network) come from `MainViewModel`.

### Expected failures are not errors

A failure the app expects and retries by itself is logged at info level, without a stack trace, and never reaches the
developer error log. Examples from the mailbox sync (`MailboxPendingSynchronizer`):

- waiting for a circuit through enough hops (`isWaitingForRoute()`): "not read: waiting for a circuit through enough hops";
- a mailbox node that is down, answers 502/503/504, or that the session node at the end of the circuit cannot reach
  (`CircuitMailboxUnreachableException`); `markingNodeUnavailable()` turns these into `MailboxNodeUnavailableException`:
  "Mailbox node of contact … is unavailable; retried on the next sync".

Right after start such a line can appear once, while the session node does not reach a mailbox node yet; the next sync
reads the mailbox. Only other failures are warnings or errors. The gateway logs the server side of the same case
("Session request to … failed", see [Docker & Troubleshooting](../server/operations.md)).

### Chat-open trace (temporary)

`ChatOpenTrace` (`:core:util`) measures how long opening a chat takes. `OverviewViewModel` starts it at 0 when a chat is
tapped (`begin("direct" | "group")`), steps log `event(stage)`, and `MessageList` ends it when the first message is laid
out (`end`). After 6 seconds (a chat without messages) it stops on its own, so sending or receiving in an open chat
logs nothing. Lines look like `[group +184ms] first message item laid out …` under the tag `ChatOpenTrace`. It uses
monotonic time only and logs no conversation, contact or message identifiers. It is a diagnostic and will be removed
once chat opening is fast enough.

## Server

Server modules use the shared `server:observability` facilities for request IDs, health/readiness and metrics/logging integration.

Useful commands:

```bash
docker compose ps
docker compose logs -f
docker compose logs --since=5m gateway federation mailbox
```

Start troubleshooting from `/index` on the Control Plane or Community Node so you do not need to remember endpoint paths.

## Secrets

Never log private keys, Firebase Admin credentials, release signing passwords, full bearer/internal tokens, mailbox capabilities or production database passwords.
