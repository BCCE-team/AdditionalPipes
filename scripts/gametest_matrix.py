#!/usr/bin/env python3
"""Emit the same GameTest build matrix locally and in GitHub Actions."""
import json

from materialize_sources import config


def matrix():
    settings = config()
    targets = settings["targets"].split(",")
    if len(set(targets)) != len(targets):
        raise ValueError("Duplicate Additional Pipes targets")
    result = []
    for target in targets:
        prefix = f"target.{target}."
        family = settings[prefix + "build.generation"]
        java = settings[prefix + "java.version"]
        daemon = {"old": "17", "1.21.X": "25", "26.X": "25"}[family]
        result.append({"target": target, "generation": family, "java": java, "daemon": daemon})
    return {"include": result}


if __name__ == "__main__":
    print(json.dumps(matrix(), separators=(",", ":")))
