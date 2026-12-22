#!/usr/bin/env python3
"""Reject missing, empty, incomplete or failing native APCE GameTest reports."""

import argparse
from collections import Counter
import json
from pathlib import Path
import xml.etree.ElementTree as ET


def verify(report: Path, expected: set[str], loader: str = "neoforge") -> int:
    if not expected:
        raise ValueError("No APCE GameTests configured")
    expected_count = len(expected)
    testcases = ET.parse(report).getroot().findall(".//testcase")
    if loader == "fabric":
        expected = {
            f"apce_gametest:fabric_apce_game_tests_{name.split(':', 1)[1]}" for name in expected
        }
    elif loader == "fabric-legacy":
        expected = {
            "fabricapcegametests." + name.split(":", 1)[1].replace("_", "") for name in expected
        }
    elif loader == "forge":
        expected = {
            name.split(":", 1)[1].replace("_", "") for name in expected
        }
    elif loader == "neoforge-legacy":
        expected = {name.split(":", 1)[1] for name in expected}
    if len(expected) != expected_count:
        raise ValueError(f"GameTest names collide in the {loader} report format")
    names = Counter(case.attrib["name"] for case in testcases)
    # Fabric also runs Mojang's built-in always-pass control. Check it for
    # failure below, but do not count it in the APCE coverage.
    if loader == "fabric" and names["minecraft:always_pass"] == 1:
        del names["minecraft:always_pass"]
    if names != Counter(expected):
        missing = sorted(expected - names.keys())
        extras = sorted(names.keys() - expected)
        duplicates = sorted(name for name, count in names.items() if count > 1)
        raise ValueError(f"Unexpected GameTest report: missing={missing}, extra={extras}, duplicates={duplicates}")
    failed = sorted(case.attrib["name"] for case in testcases
                    if any(case.find(tag) is not None for tag in ("failure", "error", "skipped")))
    if failed:
        raise ValueError(f"Failed or skipped APCE GameTests: {failed}")
    return len(expected)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path)
    parser.add_argument("--instances", type=Path, required=True,
                        help="Directory holding the test-instance JSON definitions")
    parser.add_argument("--loader", choices=("neoforge", "neoforge-legacy", "fabric", "fabric-legacy", "forge"), default="neoforge")
    args = parser.parse_args()
    try:
        expected = set()
        for instance in args.instances.glob("*.json"):
            definition = json.loads(instance.read_text(encoding="utf-8"))
            if definition.get("required") is not True:
                raise ValueError(f"APCE GameTest must be required: {instance.name}")
            expected.add(f"apce_gametest:{instance.stem}")
        count = verify(args.report, expected, args.loader)
    except (OSError, ValueError, KeyError, ET.ParseError) as error:
        parser.exit(1, f"ERROR: {error}\n")
    print(f"Verified all {count} APCE GameTests in {args.report}")


if __name__ == "__main__":
    main()
