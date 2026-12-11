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
EXACT = {"Spectre Client": "Frost Client", "Spectre Hive Map": "Frost Hive Map"}
SUB = {"Minecraft \x01 - Spectre Client": "Minecraft \x01 - Frost Client"}
CLASS_EXACT = {
    "net/spectre/client/ClientBrand.class": {"Spectre": "Frost"},
    "net/spectre/client/module/impl/render/AtmosphereModule.class": {"Spectre": "Frostbite", "Spectre Sky": "Frost Sky"},
    "net/spectre/client/gui/LoadingScreens.class": {"SPECTRE": "FROST"},
    "net/spectre/client/gui/ClickGuiRenderer.class": {"SPECTRE": "FROST", "SPECTRE   /   YOUR WORKSPACE": "FROST   /   YOUR WORKSPACE"},
    "net/spectre/client/map/HiveMapScreen.class": {"SPECTRE": "FROST", "SPECTRE   /   YOUR WORKSPACE": "FROST   /   YOUR WORKSPACE"},
    "net/spectre/client/gui/HudRenderer.class": {"SPECTRE": "FROST"},
    "net/spectre/client/gui/ImGuiScreen.class": {"SPECTRE": "FROST"},
    "net/spectre/client/gui/HudEditorScreen.class": {"SPECTRE HUD Layout": "FROST HUD Layout"},
    "net/spectre/client/gui/SuspectPanel.class": {"SPECTRE / DISCOVERIES": "FROST / DISCOVERIES"},
    "net/spectre/client/gui/mainmenu/DuskEmblem.class": {"SPECTRE CLIENT": "FROST CLIENT"},
}
# classes rebuilt by frostui/Patch.java (ASM) and new classes/art, under newassets/
CLASS_DIR = NEW + 'classes/'
EXTRA = {'frost.sodium.mixins.json': NEW + 'frost.sodium.mixins.json',
         'frost.mixins.json': NEW + 'frost.mixins.json',
         'net/spectre/client/gui/FrostDecor.class': CLASS_DIR + 'net/spectre/client/gui/FrostDecor.class',
         'net/spectre/client/module/impl/render/FrostPackModule.class': CLASS_DIR + 'net/spectre/client/module/impl/render/FrostPackModule.class',
         'net/spectre/client/module/impl/render/SnowTrailModule.class': CLASS_DIR + 'net/spectre/client/module/impl/render/SnowTrailModule.class',
         'net/spectre/client/module/impl/render/SnowTrailModule$SnowPrint.class': CLASS_DIR + 'net/spectre/client/module/impl/render/SnowTrailModule$SnowPrint.class',
         'net/spectre/client/module/FrostSusChunk.class': CLASS_DIR + 'net/spectre/client/module/FrostSusChunk.class',
    'net/spectre/client/module/FrostVanishFx.class': CLASS_DIR + 'net/spectre/client/module/FrostVanishFx.class',
         'assets/spectre/textures/particle/snow_print.png': NEW + 'snow_print.png'}
# the Frost Pack parts (frostui/gen_frostpack.py) go in as resourcepacks/frostpack_<part>/
for _d, _, _fs in os.walk(NEW + 'frostpack'):
    for _f in _fs:
        _src = os.path.join(_d, _f)
        EXTRA['resourcepacks/' + os.path.relpath(_src, NEW + 'frostpack').replace(os.sep, '/')] = _src
# the Frost Sight PvP pack (frostui/gen_frostsight.py) goes in as resourcepacks/frostsight_pvp/
for _d, _, _fs in os.walk(NEW + 'frostsight'):
    for _f in _fs:
        _src = os.path.join(_d, _f)
        EXTRA['resourcepacks/' + os.path.relpath(_src, NEW + 'frostsight').replace(os.sep, '/')] = _src
# the Frost Wardrobe art (frostui/gen_wardrobe.py) goes in under assets/spectre/ (tool skin item models, cape textures)
for _d, _, _fs in os.walk(NEW + 'wardrobe'):
    for _f in _fs:
        _src = os.path.join(_d, _f)
        EXTRA['assets/spectre/' + os.path.relpath(_src, NEW + 'wardrobe').replace(os.sep, '/')] = _src
