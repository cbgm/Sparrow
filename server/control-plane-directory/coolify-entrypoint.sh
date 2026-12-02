#!/bin/sh
# Entrypoint of the Directory and the phone verifier on Coolify (Dockerfile.coolify). The installer does not use it.
#
# The Directory signing key never leaves the directory container. The phone verifier publishes only its two
# PUBLIC keys in the shared phone-public volume; the directory container certifies them there.
set -eu

ROLE="${1:-directory}"
[ "$#" -gt 0 ] && shift

PUBLIC="/phone-public"
PHONE_KEYS="$PUBLIC/keys.json"
PHONE_CERTIFICATE="$PUBLIC/certificate.json"

certify_phone_keys() {
    # Certifies the verifier's public keys whenever they are new or changed.
    while :; do
        if [ -s "$PHONE_KEYS" ] && { [ ! -s "$PHONE_CERTIFICATE" ] || [ "$PHONE_KEYS" -nt "$PHONE_CERTIFICATE" ]; }; then
            if python -u /app/directory_service.py certify-phone-keys --key-file /state/signing.pem \
                --phone-keys "$(cat "$PHONE_KEYS")" | grep '^{' | tail -n 1 > "$PHONE_CERTIFICATE.pending" \
                && [ -s "$PHONE_CERTIFICATE.pending" ]; then
                chmod 0644 "$PHONE_CERTIFICATE.pending"
                mv -f "$PHONE_CERTIFICATE.pending" "$PHONE_CERTIFICATE"
                echo "Sparrow Directory: certified the phone verification keys."
            else
                rm -f "$PHONE_CERTIFICATE.pending"
                echo "Sparrow Directory: could not certify the phone verification keys; trying again." >&2
            fi
        fi
        sleep 5
    done
}

valid_firebase_file() {
    [ -f "$1" ] && [ -s "$1" ] && python - "$1" <<'PY'
import json
import sys
from pathlib import Path

try:
    value = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
except (OSError, ValueError):
    raise SystemExit(1)
fields = ("project_id", "private_key", "client_email")
valid = isinstance(value, dict) and value.get("type") == "service_account" and all(
    isinstance(value.get(name), str) and value.get(name) for name in fields)
raise SystemExit(0 if valid else 1)
PY
}

case "$ROLE" in
directory)
    if [ ! -s /state/signing.pem ]; then
        echo "Sparrow Directory: creating the signing key."
        python -u /app/directory_service.py init-key --key-file /state/signing.pem
    fi
    if [ -z "${SPARROW_DIRECTORY_ADMIN_TOKEN:-}" ]; then
        if [ ! -s /state/admin-token ]; then
            (umask 077 && python -c 'import secrets; print(secrets.token_urlsafe(48))' > /state/admin-token)
        fi
        SPARROW_DIRECTORY_ADMIN_TOKEN="$(cat /state/admin-token)"
        export SPARROW_DIRECTORY_ADMIN_TOKEN
    fi
    echo "Sparrow Directory public key (CONTROL_PLANE_DIRECTORY_PUBLIC_KEY):"
    python -u /app/directory_service.py show-public-key --key-file /state/signing.pem
    certify_phone_keys &
    exec python -u /app/directory_service.py serve --key-file /state/signing.pem \
        --database /state/directory.sqlite --public-host 0.0.0.0 "$@"
    ;;
phone-verifier)
    rm -f /tmp/phone-verification-off
    if [ "${PHONE_VERIFICATION_REQUIRED:-true}" = "false" ]; then
        unset FIREBASE_ADMIN_JSON
        echo "Sparrow phone verification: off (PHONE_VERIFICATION_REQUIRED=false)."
        touch /tmp/phone-verification-off
        exec sleep infinity
    fi
    # The JSON comes from the variable FIREBASE_ADMIN_JSON and lives only in this container's memory (/tmp).
    FIREBASE_FILE="/tmp/firebase-admin.json"
    (umask 077 && printf '%s' "${FIREBASE_ADMIN_JSON:-}" > "$FIREBASE_FILE")
    unset FIREBASE_ADMIN_JSON
    if ! valid_firebase_file "$FIREBASE_FILE"; then
        rm -f "$FIREBASE_FILE"
        echo "Sparrow phone verification: required, but FIREBASE_ADMIN_JSON is empty or not a Firebase Admin" \
            "service account JSON. Set it, or set PHONE_VERIFICATION_REQUIRED=false." >&2
        exit 1
    fi
    python -u /app/phone_verifier.py init-keys --state /phone | grep '^{' | tail -n 1 > "$PHONE_KEYS.pending"
    if ! cmp -s "$PHONE_KEYS.pending" "$PHONE_KEYS"; then
        mv -f "$PHONE_KEYS.pending" "$PHONE_KEYS"
    else
        rm -f "$PHONE_KEYS.pending"
    fi
    until [ -s "$PHONE_CERTIFICATE" ] && [ "$PHONE_CERTIFICATE" -nt "$PHONE_KEYS" ]; do
        echo "Sparrow phone verification: waiting for the Directory to certify its keys."
        sleep 3
    done
    exec python -u /app/phone_verifier.py serve --state /phone --certificate "$PHONE_CERTIFICATE" \
        --firebase-admin-file "$FIREBASE_FILE" --host 0.0.0.0 "$@"
    ;;
*)
    echo "Unknown role: $ROLE (directory or phone-verifier)" >&2
    exit 1
    ;;
esac
