import struct, zipfile, io, json, sys, os
NEW = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'newassets') + '/'
from PIL import Image, ImageDraw
import numpy as np

SRC = sys.argv[1]; OUT = sys.argv[2]

def parse(b):
    n = struct.unpack('>H', b[8:10])[0]; i = 10; cp = [None]*n; k = 1
    while k < n:
        t = b[i]
        if t == 1:
            l = struct.unpack('>H', b[i+1:i+3])[0]; cp[k] = (1, i, l); i += 3+l
        elif t in (3, 4): cp[k] = (t, i); i += 5
        elif t in (5, 6): cp[k] = (t,); i += 9; k += 1
        elif t in (7, 8, 16, 19, 20): cp[k] = (t, struct.unpack('>H', b[i+1:i+3])[0]); i += 3
        elif t in (9, 10, 11, 12, 17, 18): cp[k] = (t, struct.unpack('>H', b[i+1:i+3])[0], struct.unpack('>H', b[i+3:i+5])[0]); i += 5
        elif t == 15: cp[k] = (t,); i += 4
        else: raise Exception(t)
        k += 1
    return cp

# exact display strings to change; only utf8s referenced solely by String constants
EXACT = {"Spectre Client": "Doglover Client", "Spectre Hive Map": "Doglover Hive Map"}
SUB = {"Minecraft \x01 - Spectre Client": "Minecraft \x01 - Doglover Client"}
CLASS_EXACT = {
    "net/spectre/client/ClientBrand.class": {"Spectre": "Doglover"},
    "net/spectre/client/module/impl/render/AtmosphereModule.class": {"Spectre": "Dog Park", "Spectre Sky": "Doglover Sky"},
    "net/spectre/client/gui/LoadingScreens.class": {"SPECTRE": "DOGLOVER"},
    "net/spectre/client/gui/ClickGuiRenderer.class": {"SPECTRE": "DOGLOVER", "SPECTRE   /   YOUR WORKSPACE": "DOGLOVER   /   YOUR WORKSPACE"},
    "net/spectre/client/map/HiveMapScreen.class": {"SPECTRE": "DOGLOVER", "SPECTRE   /   YOUR WORKSPACE": "DOGLOVER   /   YOUR WORKSPACE"},
    "net/spectre/client/gui/HudRenderer.class": {"SPECTRE": "DOGLOVER"},
    "net/spectre/client/gui/ImGuiScreen.class": {"SPECTRE": "DOGLOVER"},
    "net/spectre/client/gui/HudEditorScreen.class": {"SPECTRE HUD Layout": "DOGLOVER HUD Layout"},
    "net/spectre/client/gui/SuspectPanel.class": {"SPECTRE / DISCOVERIES": "DOGLOVER / DISCOVERIES"},
    "net/spectre/client/gui/mainmenu/DuskEmblem.class": {"SPECTRE CLIENT": "DOGLOVER CLIENT"},
}
# classes rebuilt by dogui/Patch.java (ASM) and new classes/art, under newassets/
CLASS_DIR = NEW + 'classes/'
EXTRA = {'assets/spectre/textures/gui/dog_mascot.png': NEW + 'dog_mascot.png',
         'doglover.sodium.mixins.json': NEW + 'doglover.sodium.mixins.json',
         'doglover.mixins.json': NEW + 'doglover.mixins.json',
         'assets/spectre/textures/gui/dog_workspace_bg.png': NEW + 'dog_workspace_bg.png',
         'net/spectre/client/gui/DogDecor.class': CLASS_DIR + 'net/spectre/client/gui/DogDecor.class',
         'net/spectre/client/module/impl/render/DogPackModule.class': CLASS_DIR + 'net/spectre/client/module/impl/render/DogPackModule.class',
         'net/spectre/client/module/impl/render/PawTrailModule.class': CLASS_DIR + 'net/spectre/client/module/impl/render/PawTrailModule.class',
         'net/spectre/client/module/impl/render/PawTrailModule$PawPrint.class': CLASS_DIR + 'net/spectre/client/module/impl/render/PawTrailModule$PawPrint.class',
         'net/spectre/client/module/DogSusChunk.class': CLASS_DIR + 'net/spectre/client/module/DogSusChunk.class',
    'net/spectre/client/module/DogVanishFx.class': CLASS_DIR + 'net/spectre/client/module/DogVanishFx.class',
         'assets/spectre/textures/particle/paw_print.png': NEW + 'paw_print.png'}
