# Doglover Client: paints the "Dog Pack" resource pack (new art, made by this script).
# Usage: python gen_dogpack.py <minecraft client jar> <out dir>
# Every part is its own small pack, <out dir>/dogpack_<part>/, which becomes resourcepacks/dogpack_<part>/ inside
# the mod jar; the Dog Pack module has one on/off setting per part and switches the matching packs on and off.
# Heart and hunger icons reuse only the colours of the matching vanilla sprite, so every heart state
# (poisoned, withered, frozen, hardcore...) keeps its usual colour but is drawn as a paw; food icons become bones.
import io, json, os, sys, zipfile
from PIL import Image

MC, OUT = sys.argv[1], sys.argv[2]
jar = zipfile.ZipFile(MC)
TEX = 'assets/minecraft/textures/'
CUR = None  # the part being painted; save() writes into its pack

# part id -> pack description (the module's setting names match these parts)
PARTS = {
    'hearts': 'Paw hearts', 'food': 'Bone hunger bar', 'crosshair': 'Paw crosshair', 'totem': 'Dog idol totem',
    'balls': 'Tennis-ball snowballs and ender pearls', 'biscuit': 'Dog biscuit cookies', 'sticks': 'Bone sticks',
    'particles': 'Paw heart particles', 'path': 'Paw prints on dirt paths', 'sun': 'Smiling dog sun',
    'bow': 'Bone bow and arrows', 'bowl': 'Dog bowl with kibble', 'collar': 'Collar-and-tag name tag',
    'helmet': 'Dog-ear iron helmet', 'bed': 'Brown dog bed',
}


def part(name):
    global CUR
    CUR = name
    meta(name)


def vanilla(path):
    return Image.open(io.BytesIO(jar.read(TEX + path))).convert('RGBA')


def save(im, path):
    p = os.path.join(OUT, 'dogpack_' + CUR, 'assets', 'minecraft', 'textures', *path.split('/'))
    os.makedirs(os.path.dirname(p), exist_ok=True)
    im.save(p)


