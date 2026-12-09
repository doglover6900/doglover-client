# Doglover Client: paints the "Dog Pack" resource pack (new art, made by this script).
# Usage: python gen_dogpack.py <minecraft client jar> <out dir>
# The out dir becomes resourcepacks/dogpack/ inside the mod jar; the Dog Pack module switches it on and off.
# Heart and hunger icons reuse only the colours of the matching vanilla sprite, so every heart state
# (poisoned, withered, frozen, hardcore...) keeps its usual colour but is drawn as a paw; food icons become bones.
import io, json, os, sys, zipfile
from PIL import Image

MC, OUT = sys.argv[1], sys.argv[2]
jar = zipfile.ZipFile(MC)
TEX = 'assets/minecraft/textures/'
DST = os.path.join(OUT, 'assets', 'minecraft', 'textures')


def vanilla(path):
    return Image.open(io.BytesIO(jar.read(TEX + path))).convert('RGBA')


def save(im, path):
    p = os.path.join(DST, *path.split('/'))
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
    gold = {'o': hexc('6b3a10'), 'd': hexc('a8641c'), 'm': hexc('e0a13a'), 'h': hexc('ffd76a'), 'w': hexc('fff2b8'),
            'g': hexc('1fd36b'), 'n': hexc('3a1d08'), 'p': hexc('ff8fa0')}
    # Totem of Undying -> golden dog idol (floppy ears, emerald eyes, pink tongue)
    save(grid([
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
    ], gold), 'item/totem_of_undying.png')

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
    save(ball(hexc('d7ef3c'), hexc('a6c21f'), hexc('556610'), hexc('fbffe6')), 'item/snowball.png')
    save(ball(hexc('2fb59a'), hexc('1d7d6a'), hexc('0b3a31'), hexc('d9fff6')), 'item/ender_pearl.png')

    # Cookie -> dog biscuit (bone shaped)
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


def meta():
    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, 'pack.mcmeta'), 'w') as f:
        json.dump({'pack': {'description': 'Doglover Dog Pack: paws, bones, tennis balls and a dog sun',
                            'min_format': 88, 'max_format': 100}}, f, indent=2)
    icon = Image.new('RGBA', (64, 64), hexc('2a1630') + (255,))
    big = grid(PAW, {'o': hexc('6b3a10'), 'f': hexc('ffb347'), 's': hexc('e0892a'), 'l': hexc('ffe0a8')})
    icon.alpha_composite(big.resize((54, 54), Image.NEAREST), (5, 5))
    icon.save(os.path.join(OUT, 'pack.png'))


if __name__ == '__main__':
    import shutil
    shutil.rmtree(OUT, ignore_errors=True)
    meta()
    h, f = hud_icons()
    crosshair(); items(); particles(); path_prints(); sun()
    n = sum(len(fs) for _, _, fs in os.walk(OUT))
    print('dog pack: %d files (%d heart and %d food sprites)' % (n, h, f))
