# Wisc Client

The Fabric companion mod for [Wisc Launcher](https://github.com/wisc-team). Most behavior—configuration persistence, module state, zoom math, UI easing, and launcher bridge sync—lives in a dependency-free Java 17 core; thin Yarn and Mojang overlays provide version-specific Minecraft hooks.

## Features & Default Controls

| Feature | Module ID | Default | Keybind |
| --- | --- | --- | --- |
| Settings Menu | — | Available | `Right Control` |
| Wisc HUD | `hud` | On | `Right Shift` |
| FPS Counter | `fps_display` | On | In-game menu |
| Coordinates | `coordinates` | On | In-game menu |
| Zoom | `zoom` | On | Hold `C` |
| Fullbright | `fullbright` | Off | `B` |
| Freelook | `freelook` | Planned | — |

See [docs/README.md](docs/README.md) for configuration schema, launcher theme integration, and bridge details.

## Supported Minecraft Brackets

`brackets.json` is the single source of truth for supported Minecraft ranges, Fabric Loader/API versions, and source overlays.

| Bracket | Compile Target | Build JDK | Overlay | Supported Versions |
| --- | --- | ---: | --- | --- |
| `1.20-1.21.11` | `1.21.11` | 21 | `api-yarn` | `1.20.0–1.21.11` |
| `26.1` | `26.1` | 25 | `api-mojang`, `hud-26.1` | `26.1–26.3` |
| `26.4` | `26.4` | 25 | `api-mojang`, `hud-26.4` | `26.4.x` |

## Build & Verification

Run from the repository root:

```bash
python tools/build_client_jars.py --list          # List configured brackets
python -B -m unittest discover -s tests           # Test target selection & bracket metadata
python tools/build_client_jars.py --check-core    # Compile & test pure-Java core (Java 17)
python tools/build_client_jars.py                 # Build & verify canonical 1.21.11 bracket
python tools/build_client_jars.py --port 26.4     # Build & verify a specific target bracket
python tools/build_client_jars.py --all           # Build & verify all configured brackets
```

Add `--no-copy` to keep build outputs in `build/libs/` without updating `dist/` or sibling launcher assets.

## Releases

Tagged pushes (`v*`) trigger `.github/workflows/build.yml`, which runs the Python metadata tests, `--check-core`, and `python tools/build_client_jars.py --all`, then publishes `brackets.json` and all verified bracket JARs to GitHub Releases.
