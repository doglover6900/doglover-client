# Doglover Client

A dog-themed build of [Spectre](https://github.com/cody-raves/Spectre) for Minecraft 26.2 and 26.3 (Fabric), by doglover6900.
Spectre is made by **cody-raves**. This build changes the name, theme colors, the Atmosphere "Dog Park" sky, the logo, the menu scene and the mascots, adds six modules, **Dog Pack**, **Paw Trail**, **Dog Sight** and **Dog Wardrobe** (Visuals; the wardrobe holds the 3D Character and Knife modules plus capes and tool skins) and **Media Base Finder** and **Entity Base Finder** (Base Raid), removes the Larp Blocks module, gives Spectre's **Sus Chunk Finder** a dog bark, a screen alert and a new chunk-square look, adds a **Galaxy** sky, gives **Anti Vanish** a screen alert, adds four 3D characters, thicker ESP tracers and a dog loading bar. Everything else is Spectre 0.9.24. See [NOTICE.txt](NOTICE.txt) for the full list of changes.

## Install

**Easiest (Windows):** download [Doglover-Launcher.exe](https://github.com/doglover6900/doglover-client/releases/latest/download/Doglover-Launcher.exe), open it and press **Install / Update**, then **Play**.
Windows may warn about an unrecognized app. Choose *More info*, then *Run anyway*.

Pick **26.2** or **26.3** in the launcher. It adds a "Doglover Client 26.2" or "Doglover Client 26.3" profile (Fabric) to the official Minecraft launcher, and downloads Fabric API, Simple Voice Chat and the matching jar from this release. 26.2 goes into `.minecraft/mods`; 26.3 gets its own game folder, `.minecraft/doglover-26.3`, so both versions can stay installed. Older copies of these mods are moved into a backup folder first.

**Dog Pack** turns on built-in dog textures, and every part has its own on/off switch in the module settings: paw hearts, a bone hunger bar, a paw crosshair (off by default), tennis-ball snowballs and ender pearls, a golden dog totem (drawn small so it doesn't cover your screen), bone sticks, a bone bow and arrows, dog biscuits, a dog bowl, a collar name tag, a dog-ear iron helmet, a dog bed, paw heart particles, paw-print dirt paths and a smiling dog sun. Turn the module off and the normal textures come back.

**Paw Trail** leaves fading paw prints on the ground where you walk (color, how long they last, size, and whether other players leave them too).

**Sus Chunk Finder** (Base Raid) has a new look: every sus chunk shows as a flat, see-through square that you can see through the ground, a few blocks below you. Strong finds are red, weaker ones purple to blue. You can change the alpha, the height (below you, at your feet or at sea level) or pick one colour. New defaults: Simulation Distance 4, Sensitivity 1, and kelp, vine and bee-nest clues off. **Dark Bark** plays a deep dog bark when a new sus chunk is found, and **Screen Alert** shows a small pop-up with the chunk's coordinates.

**Media Base Finder** (Base Raid) looks through the chunks you have loaded for the blocks people build bases with: concrete, quartz, glass, smooth stone, polished stone, stripped logs, froglights, shulker boxes, ender chests, beacons and netherite, diamond, emerald, gold, iron and lapis blocks. Pick your own list with **Blocks**. A chunk with at least **Min Blocks** of them gets the same see-through square as Sus Chunk Finder (red for the most, purple to blue for fewer). Valuable blocks such as netherite or diamond blocks, beacons, ender chests and shulker boxes count extra (**Valuable Block Weight**), so even a small stash shows up. It has tracers (colour by strength or one colour, adjustable width), a dog bark and a **Screen Alert** pop-up, and the squares can sit below you, at your feet, at the blocks or at sea level.

**Entity Base Finder** (Base Raid) finds bases from the entities players leave around them instead of blocks: item frames, armor stands, paintings, trading halls (lots of villagers in one chunk), tamed pets, name-tagged mobs, crowded animal pens, hopper, furnace and TNT minecarts, donkeys and llamas carrying chests, allays and (optionally) chest minecarts and display entities. Each kind has its own switch. A chunk that scores at least **Min Score** gets the same see-through square, tracers, bark and **Screen Alert** pop-up as Media Base Finder; the pop-up says what was found, for example "6 villagers at 120, -340". Villages and natural herds have a few villagers and animals per chunk, so only the extra ones count.

**Doglover Sky** (Visuals) has a new **Galaxy** sky palette: a deep indigo night with violet and pink nebula clouds. Your hand and held item now stay visible with any sky turned on, and the sky works in 26.3 too.

**Anti Vanish** (Donut) has a new **Screen Alert** setting: when it catches a player vanishing, their character (with their skin) runs across your screen with their name, and a dog barks.

**Dog Sight** (Visuals) is low graphics for the most FPS: fast leaves, no clouds, minimal particles, no smooth lighting and a shorter render distance (each one can be switched off in its settings). It also turns on the optional **Dog Sight PvP Pack**: lower fire, smaller held items and shield, clear glass and a clear pumpkin view. Turn it off and your own video settings come back.

**Dog Wardrobe** (Visuals) is one module for everything you wear. The **3D Character** and **Knife** modules now live inside it: pick a **Section** (Character, Knife, Cape or Tools) to see its options, and your old Knife and 3D Character settings carry over. It adds 18 **capes** (Paw Print, Bone, Doglover, Galaxy, Sunset, Tennis Ball, Frost, Royal, Lava, Rainbow, Matrix, Pizza, Camo, Lightning, Ocean, Checkered, Watermelon, Neon; also shown on an elytra) and 14 **skins for your pickaxe, axe, shovel, hoe and sword** (Bone, Golden Paw, Amethyst, Ruby, Frost, Galaxy, Candy, Lava, Emerald, Rainbow, Toxic, Obsidian, Neon, Pure Gold) that show in your hand, in third person and in your inventory. Only you see them.

The 3D Character part has eleven new characters: **Dog**, **Husky**, **Pug**, **Corgi**, **Dalmatian**, **Robo Dog** (glowing eyes and an antenna), a walking **Hot Dog**, an **Astronaut**, a **Frog**, an **Alien** and a cartoon **Donald Trump**. Detail now starts on High.

**Pet** (Visuals) gives you a pet that follows you around. Pick a dog, cat, fox, parrot, bee, allay, axolotl, frog, rabbit, pig, chicken, panda, armadillo, copper golem, turtle or sniffer, give it a name, make it a baby, and choose a coat and collar colour for dogs and cats. It runs after you, flying pets hover next to you, and it sits down when you stand still. Only you see it: it isn't sent to the server, and it can't be hit, pushed or clicked.

**Amethyst Bypass** has a new **Min Growth** setting (Any, Medium+, Large+ or Full Cluster) so it only picks up buds that are grown that much. **Xray** now works with Sodium too (Spectre used to switch it off); with Sodium the blocks you don't list are hidden instead of faded.

Tracers in every module that has them (ESP, Tracers, Storage ESP, Item ESP, Block ESP, the chunk and ore finders) are thicker (2.5 pixels; every one of those modules has a **Tracer Width** slider, and they all set the same width), and they keep drawing while the module menu or HUD editor is open.

The main menu and loading screens show the night scene from the website (moon, stars, pines and floating paws), and the loading bar is a paw-print trail with a dog chasing a dog bone.

All of this works the same in 26.2 and 26.3.

The 26.3 build is a port of the 26.2 build with every feature and the same look. Features that Minecraft 26.3 broke were rewritten for it; [NOTICE.txt](NOTICE.txt) lists them.

**By hand:** install Fabric Loader for your Minecraft version and put the jar, Fabric API and Simple Voice Chat in your mods folder. Minecraft 26.2: [doglover-client.jar](https://github.com/doglover6900/doglover-client/releases/latest/download/doglover-client.jar) (Fabric Loader 0.19.3+). Minecraft 26.3: [doglover-client-26.3.jar](https://github.com/doglover6900/doglover-client/releases/latest/download/doglover-client-26.3.jar) (Fabric Loader 0.20.1+, Fabric API 0.169.0+). You need Java 25 or newer (the official launcher includes it).

Other installers: `Doglover6900Installer.ps1` (paste into PowerShell) and `Doglover6900Installer.py` (any system with Python 3.8+).

## Files

| Path | What it is |
| --- | --- |
| `release/doglover-client.jar.part1`, `.part2` | The Minecraft 26.2 jar in two pieces. The workflow joins them, checks the `.sha256` and attaches `doglover-client.jar` to each release |
| `release/doglover-client-26.3.jar.part1`, `.part2` | The Minecraft 26.3 jar, attached as `doglover-client-26.3.jar` the same way |
| `Doglover-Launcher.py` | Source of Doglover-Launcher.exe (Tk app with Install and Play buttons) |
| `Doglover6900Installer.py` / `.ps1` | Console installers |
| `jar-tools/gen.py`, `jar-tools/patch.py`, `jar-tools/build.ps1` | Scripts that turn the original Spectre 0.9.24 jar into this build |
| `jar-tools/dogui/` | The dog GUI art, the ASM patcher (`Patch.java`), the Dog Pack, Paw Trail, Dog Sight, 3D character, ESP, Sus Chunk and Anti Vanish extras source, the script that paints the Dog Pack (`gen_dogpack.py`), the one that makes the Dog Sight PvP pack (`gen_dogsight.py`) and the one that paints the menu night scene (`gen_night.py`) |
| `jar-tools/port/` | Tools and rules that turn the 26.2 jar into the 26.3 jar, plus the source of the new 26.3 classes (`compat/src`) |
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
On Windows, `.\jar-tools\build.ps1 <spectre-0.9.24.jar>` runs the whole chain: it compiles the dogui classes (including the Dog Pack and Paw Trail modules and the Sus Chunk extras, against Minecraft 26.2 and Fabric API), paints the Dog Pack with `dogui/gen_dogpack.py` and then runs `patch.py`.

The 26.3 jar is made from the 26.2 jar (needs JDK 25+, Minecraft 26.3 and Fabric API 0.169.0+26.3 installed):

```
.\jar-tools\port\port.ps1 -Jar doglover-client.jar -FabricApi fabric-api-0.169.0+26.3.jar -Check
```
