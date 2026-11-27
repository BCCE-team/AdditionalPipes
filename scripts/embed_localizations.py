#!/usr/bin/env python3
"""Stage Additional Pipes translations from BCCE-team/Localizations for every target.

The mod's own en_us.json remains authoritative. Guide text is stored in the
same language JSONs as item names, GUI labels and other translations.
"""
from __future__ import annotations

import argparse
from collections import Counter
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
from zipfile import BadZipFile, ZipFile

DEFAULT_REMOTE = "https://github.com/BCCE-team/Localizations.git"
LANG_SOURCE = Path("additionalpipes/lang")
LANG_TARGET = "assets/additionalpipes/lang/"
ENGLISH_RESOURCE = LANG_TARGET + "en_us.json"
LOCALE_PATTERN = re.compile(r"[a-z]{2,3}_[a-z]{2,3}")


class LocalizationError(Exception):
    """Reportable input or packaging error."""


def load_language(path: Path) -> dict[str, str]:
    def no_duplicate_keys(items):
        result = {}
        for key, value in items:
            if key in result:
                raise LocalizationError(f"Duplicate JSON key {key!r} in {path}")
            result[key] = value
        return result

    try:
        data = json.loads(path.read_text(encoding="utf-8-sig"), object_pairs_hook=no_duplicate_keys)
    except (UnicodeError, json.JSONDecodeError) as exc:
        raise LocalizationError(f"Invalid JSON in {path}: {exc}") from exc
    if not isinstance(data, dict) or not data:
        raise LocalizationError(f"Expected a non-empty JSON object in {path}")
    for key, value in data.items():
        if not isinstance(value, str):
            raise LocalizationError(f"Non-string translation {key!r} in {path}")
    return data


def list_resources(source: Path, english: Path) -> dict[str, Path]:
    load_language(english)
    folder = source / LANG_SOURCE
    if not folder.is_dir():
        raise LocalizationError(f"Expected {LANG_SOURCE}/*.json in {source}")
    resources = {}
    for path in sorted(folder.iterdir()):
        if not path.is_file() or path.suffix != ".json" or path.stem == "en_us":
            continue
        if not LOCALE_PATTERN.fullmatch(path.stem):
            raise LocalizationError(f"Unexpected language filename: {path}")
        load_language(path)
        resources[LANG_TARGET + path.name] = path
    if not resources:
        raise LocalizationError(f"No Additional Pipes languages to package from {source}")
    return resources


def run_git(*arguments: str, cwd: Path | None = None) -> str:
    try:
        process = subprocess.run(
            ["git", *arguments], cwd=cwd, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
            text=True, encoding="utf-8", errors="replace", timeout=120, check=False,
        )
    except (OSError, subprocess.TimeoutExpired) as exc:
        raise LocalizationError(f"Unable to run Git: {exc}") from exc
    if process.returncode:
        raise LocalizationError(f"git {' '.join(arguments[:3])} failed: {process.stderr.strip() or process.stdout.strip()}")
    return process.stdout.strip()


def discover_checkout(root: Path) -> Path | None:
    # Match BCCE: prefer CI's pinned checkout, then local sibling clones.
    candidates = (
        root / "build/external/localizations",
        root.parent / "Localizations",
        root.parent / "Localizations-main",
        root.parent / "BuildCraft-Localizations",
        root.parent / "BuildCraft-Localizations-main",
        root / "localizations",
    )
    return next((path.resolve() for path in candidates if (path / LANG_SOURCE).is_dir()), None)


