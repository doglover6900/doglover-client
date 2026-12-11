# Frost Client

A winter-themed Fabric client for Minecraft **26.2** and **26.3**, built on [Spectre](https://github.com/cody-raves/Spectre) 0.9.24 by **cody-raves** (GPL-3.0).

**Website:** https://frost-client.doglover6900.workers.dev · **Discord:** https://discord.gg/uRVc49cARC

## Install

1. Download **[Frost-Launcher.exe](https://github.com/doglover6900/frost-client/releases/latest/download/Frost-Launcher.exe)** from the latest release.
2. Open it, pick **26.2** or **26.3**, and press **Install**.
3. Press **Play**. The official Minecraft Launcher opens with the *Frost Client* profile selected.

The launcher installs Fabric (from fabricmc.net), Fabric API and Simple Voice Chat (from Modrinth) and the Frost Client jar from this repository's releases. It checks every download against its published checksum before changing anything, and moves older copies of these mods to a backup folder instead of deleting them. It never asks for your Microsoft account: sign-in stays in the official launcher.

26.2 uses your normal `.minecraft/mods` folder. 26.3 gets its own game folder, `.minecraft/frost-26.3`, so both versions can stay installed.

Windows SmartScreen may show "Windows protected your PC" because the launcher isn't code-signed. Choose **More info → Run anyway**, or install manually:

**Manual install:** install [Fabric](https://fabricmc.net/use/installer/) for your Minecraft version, then put [Fabric API](https://modrinth.com/mod/fabric-api) and [`frost-client.jar`](https://github.com/doglover6900/frost-client/releases/latest/download/frost-client.jar) (26.2) or [`frost-client-26.3.jar`](https://github.com/doglover6900/frost-client/releases/latest/download/frost-client-26.3.jar) (26.3) in your mods folder. Each jar has a `.sha256` file next to it in the release.

Open the module menu in game with **Right Shift**.

## What's in it

Everything in Spectre 0.9.24, plus:

- **PvP Bot** (Combat): locks onto the nearest player, moves around them (circle, zig-zag or straight), times every hit at full charge, with optional jump crits and W-tap. It picks your best sword and switches to an axe against shields. Aim Assist and Trigger Bot are still there as separate modules.
- **Frost Wardrobe**: 17 winter and Christmas capes (Candy Cane, Christmas Tree, Santa, Reindeer, Gingerbread, Ugly Sweater, Northern Lights and more) and 14 skins for your pickaxe, axe, shovel, hoe and sword. Only you see them.
- **3D characters**: Snowman, Santa Claus, Elf, Reindeer, Gingerbread Man, Penguin, Polar Bear, Yeti, Nutcracker and Ice Knight.
- **Frost Pack**: built-in winter textures with one switch per part: ice crystal hearts, a hot cocoa hunger bar, a snowman totem, candy cane sticks, gingerbread cookies, a Santa hat helmet, snowy paths and more.
- **Pet**: a polar bear, snow golem, wolf, cat, fox and many more that follow you around (client side only).
- **Snow Trail**: fading snowflakes where you walk.
- **Frost Sight**: high-FPS video settings plus an optional PvP texture pack. Your own settings come back when you turn it off.
- **Media Base Finder** and **Entity Base Finder**: mark chunks with many base blocks or base entities.
- **Tracers**: every module that draws tracers has **Tracer Width** and **Tracer Color** settings.
- **Sus Chunk Finder**: see-through chunk squares, tracers, an ice-chime sound and a screen alert.
- **Frost Sky** with a new Galaxy palette, a snowman mascot and an ice-blue interface.

The full list of changes is in [NOTICE.txt](NOTICE.txt).

## Source and license

Frost Client is a modified version of Spectre and is released under the **GPL-3.0** ([LICENSE](LICENSE)). The jar keeps Spectre's license (`LICENSE_spectre`) and author credit, and includes `NOTICE_frost.txt` listing every change.

- `jar-tools/` contains the scripts and Java sources used to build the jars from Spectre 0.9.24 (`build.ps1`), and the tools that port the build to Minecraft 26.3 (`jar-tools/port`).
- `launcher/` is the Frost Launcher (Python + pywebview). The release workflow builds `Frost-Launcher.exe` from it.
- `website/` is the project website.
