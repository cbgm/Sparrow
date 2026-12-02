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
  The red snackbar stays until the user dismisses it; the same text is not shown again for a minute after that.
- In a ViewModel, `userFacingError(tag, failure, Res.string.…)` logs the failure for developers and returns the
  translated sentence for the screen. Conversations use `ConversationErrors.report(Res.string.…, failure)`.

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