# the Dog Pack parts (dogui/gen_dogpack.py) go in as resourcepacks/dogpack_<part>/
for _d, _, _fs in os.walk(NEW + 'dogpack'):
    for _f in _fs:
        _src = os.path.join(_d, _f)
        EXTRA['resourcepacks/' + os.path.relpath(_src, NEW + 'dogpack').replace(os.sep, '/')] = _src
# the Dog Sight PvP pack (dogui/gen_dogsight.py) goes in as resourcepacks/dogsight_pvp/
for _d, _, _fs in os.walk(NEW + 'dogsight'):
    for _f in _fs:
        _src = os.path.join(_d, _f)
        EXTRA['resourcepacks/' + os.path.relpath(_src, NEW + 'dogsight').replace(os.sep, '/')] = _src
# the Dog Wardrobe art (dogui/gen_wardrobe.py) goes in under assets/spectre/ (tool skin item models, cape textures)
for _d, _, _fs in os.walk(NEW + 'wardrobe'):
    for _f in _fs:
        _src = os.path.join(_d, _f)
        EXTRA['assets/spectre/' + os.path.relpath(_src, NEW + 'wardrobe').replace(os.sep, '/')] = _src
# every other new Doglover class compiled into newassets/classes (DogEsp, DogSightModule, DogloverCharacters...)
_orig_names = set(zipfile.ZipFile(SRC).namelist())
for _d, _, _fs in os.walk(CLASS_DIR):
    for _f in _fs:
        _rel = os.path.relpath(os.path.join(_d, _f), CLASS_DIR).replace(os.sep, '/')
        if _rel not in _orig_names and _rel not in EXTRA:
            EXTRA[_rel] = os.path.join(_d, _f)
# applied to the final text of every String constant (after the rules above)
POST = {
    "Spectral Hood": "Glow Hood", "Spectral Halo": "Glow Halo", "Spectral Pendant": "Glow Pendant",
    "Spectral Wisps": "Glow Wisps", "Spectral sun": "Glow sun",
    "Doglover Client spectral sun": "Doglover Client glow sun",
    "A ghost hood, wraith cowl or spectral halo for your player model.": "A ghost hood, wraith cowl or glowing halo for your player model.",
    "Spectral ghost and stardust particles for totem pops, projectiles and footsteps.": "Glowing ghost and stardust particles for totem pops, projectiles and footsteps.",
    ".gg/spectre": "Doglover Client",
}
LANG = {'key.spectre.open_gui': 'Open Doglover Client', 'key.category.spectre.controls': 'Doglover Client'}
def sgn(v): return v - (1 << 32) if v >= (1 << 31) else v
INT_PATCH = {
    "net/spectre/client/config/ThemeStore.class": {-11084597: sgn(0xFFFFB347), -15195600: sgn(0xFF1C1420), -15722461: sgn(0xFF140E1A)},
    "net/spectre/client/module/impl/render/AtmosphereModule.class": {657157: 0x0B0A1C, 2890512: 0x2A1630, 15239498: 0xC2603A, 16757306: 0xFFB347, 16730670: 0x8BE28F, 16769200: 0xFFE9CF},
}

def rewrite(s):
    if s.startswith('SPECTRE / '): return 'DOGLOVER / ' + s[len('SPECTRE / '):]
    if 'Spectre' not in s: return s
    if s == 'Spectre' or s == 'SpectreClient': return s
    if 'SpectreProfile' in s or 'SpectreModule' in s: return s
    if not (' ' in s or s.startswith('[')): return s
    s = s.replace('[SpectreEventBus]', '[Doglover Client EventBus]')
    s = s.replace('an Spectre', 'a Doglover Client').replace('An Spectre', 'A Doglover Client')
    s = s.replace('[Spectre+]', '[Doglover Client]').replace('[Spectre]', '[Doglover Client]')
    return s.replace('Spectre', 'Doglover Client')

