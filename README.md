# Doglover Client

A dog-themed build of [Spectre](https://github.com/cody-raves/Spectre) for Minecraft 26.2 (Fabric), by doglover6900.
Spectre is made by **cody-raves**. This build changes the name, theme colors, the Atmosphere "Dog Park" sky, the logo, the menu scene and the mascots. Everything else is Spectre 0.9.24. See [NOTICE.txt](NOTICE.txt) for the full list of changes.

## Install

**Easiest (Windows):** download [Doglover-Launcher.exe](https://github.com/doglover6900/doglover-client/releases/latest/download/Doglover-Launcher.exe), open it and press **Install / Update**, then **Play**.
Windows may warn about an unrecognized app. Choose *More info*, then *Run anyway*.

The launcher adds a "Doglover Client" profile (Fabric, Minecraft 26.2) to the official Minecraft launcher. It also downloads Fabric API and Simple Voice Chat from Modrinth and this release's jar into `.minecraft/mods`. Older copies of these mods are moved into a backup folder first.

**By hand:** install Fabric Loader 0.19.3 or newer for 26.2 and put [doglover-client.jar](https://github.com/doglover6900/doglover-client/releases/latest/download/doglover-client.jar), Fabric API and Simple Voice Chat in your mods folder. You need Java 25 or newer (the official launcher includes it).

Other installers: `Doglover6900Installer.ps1` (paste into PowerShell) and `Doglover6900Installer.py` (any system with Python 3.8+).

## Files

| Path | What it is |
| --- | --- |
| `release/doglover-client.jar.part1`, `.part2` | The client jar in two pieces. The workflow joins them, checks the `.sha256` and attaches `doglover-client.jar` to each release |
| `Doglover-Launcher.py` | Source of Doglover-Launcher.exe (Tk app with Install and Play buttons) |
| `Doglover6900Installer.py` / `.ps1` | Console installers |
| `jar-tools/gen.py`, `jar-tools/patch.py` | Scripts that turn the original Spectre 0.9.24 jar into this build |
| `website/index.html` | The Doglover Client website |
| `.github/workflows/build.yml` | Builds the .exe files and attaches them and the jar to each published release |

## License and source

Doglover Client is a modified version of Spectre and is licensed **GPL-3.0-only**, the same as Spectre (see [LICENSE](LICENSE)).
The source code is Spectre's source at https://github.com/cody-raves/Spectre plus the patch scripts in `jar-tools/`, which produce the jar from the Spectre 0.9.24 release jar:

```
python jar-tools/gen.py <extracted-spectre-jar-dir> jar-tools/newassets
python jar-tools/patch.py <spectre-0.9.24.jar> doglover-client.jar
```

`gen.py` needs Pillow and numpy, and `jar-tools/newassets/menu/` must exist before you run it.
