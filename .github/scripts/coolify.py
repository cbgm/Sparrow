#!/usr/bin/env python3
"""Coolify deployments of the Sparrow servers from GitHub Actions.

changes  Decides which Coolify resources a push really changes (server code or their Coolify files; tests and
         documentation do not count) and writes control_plane/community_node/directory=true|false to
         GITHUB_OUTPUT.
deploy   Points one Coolify resource at a git branch and/or an image tag, deploys it and waits for the result.

Needs COOLIFY_URL (e.g. https://coolify.example.com) and COOLIFY_TOKEN (an API token with deploy rights) for deploy.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request

SHARED = (
    r"server/(protocol|security|persistence|observability)/",
    r"server/Dockerfile\.runtime$",
    r"build-logic/",
    r"gradle/",
    r"gradle\.properties$",
    r"settings\.gradle\.kts$",
)
COMPONENTS = {
    "control_plane": SHARED + (
        r"server/(node-registry|presence-directory)/",
        r"server/control-plane/(docker-compose\.coolify\.yml|Caddyfile|index\.html)$",
        r"server/installer/app/(control_plane_directory_client\.py|control_plane_directory_registration\.py"
        r"|directory-registration/)",
    ),
    "community_node": SHARED + (
        r"server/(mailbox|federation|gateway|exchange-rates|link-preview)/",
        r"server/community-node/(docker-compose\.coolify\.yml|Caddyfile|index\.html)$",
        r"server/installer/app/(control_plane_directory_client\.py|control_plane_directory_sync\.py"
        r"|directory-sync/)",
    ),
    "directory": (
        r"server/control-plane-directory/(Dockerfile\.coolify|docker-compose\.coolify\.yml|Caddyfile\.coolify"
        r"|coolify-entrypoint\.sh|directory_service\.py|phone_verifier\.py|requirements\.txt)$",
    ),
}
# Changes that never change a running server.
IGNORED = (r"/src/test/", r"\.md$", r"(^|/)README[^/]*$", r"(^|/)test_[^/]*\.py$")
FINISHED = {"finished", "success"}
FAILED = {"failed", "error", "cancelled", "cancelled-by-user"}


def git(*arguments: str) -> str:
    return subprocess.run(["git", *arguments], check=True, capture_output=True, text=True).stdout.strip()


def changed_files(base: str, head: str) -> list[str] | None:
    """None means: no usable base, treat everything as changed."""
    if not base or set(base) == {"0"}:
        try:
            base = git("merge-base", "origin/develop", head)
        except subprocess.CalledProcessError:
            return None
    try:
        git("cat-file", "-e", base + "^{commit}")
    except subprocess.CalledProcessError:
        return None
    if base == git("rev-parse", head):
        # A new branch without own commits: nothing differs from what it was created from.
        return []
    return [line for line in git("diff", "--name-only", base, head).splitlines() if line]


def affected(files: list[str] | None) -> dict[str, bool]:
    if files is None:
        return {name: True for name in COMPONENTS}
    relevant = [path for path in files if not any(re.search(pattern, path) for pattern in IGNORED)]
    return {
        name: any(re.match(pattern, path) for path in relevant for pattern in patterns)
        for name, patterns in COMPONENTS.items()
    }


def changes(arguments: argparse.Namespace) -> int:
    files = changed_files(arguments.base, arguments.head)
    result = affected(files)
    with open(os.environ.get("GITHUB_OUTPUT", "/dev/stdout"), "a", encoding="utf-8") as output:
        for name, value in result.items():
            output.write(f"{name}={'true' if value else 'false'}\n")
    print("Changed files:", "all (no usable base)" if files is None else len(files))
    for name, value in result.items():
        print(f"{name}: {'redeploy' if value else 'unchanged'}")
    return 0


def api(method: str, path: str, body: dict | None = None) -> tuple[int, dict | list | None]:
    url = os.environ["COOLIFY_URL"].rstrip("/") + "/api/v1" + path
    data = None if body is None else json.dumps(body).encode("utf-8")
    request = urllib.request.Request(url, data=data, method=method, headers={
        "Authorization": "Bearer " + os.environ["COOLIFY_TOKEN"],
        "Accept": "application/json",
        **({"Content-Type": "application/json"} if data is not None else {}),
    })
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            text = response.read().decode("utf-8")
            return response.status, json.loads(text) if text else None
    except urllib.error.HTTPError as error:
        text = error.read().decode("utf-8", "replace")
        try:
            return error.code, json.loads(text)
        except ValueError:
            return error.code, {"message": text[:300]}


def require(status: int, payload, what: str) -> None:
    if status >= 300:
        raise RuntimeError(f"{what} failed with HTTP {status}: {json.dumps(payload)[:300]}")


def set_variable(uuid: str, key: str, value: str) -> None:
    body = {"key": key, "value": value, "is_preview": False}
    status, payload = api("PATCH", f"/applications/{uuid}/envs", body)
    if status == 404:
        status, payload = api("POST", f"/applications/{uuid}/envs", body)
    require(status, payload, f"Setting {key}")


def start_deployment(uuid: str) -> str:
    status, payload = api("POST", f"/deploy?uuid={uuid}&force=false")
    if status in (404, 405):
        # Older Coolify versions only accept GET.
        status, payload = api("GET", f"/deploy?uuid={uuid}&force=false")
    require(status, payload, "Starting the deployment")
    deployments = (payload or {}).get("deployments") or []
    if not deployments or not deployments[0].get("deployment_uuid"):
        raise RuntimeError(f"Coolify started no deployment: {json.dumps(payload)[:300]}")
    return deployments[0]["deployment_uuid"]


def wait(deployment: str, timeout_seconds: int) -> None:
    deadline = time.monotonic() + timeout_seconds
    state = "unknown"
    while time.monotonic() < deadline:
        status, payload = api("GET", f"/deployments/{deployment}")
        if status < 300 and isinstance(payload, dict):
            state = str(payload.get("status", "unknown")).lower()
            if state in FINISHED:
                print(f"Deployment {deployment}: {state}")
                return
            if state in FAILED:
                raise RuntimeError(f"Deployment {deployment} ended as {state}; see its log in Coolify.")
        time.sleep(15)
    raise RuntimeError(f"Deployment {deployment} did not finish in time (last state: {state}).")


def deploy(arguments: argparse.Namespace) -> int:
    if arguments.git_branch:
        status, payload = api("PATCH", f"/applications/{arguments.uuid}", {"git_branch": arguments.git_branch})
        require(status, payload, "Setting the git branch")
        print(f"{arguments.name}: git branch {arguments.git_branch}")
    if arguments.image_tag:
        set_variable(arguments.uuid, "SPARROW_IMAGE_TAG", arguments.image_tag)
        print(f"{arguments.name}: SPARROW_IMAGE_TAG={arguments.image_tag}")
    deployment = start_deployment(arguments.uuid)
    print(f"{arguments.name}: deployment {deployment} started")
    wait(deployment, arguments.timeout)
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    change = commands.add_parser("changes")
    change.add_argument("--base", default="")
    change.add_argument("--head", default="HEAD")
    change.set_defaults(run=changes)
    release = commands.add_parser("deploy")
    release.add_argument("--name", required=True, help="shown in the log, e.g. Control Plane")
    release.add_argument("--uuid", required=True, help="the Coolify resource (application) UUID")
    release.add_argument("--git-branch", default="")
    release.add_argument("--image-tag", default="")
    release.add_argument("--timeout", type=int, default=1800)
    release.set_defaults(run=deploy)
    arguments = parser.parse_args()
    try:
        return arguments.run(arguments)
    except (RuntimeError, OSError, subprocess.CalledProcessError) as error:
        print(f"::error::{error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
