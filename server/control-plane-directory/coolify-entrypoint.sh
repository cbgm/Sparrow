#!/bin/sh
set -eu

ROLE="${SPARROW_SERVICE_ROLE:-directory}"

if [ "$ROLE" = "phone-verifier" ]; then
  PHONE_STATE="${PHONE_VERIFIER_STATE_PATH:-/phone}"
  DIRECTORY_KEY="${PHONE_DIRECTORY_SIGNING_KEY_FILE:-/directory-state/signing.pem}"
  FIREBASE_FILE="${FIREBASE_ADMIN_FILE_PATH:-/run/firebase-admin.json}"
  CERT_FILE="${PHONE_KEYS_CERTIFICATE_PATH:-/phone/phone-key-certificate.json}"

  mkdir -p "$PHONE_STATE"

  # Wait for the operator to add the Firebase service-account file in Coolify.
  # The verifier remains in a restart-safe waiting state until valid credentials exist.
  while :; do
    if [ -s "$FIREBASE_FILE" ] && python - "$FIREBASE_FILE" <<'PY'
import json, sys
from pathlib import Path
try:
    value = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
    valid = (isinstance(value, dict)
             and value.get("type") == "service_account"
             and isinstance(value.get("project_id"), str)
             and isinstance(value.get("private_key"), str)
             and isinstance(value.get("client_email"), str))
except Exception:
    valid = False
raise SystemExit(0 if valid else 1)
PY
    then
      break
    fi
    echo "Sparrow phone verifier: waiting for a valid Firebase service-account JSON file at $FIREBASE_FILE (add it in Coolify File Mounts)."
    sleep 15
  done

  # The Directory must have initialized its persistent signing key first.
  while [ ! -s "$DIRECTORY_KEY" ]; do
    echo "Sparrow phone verifier: waiting for Directory signing key at $DIRECTORY_KEY."
    sleep 3
  done

  # Generate verifier keys only once in the persistent phone volume.
  python -u /app/phone_verifier.py init-keys --state "$PHONE_STATE"
  PHONE_KEYS="$(python -u /app/phone_verifier.py show-public-keys --state "$PHONE_STATE")"

  # Reissue the public certificate on each start. The private phone keys and
  # Directory signing key remain unchanged; only the certificate is refreshed.
  CERT_TMP="${CERT_FILE}.tmp"
  python -u /app/directory_service.py certify-phone-keys \
    --key-file "$DIRECTORY_KEY" \
    --phone-keys "$PHONE_KEYS" > "$CERT_TMP"
  chmod 0644 "$CERT_TMP"
  mv -f "$CERT_TMP" "$CERT_FILE"

  exec python -u /app/phone_verifier.py "$@" \
    --state "$PHONE_STATE" \
    --certificate "$CERT_FILE" \
    --firebase-admin-file "$FIREBASE_FILE"
fi

if [ "$ROLE" != "directory" ]; then
  echo "Unknown SPARROW_SERVICE_ROLE: $ROLE" >&2
  exit 1
fi

# Initialize the persistent Directory signing key on first deployment only.
KEY_FILE="${DIRECTORY_SIGNING_KEY_FILE:-/state/signing.pem}"
if [ ! -s "$KEY_FILE" ]; then
  echo "Sparrow Directory: initializing signing key at $KEY_FILE"
  if ! python -u /app/directory_service.py init-key --key-file "$KEY_FILE"; then
    [ -s "$KEY_FILE" ] || exit 1
  fi
fi

# Generate and persist an administrator token if the operator did not supply one.
if [ -z "${SPARROW_DIRECTORY_ADMIN_TOKEN:-}" ]; then
  TOKEN_FILE="${DIRECTORY_ADMIN_TOKEN_FILE:-/state/admin-token}"
  if [ ! -s "$TOKEN_FILE" ]; then
    umask 077
    python -c 'import secrets; print(secrets.token_urlsafe(48))' > "$TOKEN_FILE.tmp"
    mv "$TOKEN_FILE.tmp" "$TOKEN_FILE"
    echo "Sparrow Directory generated its admin token in persistent state."
  fi
  SPARROW_DIRECTORY_ADMIN_TOKEN="$(cat "$TOKEN_FILE")"
  export SPARROW_DIRECTORY_ADMIN_TOKEN
fi

exec python -u /app/directory_service.py "$@"
