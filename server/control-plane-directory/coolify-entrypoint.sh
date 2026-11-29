#!/bin/sh
set -eu

# Coolify-ready default: generate and persist an administrator token on first start.
# It is only accepted by the loopback-only admin listener.
if [ -z "${SPARROW_DIRECTORY_ADMIN_TOKEN:-}" ]; then
  TOKEN_FILE="${DIRECTORY_ADMIN_TOKEN_FILE:-/state/admin-token}"
  if [ ! -s "$TOKEN_FILE" ]; then
    umask 077
    python -c 'import secrets; print(secrets.token_urlsafe(48))' > "$TOKEN_FILE.tmp"
    mv "$TOKEN_FILE.tmp" "$TOKEN_FILE"
    echo "Sparrow Directory generated its admin token. Retrieve it from the persistent file: $TOKEN_FILE (inside the container)."
  fi
  SPARROW_DIRECTORY_ADMIN_TOKEN="$(cat "$TOKEN_FILE")"
  export SPARROW_DIRECTORY_ADMIN_TOKEN
fi
exec python -u /app/directory_service.py "$@"