# every other new Frost class compiled into newassets/classes (FrostEsp, FrostSightModule, FrostCharacters...)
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
    "Frost Client spectral sun": "Frost Client glow sun",
    "A ghost hood, wraith cowl or spectral halo for your player model.": "A ghost hood, wraith cowl or glowing halo for your player model.",
    "Spectral ghost and stardust particles for totem pops, projectiles and footsteps.": "Glowing ghost and stardust particles for totem pops, projectiles and footsteps.",
    ".gg/spectre": "Frost Client",
}
LANG = {'key.spectre.open_gui': 'Open Frost Client', 'key.category.spectre.controls': 'Frost Client'}
def sgn(v): return v - (1 << 32) if v >= (1 << 31) else v
INT_PATCH = {
    "net/spectre/client/config/ThemeStore.class": {-11084597: sgn(0xFF7FD4FF), -15195600: sgn(0xFF101C2C), -15722461: sgn(0xFF0A1220)},
    "net/spectre/client/gui/ClickGuiRenderer.class": {-624588: sgn(0xFF7FD4FF), -3690448: sgn(0xFFB07BFF), 8048116: 0xFFDC9F},
    "net/spectre/client/map/HiveMapScreen.class": {8048116: 0xFFDC9F},
    "net/spectre/client/gui/GuiPalette.class": {-624588: sgn(0xFF7FD4FF), -486564: sgn(0xFFA8E2FF)},
    # Accounts / Proxies panel and menu text: Spectre's amber, gold, cream and brown become ice, frost and slate
    **{"net/spectre/client/gui/mainmenu/" + _c + ".class": {
        -871878: sgn(0xFF7FD4FF), -1326998: sgn(0xFFBFE6FF), -923950: sgn(0xFFEAF4FF), -7372954: sgn(0xFF7F93AD),
        -4676216: sgn(0xFF9FB4CC), -16120059: sgn(0xFF050B16), -16053748: sgn(0xFF08101C), -15461610: sgn(0xFF0F1A2B),
        -1733516: sgn(0xFFF07A7A), -6501498: sgn(0xFF6FE0A8)}
       for _c in ("ConnectionsPanel", "DuskWidgets", "MultiplayerOverlay", "DuskMenu", "PlayerFaces")},
    "net/spectre/client/module/impl/render/AtmosphereModule.class": {657157: 0x050B1C, 2890512: 0x0E2A4A, 15239498: 0x2E7FB0, 16757306: 0x7FD4FF, 16730670: 0x5FFFC8, 16769200: 0xE6F7FF},
}

def rewrite(s):
    if s.startswith('SPECTRE / '): return 'FROST / ' + s[len('SPECTRE / '):]
    if 'Spectre' not in s: return s
    if s == 'Spectre' or s == 'SpectreClient': return s
    if 'SpectreProfile' in s or 'SpectreModule' in s: return s
    if not (' ' in s or s.startswith('[')): return s
    s = s.replace('[SpectreEventBus]', '[Frost Client EventBus]')
    s = s.replace('an Spectre', 'a Frost Client').replace('An Spectre', 'A Frost Client')
    s = s.replace('[Spectre+]', '[Frost Client]').replace('[Spectre]', '[Frost Client]')
    return s.replace('Spectre', 'Frost Client')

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

