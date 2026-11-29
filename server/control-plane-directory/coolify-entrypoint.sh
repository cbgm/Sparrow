#!/bin/sh
set -eu

# Generate the persistent Ed25519 signing key once, before starting the API.
KEY_FILE="${DIRECTORY_SIGNING_KEY_FILE:-/state/signing.pem}"
if [ ! -s "$KEY_FILE" ]; then
  echo "Sparrow Directory: initializing signing key at $KEY_FILE"
  if ! python -u /app/directory_service.py init-key --key-file "$KEY_FILE"; then
    # Tolerate another first-start process creating the key concurrently.
    [ -s "$KEY_FILE" ] || exit 1
  fi
fi

# Generate and persist an administrator token when one was not supplied.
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
