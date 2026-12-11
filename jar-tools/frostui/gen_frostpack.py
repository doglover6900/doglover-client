# Frost Client: paints the "Frost Pack" resource pack (new art, made by this script).
# Usage: python gen_frostpack.py <minecraft client jar> <out dir>
# Every part is its own small pack, <out dir>/frostpack_<part>/, which becomes resourcepacks/frostpack_<part>/ inside
# the mod jar; the Frost Pack module has one on/off setting per part and switches the matching packs on and off.
# Heart icons become ice crystals (normal hearts turn icy blue, every other heart state keeps its usual colour) and
# food icons become mugs of hot cocoa. Only colours are read from the vanilla sprites; all shapes are drawn here.
import io, json, os, sys, zipfile
from PIL import Image

MC, OUT = sys.argv[1], sys.argv[2]
jar = zipfile.ZipFile(MC)
TEX = 'assets/minecraft/textures/'
CUR = None  # the part being painted; save() writes into its pack

# part id -> pack description (the module's setting names match these parts)
PARTS = {
    'hearts': 'Ice crystal hearts', 'food': 'Hot cocoa hunger bar', 'crosshair': 'Snowflake crosshair',
    'totem': 'Snowman totem', 'balls': 'Ice orb snowballs and frozen ender pearls', 'gingerbread': 'Gingerbread cookies',
    'canes': 'Candy cane sticks', 'particles': 'Snowflake heart particles', 'path': 'Snowy dirt paths',
    'sun': 'Frosty winter sun', 'bow': 'Ice bow and icicle arrows', 'cocoa': 'Hot cocoa bowl',
    'ornament': 'Christmas ornament name tag', 'hat': 'Santa hat iron helmet', 'bed': 'Frosty blue bed',
}


def part(name):
    global CUR
    CUR = name
    meta(name)


def vanilla(path):
    return Image.open(io.BytesIO(jar.read(TEX + path))).convert('RGBA')


def save(im, path):
    p = os.path.join(OUT, 'frostpack_' + CUR, 'assets', 'minecraft', 'textures', *path.split('/'))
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
    for c in [im.getpixel((x, y)) for y in range(im.height) for x in range(im.width)]:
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
CRYSTAL = [
    ".oo...oo.",
    "olloolfso",
    "olffoffso",
    "offlfffso",
    ".offlffo.",
    "..offso..",
    "...oso...",
    "....o....",
    ".........",
]
MUG = [
    "..l.l....",
    ".ollllo..",
    ".osssso..",
    ".offffooo",
    ".oflffo.o",
    ".oflffooo",
    ".offffo..",
    ".offffo..",
    "..oooo...",
]
ICE_HEART = (hexc('7fd4ff'), hexc('3f8fd0'), hexc('e6f7ff'), hexc('1c3d63'))
# hot cocoa: red mug, cocoa top, marshmallows; greenish while the Hunger effect is on
MUG_COLS = {False: (hexc('d8303a'), hexc('7a4a2a'), hexc('fff4f4'), hexc('3a1010')),
            True: (hexc('8fb04a'), hexc('4d6a22'), hexc('e8f5c8'), hexc('25330f'))}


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
            plain = base.replace('hardcore_', '') in ('full', 'half', 'full_blinking', 'half_blinking')
            shape, cols = CRYSTAL, ICE_HEART if plain else colours(v)
        else:
            shape = MUG
            cols = colours(v) if 'empty' in base else MUG_COLS['hunger' in base]
        save(recolour(shape, cols, keep=v if 'half' in base else None), rel)
    return len(hearts), len(food)


def crosshair():
    """Optional snowflake crosshair (off by default in the module)."""
    v = vanilla('gui/sprites/hud/crosshair.png')
    im = Image.new('LA', v.size, (0, 0))
    flake = ["x..x..x",
             ".x.x.x.",
             "..xxx..",
             "xxx.xxx",
             "..xxx..",
             ".x.x.x.",
             "x..x..x"]
    ox = (v.width - 7) // 2
    oy = (v.height - 7) // 2
    for y, row in enumerate(flake):
        for x, ch in enumerate(row):
            if ch == 'x':
                im.putpixel((ox + x, oy + y), (255, 255))
    save(im, 'gui/sprites/hud/crosshair.png')


