import contextlib
import io
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from tools import build_client_jars as build


def bracket(key, compile_against, minimum, maximum):
    return {
        "key": key,
        "compile_against": compile_against,
        "min_version": minimum,
        "max_version": maximum,
        "jdk": 25 if compile_against.startswith("26.") else 21,
        "mappings": "none" if compile_against.startswith("26.") else "yarn",
        "yarn": "1.21.11+build.1" if compile_against == "1.21.11" else None,
        "fabric_api": "test-api",
        "depends": "test-range",
        "overlays": ["api-mojang" if compile_against.startswith("26.") else "api-yarn"],
    }


class BuildClientCliTests(unittest.TestCase):
    def setUp(self):
        self.matrix = {
            "default_version": "1.21.11",
            "loader_version": "0.16.10",
            "brackets": [
                bracket("1.20-1.21.11", "1.21.11", "1.20.0", "1.21.11"),
                bracket("26.1", "26.1", "26.1.0", "26.3.99"),
                bracket("26.4", "26.4", "26.4.0", "26.4.99"),
            ],
        }

    def invoke(self, args):
        built = []
        stdout = io.StringIO()
        stderr = io.StringIO()
        with (
            patch.object(build, "load_matrix", return_value=self.matrix),
            patch.object(build, "validate_bracket", return_value=[]),
            patch.object(
                build,
                "build_bracket",
                side_effect=lambda key, copy_to_assets=True: built.append((key, copy_to_assets)) or 0,
            ),
            contextlib.redirect_stdout(stdout),
            contextlib.redirect_stderr(stderr),
        ):
            exit_code = build.main(args)
        return exit_code, built, stdout.getvalue(), stderr.getvalue()

    def test_default_build_selects_only_canonical_bracket(self):
        exit_code, built, _, _ = self.invoke([])
        self.assertEqual(exit_code, 0)
        self.assertEqual(built, [("1.20-1.21.11", True)])

    def test_port_build_selects_only_exact_target(self):
        exit_code, built, stdout, _ = self.invoke(["--port", "26.4", "--no-copy"])
        self.assertEqual(exit_code, 0)
        self.assertEqual(built, [("26.4", False)])
        self.assertIn("compile against Minecraft 26.4", stdout)
        self.assertIn("manual edits in the target overlay", stdout)

    def test_port_rejects_version_covered_by_a_different_compile_target(self):
        exit_code, built, _, stderr = self.invoke(["--port", "26.2"])
        self.assertEqual(exit_code, 2)
        self.assertEqual(built, [])
        self.assertIn("compiled against 26.1", stderr)
        self.assertIn("not an exact port target", stderr)
        self.assertIn("Add and review a brackets.json entry", stderr)

    def test_port_rejects_unconfigured_future_target_without_building(self):
        exit_code, built, _, stderr = self.invoke(["--port", "26.5"])
        self.assertEqual(exit_code, 2)
        self.assertEqual(built, [])
        self.assertIn("No exact build target is configured for 26.5", stderr)

    def test_all_is_explicit_and_builds_every_bracket(self):
        exit_code, built, _, _ = self.invoke(["--all"])
        self.assertEqual(exit_code, 0)
        self.assertEqual(built, [("1.20-1.21.11", True), ("26.1", True), ("26.4", True)])

    def test_metadata_validation_detects_missing_overlay(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            (root / "src" / "main" / "java-overlay-api-mojang").mkdir(parents=True)
            with patch.object(build, "CLIENT_MOD_DIR", root):
                issues = build.validate_bracket(self.matrix["brackets"][0], self.matrix)
        self.assertTrue(any("required source overlay is missing" in issue for issue in issues))

    def test_repo_brackets_json_is_valid(self):
        matrix = build.load_matrix()
        brackets = matrix.get("brackets")
        self.assertIsInstance(brackets, list)
        self.assertTrue(brackets)
        for entry in brackets:
            with self.subTest(bracket=entry.get("key")):
                self.assertEqual(build.validate_bracket(entry, matrix), [])


if __name__ == "__main__":
    unittest.main()
