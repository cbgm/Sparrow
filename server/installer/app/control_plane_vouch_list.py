#!/usr/bin/env python3
"""Saves the Control Planes this one vouches for, runs the given command, then starts the vouch signer.

Usage: control_plane_vouch_list.py --vouches="https://control-b.example.com=MCowBQYDK2VwAyEA..." [--then COMMAND ...]

Entries are "https://address=public key", separated by commas, semicolons or new lines; an empty list vouches for
none. The list is kept in control-plane/sparrow.conf (CONTROL_PLANE_VOUCHES). After a successful command, on a Public
installation with a Control Plane, vouch-signer.compose.yml signs the vouches with the Control Plane's root identity,
renews them every day and publishes them with the plane's own address and key (/v1/control-plane-vouches,
/v1/control-plane-identity). The signer checks every key; a failure there never fails the Start.
"""
from __future__ import annotations

from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parent.parent
SETTINGS = ROOT / "control-plane" / "sparrow.conf"
SIGNER_SETTINGS = ROOT / "control-plane" / "vouches.conf"
OUTPUT = ROOT / "control-plane" / "control-plane-vouches"
COMPOSE = ROOT / "public-proxy" / "vouch-signer.compose.yml"
KEY = "CONTROL_PLANE_VOUCHES"
ENTRY = re.compile(r"https://[a-z0-9.-]+=[A-Za-z0-9_-]{40,100}")
IDENTITY_VOLUME = "sparrow-control-plane_registry-identity"


def parse(text: str) -> list[str]:
    entries = []
    for raw in re.split(r"[,;\n]+", text or ""):
        entry = raw.strip()
        if not entry:
            continue
        origin, _, key = entry.partition("=")
        entry = origin.strip().rstrip("/").lower() + "=" + key.strip()
        if not ENTRY.fullmatch(entry):
            raise ValueError(f"Expected https://address=key (the key from /v1/control-plane-identity): {raw.strip()[:80]}")
        entries.append(entry)
    return list(dict.fromkeys(entries))


def properties(path: Path) -> dict[str, str]:
    if not path.is_file():
        return {}
    return dict(line.split("=", 1) for line in path.read_text(encoding="utf-8").splitlines()
                if "=" in line and not line.startswith("#"))


def save(entries: list[str]) -> None:
    if not SETTINGS.is_file():
        return
    value = ",".join(entries)
    lines = SETTINGS.read_text(encoding="utf-8").splitlines()
    if next((line.split("=", 1)[1] for line in lines if line.startswith(KEY + "=")), "") == value:
        return
    output = [line for line in lines if not line.startswith(KEY + "=")] + ([f"{KEY}={value}"] if value else [])
    pending = SETTINGS.with_name(SETTINGS.name + ".pending")
    pending.write_text("\n".join(output) + "\n", encoding="utf-8")
    pending.chmod(SETTINGS.stat().st_mode & 0o777)
    pending.replace(SETTINGS)


def start_signer(entries: list[str]) -> None:
    settings = properties(SETTINGS)
    if settings.get("MODE") != "public" or not settings.get("PUBLIC_DOMAIN") or not COMPOSE.is_file():
        return
    volume = subprocess.run(["docker", "volume", "inspect", IDENTITY_VOLUME], capture_output=True)
    if volume.returncode:
        return
    OUTPUT.mkdir(parents=True, exist_ok=True)
    SIGNER_SETTINGS.write_text(f"{KEY}={','.join(entries)}\n"
                               f"SPARROW_REGISTRATION_PLANE_URL=https://{settings['PUBLIC_DOMAIN']}\n", encoding="utf-8")
    result = subprocess.run(["docker", "compose", "-f", str(COMPOSE), "up", "-d", "--build"],
                            cwd=COMPOSE.parent, capture_output=True, text=True)
    if result.returncode:
        print("Vouch signer not started; messaging is not affected: " +
              ((result.stderr or result.stdout) or "docker compose failed").strip()[-300:], flush=True)
    elif entries:
        print("Vouching for: " + ", ".join(entry.split("=", 1)[0] for entry in entries), flush=True)


def main() -> int:
    arguments = sys.argv[1:]
    then = arguments[arguments.index("--then") + 1:] if "--then" in arguments else []
    own = arguments[:arguments.index("--then")] if "--then" in arguments else arguments
    text = next((argument.split("=", 1)[1] for argument in own if argument.startswith("--vouches=")), "")
    try:
        entries = parse(text)
        save(entries)
    except (ValueError, OSError) as error:
        print(f"Sparrow: {error}", file=sys.stderr, flush=True)
        return 1
    code = subprocess.call(then) if then else 0
    if code == 0:
        try:
            start_signer(entries)
        except OSError as error:
            print(f"Vouch signer not started; messaging is not affected: {error}", flush=True)
    return code


if __name__ == "__main__":
    sys.exit(main())
