#!/usr/bin/env python3
"""Signs this Control Plane's vouches for other Control Planes and publishes them with its own identity.

A vouch says: "the Control Plane at this HTTPS address with this public key is trustworthy", signed with this
Control Plane's EXISTING root identity. Apps add a Control Plane that is not in the Directory's signed list once two
Control Planes they already trust vouch for it, so the network can recover while the Directory is unreachable.

The operator lists the Control Planes to vouch for in CONTROL_PLANE_VOUCHES, one per line (or comma-separated):

    https://control-b.example.com=MCowBQYDK2VwAyEA...

Every run writes two public files into the output folder, served by Caddy:

- control-plane-vouches.json: the signed vouches (GET /v1/control-plane-vouches);
- control-plane-identity.json: this Control Plane's address and key, to give to other operators
  (GET /v1/control-plane-identity).

Vouches can also be changed without a redeployment, in a terminal of the running signer container:

    vouch add https://control-b.example.com=MCowBQYDK2VwAyEA...
    vouch remove https://control-b.example.com
    vouch list

The change is signed and published at once; this list is kept in the output volume (vouch-list.txt, never served).

Vouches are valid for 30 days; with --every the signer renews them, so a removed entry stops vouching within 30 days.
This container needs no network: it only reads the identity and writes files.
"""
from __future__ import annotations

import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import sys
import tempfile
import time

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PublicKey

from control_plane_directory_client import DirectoryError
from control_plane_directory_registration import _canonical, _encode, load_existing_identity

VOUCH_PROTOCOL = "sparrow-control-plane-vouch-v1"
VOUCHES_PROTOCOL = "sparrow-control-plane-vouches-v1"
IDENTITY_PROTOCOL = "sparrow-control-plane-identity-v1"
VOUCH_DOMAIN = (VOUCH_PROTOCOL + "\n").encode("ascii")
VALIDITY_MS = 30 * 24 * 60 * 60 * 1000
MAX_VOUCHES = 32
HOST_LABEL = re.compile(r"[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\Z")


class VouchError(ValueError):
    pass


def canonical_origin(value: str) -> str:
    """The same HTTPS origin rule as the Directory and the app: lowercase DNS name, no port, path or IP address."""
    origin = value.strip().rstrip("/")
    if not origin.startswith("https://") or len(origin) > 253:
        raise VouchError(f"Not an HTTPS address: {value.strip()}")
    host = origin[len("https://"):]
    labels = host.split(".")
    if (host != host.lower() or len(labels) < 2 or all(label.isdigit() for label in labels)
            or host == "localhost" or host.endswith((".local", ".internal"))
            or not all(HOST_LABEL.match(label) for label in labels)):
        raise VouchError(f"Not a public HTTPS address without port or path: {value.strip()}")
    return origin


def decode_public_key(value: str) -> bytes:
    """Unpadded base64url of the X.509 DER Ed25519 key, as the Directory publishes it."""
    text = value.strip()
    if not text or not re.fullmatch(r"[A-Za-z0-9_-]{40,100}", text):
        raise VouchError("The key must be unpadded base64url")
    der = base64.urlsafe_b64decode(text + "=" * (-len(text) % 4))
    if _encode(der) != text:
        raise VouchError("The key is not canonical base64url")
    try:
        key = serialization.load_der_public_key(der)
    except ValueError as exc:
        raise VouchError("The key is not a DER public key") from exc
    if not isinstance(key, Ed25519PublicKey):
        raise VouchError("The key is not an Ed25519 key")
    return der


def parse_vouches(text: str) -> list[tuple[str, str]]:
    """Entries 'https://host=key', separated by new lines, commas or semicolons; empty entries are ignored."""
    entries = []
    for raw in re.split(r"[,;\n]+", text or ""):
        entry = raw.strip()
        if not entry:
            continue
        origin, separator, key = entry.partition("=")
        if not separator:
            raise VouchError(f"Expected https://address=key: {entry[:80]}")
        entries.append((canonical_origin(origin), _encode(decode_public_key(key))))
    if len(entries) > MAX_VOUCHES:
        raise VouchError(f"At most {MAX_VOUCHES} Control Planes can be vouched for")
    if len({origin for origin, _ in entries}) != len(entries):
        raise VouchError("A Control Plane address is listed twice")
    return entries


def sign_vouches(private_key, own_id: str, own_key: str, entries: list[tuple[str, str]], now_ms: int) -> dict:
    vouches = []
    for origin, key in entries:
        if key == own_key:
            raise VouchError("A Control Plane cannot vouch for itself")
        der = decode_public_key(key)
        payload = {
            "issuedAtEpochMilliseconds": now_ms,
            "protocol": VOUCH_PROTOCOL,
            "subjectBaseUrl": origin,
            "subjectControlPlaneId": hashlib.sha256(der).hexdigest(),
            "subjectPublicKey": key,
            "validUntilEpochMilliseconds": now_ms + VALIDITY_MS,
            "voucherControlPlaneId": own_id,
        }
        signature = private_key.sign(VOUCH_DOMAIN + _canonical(payload))
        vouches.append({"payload": payload, "signature": _encode(signature)})
    return {"protocol": VOUCHES_PROTOCOL, "vouches": vouches}