def grid(rows, pal):
    """Pixel art from strings; '.' is transparent, other characters index the palette."""
    im = Image.new('RGBA', (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == im.width, (row, im.width)
        for x, ch in enumerate(row):
            if ch != '.':
                c = pal[ch]
                im.putpixel((x, y), c if len(c) == 4 else c + (255,))
    return im


def hexc(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def colours(im):
    """Fill, shade, highlight and outline colours of a vanilla HUD sprite."""
    count = {}
    for c in im.convert('RGBA').tobytes() and [im.getpixel((x, y)) for y in range(im.height) for x in range(im.width)]:
        if c[3] > 0:
            count[c[:3]] = count.get(c[:3], 0) + 1
    cs = sorted(count, key=lambda c: -count[c])
    outline = min(cs, key=lum)
    rest = [c for c in cs if c != outline] or [outline]
    fill = rest[0]
    shade = min(rest, key=lum)
    light = max(rest, key=lum)
    return fill, shade, light, outline


# 9x9 silhouettes: o = outline, f = fill, s = shade, l = light
PAW = [
    "..oo.oo..",
    ".olfoffo.",
    ".offoffo.",
    "oo.ooo.oo",
    "lfoffsofs",
    "ofoffffos",
    "..offffo.",
    "..offsso.",
    "...ooo...",
]
BONE = [
    ".........",
    ".........",
    ".oo...oo.",
    "olfoooffo",
    ".ofllffo.",
    "osfoooffo",
    ".oo...oo.",
    ".........",
    ".........",
]
# Bone colours for the hunger bar (cream bones; greenish while the Hunger effect is on).
BONE_COLS = {False: (hexc('e9e1c6'), hexc('b5aa86'), hexc('fffbea'), hexc('3b2a14')),
             True: (hexc('a9c07a'), hexc('6f8a46'), hexc('d8ecb0'), hexc('25330f'))}


def recolour(shape, cols, keep=None):
    fill, shade, light, outline = cols
    im = grid(shape, {'o': outline, 'f': fill, 's': shade, 'l': light})
    if keep is not None:  # half icons: keep only the columns the vanilla half icon uses
        for x in range(im.width):
            if not any(keep.getpixel((x, y))[3] for y in range(keep.height)):
                for y in range(im.height):
                    im.putpixel((x, y), (0, 0, 0, 0))
    return im


def hud_icons():
    names = [n for n in jar.namelist() if n.startswith(TEX + 'gui/sprites/hud/') and n.endswith('.png')]
    hearts = [n for n in names if '/hud/heart/' in n]
    food = [n for n in names if n.split('/')[-1].startswith('food_')]
    for n in hearts + food:
        part('hearts' if '/heart/' in n else 'food')
        rel = n[len(TEX):]
        base = os.path.basename(rel)[:-4]
        v = vanilla(rel)
        if v.size != (9, 9):
            continue
        if '/heart/' in rel:
            shape, cols = PAW, colours(v)
        else:
            shape = BONE
            cols = colours(v) if 'empty' in base else BONE_COLS['hunger' in base]
        save(recolour(shape, cols, keep=v if 'half' in base else None), rel)
    return len(hearts), len(food)

def crosshair():
    """Optional paw crosshair (off by default in the module)."""
    v = vanilla('gui/sprites/hud/crosshair.png')
    im = Image.new('LA', v.size, (0, 0))
    paw = ["..x.x..",
           ".......",
           "x.....x",
           "..xxx..",
           ".xxxxx.",
           ".xxxxx.",
           "..x.x.."]
    ox = (v.width - 7) // 2
    oy = (v.height - 7) // 2
    for y, row in enumerate(paw):
        for x, ch in enumerate(row):
            if ch == 'x':
                im.putpixel((ox + x, oy + y), (255, 255))
    save(im, 'gui/sprites/hud/crosshair.png')


def items():
    part('totem')
    gold = {'o': hexc('6b3a10'), 'd': hexc('a8641c'), 'm': hexc('e0a13a'), 'h': hexc('ffd76a'), 'w': hexc('fff2b8'),
            'g': hexc('1fd36b'), 'n': hexc('3a1d08'), 'p': hexc('ff8fa0')}
    # Totem of Undying -> golden dog idol (floppy ears, emerald eyes, pink tongue)
    totem_img = grid([
        "................",
        "....oooooooo....",
        "..oodmmhhmmdoo..",
        ".oddohhwwhhoddo.",
        "oddoohhhhhhooddo",
        "oddohhhhhhhhoddo",
        "oddohgghhgghoddo",
        "oddohgnhhgnhoddo",
        "oddommhhhhmmoddo",
        ".oddmhwwwwhmddo.",
        "..odmwwnnwwmdo..",
        "...omwwnnwwmo...",
        "...odmwwwwmdo...",
        "....oddppddo....",
        ".....ooppoo.....",
        "......oooo......",
    ], gold)
    # Doglover: drawn at half size (16px idol centred on a 32px canvas) - the full-size idol covered too much of the screen
    small = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    small.paste(totem_img, (8, 8), totem_img)
    save(small, 'item/totem_of_undying.png')

    def ball(core, shade, dark, seam):
        rows = [
            "................",
            "................",
            ".....oooooo.....",
            "....occccccco...",
            "...occcsscccco..",
            "..occcsccscccco.",
            "..occsccccsccco.",
            "..occsccccscdco.",
            "..ocdcsccccscdo.",
            "..occdcsccsccdo.",
            "..occcdcsscdcdo.",
            "...occcddcddco..",
            "....odddddddo...",
            ".....oooooo.....",
            "................",
            "................",
        ]
        rows = [r[:16].ljust(16, '.') for r in rows]
        return grid(rows, {'o': dark, 'c': core, 's': seam, 'd': shade})

    # Snowball -> tennis ball; Ender Pearl -> teal tennis ball
    part('balls')
    save(ball(hexc('d7ef3c'), hexc('a6c21f'), hexc('556610'), hexc('fbffe6')), 'item/snowball.png')
    save(ball(hexc('2fb59a'), hexc('1d7d6a'), hexc('0b3a31'), hexc('d9fff6')), 'item/ender_pearl.png')

    # Cookie -> dog biscuit (bone shaped)
    part('biscuit')
    biscuit = {'o': hexc('5a2d0c'), 'b': hexc('b46a2c'), 'l': hexc('d89a55'), 'd': hexc('8a4a1a'), 'k': hexc('6b3510')}
    save(grid([
        "................",
        "................",
        "................",
        "..ooo......ooo..",
        ".oblbo....obbbo.",
        ".obbbboooobbbbo.",
        "..obbbbbbbbkbo..",
        "...obkbbbbbbo...",
        "..obbbbbkbbbbo..",
        ".obdbbddddbbdbo.",
        ".obddo....odddo.",
        "..ooo......ooo..",
        "................",
        "................",
        "................",
        "................",
    ], biscuit), 'item/cookie.png')

    # Stick -> slim bone
    part('sticks')
    bonec = {'o': hexc('6e6650'), 'w': hexc('f3eedb'), 's': hexc('c9c0a1')}
    save(grid([
        "............oo..",
        "...........owwo.",
        "...........owswo",
        "..........owsoo.",
        ".........owso...",
        "........owso....",
        ".......owso.....",
        "......owso......",
        ".....owso.......",
        "....owso........",
        "...owso.........",
        ".oowso..........",
        "owsswo..........",
        ".owwo...........",
        "..oo............",
        "................",
    ], bonec), 'item/stick.png')


def particles():
    save(grid([
        ".oo..oo.",
        "orfo.ofo",
        ".oo..oo.",
        "oo.oo.oo",
        "ofoffofo",
        ".offffo.",
        ".offsfo.",
        "..oooo..",
    ], {'o': hexc('5a0d12'), 'f': hexc('e8303a'), 'r': hexc('ff8a8f'), 's': hexc('a51d26')}), 'particle/heart.png')


def path_prints():
    im = vanilla('block/dirt_path_top.png')
    dark = (0, 0, 0, 0)
    prints = [(2, 3), (10, 10)]
    paw = ["x.x", ".x.", "xxx"]  # tiny print: two toes over a pad
    for px, py in prints:
        for y, row in enumerate(paw):
            for x, ch in enumerate(row):
                if ch == 'x':
                    c = im.getpixel((px + x, py + y))
                    im.putpixel((px + x, py + y), (int(c[0] * 0.72), int(c[1] * 0.72), int(c[2] * 0.72), 255))
    save(im, 'block/dirt_path_top.png')


def sun():
    v = vanilla('environment/celestial/sun.png')
    im = Image.new('RGBA', v.size, (0, 0, 0, 255))
    face = grid([
        "...oo......oo...",
        "..ohho....ohho..",
        ".ohhhoooooohhho.",
        ".ohhyyyyyyyyhho.",
        ".ohyyyyyyyyyyho.",
        "..oyyyyyyyyyyo..",
        "..oykyyyyyykyo..",
        "..oyyyyyyyyyyo..",
        "..oyyywwwwyyyo..",
        "..oyywwkkwwyyo..",
        "...oywwkkwwyo...",
        "...oyywwwwyyo...",
        "....oyyppyyo....",
        ".....oyppyo.....",
        "......oooo......",
        "................",
    ], {'o': hexc('c98a12'), 'h': hexc('e8a61e'), 'y': hexc('ffd84a'), 'w': hexc('fff6c8'), 'k': hexc('5c3a08'),
        'p': hexc('ff9aa8')})
    glow = Image.new('RGBA', v.size, (0, 0, 0, 255))
    cx = cy = v.width / 2 - 0.5
    for y in range(v.height):
        for x in range(v.width):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            a = max(0.0, 1 - d / 15.5) ** 2
            glow.putpixel((x, y), (int(70 * a), int(52 * a), int(10 * a), 255))
    glow.alpha_composite(face, ((v.width - 16) // 2, (v.height - 16) // 2))
    save(glow, 'environment/celestial/sun.png')


def ramp(cols, t):
    """Colour at t (0 dark .. 1 light) along a list of colours."""
    t = min(1.0, max(0.0, t)) * (len(cols) - 1)
    i = min(int(t), len(cols) - 2)
    f = t - i
    a, b = cols[i], cols[i + 1]
    return tuple(int(a[k] + (b[k] - a[k]) * f) for k in range(3))


def hue_of(c):
    import colorsys
    h, s, v = colorsys.rgb_to_hsv(c[0] / 255, c[1] / 255, c[2] / 255)
    return h * 360, s, v


def recolour_where(im, test, cols, lo=None, hi=None):
    """Repaint the pixels where test(rgb) is true along cols, keeping their light and dark."""
    px = [im.getpixel((x, y)) for y in range(im.height) for x in range(im.width)]
    ls = [lum(p) for p in px if p[3] and test(p)]
    if not ls:
        return im
    lo = min(ls) if lo is None else lo
    hi = max(ls) if hi is None else hi
    out = im.copy()
    for y in range(im.height):
        for x in range(im.width):
            p = im.getpixel((x, y))
            if p[3] and test(p):
                out.putpixel((x, y), ramp(cols, (lum(p) - lo) / max(1, hi - lo)) + (p[3],))
    return out


def woody(p):
    h, s, v = hue_of(p)
    return 15 <= h <= 50 and s > 0.25


BONE_RAMP = [hexc('6e6650'), hexc('b5aa86'), hexc('e9e1c6'), hexc('fffbea')]


def bone_bow_and_arrows():
    # Bow and its three pulling frames: the wooden limbs become bone; the string stays.
    for n in ['item/bow.png', 'item/bow_pulling_0.png', 'item/bow_pulling_1.png', 'item/bow_pulling_2.png']:
        save(recolour_where(vanilla(n), woody, BONE_RAMP), n)
    # Arrows: bone shaft (item and the flying arrow), flint tip and feathers unchanged.
    for n in ['item/arrow.png', 'entity/projectiles/arrow.png']:
        save(recolour_where(vanilla(n), woody, BONE_RAMP), n)


def dog_bowl():
    v = vanilla('item/bowl.png')
    red = [hexc('5a0d12'), hexc('a51d26'), hexc('e8303a'), hexc('ff8a8f')]
    im = recolour_where(v, lambda p: True, red)
    # Kibble on top: the bowl's inner (top) rows get brown bits.
    rows = [y for y in range(v.height) if any(v.getpixel((x, y))[3] for x in range(v.width))]
    top = rows[0]
    kib = [hexc('6b3510'), hexc('8a4a1a'), hexc('b46a2c')]
    xs = [x for x in range(v.width) if v.getpixel((x, top + 1))[3]]
    for i, x in enumerate(xs[1:-1]):
        for dy in (0, 1):
            if v.getpixel((x, top + dy))[3] and (x + dy) % 2 == 0:
                im.putpixel((x, top + dy), kib[(x + i) % 3] + (255,))
    save(im, 'item/bowl.png')


def collar_tag():
    # Name tag -> red dog collar with a gold bone-shaped tag.
    save(grid([
        "................",
        ".....oooooo.....",
        "...oorrrrrroo...",
        "..orroooooorro..",
        ".orro......orro.",
        ".oro........oro.",
        "oro..........oro",
        "oro..........oro",
        "oro..........oro",
        ".oro........oro.",
        ".orro..ss..orro.",
        "..orroossoorro..",
        "...oorrggrroo...",
        ".....ogYYgo.....",
        "......oYYo......",
        ".....ogYYgo.....",
    ], {'o': hexc('3a0a0e'), 'r': hexc('d8303a'), 's': hexc('c9c9c9'), 'g': hexc('c98a12'), 'Y': hexc('ffd84a')}),
        'item/name_tag.png')


EAR = [hexc('4a2a10'), hexc('7a4a20'), hexc('a8692e')]


def dog_ear_helmet():
    # Item icon: the iron helmet with floppy brown ears on both sides.
    im = vanilla('item/iron_helmet.png')
    ear_l = ["oo.", "off", "ofs", "ofs", "offo", "oso", ".o."]
    for side in (0, 1):
        for y, row in enumerate(ear_l):
            for x, ch in enumerate(row):
                if ch == '.':
                    continue
                px = x if side == 0 else im.width - 1 - x
                py = 4 + y
                c = {'o': EAR[0], 'f': EAR[1], 's': EAR[2]}[ch]
                im.putpixel((px, py), c + (255,))
    save(im, 'item/iron_helmet.png')
    # Worn helmet (equipment layer): ears painted on the two side faces of the head box
    # (right side u0-8, left side u16-24, both v8-16), hanging down from the top edge.
    eq = vanilla('entity/equipment/humanoid/iron.png')
    face = ["ffffssff",
            "fssfffsf",
            "ffffffff",
            ".fssfff.",
            ".ffffsf.",
            "..fsff..",
            "..ffff..",
            "...ff..."]
    for u0 in (0, 16):
        for y, row in enumerate(face):
            for x, ch in enumerate(row):
                if ch != '.':
                    eq.putpixel((u0 + x, 8 + y), {'f': EAR[1], 's': EAR[2]}[ch] + (255,))
    save(eq, 'entity/equipment/humanoid/iron.png')


def dog_bed():
    # Red bed -> brown dog bed with a cream pillow and a paw print on the foot end.
    def reddish(p):
        h, s, v = hue_of(p)
        return (h < 20 or h > 330) and s > 0.35
    brown = [hexc('3a2210'), hexc('6b4020'), hexc('9a6233'), hexc('c48a4e')]
    for part in ['head_up', 'foot_up', 'head_east', 'foot_east', 'foot_south', 'head_west', 'foot_west']:
        n = 'block/red_bed_%s.png' % part
        im = recolour_where(vanilla(n), reddish, brown)
        if part == 'foot_up':
            pawc = {'o': hexc('3a2210'), 'f': hexc('e9c08a'), 's': hexc('d0a06a'), 'l': hexc('f6dcb4')}
            paw = grid(PAW, pawc)
            im.alpha_composite(paw, ((16 - 9) // 2, (16 - 9) // 2))
        save(im, n)


def paw_print_particle(path):
    """White paw print for the Paw Trail module (tinted in game); 16x16, toes at the top."""
    im = grid([
        "................",
        "....xx....xx....",
        "...xxxx..xxxx...",
        "...xxxx..xxxx...",
        "....xx....xx....",
        ".xx..........xx.",
        "xxxx........xxxx",
        "xxxx..xxxx..xxxx",
        ".xx..xxxxxx..xx.",
        ".....xxxxxx.....",
        "....xxxxxxxx....",
        "....xxxxxxxx....",
        "....xxxxxxxx....",
        ".....xxxxxx.....",
        "................",
        "................",
    ], {'x': (255, 255, 255)})
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path)


def meta(name):
    d = os.path.join(OUT, 'dogpack_' + name)
    if os.path.exists(os.path.join(d, 'pack.mcmeta')):
        return
    os.makedirs(d, exist_ok=True)
    with open(os.path.join(d, 'pack.mcmeta'), 'w') as f:
        json.dump({'pack': {'description': 'Doglover Dog Pack: ' + PARTS[name],
                            'min_format': 88, 'max_format': 100}}, f, indent=2)
    icon = Image.new('RGBA', (64, 64), hexc('2a1630') + (255,))
    big = grid(PAW, {'o': hexc('6b3a10'), 'f': hexc('ffb347'), 's': hexc('e0892a'), 'l': hexc('ffe0a8')})
    icon.alpha_composite(big.resize((54, 54), Image.NEAREST), (5, 5))
    icon.save(os.path.join(d, 'pack.png'))


if __name__ == '__main__':
    import shutil
    shutil.rmtree(OUT, ignore_errors=True)
    h, f = hud_icons()
    part('crosshair'); crosshair()
    items()
    part('particles'); particles()
    part('path'); path_prints()
    part('sun'); sun()
    part('bow'); bone_bow_and_arrows()
    part('bowl'); dog_bowl()
    part('collar'); collar_tag()
    part('helmet'); dog_ear_helmet()
    part('bed'); dog_bed()
    assert sorted(os.listdir(OUT)) == sorted('dogpack_' + p for p in PARTS), os.listdir(OUT)
    # not part of the pack: the Paw Trail module's print, always loaded from the mod's own assets
    paw_print_particle(os.path.join(os.path.dirname(os.path.abspath(OUT)), 'paw_print.png'))
    n = sum(len(fs) for _, _, fs in os.walk(OUT))
    print('dog pack: %d packs, %d files (%d heart and %d food sprites)' % (len(PARTS), n, h, f))
