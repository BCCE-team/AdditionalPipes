"""Ensure every shipped pipe has a distinct real scenario on every CI target."""
from pathlib import Path
import json
import re
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts"))
from gametest_matrix import matrix
from materialize_sources import config, materialize

MOD_ID = "apce_gametest"
PACKAGE = Path("src/gametest/java/buildcraft/additionalpipes/gametest")
SOURCE = ROOT / "source-shared" / PACKAGE
NEO = ROOT / "source-platforms/neoforge"
INSTANCES = NEO / "src/gametest/resources/data/apce_gametest/test_instance"
SMOKE_IDS = {
    "registries_and_recipes_match_shipped_pipes",
    "every_pipe_places_and_round_trips",
    "chunk_ticket_ownership_is_reference_counted",
}


class PipeGameTestCoverageTests(unittest.TestCase):
    def manifest(self):
        content = ROOT / "source-shared/src/main/java/buildcraft/additionalpipes/content/APContent.java"
        pipes = set(re.findall(r'new Definition\("([^"]+)"', content.read_text(encoding="utf-8")))
        coverage = json.loads(Path(__file__).with_name("pipe_gametest_coverage.json").read_text(encoding="utf-8"))
        self.assertTrue(pipes)
        self.assertEqual(pipes, set(coverage), "Each pipe needs its own functional GameTest")
        self.assertEqual(len(coverage), len(set(coverage.values())), "Do not replace behavior tests with a shared smoke test")
        self.assertFalse(set(coverage.values()) & SMOKE_IDS)
        expected = set(coverage.values()) | SMOKE_IDS
        defs = {f.stem: json.loads(f.read_text(encoding="utf-8")) for f in INSTANCES.glob("*.json")}
        self.assertEqual(defs.keys(), expected)
        neo_entry = (NEO / PACKAGE / "ApceNeoGameTests.java").read_text(encoding="utf-8")
        registrations = re.findall(r'register\(registry, "(\w+)", (\w+)::(\w+)\);', neo_entry)
        self.assertEqual(len(registrations), len(expected))
        self.assertEqual({name for name, _, _ in registrations}, expected)
        for name, clazz, method in registrations:
            self.assertIs(defs[name]["required"], True)
            self.assertEqual(defs[name]["function"], f"{MOD_ID}:{name}")
            self.assertIn(f"static void {method}(GameTestHelper helper)", (SOURCE / f"{clazz}.java").read_text())
        return registrations, defs

    def test_all_targets_register_and_exercise_the_same_test_methods(self):
        registrations, defs = self.manifest()
        with tempfile.TemporaryDirectory() as tmp:
            for target in config()["targets"].split(","):
                with self.subTest(target=target):
                    minecraft, loader = target.rsplit("-", 1)
                    dest = Path(tmp) / target
                    materialize(target, dest)
                    folder = dest / PACKAGE
                    runner_name = {"forge": "ForgeApceGameTests", "fabric": "FabricApceGameTests", "neoforge": "ApceNeoGameTests"}[loader]
                    wrapper = (folder / f"{runner_name}.java").read_text()
                    for name, clazz, method in registrations:
                        self.assertIn(f"static void {method}(GameTestHelper helper)", (folder / f"{clazz}.java").read_text())
                        timeout = defs[name]["max_ticks"]
                        if loader == "neoforge" and minecraft != "1.21.1":
                            self.assertIn(f'register(registry, "{name}", {clazz}::{method});', wrapper)
                        else:
                            match = re.search(rf'@GameTest\(([^\n]+)\)\s*public (?:static )?void \w+\(GameTestHelper helper\)\s*\{{\s*{clazz}\.{method}\(helper\);', wrapper)
                            self.assertIsNotNone(match, f"Native {target} discovery missing scenario {name}")
                            self.assertRegex(match[1], rf"(?:maxTicks|timeoutTicks)\s*=\s*{timeout}(?:,|$)")
                    instance_root = dest / "src/gametest/resources/data/apce_gametest"
                    self.assertTrue(any(f.name in ("empty.nbt", "empty.snbt") for f in instance_root.rglob("*")), target)

    def test_ci_runs_game_test_server_for_every_configured_target(self):
        targets = config()["targets"].split(",")
        rows = matrix()["include"]
        self.assertEqual([row["target"] for row in rows], targets)
        self.assertEqual(len(targets), 15)
        self.assertNotIn("26.4-fabric", targets)
        self.assertNotIn("26.4-neoforge", targets)
        for row in rows:
            self.assertEqual(row["java"], config()[f"target.{row['target']}.java.version"])
        workflow = (ROOT / ".github/workflows/ci.yml").read_text()
        self.assertIn('matrix=$(python3 scripts/gametest_matrix.py)', workflow)
        self.assertIn('matrix: ${{ fromJSON(needs.validate.outputs.gametest_matrix) }}', workflow)
        self.assertIn('":$AP_TARGET:runGameTestServer"', workflow)
        self.assertIn('set -euo pipefail', workflow)
        self.assertIn('if: always()', workflow)