SNOWMAN16 = [
    "................",
    "......hhhh......",
    "......hrrh......",
    "....hhhhhhhh....",
    ".....owwwwo.....",
    "....owkwwkwo....",
    "....owwwnnno....",
    ".....owwwwo.....",
    "....osssssso....",
    "...owwwswwwwo...",
    "..owwwwkwwwwwo..",
    "..owwwwwwwwwwo..",
    "..owwwwkwwwwwo..",
    "...owwwwwwwwo...",
    "....oooooooo....",
    "................",
]
SNOWMAN_PAL = {'o': hexc('5a7a99'), 'w': hexc('f4fbff'), 'k': hexc('1a2130'), 'n': hexc('ff8a2a'),
               's': hexc('d8303a'), 'h': hexc('1c2433'), 'r': hexc('d8303a')}


def items():
    # Totem of Undying -> snowman, drawn at half size (16px on a 32px canvas) so it doesn't cover the screen
    part('totem')
    small = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    sm = grid(SNOWMAN16, SNOWMAN_PAL)
    small.paste(sm, (8, 8), sm)
    save(small, 'item/totem_of_undying.png')

    def ball(core, shade, dark, glint):
        rows = [
            "................",
            "................",
            ".....oooooo.....",
            "....occggccco...",
            "...ocggcccccco..",
            "..occgcccccccco.",
            "..occcccccsccco.",
            "..occcccccsscdo.",
            "..ocdcccccscddo.",
            "..occdcccccccdo.",
            "..occcdccccdcdo.",
            "...occcddcddco..",
            "....odddddddo...",
            ".....oooooo.....",
            "................",
            "................",
        ]
        return grid(rows, {'o': dark, 'c': core, 'g': glint, 's': glint, 'd': shade})

    # Snowball -> glowing ice orb; Ender Pearl -> frozen pearl
    part('balls')
    save(ball(hexc('bfeaff'), hexc('6fb4e0'), hexc('1c3d63'), hexc('ffffff')), 'item/snowball.png')
    save(ball(hexc('8fe8f0'), hexc('3fa8c0'), hexc('0b3a4a'), hexc('e6ffff')), 'item/ender_pearl.png')

    # Cookie -> gingerbread man with icing and a red button
    part('gingerbread')
    save(grid([
        "................",
        "......oooo......",
        ".....obbbbo.....",
        ".....obkbko.....",
        ".....obwwbo.....",
        "...ooobbbbooo...",
        "..obbbbwbbbbbo..",
        "...oooobRbooo...",
        "......obbbo.....",
        ".....obbRbbo....",
        ".....obbbbbo....",
        "....obbbobbbo...",
        "....obbo.obbo...",
        "...obbo...obbo..",
        "...oww.....wwo..",
        "................",
    ], {'o': hexc('5a2d0c'), 'b': hexc('c07a3a'), 'k': hexc('2a1608'), 'w': hexc('ffffff'), 'R': hexc('e8303a')}),
        'item/cookie.png')

    # Stick -> candy cane
    part('canes')
    save(grid([
        "........oooo....",
        ".......orwrwo...",
        "......orwoowro..",
        "......owo..orwo.",
        ".....orwo...owo.",
        ".....owro...oro.",
        "....orwo.....o..",
        "....owro........",
        "...orwo.........",
        "...owro.........",
        "..orwo..........",
        "..owro..........",
        ".orwo...........",
        ".owro...........",
        ".oro............",
        "..o.............",
    ], {'o': hexc('6a1018'), 'r': hexc('e8303a'), 'w': hexc('ffffff')}), 'item/stick.png')


def particles():
    save(grid([
        "w..w..w.",
        ".w.w.w..",
        "..www...",
        "wwwlwww.",
        "..www...",
        ".w.w.w..",
        "w..w..w.",
        "........",
    ], {'w': hexc('cfeeff'), 'l': hexc('ffffff')}), 'particle/heart.png')


def snowy_path():
    """Dirt path top dusted with snow: about half the pixels drift toward white."""
    im = vanilla('block/dirt_path_top.png')
    for y in range(im.height):
        for x in range(im.width):
            h = (x * 73856093 ^ y * 19349663) & 255
            if h < 120:
                c = im.getpixel((x, y))
                k = 0.55 + (h & 31) / 100
                im.putpixel((x, y), tuple(int(c[i] + (245 - c[i]) * k) for i in range(3)) + (255,))
    save(im, 'block/dirt_path_top.png')


