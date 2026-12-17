# Wisc Client Guide (`wisc-client/`)

Companion Fabric mod for Wisc Launcher.

## Structure

- `brackets.json`: Single source of truth for the canonical development version, supported Minecraft ranges, per-bracket Fabric Loader build versions, Fabric API versions, and source overlays (`api-yarn` for 1.20–1.21.11, `api-mojang` for 26.1–26.3 and 26.4.x).
- `src/main/java/`: Pure, Minecraft-free Java core (`MiniJson`, `WiscConfig`, `ModuleRegistry`, `LauncherBridgeClient`). Keep 80%+ of client logic here so it compiles and tests independently of Minecraft internals.
- `src/main/java-overlay-api-yarn/` & `src/main/java-overlay-api-mojang/`: Thin Fabric/Minecraft entrypoints and HUD/keybind hooks.
- `tools/build_client_jars.py`: Builds and verifies one selected bracket into `dist/` and mirrors it (plus `brackets.json`) into `../wisc-launcher/.assets/client-jars/`.

## Compatibility Rules

- Keep `fabricloader` as a lower bound (`>=0.15.0`) and `fabric-api` under `recommends` in `src/main/resources/fabric.mod.json` so missing/newer Fabric API never crashes startup.
- Emit Java 17 bytecode (`options.release = 17` in `build.gradle`) so `wisc-client.mixins.json` (`JAVA_17`) works across all brackets.
- Keep each bracket's `min_version`, `max_version`, and `depends` aligned. Use `~<version>` for a single Minecraft release line so patch releases reuse that bracket automatically; do not claim later release lines until explicitly ported.
- Set `loader_version` on a bracket when its target needs a different build-time Fabric Loader; the top-level value remains the fallback for older entries.

## Build & Check Commands

Run from the repository root:

- `python tools/build_client_jars.py --list` — list configured Minecraft brackets.
- `python -B -m unittest discover -s tests` — test target selection and bracket metadata validation.
- `python tools/build_client_jars.py --check-core` — compile the pure-Java core with `javac --release 17` and run its dependency-free regression checks.
- `python tools/build_client_jars.py` — build and verify only the canonical 1.21.11 bracket.
- `python tools/build_client_jars.py --port 26.4` — validate and build only the configured 26.4 target; API-specific edits belong in a thin target overlay.
- `python tools/build_client_jars.py --all` — build every configured bracket explicitly.
- `python tools/build_client_jars.py --no-copy` — leave the verified build in `build/libs/` without copying it to `dist/` or launcher assets.

| Bracket | Compile against | Build JDK | Overlay | Supported game versions |
| --- | --- | ---: | --- | --- |
| `1.20-1.21.11` | 1.21.11 | 21 | `api-yarn` | 1.20.0–1.21.11 |
| `26.1` | 26.1 | 25 | `api-mojang`, `hud-26.1` | 26.1–26.3 |
| `26.4` | 26.4 | 25 | `api-mojang`, `hud-26.4` | 26.4.x |

## Documentation maintenance

- Keep [the client reference](docs/README.md) accurate when module defaults,
  controls, configuration or runtime dependencies change. Keep build guidance
  in [README.md](README.md) consistent with `brackets.json`.
- Keep repository docs usable from a standalone clone. Exclude private material,
  workspace logs, local planning files and cross-project handoffs.