def patch_ints(name, b):
    tbl = INT_PATCH.get(name)
    if not tbl: return b, 0
    cp = parse(b); b = bytearray(b); n = 0
    for e in cp:
        if e and e[0] == 3:
            v = sgn(struct.unpack('>I', bytes(b[e[1]+1:e[1]+5]))[0])
            if v in tbl:
                b[e[1]+1:e[1]+5] = struct.pack('>i', tbl[v]) if tbl[v] < 0 else struct.pack('>I', tbl[v]); n += 1
    return bytes(b), n

def patch_class(name, b):
    b, ni = patch_ints(name, b)
    try:
        cp = parse(b)
    except Exception:
        return b, 0
    n = len(cp)
    string_refs = {}; other_refs = set()
    for e in cp:
        if not e: continue
        if e[0] == 8: string_refs.setdefault(e[1], 0)
        elif e[0] in (7, 16, 19, 20): other_refs.add(e[1])
        elif e[0] in (9, 10, 11, 12): other_refs.update(e[1:])
        elif e[0] in (17, 18): other_refs.add(e[2])
    repl = {}
    table = dict(EXACT); table.update(CLASS_EXACT.get(name, {}))
    for idx in string_refs:
        e = cp[idx]
        if not e or e[0] != 1 or idx in other_refs: continue
        s = b[e[1]+3:e[1]+3+e[2]]
        try: s = s.decode('utf8')
        except Exception: continue
        if s in table: r = table[s]
        elif s in SUB: r = SUB[s]
        else: r = rewrite(s)
        r = POST.get(r, r)
        if r != s: repl[idx] = r
    if not repl: return b, ni
    out = bytearray(); pos = 0
    for idx in sorted(repl, key=lambda x: cp[x][1]):
        off = cp[idx][1]; l = cp[idx][2]
        out += b[pos:off]
        nb = repl[idx].encode('utf8')
        out += b'\x01' + struct.pack('>H', len(nb)) + nb
        pos = off + 3 + l
    out += b[pos:]
    return bytes(out), len(repl) + ni

