"""Build and verify Wisc Client companion JARs from brackets.json.

Usage:
    python tools/build_client_jars.py --list
    python tools/build_client_jars.py --check-core
    python tools/build_client_jars.py
    python tools/build_client_jars.py --port 26.4
    python tools/build_client_jars.py --all
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
CLIENT_MOD_DIR = ROOT
BRACKETS_FILE = CLIENT_MOD_DIR / "brackets.json"
LIBS_DIR = CLIENT_MOD_DIR / "build" / "libs"
DIST_DIR = ROOT / "dist"
LAUNCHER_ASSETS_JARS = ROOT.parent / "wisc-launcher" / ".assets" / "client-jars"
DEFAULT_VERSION = "1.21.11"

REQUIRED_JAR_ENTRIES = (
    "fabric.mod.json",
    "wisc-client.mixins.json",
    "assets/wisc-client/icon.png",
    "assets/wisc-client/font/ui.json",
    "assets/wisc-client/font/ui_title.json",
    "assets/wisc-client/font/outfit_medium.ttf",
    "assets/wisc-client/font/outfit_semibold.ttf",
    "assets/wisc-client/font/ofl.txt",
    "assets/wisc-client/textures/ui/glass.png",
    "assets/wisc-client/textures/ui/modules.png",
    "com/wisc/client/mixin/WiscMotionMixin.class",
    "com/wisc/client/ui/WorldEffects.class",
    "com/wisc/client/WidgetCanvas.class",
    *(f"assets/wisc-client/post_effect/motion_{axis}{strength}.json" for axis in "xy" for strength in (1, 2, 3)),
    "assets/wisc-client/textures/ui/glass.png.mcmeta",
    "com/wisc/client/WiscSettingsScreen.class",
    "com/wisc/client/ui/GlassMenu.class",
    "com/wisc/client/ui/HudReadout.class",
    "com/wisc/client/ui/WidgetReadout.class",
    "com/wisc/client/ui/HardwareReadout.class",
    "com/wisc/client/HardwareSensors.class",
    "com/wisc/client/ui/GameplayTweaks.class",
    "com/wisc/client/ui/GameEvents.class",
    "com/wisc/client/ui/InventoryLens.class",
    "com/wisc/client/ui/ChatLabels.class",
    "com/wisc/client/mixin/WiscBossAccess.class",
    "com/wisc/client/mixin/WiscOverlayMixin.class",
    "com/wisc/client/mixin/WiscChatMixin.class",
    "com/wisc/client/mixin/WiscParticleMixin.class",
    "com/wisc/client/mixin/WiscInventoryMixin.class",
    "com/wisc/client/mixin/WiscEventsMixin.class",
    "com/wisc/client/module/Widget.class",
    "com/wisc/client/WidgetAdapter.class",
    "com/wisc/client/mixin/WiscMouseMixin.class",
    "com/wisc/client/mixin/WiscViewMixin.class",
    "com/wisc/client/mixin/WiscFpsMixin.class",
    "com/wisc/client/mixin/WiscZoomMixin.class",
    "com/wisc/client/ui/HudLayout.class",
    "com/wisc/client/ui/HudLayoutEditor.class",
    "com/wisc/client/WiscClientMod.class",
    "com/wisc/client/config/WiscConfig.class",
    "com/wisc/client/module/ModuleRegistry.class",
    "com/wisc/client/bridge/LauncherBridgeClient.class",
)
REQUIRED_BRACKET_FIELDS = (
    "key",
    "compile_against",
    "min_version",
    "max_version",
    "jdk",
    "mappings",
    "fabric_api",
    "depends",
    "overlays",
)


def load_matrix() -> dict:
    return json.loads(BRACKETS_FILE.read_text(encoding="utf-8"))


def _version_tuple(value: object) -> tuple[int, int, int] | None:
    match = re.fullmatch(r"\s*(\d+)(?:\.(\d+))?(?:\.(\d+))?\s*", str(value or ""))
    if not match:
        return None
    return tuple(int(part or 0) for part in match.groups())  # type: ignore[return-value]


def _matching_exact_target(version: str, brackets: list[dict]) -> dict | None:
    matches = []
    seen_keys: set[str] = set()
    for entry in brackets:
        if not isinstance(entry, dict):
            continue
        key = str(entry.get("key") or "")
        compile_against = str(entry.get("compile_against") or "")
        if version in (key, compile_against) and key not in seen_keys:
            seen_keys.add(key)
            matches.append(entry)
    return matches[0] if len(matches) == 1 else None


def _target_error(version: str, brackets: list[dict]) -> str:
    requested = _version_tuple(version)
    covered = []
    if requested is not None:
        for entry in brackets:
            if not isinstance(entry, dict):
                continue
            minimum = _version_tuple(entry.get("min_version"))
            maximum = _version_tuple(entry.get("max_version"))
            if minimum is not None and maximum is not None and minimum <= requested <= maximum:
                covered.append(
                    f"{entry.get('key')} (compiled against {entry.get('compile_against')})"
                )
    detail = (
        "It falls inside an existing compatibility range, but that range is compiled against "
        + ", ".join(covered)
        + "; it is not an exact port target."
        if covered
        else ""
    )
    return (
        f"No exact build target is configured for {version}. {detail}\n"
        "Add and review a brackets.json entry with key, compile_against, min_version, max_version, "
        "jdk, mappings, fabric_api, depends, overlays, and loader_version when needed. Add a thin "
        "source overlay under src/main/java-overlay-<name> only if the target API requires one."
    ).strip()


def validate_bracket(bracket: dict, matrix: dict) -> list[str]:
    """Return actionable metadata errors before starting a Gradle build."""
    if not isinstance(bracket, dict):
        return ["bracket entry must be an object"]

    issues = [f"missing {field}" for field in REQUIRED_BRACKET_FIELDS if field not in bracket]
    for field in ("key", "compile_against", "fabric_api", "depends"):
        if field in bracket and not str(bracket[field]).strip():
            issues.append(f"{field} must not be empty")

    compile_version = _version_tuple(bracket.get("compile_against"))
    min_version = _version_tuple(bracket.get("min_version"))
    max_version = _version_tuple(bracket.get("max_version"))
    if bracket.get("compile_against") and compile_version is None:
        issues.append("compile_against must be a numeric Minecraft version")
    if bracket.get("min_version") and min_version is None:
        issues.append("min_version must be a numeric Minecraft version")
    if bracket.get("max_version") and max_version is None:
        issues.append("max_version must be a numeric Minecraft version")
    if min_version is not None and max_version is not None:
        if min_version > max_version:
            issues.append("min_version must not be greater than max_version")
        if compile_version is not None and not min_version <= compile_version <= max_version:
            issues.append("compile_against must be inside the bracket's min/max version range")

    try:
        jdk = int(bracket.get("jdk", 0))
        if jdk < 17:
            issues.append("jdk must be at least 17")
    except (TypeError, ValueError):
        issues.append("jdk must be an integer")

    mappings = bracket.get("mappings")
    if mappings not in ("yarn", "none"):
        issues.append("mappings must be 'yarn' or 'none'")
    if mappings == "yarn" and not str(bracket.get("yarn") or "").strip():
        issues.append("Yarn-mapped brackets must declare a yarn version")

    loader_version = bracket.get("loader_version") or matrix.get("loader_version")
    if not str(loader_version or "").strip():
        issues.append("loader_version must be set on the bracket or matrix")

    overlays = bracket.get("overlays")
    if not isinstance(overlays, list) or not overlays:
        issues.append("overlays must be a non-empty list")
    else:
        for overlay in overlays:
            if not isinstance(overlay, str) or not overlay.strip():
                issues.append("overlay names must be non-empty strings")
                continue
            overlay_dir = CLIENT_MOD_DIR / "src" / f"main/java-overlay-{overlay}"
            if not overlay_dir.is_dir():
                issues.append(f"required source overlay is missing: {overlay_dir}")

    return issues


def verify_jar(jar_path: Path) -> list[str]:
    """Return missing required entries, or an empty list if valid."""
    if not jar_path.is_file():
        return [f"missing file: {jar_path}"]
    try:
        with zipfile.ZipFile(jar_path, "r") as archive:
            names = set(archive.namelist())
    except (OSError, zipfile.BadZipFile) as exc:
        return [f"unreadable jar: {exc}"]
    return [entry for entry in REQUIRED_JAR_ENTRIES if entry not in names]


def check_pure_java_core() -> int:
    """Compile and run dependency-free checks for the Minecraft-free Java core."""
    javac = shutil.which("javac")
    java = shutil.which("java")
    if not javac or not java:
        print("A JDK with javac and java is required for --check-core.", file=sys.stderr)
        return 1

    core_dir = CLIENT_MOD_DIR / "src" / "main" / "java"
    test_dir = CLIENT_MOD_DIR / "src" / "test" / "java"
    core_sources = sorted(str(path) for path in core_dir.rglob("*.java"))
    test_sources = sorted(str(path) for path in test_dir.rglob("*.java"))
    if not core_sources:
        print("No Java core sources found.", file=sys.stderr)
        return 1
    if not test_sources:
        print("No dependency-free core tests found under src/test/java.", file=sys.stderr)
        return 1

    temp_parent = CLIENT_MOD_DIR / "build"
    temp_parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="wisc-client-core-", dir=temp_parent) as tmp:
        compile_cmd = [javac, "--release", "17", "-Xlint:all", "-d", tmp, *core_sources, *test_sources]
        compile_proc = subprocess.run(compile_cmd, capture_output=True, text=True)
        if compile_proc.stdout:
            print(compile_proc.stdout, end="")
        if compile_proc.stderr:
            print(compile_proc.stderr, end="", file=sys.stderr)
        if compile_proc.returncode != 0:
            return compile_proc.returncode

        test_proc = subprocess.run(
            [java, "-cp", tmp, "com.wisc.client.CoreChecks"],
            capture_output=True,
            text=True,
        )
        if test_proc.stdout:
            print(test_proc.stdout, end="")
        if test_proc.stderr:
            print(test_proc.stderr, end="", file=sys.stderr)
        return test_proc.returncode


def _gradle_command() -> list[str] | None:
    wrapper = CLIENT_MOD_DIR / ("gradlew.bat" if os.name == "nt" else "gradlew")
    if wrapper.is_file():
        return [str(wrapper)]
    gradle = shutil.which("gradle")
    if gradle:
        return [gradle]
    return None


def _sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def _write_manifest(dest_dir: Path, matrix: dict) -> None:
    dest_dir.mkdir(parents=True, exist_ok=True)
    enriched = json.loads(json.dumps(matrix))
    mod_version = enriched["mod_version"]
    template = enriched["jar_name"]
    for entry in enriched.get("brackets", []):
        jar_name = template.format(version=mod_version, key=entry["key"])
        jar_path = dest_dir / jar_name
        if jar_path.is_file():
            entry["sha256"] = _sha256(jar_path)
    (dest_dir / "brackets.json").write_text(
        json.dumps(enriched, indent=2),
        encoding="utf-8",
    )


def build_bracket(key: str, *, copy_to_assets: bool = True) -> int:
    matrix = load_matrix()
    brackets = matrix.get("brackets", [])
    bracket = next((entry for entry in brackets if entry.get("key") == key), None)
    if bracket is None:
        print(_target_error(key, brackets), file=sys.stderr)
        return 2
    issues = validate_bracket(bracket, matrix)
    if issues:
        print(f"Invalid metadata for target {key}:", file=sys.stderr)
        for issue in issues:
            print(f"  - {issue}", file=sys.stderr)
        return 2

    gradle_cmd = _gradle_command()
    if gradle_cmd is None:
        print("Neither gradlew nor system gradle was found.", file=sys.stderr)
        return 1
    cmd = [*gradle_cmd, "build", f"-PmcVersion={key}"]
    proc = subprocess.run(cmd, cwd=str(CLIENT_MOD_DIR))
    if proc.returncode != 0:
        print(
            f"Build failed for {key} (Minecraft {bracket['compile_against']}). "
            "Review the target overlay for API changes reported by Gradle.",
            file=sys.stderr,
        )
        return proc.returncode

    mod_version = matrix["mod_version"]
    jar_name = matrix["jar_name"].format(version=mod_version, key=key)
    built_jar = LIBS_DIR / jar_name
    missing = verify_jar(built_jar)
    if missing:
        print(f"Verification failed for {built_jar}: {missing}", file=sys.stderr)
        return 1
    if copy_to_assets:
        DIST_DIR.mkdir(parents=True, exist_ok=True)
        shutil.copy2(built_jar, DIST_DIR / jar_name)
        _write_manifest(DIST_DIR, matrix)
        if LAUNCHER_ASSETS_JARS.parent.is_dir():
            LAUNCHER_ASSETS_JARS.mkdir(parents=True, exist_ok=True)
            shutil.copy2(built_jar, LAUNCHER_ASSETS_JARS / jar_name)
            _write_manifest(LAUNCHER_ASSETS_JARS, matrix)
    print(f"Built and verified {jar_name}")
    return 0


def _select_targets(args: argparse.Namespace, matrix: dict) -> tuple[list[dict] | None, str | None]:
    brackets = matrix.get("brackets")
    if not isinstance(brackets, list) or not brackets:
        return None, "brackets.json must contain a non-empty brackets list."

    if args.port is not None:
        selected = _matching_exact_target(args.port, brackets)
        if selected is None:
            return None, _target_error(args.port, brackets)
        return [selected], None
    if args.all:
        return [entry for entry in brackets if isinstance(entry, dict)], None
    if args.versions:
        selected = []
        seen = set()
        for version in args.versions:
            bracket = _matching_exact_target(version, brackets)
            if bracket is None:
                return None, _target_error(version, brackets)
            key = str(bracket.get("key"))
            if key not in seen:
                seen.add(key)
                selected.append(bracket)
        return selected, None

    default_version = str(matrix.get("default_version") or DEFAULT_VERSION)
    default = _matching_exact_target(default_version, brackets)
    if default is None:
        return None, (
            f"Default version {default_version} does not match a configured bracket. "
            "Set default_version to a bracket key or compile_against version in brackets.json."
        )
    return [default], None


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Build and verify Wisc Client companion JARs.")
    parser.add_argument("versions", nargs="*", help="Exact bracket key or compile-against version(s).")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--all", action="store_true", help="Build every configured bracket.")
    mode.add_argument("--port", metavar="VERSION", help="Validate and build one exact configured port target.")
    parser.add_argument("--list", action="store_true", help="List configured Minecraft brackets.")
    parser.add_argument("--check-core", action="store_true", help="Compile and test the Minecraft-free Java core.")
    parser.add_argument("--no-copy", action="store_true", help="Do not copy built JARs to dist or launcher assets.")
    args = parser.parse_args(argv)

    if args.list and args.check_core:
        parser.error("--list and --check-core cannot be combined.")
    if (args.list or args.check_core) and (args.versions or args.all or args.port):
        parser.error("--list and --check-core cannot be combined with build targets.")
    if args.all and args.versions:
        parser.error("--all cannot be combined with positional versions.")
    if args.port and args.versions:
        parser.error("--port cannot be combined with positional versions.")

    matrix = load_matrix()
    brackets = matrix.get("brackets", [])
    if args.list:
        for entry in brackets:
            loader = entry.get("loader_version") or matrix.get("loader_version", "unknown")
            print(
                f"{entry.get('key', '?'):14s} compile={entry.get('compile_against', '?'):8s} "
                f"jdk={entry.get('jdk', '?')} loader={loader} mappings={entry.get('mappings', '?')} "
                f"depends={entry.get('depends', '?')}"
            )
        return 0
    if args.check_core:
        return check_pure_java_core()

    targets, selection_error = _select_targets(args, matrix)
    if selection_error:
        print(selection_error, file=sys.stderr)
        return 2
    assert targets is not None

    for target in targets:
        issues = validate_bracket(target, matrix)
        if issues:
            print(f"Invalid metadata for target {target.get('key', '?')}:", file=sys.stderr)
            for issue in issues:
                print(f"  - {issue}", file=sys.stderr)
            print("Review this brackets.json entry before building.", file=sys.stderr)
            return 2

    if args.port:
        target = targets[0]
        overlays = ", ".join(target.get("overlays", []))
        loader = target.get("loader_version") or matrix.get("loader_version", "unknown")
        print(
            f"Port target {args.port}: bracket {target['key']}, compile against "
            f"Minecraft {target['compile_against']}, JDK {target['jdk']}, Loader {loader}, "
            f"overlay(s): {overlays}."
        )
        print("Compiler API errors require manual edits in the target overlay.")

    for target in targets:
        rc = build_bracket(str(target["key"]), copy_to_assets=not args.no_copy)
        if rc != 0:
            return rc
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
