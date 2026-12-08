#!/usr/bin/env python3
"""Reads changed file paths on stdin and prints them again, without gradle/libs.versions.toml when the change to the
version catalog touches nothing the server build uses (an app-only library such as SQLCipher).

Usage: git diff --name-only BASE HEAD | python3 .github/scripts/server-relevant-changes.py BASE HEAD

Used entries are the catalog accessors in server/**/*.gradle.kts, build-logic, the root build and settings files.
A changed version counts through every library and plugin that refers to it; a changed library through every bundle
that contains it. When the old catalog cannot be read, the catalog counts as changed.
"""
import pathlib
import re
import subprocess
import sys
import tomllib

CATALOG = "gradle/libs.versions.toml"


def normalize(name: str) -> str:
    return re.sub(r"[-_.]", ".", name.lower())


def load(revision: str) -> dict | None:
    try:
        text = subprocess.run(
            ["git", "show", f"{revision}:{CATALOG}"], check=True, capture_output=True, text=True
        ).stdout
        return tomllib.loads(text)
    except (subprocess.CalledProcessError, tomllib.TOMLDecodeError):
        return None


def changed_entries(old: dict, new: dict) -> set[str]:
    """Accessor names (libraries, bundles, plugins, versions) whose effective value differs."""
    versions_old, versions_new = old.get("versions", {}), new.get("versions", {})
    changed_versions = {
        key for key in versions_old.keys() | versions_new.keys() if versions_old.get(key) != versions_new.get(key)
    }

    def entry_changed(section: str, key: str) -> bool:
        before, after = old.get(section, {}).get(key), new.get(section, {}).get(key)
        if before != after:
            return True
        version = after.get("version") if isinstance(after, dict) else None
        return isinstance(version, dict) and version.get("ref") in changed_versions

    changed = {f"version:{normalize(key)}" for key in changed_versions}
    changed_libraries = {
        key
        for key in old.get("libraries", {}).keys() | new.get("libraries", {}).keys()
        if entry_changed("libraries", key)
    }
    changed |= {normalize(key) for key in changed_libraries}
    for key in old.get("plugins", {}).keys() | new.get("plugins", {}).keys():
        if entry_changed("plugins", key):
            changed.add(f"plugins.{normalize(key)}")
    bundles_old, bundles_new = old.get("bundles", {}), new.get("bundles", {})
    for key in bundles_old.keys() | bundles_new.keys():
        members = set(bundles_old.get(key, [])) | set(bundles_new.get(key, []))
        if bundles_old.get(key) != bundles_new.get(key) or members & changed_libraries:
            changed.add(f"bundles.{normalize(key)}")
    return changed


def server_used_entries() -> set[str]:
    files = list(pathlib.Path("server").rglob("*.gradle.kts"))
    files += list(pathlib.Path("build-logic").rglob("*.kt")) + list(pathlib.Path("build-logic").rglob("*.kts"))
    files += [pathlib.Path(name) for name in ("build.gradle.kts", "settings.gradle.kts") if pathlib.Path(name).exists()]
    used: set[str] = set()
    for file in files:
        text = file.read_text(encoding="utf-8")
        used |= {normalize(match) for match in re.findall(r"\blibs\.([A-Za-z0-9_.]+)", text)}
        used |= {normalize(match) for match in re.findall(r'find(?:Library|Bundle)\("([^"]+)"\)', text)}
        used |= {f"plugins.{normalize(match)}" for match in re.findall(r'findPlugin\("([^"]+)"\)', text)}
        used |= {f"version:{normalize(match)}" for match in re.findall(r'(?:findVersion|intVersion)\("([^"]+)"\)', text)}
    return used


def catalog_matters(base: str, head: str) -> bool:
    old, new = load(base), load(head)
    if old is None or new is None:
        return True
    return bool(changed_entries(old, new) & server_used_entries())


def main() -> None:
    base, head = sys.argv[1], sys.argv[2]
    paths = [line.strip() for line in sys.stdin if line.strip()]
    if CATALOG in paths and not catalog_matters(base, head):
        paths.remove(CATALOG)
        print(f"{CATALOG}: only app libraries changed, not a server change", file=sys.stderr)
    print("\n".join(paths))


if __name__ == "__main__":
    main()