def write_atomically(path: Path, value: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    handle, temporary = tempfile.mkstemp(dir=path.parent, prefix=".tmp-", suffix=".json")
    with os.fdopen(handle, "wb") as output:
        output.write(_canonical(value))
    os.chmod(temporary, 0o644)
    os.replace(temporary, path)


LIST_FILE = "vouch-list.txt"


def read_list(output: Path) -> str:
    path = output / LIST_FILE
    return path.read_text(encoding="utf-8") if path.is_file() else ""


def write_list(output: Path, entries: list[tuple[str, str]]) -> None:
    output.mkdir(parents=True, exist_ok=True)
    handle, temporary = tempfile.mkstemp(dir=output, prefix=".tmp-", suffix=".txt")
    with os.fdopen(handle, "w", encoding="utf-8") as stream:
        stream.write("".join(f"{origin}={key}\n" for origin, key in entries))
    os.replace(temporary, output / LIST_FILE)


def merged(env_text: str, list_text: str) -> list[tuple[str, str]]:
    """CONTROL_PLANE_VOUCHES and the list kept by `vouch add` together; an address in both counts once."""
    entries = {}
    for origin, key in parse_vouches(env_text) + parse_vouches(list_text):
        if entries.setdefault(origin, key) != key:
            raise VouchError(f"{origin} is listed with two different keys")
    return list(entries.items())


def publish(identity_file: Path, output: Path, own_url: str, entries: list[tuple[str, str]]) -> int:
    private_key, own_key, own_id = load_existing_identity(identity_file)
    if len(entries) > MAX_VOUCHES:
        raise VouchError(f"At most {MAX_VOUCHES} Control Planes can be vouched for")
    document = sign_vouches(private_key, own_id, own_key, entries, int(time.time() * 1000))
    write_atomically(output / "control-plane-vouches.json", document)
    identity = {"protocol": IDENTITY_PROTOCOL, "controlPlaneId": own_id, "publicKey": own_key}
    if own_url:
        identity["baseUrl"] = canonical_origin(own_url)
    write_atomically(output / "control-plane-identity.json", identity)
    print(f"This Control Plane: {identity.get('baseUrl', '(address unknown)')} key {own_key} "
          f"(ID begins with {own_id[:16]})", flush=True)
    for origin, _ in entries:
        print(f"Vouching for {origin} until renewed or removed", flush=True)
    if not entries:
        print("Vouching for no other Control Plane", flush=True)
    return len(entries)


def change_list(output: Path, action: str, entry: str) -> list[tuple[str, str]]:
    """`vouch add https://address=key` / `vouch remove https://address` edit the list kept in the output volume."""
    current = parse_vouches(read_list(output))
    if action == "add":
        if not entry:
            raise VouchError("Usage: vouch add https://address=key")
        added = parse_vouches(entry)
        current = [item for item in current if item[0] not in {origin for origin, _ in added}] + added
    elif action == "remove":
        if not entry:
            raise VouchError("Usage: vouch remove https://address")
        origin = canonical_origin(entry.partition("=")[0])
        if origin not in {item[0] for item in current}:
            raise VouchError(f"Not in the list kept by vouch add: {origin}")
        current = [item for item in current if item[0] != origin]
    write_list(output, current)
    return current


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Signs and publishes this Control Plane's vouches. In the running container: "
                    "vouch add https://address=key | vouch remove https://address | vouch list")
    parser.add_argument("action", nargs="?", choices=["run", "add", "remove", "list"], default="run")
    parser.add_argument("entry", nargs="?", default="")
    parser.add_argument("--identity-file", type=Path, default=Path("/run/control-plane/registry.identity"))
    parser.add_argument("--output", type=Path, default=Path("/vouches"))
    parser.add_argument("--every", type=int, default=0, help="run: renew every N seconds; 0 = once")
    args = parser.parse_args()
    own_url = os.environ.get("SPARROW_REGISTRATION_PLANE_URL", "")
    env_text = os.environ.get("CONTROL_PLANE_VOUCHES", "")
    try:
        if args.action in ("add", "remove"):
            change_list(args.output, args.action, args.entry)
        if args.action != "run":
            entries = merged(env_text, read_list(args.output))
            if args.action == "list":
                for origin, key in entries:
                    print(f"{origin}={key}")
                return 0
            # A change is signed and published at once; no restart or redeployment is needed.
            publish(args.identity_file, args.output, own_url, entries)
            return 0
    except (VouchError, DirectoryError, OSError) as error:
        print(f"Sparrow vouches: {error}", file=sys.stderr, flush=True)
        return 1
    while True:
        try:
            publish(args.identity_file, args.output, own_url, merged(env_text, read_list(args.output)))
        except (VouchError, DirectoryError, OSError) as error:
            print(f"Sparrow vouches: {error}", file=sys.stderr, flush=True)
            if not args.every:
                return 1
        if not args.every:
            return 0
        time.sleep(args.every)


if __name__ == "__main__":
    sys.exit(main())