def sun():
    """Pale winter sun: an ice-white disc with a soft blue glow and a tiny snowflake in the middle."""
    v = vanilla('environment/celestial/sun.png')
    im = Image.new('RGBA', v.size, (0, 0, 0, 255))
    cx = cy = v.width / 2 - 0.5
    for y in range(v.height):
        for x in range(v.width):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if d < 6.5:
                c = (236, 248, 255)
            elif d < 8:
                c = (170, 220, 250)
            else:
                a = max(0.0, 1 - (d - 8) / 8) ** 2
                c = (int(60 * a), int(110 * a), int(150 * a))
            im.putpixel((x, y), c + (255,))
    flake = grid(["x.x.x", ".xxx.", "xx.xx", ".xxx.", "x.x.x"], {'x': hexc('7fbfe8')})
    im.alpha_composite(flake, (int(cx) - 2, int(cy) - 2))
    save(im, 'environment/celestial/sun.png')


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
    """Repaint the pixels where test(rgba) is true along cols, keeping their light and dark."""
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


ICE_RAMP = [hexc('1c3d63'), hexc('3f8fd0'), hexc('9fdcff'), hexc('f2fbff')]
RED_RAMP = [hexc('4a0a0e'), hexc('a51d26'), hexc('e8303a'), hexc('ff8a8f')]


def ice_bow_and_arrows():
    # Bow and its three pulling frames: the wooden limbs become ice; the string stays.
    for n in ['item/bow.png', 'item/bow_pulling_0.png', 'item/bow_pulling_1.png', 'item/bow_pulling_2.png']:
        save(recolour_where(vanilla(n), woody, ICE_RAMP), n)
    # Arrows: icicle shaft (item and the flying arrow); flint tip and feathers unchanged.
    for n in ['item/arrow.png', 'entity/projectiles/arrow.png']:
        save(recolour_where(vanilla(n), woody, ICE_RAMP), n)


def cocoa_bowl():
    """Bowl -> red bowl of hot cocoa with marshmallows on top."""
    v = vanilla('item/bowl.png')
    im = recolour_where(v, lambda p: True, RED_RAMP)
    rows = [y for y in range(v.height) if any(v.getpixel((x, y))[3] for x in range(v.width))]
    top = rows[0]
    cocoa = [hexc('5a3018'), hexc('7a4a2a')]
    xs = [x for x in range(v.width) if v.getpixel((x, top + 1))[3]]
    for i, x in enumerate(xs[1:-1]):
        for dy in (0, 1):
            if v.getpixel((x, top + dy))[3]:
                white = (x * 7 + dy * 3) % 5 == 0
                im.putpixel((x, top + dy), (hexc('ffffff') if white else cocoa[(x + dy) % 2]) + (255,))
    save(im, 'item/bowl.png')


def ornament_tag():
    # Name tag -> red Christmas ornament with a gold cap and band.
    save(grid([
        ".......oo.......",
        "......oggo......",
        ".....ogYYgo.....",
        ".....oooooo.....",
        "....orrrrrro....",
        "...orwwrrrrro...",
        "..orwrrrrrrrro..",
        "..orrrrrrrrrro..",
        "..oYYYYYYYYYYo..",
        "..orrrrrrrrrro..",
        "..orrrrrrrrrdo..",
        "...orrrrrrrdo...",
        "....orrrrrdo....",
        ".....oooooo.....",
        "................",
        "................",
    ], {'o': hexc('4a0a0e'), 'r': hexc('d8303a'), 'w': hexc('ffffff'), 'd': hexc('8a1a20'), 'g': hexc('c98a12'),
        'Y': hexc('ffd84a')}), 'item/name_tag.png')