def paw(size, bg=None):
    S = 4; W = size*S
    im = Image.new('RGBA', (W, W), bg or (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    amber = (255, 179, 71, 255); dark = (120, 62, 18, 255)
    def e(cx, cy, rx, ry, col):
        d.ellipse([(cx-rx)*W, (cy-ry)*W, (cx+rx)*W, (cy+ry)*W], fill=col)
    for col, dx, dy in ((dark, .012, .016), (amber, 0, 0)):
        e(.5+dx, .64+dy, .24, .19, col)
        e(.21+dx, .47+dy, .09, .125, col); e(.37+dx, .27+dy, .10, .14, col)
        e(.63+dx, .27+dy, .10, .14, col); e(.79+dx, .47+dy, .09, .125, col)
    return im.resize((size, size), Image.LANCZOS)

def png(im):
    buf = io.BytesIO(); im.save(buf, 'PNG', optimize=True); return buf.getvalue()

def backdrop(data):
    im = Image.open(io.BytesIO(data)).convert('RGB')
    hsv = np.array(im.convert('HSV'), dtype=np.int16)
    hsv[..., 0] = (hsv[..., 0] + 130) % 256   # rotate purple/blue dusk to amber
    out = Image.fromarray(hsv.astype(np.uint8), 'HSV').convert('RGB')
    return png(out)

zin = zipfile.ZipFile(SRC)
zout = zipfile.ZipFile(OUT, 'w')
changed = {}
for info in zin.infolist():
    data = zin.read(info.filename); fn = info.filename
    if fn.endswith('.class'):
        if os.path.isfile(CLASS_DIR + fn):
            data = open(CLASS_DIR + fn, 'rb').read(); changed[fn] = 1
        data, n = patch_class(fn, data)
        if n: changed[fn] = changed.get(fn, 0) + n
    elif fn == 'assets/spectre/lang/en_us.json':
        j = json.loads(data); j.update(LANG)
        data = (json.dumps(j, indent=2) + '\n').encode(); changed[fn] = 1
    elif fn == 'fabric.mod.json':
        j = json.loads(data)
        j['name'] = 'Doglover Client'
        j['description'] = 'Doglover Client is a dog-themed build of Spectre (GPL-3.0), modified by doglover6900. Original client by cody-raves.'
        j['contributors'] = j.get('contributors', []) + ['doglover6900 (dog theme, modifications)']
        j['mixins'] = j['mixins'] + ['doglover.sodium.mixins.json', 'doglover.mixins.json']
        data = json.dumps(j, separators=(',', ':')).encode()
        changed[fn] = 1
    elif fn == 'assets/spectre/textures/gui/logo.png' or (fn.startswith('assets/spectre/icons/icon_') and fn.endswith('.png')):
        w, h = Image.open(io.BytesIO(data)).size
        data = png(paw(w)); changed[fn] = 1
    elif fn.startswith('assets/spectre/textures/gui/') and os.path.isfile(NEW + fn[len('assets/spectre/textures/gui/'):]):
        data = open(NEW + fn[len('assets/spectre/textures/gui/'):], 'rb').read(); changed[fn] = 1
    ni = zipfile.ZipInfo(fn, date_time=info.date_time); ni.compress_type = info.compress_type; ni.external_attr = info.external_attr
    zout.writestr(ni, data)
for fn, src in EXTRA.items():
    zout.writestr(zipfile.ZipInfo(fn, date_time=(2026, 12, 8, 0, 0, 0)), open(src, 'rb').read(), compress_type=zipfile.ZIP_DEFLATED)
    changed[fn] = 1
zout.writestr('NOTICE_doglover.txt', (
    'Doglover Client is a modified build of Spectre 0.9.24 by cody-raves, licensed GPL-3.0-only (see LICENSE_spectre).\n'
    'Original source: https://github.com/cody-raves/Spectre\n\n'
    'Modified by doglover6900 on 2026-12-08. Changes:\n'
    '- Display name "Spectre Client" changed to "Doglover Client" (window title, logs, UI text)\n'
    '- "Spectre Hive Map" renamed "Doglover Hive Map"\n'
    '- Atmosphere module renamed "Doglover Sky"; its "Spectre" palette renamed "Dog Park" with amber/plum dusk colors\n'
    '- Default theme changed to an amber accent with warm dark panels\n'
    '- Logo and window icons replaced with a paw; menu backdrop, menu scene layers and ghost mascots replaced with dog art\n'
    '- fabric.mod.json name, description and contributors updated\n'
    '- "SPECTRE" headings (loading screen, module workspace, HUD bar, HUD editor, map, main-menu emblem) and keybind names changed to Doglover\n'
    '- The animated ghost mascot (WorkspaceMascot.drawRig/drawSplash) now draws a dog image via the new class DogDecor\n'
    '- The module workspace (ClickGuiRenderer.renderWorkspaceFrame) draws a dog-park backdrop via DogDecor\n'
    '- Themed surfaces (SurfaceBackground.draw: panels, cards, tab bar) get a faint paw-print pattern via DogDecor\n'
    '- GUI decorations are static (nothing follows the mouse) so panels stay easy to drag\n'
    '- Main menu and loading-screen backdrop repainted as the night scene from the Doglover website: moon, stars, pines, faint paws (dogui/gen_night.py); DuskScene.draw adds slowly floating paw prints\n'
    '- HUD cards (HudChrome.card) get a warm amber trim and a paw badge\n'
    '  (method bodies rewritten with ASM by dogui/Patch.java; DogDecor source is dogui/src)\n'
    '- New Visuals module "Dog Pack" (DogPackModule, added to BuiltinModuleProvider.createModules) turns on bundled resource packs,\n'
    '  one per part, each with its own on/off setting (resourcepacks/dogpack_<part>, painted by dogui/gen_dogpack.py): paw hearts,\n'
    '  a bone hunger bar, an optional paw crosshair (off by default), tennis-ball snowballs and ender pearls, a dog totem, bone sticks,\n'
    '  dog biscuits, a paw heart particle, paw prints on dirt paths, a dog sun, a bone bow and bone arrows, a red dog bowl with kibble,\n'
    '  a collar-and-tag name tag, a dog-ear iron helmet and a brown dog bed\n'
    '- New Visuals module "Paw Trail" (PawTrailModule, added to BuiltinModuleProvider.createModules) leaves fading paw prints\n'
    '  where you walk (client-side particles; texture assets/spectre/textures/particle/paw_print.png, painted by dogui/gen_dogpack.py)\n'
    '- Sus Chunk Finder (SusChunkFinderModule; calls added with ASM by dogui/Patch.java into the new class DogSusChunk) gets\n'
    '  optional settings: "Dark Bark" plays a deep dog bark (vanilla big-wolf bark and growl, pitched down) when a new sus chunk is\n'
    '  found, and "Chunk Squares" draws each flagged chunk as a flat, see-through 16x16 square shown through the ground, a few blocks\n'
    '  below you (or at your feet, or at sea level), red for the strongest finds through purple to blue for the weakest (alpha and\n'
    '  colour adjustable), and "Screen Alert" shows a small pop-up with the chunk\'s coordinates when a new one is found; new\n'
    '  defaults: Simulation Distance 4, Sensitivity 1, kelp / vine / bee-nest clues off\n'
    '- Doglover Sky (ASM edits by dogui/Patch.java): new "Galaxy" sky palette (deep indigo sky, violet and pink nebulae);\n'
    '  SkyMesh.draw passes a copy of the model-view matrix to DynamicUniforms.writeTransform (it passed the live stack, which\n'
    '  made the first-person hand and held item disappear while the sky was on); stars re-twinkle every 100 ms instead of 50 ms\n'
    '- Anti Vanish (AntiVanishModule; calls added with ASM into the new class DogVanishFx) gets an optional "Screen Alert":\n'
    '  the vanished player\'s character, drawn from their skin, runs across the screen with their name, and a dog barks\n'
    '- Dog Pack: the dog idol totem is drawn at half size; part changes are applied together after 1.5 s (one resource reload)\n'
    '- Menu backdrop veil lightened so the connecting / loading screens are not almost black\n'
    '- Loading screens (LoadingScreens.draw; ASM by dogui/Patch.java): the progress bar is drawn by DogDecor as a trail of\n'
    '  paw prints with a running dog chasing a dog bone at the end of the bar\n'
    '- ESP: new "Tracer Width" setting (new class DogEsp, called from EspModule\'s constructor); TracerEngine draws tracer\n'
    '  lines that many pixels wide (default 2.5) instead of exactly 1 pixel, for every module\'s tracers\n'
    '- Tracers (all modules): TracerEngine.beginFrame also draws tracers while the module menu or HUD editor is open\n'
    '  (DogEsp.screenOk); Spectre only allowed the chat screen\n'
    '- Tracer Width: the slider is also added to Tracers, Item ESP, Storage ESP, Block ESP, Block Entity Debug, Chunk Scanner,\n'
    '  Prime Chunk Finder, Player Bypass, Amethyst Bypass and Netherite Finder; all of them set the same width\n'
    '- Amethyst Bypass: new \"Min Growth\" setting (Any / Medium+ / Large+ / Full Cluster; new class DogAmethyst); its isBud and\n'
    '  isBudLight checks now skip buds that are less grown than that\n'
    '- Xray: works with Sodium. XrayModule no longer switches itself off when Sodium is installed; new mixins\n'
    '  DogSodiumMeshingMixin and DogSodiumCullMixin (doglover.sodium.mixins.json, only applied when Sodium is present) hide\n'
    '  non-listed blocks while Sodium builds chunks and draw every face of listed blocks; with Sodium, faded blocks are hidden\n'
    '- New Visuals module "Dog Wardrobe" (DogWardrobeModule, added to BuiltinModuleProvider.createModules): it takes over the\n'
    '  Knife and 3D Character modules (DogWardrobeModule.adopt removes them from the module list and shows their settings under\n'
    '  a Section picker; old Knife/3D Character settings are carried over once) and adds capes and pickaxe/axe/shovel/hoe/sword skins\n'
    '  for your own player only: DogCapeMixin (AvatarRenderer.extractRenderState) swaps your cape texture, DogToolSkinMixin\n'
    '  (ItemModelResolver.appendItemLayers) swaps your tools\' item models (doglover.mixins.json); the cape and tool art in\n'
    '  assets/spectre/ (textures/entity/dog_cape, textures/item/dog_*, models/item, items) is painted by dogui/gen_wardrobe.py\n'
    '- New Base Raid module "Media Base Finder" (MediaBaseFinderModule, added to BuiltinModuleProvider.createModules): scans\n'
    '  loaded chunks for a pickable list of popular base-building blocks and marks chunks with enough of them with the same\n'
    '  see-through chunk squares as Sus Chunk Finder, plus optional tracers, bark and a "Screen Alert" pop-up;\n'
    '  valuable blocks (netherite/diamond/emerald/gold/lapis blocks, beacons, ender chests, shulker boxes...) count extra\n'
    '- New Base Raid module "Entity Base Finder" (EntityBaseFinderModule, added to BuiltinModuleProvider.createModules): scores\n'
    '  each chunk from the entities your client can see (item frames, armor stands, paintings, packed villagers, tamed pets,\n'
    '  name-tagged mobs, crowded animal pens, hopper/furnace/TNT minecarts, chest donkeys/llamas, allays, display entities)\n'
    '  and marks chunks over "Min Score" with the same chunk squares, tracers, bark and "Screen Alert" as Media Base Finder\n'
    '- Larp Blocks module removed from the module list (DogWardrobeModule.adopt drops it; the class is still in the jar)\n'
    '- New Visuals module "Dog Sight" (DogSightModule, added to BuiltinModuleProvider.createModules): low-quality, high-FPS\n'
    '  video settings while it is on (your own settings are saved and put back when it turns off), plus an optional bundled\n'
    '  "Dog Sight PvP Pack" (resourcepacks/dogsight_pvp, made by dogui/gen_dogsight.py): lower fire, smaller and lower held\n'
    '  items and shield, clear glass, almost clear pumpkin and underwater overlays\n'
    '- 3D Character: four new built-in characters made with Spectre\'s character kit (new class DogloverCharacters, added to\n'
    '  CharacterCatalog with ASM): Dog, Husky, Pug and a cartoon Donald Trump; the Detail setting now defaults to High\n'
    '- dog18: seven more built-in characters (Corgi, Dalmatian, Robo Dog, Hot Dog, Astronaut, Frog, Alien), ten more capes\n'
    '  (Lava, Rainbow, Matrix, Pizza, Camo, Lightning, Ocean, Checkered, Watermelon, Neon), seven more tool skins (Lava,\n'
    '  Emerald, Rainbow, Toxic, Obsidian, Neon, Pure Gold) and a Sword slot in Dog Wardrobe\'s Tools section\n'
    '- New Visuals module \"Pet\" (PetModule, added to BuiltinModuleProvider.createModules): a pet that follows you. It is a\n'
    '  client-only copy of a vanilla animal (dog, cat, fox, parrot, bee, allay, axolotl, frog, rabbit, pig, chicken, panda,\n'
    '  armadillo, copper golem, turtle, sniffer) added to the client level with a negative entity id; it can\'t be clicked,\n'
    '  hit or pushed, the server never sees it, and Entity Base Finder ignores it\n'
    '- Doglover Sky: AtmosphereSky.renderDome and SkyScenery.sun are renamed (dogRenderDomeFull, dogSunFull) and replaced by\n'
    '  small methods (Patch.java) that redraw the sky dome and sun corona already on the GPU, rebuilding them only 20 and\n'
    '  60 times a second instead of every frame (new class DogSky)\n'
    '- dog21: Sus Chunk Finder gets tracers (DogSusChunk: Tracers, Tracer Color By Strength, Tracer Color). Sus Chunk, Media\n'
    '  Base and Entity Base Finder squares get a new \"Ground\" height (the chunk\'s own ground from the heightmap), now the\n'
    '  default under a new setting id; Media Base Finder no longer skips tracers and squares for found chunks near the edge of\n'
    '  your view distance. Pet: runs at your speed plus a catch-up push (up to 8 blocks a tick) and finds the ground below you\n'
    '- dog21: every module that draws tracers gets its own Tracer Width (DogEsp; was one shared slider), and modules\n'
    '  without a tracer colour option get Custom Tracer Color + Tracer Color. Patch.java wraps their onRender3D in\n'
    '  DogEsp.begin/end and passes the TracerEngine draw/stem colour through DogEsp.color\n'
    '- "Spectral" cosmetic names changed to "Glow" (Glow Hood/Halo/Pendant/Wisps/sun); FakeStats default text ".gg/spectre" changed to "Doglover Client"\n'
    'The mod id, Java packages, config folder and share-code prefixes are unchanged.\n'
    'These changes were made by patching the compiled jar; the scripts used (gen.py, patch.py) are published with the release.\n'))
zout.close()
for k, v in sorted(changed.items()): print(v, k)
