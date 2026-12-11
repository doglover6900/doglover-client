"""Paints the Frost Wardrobe art (original pixel art, drawn by code) into newassets/wardrobe/:
textures/item/frost_<tool>_<skin>.png (16x16), models/item + items JSON for each, and textures/entity/frost_cape/<cape>.png
(64x32). Winter and Christmas themed. patch.py puts everything under assets/spectre/ in the jar.
Usage: python -I gen_wardrobe.py [preview.png]"""
import json, math, os, random, sys
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'newassets', 'wardrobe')


def hexc(h, a=255):
    h = h.lstrip('#'); return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def mul(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (c[3],)


def lerp(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


# ---------- tool shapes: 'H' handle, 'J' joint, 'M' head ----------
def shape(tool):
    g = {}
    for x in range(1, 10):                       # diagonal handle, bottom-left to top-right
        g[(x, 15 - x)] = 'H'
    if tool == 'sword':                          # pommel, grip, cross guard and a two-pixel blade
        g = {(1, 14): 'J', (2, 13): 'H', (3, 12): 'H', (4, 11): 'H'}
        for q in ((3, 8), (4, 9), (5, 10), (6, 11), (7, 12)): g[q] = 'J'
        for x in range(6, 14):
            g[(x, 15 - x)] = 'M'
            if x < 13: g[(x, 14 - x)] = 'M'
        g[(14, 1)] = 'M'
        return g
    top = {'pickaxe': 9, 'axe': 9, 'shovel': 8, 'hoe': 9}[tool]
    for x in range(top + 1, 10): g.pop((x, 15 - x), None)
    g[(top, 15 - top)] = 'J'
    if tool == 'pickaxe':
        cx, cy = 4.0, 12.0
        for y in range(16):
            for x in range(16):
                r = math.hypot(x - cx, y - cy); a = math.degrees(math.atan2(y - cy, x - cx))
                if 8.6 <= r <= 10.4 and -84 <= a <= -6: g[(x, y)] = 'M'
    elif tool == 'axe':
        g.pop((9, 6), None); g[(10, 5)] = 'H'; g[(11, 4)] = 'J'
        for y in range(16):
            for x in range(16):
                d = (15 - (x + y)) / math.sqrt(2); s = (x - y) - 6.5
                if 0.6 < d <= 5.3 and abs(s) <= 1.6 + d * 0.62 and (x, y) not in g: g[(x, y)] = 'M'
    elif tool == 'shovel':
        cx, cy = 11.6, 3.4
        for y in range(16):
            for x in range(16):
                u = ((x - cx) + (y - cy)) / math.sqrt(2); v = ((x - cx) - (y - cy)) / math.sqrt(2)
                if abs(u) <= 2.4 and -3.0 <= v <= 2.6 and (abs(u) + max(0, v)) <= 4.2: g[(x, y)] = 'M'
    elif tool == 'hoe':
        for x in range(6, 13):
            g[(x, 3)] = 'M'; g[(x, 4)] = 'M'
        for y in (5, 6): g[(6, y)] = 'M'; g[(7, y)] = 'M'
        g[(6, 7)] = 'M'
    return g


# skin name -> colours and an optional pattern on the head
SKINS = {
    'ice':          dict(head='#9EE6FF', light='#FFFFFF', dark='#3F94C2', handle='#DDEFF7', hdark='#8FB0C2', joint='#FFFFFF'),
    'candy_cane':   dict(head='#FFFFFF', light='#FFFFFF', dark='#C9C9D6', handle='#FFFFFF', hdark='#E8344E', joint='#2FA84F', candy=True),
    'gingerbread':  dict(head='#C07A3A', light='#E8A868', dark='#7A4A1A', handle='#8A5A2A', hdark='#5A3418', joint='#FFFFFF', icing=True),
    'holly':        dict(head='#1F8A4C', light='#6FD69A', dark='#0E4A26', handle='#5A3A22', hdark='#33200F', joint='#E8303A', berries=True),
    'snowflake':    dict(head='#CFEFFF', light='#FFFFFF', dark='#6FA8D0', handle='#2B4A7A', hdark='#16294A', joint='#FFFFFF', flakes=True),
    'aurora':       dict(head='#2FE0B0', light='#C8FFF0', dark='#0E5A6A', handle='#1A1033', hdark='#0B0618', joint='#B07BFF', aurora=True),
    'glacier':      dict(head='#5FB8E8', light='#E6F7FF', dark='#1C4F80', handle='#2A3A4A', hdark='#141C24', joint='#9EE6FF'),
    'ornament':     dict(head='#D8303A', light='#FF9AA8', dark='#7E1024', handle='#F5C542', hdark='#A87908', joint='#F5C542', shine=True),
    'present':      dict(head='#2FA84F', light='#8FE0A8', dark='#13602A', handle='#E8303A', hdark='#8A1A20', joint='#F5C542', ribbon=True),
    'evergreen':    dict(head='#1F5E4A', light='#4FA888', dark='#0C2E24', handle='#6A4428', hdark='#3A2414', joint='#F4FBFF', snowcap=True),
    'starlight':    dict(head='#1C2A5A', light='#8FA8FF', dark='#0A1030', handle='#10183A', hdark='#060A1C', joint='#FFE27A', stars=True),
    'frostbite':    dict(head='#2B3F8A', light='#9FB8FF', dark='#101A40', handle='#0E1426', hdark='#05080F', joint='#7FD4FF'),
    'peppermint':   dict(head='#FFFFFF', light='#FFFFFF', dark='#D8D8E0', handle='#E8303A', hdark='#8A1A20', joint='#FFFFFF', swirl=True),
    'golden_star':  dict(head='#FFD23A', light='#FFF6C2', dark='#B07D00', handle='#1F5E4A', hdark='#0C2E24', joint='#FFFFFF'),
}


def hue(h):
    import colorsys
    r, g, b = colorsys.hsv_to_rgb(h % 1.0, 0.75, 1.0)
    return (int(r * 255), int(g * 255), int(b * 255), 255)


def tool_png(tool, skin):
    p = {k: (hexc(v) if isinstance(v, str) else v) for k, v in SKINS[skin].items()}
    g = shape(tool); img = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = img.load()
    rnd = random.Random(tool + skin)
    for (x, y), k in g.items():
        if k == 'H':
            c = p['handle']
            if p.get('candy') and (x % 2 == 0): c = p['hdark']
        elif k == 'J':
            c = p['joint']
        else:
            c = p['head']
            edge_l = (x - 1, y - 1) not in g or (x, y - 1) not in g
            edge_d = (x + 1, y + 1) not in g or (x, y + 1) not in g
            if edge_l: c = p['light']
            elif edge_d: c = p['dark']
            if p.get('candy') and (x + y) % 3 == 0: c = hexc('#E8303A')
            if p.get('swirl') and (x * 2 + y) % 5 < 2: c = hexc('#E8303A')
            if p.get('icing') and edge_l: c = hexc('#FFFFFF')
            if p.get('berries') and rnd.random() < 0.16: c = hexc('#E8303A')
            if p.get('flakes') and rnd.random() < 0.2: c = hexc('#FFFFFF')
            if p.get('aurora'): c = mul(lerp(hexc('#2FE0B0'), hexc('#B07BFF'), (x - y + 14) / 28), 1.15 if edge_l else 0.7 if edge_d else 1.0)
            if p.get('stars') and rnd.random() < 0.18: c = hexc(rnd.choice(['#FFFFFF', '#FFE27A', '#BFE3FF']))
            if p.get('shine') and (x + y) in (12, 13) and not edge_d: c = hexc('#FFFFFF')
            if p.get('ribbon') and (x == 10 or y == 5): c = hexc('#F5C542')
            if p.get('snowcap') and edge_l: c = hexc('#F4FBFF')
        px[x, y] = c
    outline = mul(p['hdark'], 0.55) if not p.get('candy') else hexc('#6E1F3B')
    for y in range(16):                            # dark outline around everything
        for x in range(16):
            if (x, y) in g: continue
            if any((x + dx, y + dy) in g for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                n = next(g[(x + dx, y + dy)] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if (x + dx, y + dy) in g)
                px[x, y] = mul(p['dark'], 0.6) if n == 'M' else outline
    return img


# ---------- capes (64x32, cape faces at (1,1) and (12,1), 10x16) ----------
FLAKE = ["X.X.X", ".XXX.", "XX.XX", ".XXX.", "X.X.X"]
TREE = ["....X....", "...XXX...", "..XXXXX..", "...XXX...", "..XXXXX..", ".XXXXXXX.", "..XXXXX..",
        ".XXXXXXX.", "XXXXXXXXX", "....T....", "....T...."]
SNOWMAN = ["..HHH..", "..HHH..", ".HHHHH.", "..WWW..", ".WKWKW.", ".WWNWW.", "..WWW..", ".WWWWW.", "WWWKWWW",
           "WWWWWWW", "WWWKWWW", ".WWWWW."]
STAR = ["..X..", ".XXX.", "XXXXX", ".X.X."]
DEER = ["X...X", "XX.XX", ".XXX.", ".XXX.", "..X..", ".XXX.", ".XNX."]
GINGER = ["..XX..", ".XWWX.", "..XX..", "XXXXXX", ".XRRX.", ".XXXX.", ".X..X.", "XX..XX"]


def stamp(px, pat, ox, oy, cols):
    if not isinstance(cols, dict): cols = {'X': cols}
    for j, row in enumerate(pat):
        for i, ch in enumerate(row):
            if ch in cols and 0 <= ox + i < 64 and 0 <= oy + j < 32: px[ox + i, oy + j] = cols[ch]


def cape_png(name):
    img = Image.new('RGBA', (64, 32), (0, 0, 0, 255)); px = img.load(); rnd = random.Random(name)

    def fill(fn):
        for y in range(32):
            for x in range(64): px[x, y] = fn(x, y)

    def faces(draw):                               # outer and inner face (mirrored) of the cape
        for fx, mirror in ((1, False), (12, True)):
            draw(fx, 1, mirror)

    W = hexc('#FFFFFF'); RED = hexc('#D8303A'); GRN = hexc('#1F8A4C'); GOLD = hexc('#F5C542')
    if name == 'snowflake':
        fill(lambda x, y: lerp(hexc('#2B6FA8'), hexc('#0E2A4A'), (y % 17) / 16))
        faces(lambda fx, fy, m: [stamp(px, FLAKE, fx + 1, fy + 2, W), stamp(px, FLAKE, fx + 4, fy + 9, hexc('#BFE8FF'))])
    elif name == 'candy_cane':
        fill(lambda x, y: RED if ((x + y) // 2) % 2 else W)
    elif name == 'christmas_tree':
        fill(lambda x, y: lerp(hexc('#0E1A3A'), hexc('#1A2E5A'), (y % 17) / 16))
        def tree(fx, fy, m):
            stamp(px, TREE, fx, fy + 3, {'X': GRN, 'T': hexc('#6A4428')})
            stamp(px, ["X"], fx + 4, fy + 2, GOLD)
            for (i, j, c) in ((3, 6, RED), (5, 8, GOLD), (2, 10, hexc('#3FA8FF')), (6, 11, RED), (4, 11, W)):
                px[fx + i, fy + j] = c
        faces(tree)
    elif name == 'santa':
        fill(lambda x, y: RED)
        def suit(fx, fy, m):
            for x in range(10):
                for y in (0, 1, 14, 15): px[fx + x, fy + y] = W
                px[fx + x, fy + 8] = hexc('#1A1A1A'); px[fx + x, fy + 9] = hexc('#1A1A1A')
            for (i, j) in ((4, 7), (5, 7), (4, 10), (5, 10), (3, 8), (6, 8), (3, 9), (6, 9)): px[fx + i, fy + j] = GOLD
        faces(suit)
    elif name == 'reindeer':
        fill(lambda x, y: lerp(hexc('#8A5A34'), hexc('#5A3418'), (y % 17) / 16))
        faces(lambda fx, fy, m: stamp(px, DEER, fx + 2 + (1 if m else 0), fy + 4, {'X': hexc('#E8D2B0'), 'N': RED}))
    elif name == 'gingerbread':
        fill(lambda x, y: hexc('#C07A3A') if (x * 3 + y * 5) % 11 else hexc('#B06A2A'))
        def gb(fx, fy, m):
            for x in range(10): px[fx + x, fy + 1] = W; px[fx + x, fy + 14] = W if x % 2 else hexc('#C07A3A')
            stamp(px, GINGER, fx + 2, fy + 4, {'W': W, 'R': RED, 'X': hexc('#E8A868')})
        faces(gb)
    elif name == 'ugly_sweater':
        def sweater(x, y):
            r = y % 17
            if r in (2, 14): return W
            if r in (3, 13): return GRN
            if 5 <= r <= 11 and (x + r) % 4 == 0 and (x - r) % 4 == 0: return W
            return RED
        fill(sweater)
        faces(lambda fx, fy, m: stamp(px, STAR, fx + 2 + (1 if m else 0), fy + 6, GOLD))
    elif name == 'northern_lights':
        def aurora(x, y):
            r = (y % 17) / 16
            band = math.sin(x * 0.35 + r * 5) * 0.5 + 0.5
            base = lerp(hexc('#050A1C'), hexc('#0E1A3A'), r)
            glow = lerp(hexc('#2FE0B0'), hexc('#B07BFF'), band)
            k = max(0.0, 1 - abs(r - 0.35 - 0.12 * math.sin(x * 0.5)) * 4)
            return lerp(base, glow, k)
        fill(aurora)
        for _ in range(40): px[rnd.randrange(64), rnd.randrange(32)] = W
    elif name == 'frozen':
        def ice(x, y):
            v = math.sin(x * 1.3 + y * 0.7) + math.sin(y * 1.1 - x * 0.6)
            return hexc('#E6F7FF') if v > 1.3 else hexc('#9EE6FF') if v > 0.2 else hexc('#5FB8E8') if v > -0.9 else hexc('#3F94C2')
        fill(ice)
    elif name == 'holly':
        fill(lambda x, y: hexc('#F4FBFF') if (y % 17) < 3 else hexc('#0E4A26'))
        def leaves(fx, fy, m):
            stamp(px, ["XX...XX", "XXX.XXX", ".XXXXX.", "..XRX..", "..RRR.."], fx + 1 + (1 if m else 0), fy + 6,
                  {'X': hexc('#2FA84F'), 'R': RED})
        faces(leaves)
    elif name == 'present':
        fill(lambda x, y: hexc('#2F5BD3'))
        def ribbon(fx, fy, m):
            for y in range(16): px[fx + 4, fy + y] = px[fx + 5, fy + y] = GOLD
            for x in range(10): px[fx + x, fy + 6] = px[fx + x, fy + 7] = GOLD
            stamp(px, ["XX..XX", "X.XX.X", "XX..XX"], fx + 2, fy + 2, hexc('#FFE27A'))
        faces(ribbon)
    elif name == 'snowman':
        fill(lambda x, y: lerp(hexc('#1C3D63'), hexc('#0B1A2E'), (y % 17) / 16))
        faces(lambda fx, fy, m: stamp(px, SNOWMAN, fx + 1 + (1 if m else 0), fy + 2,
                                      {'H': hexc('#1C2433'), 'W': W, 'K': hexc('#1A2130'), 'N': hexc('#FF8A2A')}))
        for _ in range(30): px[rnd.randrange(64), rnd.randrange(32)] = W
    elif name == 'blizzard':
        fill(lambda x, y: lerp(hexc('#C8D8E8'), hexc('#7A8FA8'), (y % 17) / 16))
        for _ in range(220):
            x, y = rnd.randrange(64), rnd.randrange(32)
            px[x, y] = W
            if x + 1 < 64 and y + 1 < 32: px[x + 1, y + 1] = hexc('#E6F0FA')
    elif name == 'icicle':
        def icicle(x, y):
            r = y % 17
            length = 4 + ((x * 7919) % 9)
            if r < length: return lerp(hexc('#E6F7FF'), hexc('#7FC8F0'), r / max(1, length))
            return lerp(hexc('#14284A'), hexc('#0A1428'), (r - length) / 16)
        fill(icicle)
    elif name == 'starry_night':
        fill(lambda x, y: lerp(hexc('#060A1C'), hexc('#1C2A5A'), (y % 17) / 16))
        for _ in range(90): px[rnd.randrange(64), rnd.randrange(32)] = hexc(rnd.choice(['#FFFFFF', '#FFE27A', '#BFE3FF']))
        faces(lambda fx, fy, m: stamp(px, STAR, fx + 3 if not m else fx + 2, fy + 3, GOLD))
    elif name == 'peppermint':
        def mint(x, y):
            r = y % 17
            cx, cy = (6 if x < 12 else 17), 8
            a = math.atan2(r - cy, (x % 11) - 5) + math.hypot(r - cy, (x % 11) - 5) * 0.35
            return RED if math.sin(a * 4) > 0 else W
        fill(mint)
    elif name == 'glacier':
        fill(lambda x, y: lerp(hexc('#9EE6FF'), hexc('#1C4F80'), (y % 17) / 16 + 0.15 * math.sin(x * 0.6)))
        faces(lambda fx, fy, m: [stamp(px, ["X.....X", ".X...X.", "..X.X..", "...X..."], fx + 1, fy + 4 + k * 4, hexc('#E6F7FF'))
                                 for k in range(2)])
    return img


CAPES = ['snowflake', 'candy_cane', 'christmas_tree', 'santa', 'reindeer', 'gingerbread', 'ugly_sweater',
         'northern_lights', 'frozen', 'holly', 'present', 'snowman', 'blizzard', 'icicle', 'starry_night',
         'peppermint', 'glacier']


def main():
    import shutil
    shutil.rmtree(OUT, ignore_errors=True)
    tools = ['pickaxe', 'axe', 'shovel', 'hoe', 'sword']
    for d in ('textures/item', 'textures/entity/frost_cape', 'models/item', 'items'):
        os.makedirs(os.path.join(OUT, d), exist_ok=True)
    sheet = Image.new('RGBA', (64 * len(SKINS), 64 * len(tools) + 8 + 64 * ((len(CAPES) + 3) // 4)), (40, 40, 48, 255))
    for ti, t in enumerate(tools):
        for si, s in enumerate(SKINS):
            n = 'frost_%s_%s' % (t, s); im = tool_png(t, s)
            im.save(os.path.join(OUT, 'textures/item', n + '.png'))
            json.dump({'parent': 'minecraft:item/handheld', 'textures': {'layer0': 'spectre:item/' + n}},
                      open(os.path.join(OUT, 'models/item', n + '.json'), 'w'), indent=2)
            json.dump({'model': {'type': 'minecraft:model', 'model': 'spectre:item/' + n}},
                      open(os.path.join(OUT, 'items', n + '.json'), 'w'), indent=2)
            sheet.alpha_composite(im.resize((64, 64), Image.NEAREST), (si * 64, ti * 64))
    for ci, c in enumerate(CAPES):
        im = cape_png(c); im.save(os.path.join(OUT, 'textures/entity/frost_cape', c + '.png'))
        sheet.alpha_composite(im.resize((128, 64), Image.NEAREST), ((ci % 4) * 128, 64 * len(tools) + 8 + (ci // 4) * 64))
    if len(sys.argv) > 1: sheet.save(sys.argv[1])
    print('wrote', len(tools) * len(SKINS), 'tool skins and', len(CAPES), 'capes')


main()