def resolve_source(args: argparse.Namespace) -> Path:
    if args.source:
        source = Path(args.source).expanduser()
        if not source.is_absolute():
            source = args.root / source
        if not source.is_dir():
            raise LocalizationError(f"Configured localization checkout does not exist: {source}. "
                                    "Supply -PbcceLocalizationsDir=<path> or BCCE_LOCALIZATIONS_DIR.")
        return source.resolve()
    discovered = discover_checkout(args.root)
    if discovered:
        return discovered
    cache = args.cache.resolve()
    if (cache / ".git").is_dir():
        if not args.offline:
            run_git("remote", "set-url", "origin", args.remote, cwd=cache)
            run_git("fetch", "--quiet", "--no-tags", "--depth=1", "origin", args.ref, cwd=cache)
            run_git("checkout", "--quiet", "--detach", "--force", "FETCH_HEAD", cwd=cache)
        return cache
    if args.offline:
        raise LocalizationError("Additional Pipes localizations missing and Gradle is offline. Clone "
                                f"{DEFAULT_REMOTE} beside the mod or specify -PbcceLocalizationsDir=<path>.")
    if cache.exists():
        raise LocalizationError(f"Localization cache already exists but is not a Git checkout: {cache}")
    cache.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="ap-localizations-fetch-", dir=cache.parent) as temporary:
        checkout = Path(temporary) / "checkout"
        run_git("init", "--quiet", str(checkout))
        run_git("remote", "add", "origin", args.remote, cwd=checkout)
        run_git("fetch", "--quiet", "--no-tags", "--depth=1", "origin", args.ref, cwd=checkout)
        run_git("checkout", "--quiet", "--detach", "--force", "FETCH_HEAD", cwd=checkout)
        shutil.move(str(checkout), cache)
    return cache


def stage_resources(args: argparse.Namespace) -> None:
    source = resolve_source(args)
    resources = list_resources(source, args.english)
    output = args.output.resolve()
    if output == source or source in output.parents or output in source.parents:
        raise LocalizationError("Localization staging must not overwrite the source checkout")
    # The Gradle task always uses an ignored build directory; protect maintained
    # sources even when the script is invoked manually.
    english = args.english.resolve()
    if output == args.root or output in args.root.parents or output in english.parents:
        raise LocalizationError("Localization staging must not overwrite maintained sources")
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="ap-localizations-stage-", dir=output.parent) as temporary:
        temporary_root = Path(temporary) / "resources"
        for resource, original in resources.items():
            target = temporary_root / resource
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(original, target)
        if output.exists():
            shutil.rmtree(output)
        shutil.move(str(temporary_root), output)
    print(f"Staged {len(resources)} Additional Pipes languages (including guide text) from {source} into {output}")
    if (source / ".git").exists():
        print(f"Localization revision: {run_git('rev-parse', 'HEAD', cwd=source)}")


def verify_jar(args: argparse.Namespace) -> None:
    resources = list_resources(args.source.resolve(), args.english)
    expected = {**resources, ENGLISH_RESOURCE: args.english}
    with ZipFile(args.jar) as archive:
        counts = Counter(archive.namelist())
        actual = {name for name in counts if name.startswith(LANG_TARGET) and name.endswith(".json")}
        missing = expected.keys() - actual
        unexpected = actual - expected.keys()
        if missing or unexpected:
            raise LocalizationError(f"JAR language set mismatch: missing={sorted(missing)}, unexpected={sorted(unexpected)}")
        for name, original in expected.items():
            if counts[name] != 1:
                raise LocalizationError(f"Duplicate localization ZIP entry: {name}")
            if archive.read(name) != original.read_bytes():
                raise LocalizationError(f"JAR resource differs from source: {name}")
        if any(name.startswith(("assets/buildcraft/lang/", "assets/buildcraft/guide/text/", "assets/irontanks/lang/")) for name in counts):
            raise LocalizationError("Translations of other BCCE projects must not be embedded in Additional Pipes")
    print(f"Verified {len(resources)} external languages and original en_us.json in {args.jar}")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    stage = commands.add_parser("stage", help="stage external language JSONs into generated resources")
    stage.add_argument("--root", type=Path, required=True)
    stage.add_argument("--output", type=Path, required=True)
    stage.add_argument("--cache", type=Path, required=True)
    stage.add_argument("--english", type=Path, required=True)
    stage.add_argument("--source", help="explicit localization checkout; overrides automatic discovery")
    stage.add_argument("--ref", default="main", help="Git revision for automatic checkout")
    stage.add_argument("--remote", default=DEFAULT_REMOTE)
    stage.add_argument("--offline", action="store_true")
    verify = commands.add_parser("verify-jar", help="verify the exact source JSONs in a production JAR")
    verify.add_argument("--source", type=Path, required=True)
    verify.add_argument("--english", type=Path, required=True)
    verify.add_argument("--jar", type=Path, required=True)
    args = parser.parse_args(argv)
    try:
        if args.command == "stage":
            args.root = args.root.resolve()
            stage_resources(args)
        else:
            verify_jar(args)
    except (LocalizationError, OSError, ValueError, BadZipFile) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