def snowflake(size, bg=None):
    """Frost logo: a six-armed ice-blue snowflake with a white core."""
    import math
    S = 4; W = size*S
    im = Image.new('RGBA', (W, W), bg or (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    ice = (127, 212, 255, 255); deep = (28, 79, 128, 255); white = (240, 250, 255, 255)
    c = W/2
    for col, th in ((deep, .12), (ice, .075)):
        w = max(1, int(W*th))
        for i in range(6):
            a = math.pi/2 + i*math.pi/3
            ex, ey = c + math.cos(a)*W*.44, c - math.sin(a)*W*.44
            d.line([(c, c), (ex, ey)], fill=col, width=w)
            for k in (.55, .78):
                bx, by = c + math.cos(a)*W*.44*k, c - math.sin(a)*W*.44*k
                for s in (-1, 1):
                    b2 = a + s*.75; L = W*.14*(1.25-k)
                    d.line([(bx, by), (bx + math.cos(b2)*L, by - math.sin(b2)*L)], fill=col, width=w)
    r = W*.11; d.ellipse([c-r, c-r, c+r, c+r], fill=white, outline=deep, width=max(1, int(W*.03)))
    return im.resize((size, size), Image.LANCZOS)

def png(im):
    buf = io.BytesIO(); im.save(buf, 'PNG', optimize=True); return buf.getvalue()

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
        j['name'] = 'Frost Client'
        j['description'] = 'Frost Client is a winter-themed build of Spectre (GPL-3.0). Original client by cody-raves.'
        j['contributors'] = j.get('contributors', []) + ['Frost Client (winter theme, modifications)']
        j['mixins'] = j['mixins'] + ['frost.sodium.mixins.json', 'frost.mixins.json']
        data = json.dumps(j, separators=(',', ':')).encode()
        changed[fn] = 1
    elif fn == 'assets/spectre/textures/gui/logo.png' or (fn.startswith('assets/spectre/icons/icon_') and fn.endswith('.png')):
        w, h = Image.open(io.BytesIO(data)).size
        data = png(snowflake(w)); changed[fn] = 1
    elif fn.startswith('assets/spectre/textures/gui/') and os.path.isfile(NEW + fn[len('assets/spectre/textures/gui/'):]):
        data = open(NEW + fn[len('assets/spectre/textures/gui/'):], 'rb').read(); changed[fn] = 1
    ni = zipfile.ZipInfo(fn, date_time=info.date_time); ni.compress_type = info.compress_type; ni.external_attr = info.external_attr
    zout.writestr(ni, data)
for fn, src in EXTRA.items():
    zout.writestr(zipfile.ZipInfo(fn, date_time=(2026, 12, 8, 0, 0, 0)), open(src, 'rb').read(), compress_type=zipfile.ZIP_DEFLATED)
    changed[fn] = 1
zout.writestr('NOTICE_frost.txt', 'Frost Client is a modified build of Spectre 0.9.24 by cody-raves, licensed GPL-3.0-only (see LICENSE_spectre).\nOriginal source: https://github.com/cody-raves/Spectre\n\nModified for Frost Client, 2026-12. Changes:\n- Display name "Spectre Client" changed to "Frost Client" (window title, logs, UI text, keybind names, headings)\n- "Spectre Hive Map" renamed "Frost Hive Map"; Atmosphere module renamed "Frost Sky", its "Spectre" palette renamed\n  "Frostbite" with icy night colours; new "Galaxy" palette\n- Default theme changed to an ice-blue accent with dark navy panels; logo and window icons replaced with a snowflake\n- fabric.mod.json name, description and contributors updated; "Spectral" cosmetics renamed "Glow"\n- New frost interface classes in frostui/src, wired in with ASM edits in frostui/Patch.java:\n  - FrostGui: a new module menu (header with a crystal logo, pill tabs, module tiles with switches, search, category\n    chips and a settings drawer) in place of ClickGuiRenderer.renderWorkspaceFrame / renderProfessionalWorkspace\n  - FrostMenu: a new centred title screen in place of DuskMenu.render, and a rounded ice look for the Accounts panel\n    (DuskWidgets helpers and ConnectionsPanel.draw)\n  - FrostDecor: the ghost mascot (WorkspaceMascot) is replaced by a crystal snowflake; crystal snowflakes fall on the\n    loading screen, the title screen, themed panels and the module menu; HUD cards get icy trim; the loading bar\n    becomes a frost line with a spinning snowflake\n- Main menu / loading backdrop repainted as a snowy sky with pine trees (frostui/gen_night.py); icons redrawn as\n  snowflakes (gen.py)\n- Snowfall (Visuals, new module): client-side snow falling around you\n- New modules (added to BuiltinModuleProvider.createModules with ASM):\n  - Frost Pack (Visuals): bundled resource packs, one per part (frostui/gen_frostpack.py): ice crystal hearts, hot cocoa\n    hunger bar, snowflake crosshair, snowman totem, ice orb snowballs, candy cane sticks, gingerbread cookies, ice bow,\n    cocoa bowl, ornament name tag, Santa hat helmet, frosty bed, snowflake particles, snowy paths, winter sun\n  - Snow Trail (Visuals): fading snowflakes where you walk\n  - Frost Sight (Visuals): high-FPS video settings plus an optional PvP pack (frostui/gen_frostsight.py)\n  - Frost Wardrobe (Visuals): takes over Knife and 3D Character; adds winter and Christmas capes and\n    pickaxe/axe/shovel/hoe/sword skins for your own player (FrostCapeMixin, FrostToolSkinMixin; art by frostui/gen_wardrobe.py)\n  - Media Base Finder and Entity Base Finder (Base Raid): mark chunks with many base blocks / base entities\n  - Pet (Visuals): a client-only animal that follows you\n  - PvP Bot (Combat): locks onto a target, moves around it (circle, zig-zag or straight), times hits at full charge with\n    optional jump crits and W-tap, picks your best sword and swaps to an axe against shields\n- 3D Character: ten new characters (FrostCharacters): Snowman, Santa Claus, Elf, Reindeer, Gingerbread Man, Penguin,\n  Polar Bear, Yeti, Nutcracker and Ice Knight; Detail defaults to High\n- Sus Chunk Finder (FrostSusChunk): "Ice Chime" sound, see-through chunk squares (Ground / below you / feet / sea level),\n  tracers, Screen Alert and new defaults\n- Anti Vanish (FrostVanishFx): optional Screen Alert showing the vanished player\'s character running across the screen\n- Tracers (FrostEsp): every module that draws tracers gets its own Tracer Width, and modules without a tracer colour get\n  Custom Tracer Color + Tracer Color; tracers also draw while the module menu or HUD editor is open\n- Amethyst Bypass: "Min Growth" setting (FrostAmethyst)\n- Xray works with Sodium (FrostSodiumMeshingMixin, FrostSodiumCullMixin; frost.sodium.mixins.json)\n- Frost Sky: sky dome and sun corona are redrawn from the GPU and rebuilt 20 / 60 times a second (FrostSky); SkyMesh.draw\n  passes a copy of the model-view matrix so the first-person hand stays visible\n- Larp Blocks removed from the module list (the class is still in the jar)\nThe mod id, Java packages, config folder and share-code prefixes are unchanged.\nThese changes were made by patching the compiled jar; the scripts used are published with the release.\n')
zout.close()
for k, v in sorted(changed.items()): print(v, k)
