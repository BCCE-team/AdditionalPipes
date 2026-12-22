"""Verification must never confuse a launch or a partial report with a pass."""
from pathlib import Path
import sys
import tempfile
import unittest
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from verify_gametest_report import verify


class GameTestReportTests(unittest.TestCase):
    def assert_report(self, cases, *, loader="neoforge", valid=False):
        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "report.xml"
            suite = ET.Element("testsuite")
            for name, result in cases:
                case = ET.SubElement(suite, "testcase", name=name)
                if result:
                    ET.SubElement(case, result)
            ET.ElementTree(suite).write(path)
            expected = {"apce_gametest:one", "apce_gametest:two"}
            if valid:
                self.assertEqual(verify(path, expected, loader), 2)
            else:
                with self.assertRaises(ValueError):
                    verify(path, expected, loader)

    def test_requires_exact_set_with_all_cases_passing(self):
        one, two = "apce_gametest:one", "apce_gametest:two"
        self.assert_report([(one, None), (two, None)], valid=True)
        for cases in ([], [(one, None)], [(one, None), (one, None), (two, None)],
                      [(one, None), (two, None), ("apce_gametest:other", None)]):
            self.assert_report(cases)
        for result in ("error", "failure", "skipped"):
            self.assert_report([(one, None), (two, result)])

    def test_fabric_control_does_not_count_as_an_apce_test(self):
        prefix = "apce_gametest:fabric_apce_game_tests_"
        base = [(prefix + "one", None), (prefix + "two", None)]
        self.assert_report(base + [("minecraft:always_pass", None)], loader="fabric", valid=True)
        self.assert_report(base + [("minecraft:always_pass", "failure")], loader="fabric")
        self.assert_report([("minecraft:always_pass", None)], loader="fabric")

    def test_native_legacy_report_names_are_strict_and_loader_specific(self):
        for loader, prefix in (
            ("forge", ""),
            ("fabric-legacy", "fabricapcegametests."),
            ("neoforge-legacy", ""),
        ):
            with self.subTest(loader=loader):
                self.assert_report([(prefix + "one", None), (prefix + "two", None)],
                                   loader=loader, valid=True)
                self.assert_report([(prefix + "one", None), (prefix + "two", "failure")],
                                   loader=loader)
                self.assert_report([(prefix + "one", None)], loader=loader)
                self.assert_report([(prefix + "one", None), ("misleading.two", None)],
                                   loader=loader)