def santa_hat_helmet():
    # Item icon: the iron helmet turns red with a white fur rim and a white pom-pom.
    im = vanilla('item/iron_helmet.png')
    out = recolour_where(im, lambda p: True, RED_RAMP)
    rows = [y for y in range(im.height) if any(im.getpixel((x, y))[3] for x in range(im.width))]
    fur = [hexc('c9d6e0'), hexc('ffffff')]
    for y in rows[-2:]:
        for x in range(im.width):
            if im.getpixel((x, y))[3]:
                out.putpixel((x, y), fur[(x + y) % 2] + (255,))
    for (x, y) in ((12, rows[0]), (13, rows[0]), (12, rows[0] + 1), (13, rows[0] + 1)):
        out.putpixel((x, y), hexc('ffffff') + (255,))
    save(out, 'item/iron_helmet.png')
    # Worn helmet (equipment layer): only the head box (u 0-32, v 0-16) turns red, with a white fur band along the
    # bottom row of every side face; the chestplate and boots in the same texture keep their iron look.
    eq = vanilla('entity/equipment/humanoid/iron.png')
    head = eq.crop((0, 0, 32, 16))
    head = recolour_where(head, lambda p: True, RED_RAMP)
    for x in range(32):
        for y in (14, 15):
            if head.getpixel((x, y))[3]:
                head.putpixel((x, y), fur[(x + y) % 2] + (255,))
    eq.paste(head, (0, 0))
    save(eq, 'entity/equipment/humanoid/iron.png')


def frosty_bed():
    # Red bed -> icy blue bed with a white snowflake on the foot end.
    def reddish(p):
        h, s, v = hue_of(p)
        return (h < 20 or h > 330) and s > 0.35
    blue = [hexc('1c3d63'), hexc('2b6fa8'), hexc('5fa8d8'), hexc('9fdcff')]
    flake = grid(["x...x...x", ".x..x..x.", "..x.x.x..", "...xxx...", "xxxxlxxxx", "...xxx...", "..x.x.x..",
                  ".x..x..x.", "x...x...x"], {'x': hexc('e6f7ff'), 'l': hexc('ffffff')})
    for side in ['head_up', 'foot_up', 'head_east', 'foot_east', 'foot_south', 'head_west', 'foot_west']:
        n = 'block/red_bed_%s.png' % side
        im = recolour_where(vanilla(n), reddish, blue)
        if side == 'foot_up':
            im.alpha_composite(flake, ((16 - 9) // 2, (16 - 9) // 2))
        save(im, n)


def snow_print_particle(path):
    """White snowflake for the Snow Trail module (tinted in game); 16x16."""
    im = grid([
        "................",
        ".......x........",
        "....x..x..x.....",
        ".....x.x.x......",
        "..x...xxx...x...",
        "...x...x...x....",
        "....xx.x.xx.....",
        ".xxxxxxxxxxxxx..",
        "....xx.x.xx.....",
        "...x...x...x....",
        "..x...xxx...x...",
        ".....x.x.x......",
        "....x..x..x.....",
        ".......x........",
        "................",
        "................",
    ], {'x': (255, 255, 255)})
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path)


def meta(name):
    d = os.path.join(OUT, 'frostpack_' + name)
    if os.path.exists(os.path.join(d, 'pack.mcmeta')):
        return
    os.makedirs(d, exist_ok=True)
    with open(os.path.join(d, 'pack.mcmeta'), 'w') as f:
        json.dump({'pack': {'description': 'Frost Pack: ' + PARTS[name], 'min_format': 88, 'max_format': 100}}, f, indent=2)
    icon = Image.new('RGBA', (64, 64), hexc('0b1a2e') + (255,))
    big = grid(SNOWMAN16, SNOWMAN_PAL)
    icon.alpha_composite(big.resize((56, 56), Image.NEAREST), (4, 4))
    icon.save(os.path.join(d, 'pack.png'))


if __name__ == '__main__':
    import shutil
    shutil.rmtree(OUT, ignore_errors=True)
    h, f = hud_icons()
    part('crosshair'); crosshair()
    items()
    part('particles'); particles()
    part('path'); snowy_path()
    part('sun'); sun()
    part('bow'); ice_bow_and_arrows()
    part('cocoa'); cocoa_bowl()
    part('ornament'); ornament_tag()
    part('hat'); santa_hat_helmet()
    part('bed'); frosty_bed()
    assert sorted(os.listdir(OUT)) == sorted('frostpack_' + p for p in PARTS), os.listdir(OUT)
    # not part of the pack: the Snow Trail module's snowflake, always loaded from the mod's own assets
    snow_print_particle(os.path.join(os.path.dirname(os.path.abspath(OUT)), 'snow_print.png'))
    n = sum(len(fs) for _, _, fs in os.walk(OUT))
    print('frost pack: %d packs, %d files (%d heart and %d food sprites)' % (len(PARTS), n, h, f))
