"""Paints the Doglover Dog Wardrobe art (original pixel art, drawn by code) into newassets/wardrobe/:
textures/item/dog_<tool>_<skin>.png (16x16), models/item + items JSON for each, and textures/entity/dog_cape/<cape>.png (64x32).
patch.py puts everything under assets/spectre/ in the jar. Usage: python -I gen_wardrobe.py [preview.png]"""
import json, math, os, random, sys
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'newassets', 'wardrobe')


def hexc(h, a=255):
    h = h.lstrip('#'); return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def mul(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (c[3],)


def lerp(a, b, t):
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
        g.pop((9, 6), None); g[(10, 5)] = 'H'; g[(11, 4)] = 'J'   # longer handle, blade flares up-left of its top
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


SKINS = {
    'bone':       dict(head='#EDE6D3', light='#FFFFFF', dark='#A89F86', handle='#8A5A34', hdark='#5E3B20', joint='#C9BFA5'),
    'golden_paw': dict(head='#F5C542', light='#FFF1A8', dark='#A87908', handle='#6A44A8', hdark='#3B2560', joint='#FF7FB0', paw='#FF7FB0'),
    'amethyst':   dict(head='#A76BE0', light='#E2C2FF', dark='#5E3590', handle='#3A2A4A', hdark='#24182F', joint='#E2C2FF'),
    'ruby':       dict(head='#E0314B', light='#FF9AA8', dark='#7E1024', handle='#2E2E2E', hdark='#151515', joint='#F5C542'),
    'frost':      dict(head='#9EE6FF', light='#FFFFFF', dark='#3F94C2', handle='#DDEFF7', hdark='#8FB0C2', joint='#FFFFFF'),
    'galaxy':     dict(head='#2E1D58', light='#8F7BFF', dark='#120A26', handle='#1A1033', hdark='#0B0618', joint='#FF7FB0', stars=True),
    'candy':      dict(head='#FF7FB0', light='#FFD1E3', dark='#B8386E', handle='#FFFFFF', hdark='#E8344E', joint='#7FE0C8', stripes=True),
    'lava':       dict(head='#7A1408', light='#FFB020', dark='#3A0804', handle='#2A2220', hdark='#120E0C', joint='#FF6A00', lava=True),
    'emerald':    dict(head='#2FD27A', light='#B8FFD6', dark='#0E7A40', handle='#5A3A22', hdark='#33200F', joint='#FFE27A'),
    'rainbow':    dict(head='#FF0000', light='#FFFFFF', dark='#444444', handle='#FFFFFF', hdark='#9A9AB0', joint='#FFE27A', rainbow=True),
    'toxic':      dict(head='#9CFF2E', light='#E8FFB0', dark='#3E8A00', handle='#1C1C1C', hdark='#0A0A0A', joint='#FFE600', drip=True),
    'obsidian':   dict(head='#2A1840', light='#9B6BFF', dark='#0C0614', handle='#1A1424', hdark='#08050C', joint='#C77DFF'),
    'neon':       dict(head='#21F0FF', light='#E0FFFF', dark='#0A8CA0', handle='#FF2BD6', hdark='#8A0A72', joint='#FFFFFF'),
    'pure_gold':  dict(head='#FFD23A', light='#FFF6C2', dark='#B07D00', handle='#FFD23A', hdark='#8A6200', joint='#FF4F7A'),
}


def hue(h):
    import colorsys
    r, g, b = colorsys.hsv_to_rgb(h % 1.0, 0.85, 1.0)
    return (int(r * 255), int(g * 255), int(b * 255), 255)


def tool_png(tool, skin):
    p = {k: (hexc(v) if isinstance(v, str) else v) for k, v in SKINS[skin].items()}
    g = shape(tool); img = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = img.load()
    rnd = random.Random(tool + skin)
    for (x, y), k in g.items():
        if k == 'H':
            c = p['handle']
            if p.get('stripes') and (x % 2 == 0): c = p['hdark']
        elif k == 'J':
            c = p['joint']
        else:
            c = p['head']
            if (x - 1, y - 1) not in g or (x, y - 1) not in g: c = p['light']
            elif (x + 1, y + 1) not in g or (x, y + 1) not in g: c = p['dark']
            if p.get('stars') and rnd.random() < 0.18: c = hexc(rnd.choice(['#FFFFFF', '#FFC8F0', '#BFE3FF']))
            if p.get('rainbow'): c = mul(hue((x - y) / 14.0), 1.15 if c == p['light'] else 0.7 if c == p['dark'] else 1.0)
            if p.get('lava') and c == p['head'] and rnd.random() < 0.45: c = hexc(rnd.choice(['#FF6A00', '#FF9A1A', '#FFD040']))
            if p.get('drip') and c == p['head'] and rnd.random() < 0.2: c = hexc('#E8FF6A')
        if k == 'H' and p.get('rainbow'):
            c = hexc('#FFFFFF') if (x % 2) else hexc('#E0E0F0')
        px[x, y] = c
    if 'paw' in p:                                 # tiny paw on the head
        heads = sorted([q for q, k in g.items() if k == 'M'], key=lambda q: (q[0] - 10) ** 2 + (q[1] - 4) ** 2)
        if heads: px[heads[0]] = p['paw']
    outline = mul(p['hdark'], 0.55) if not p.get('stripes') else hexc('#6E1F3B')
    for y in range(16):                            # dark outline around everything
        for x in range(16):
            if (x, y) in g: continue
            if any((x + dx, y + dy) in g for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                n = next(g[(x + dx, y + dy)] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if (x + dx, y + dy) in g)
                px[x, y] = mul(p['dark'], 0.6) if n == 'M' else outline
    return img


# ---------- capes (64x32, cape faces at (1,1) and (12,1), 10x16) ----------
PAW = [".X.X.", "X...X", ".XXX.", ".XXX."]
BONE = ["XX..XX", ".XXXX.", ".XXXX.", "XX..XX"]


def stamp(px, pat, ox, oy, c):
    for j, row in enumerate(pat):
        for i, ch in enumerate(row):
            if ch == 'X' and 0 <= ox + i < 64 and 0 <= oy + j < 32: px[ox + i, oy + j] = c


def cape_png(name):
    img = Image.new('RGBA', (64, 32), (0, 0, 0, 255)); px = img.load(); rnd = random.Random(name)

    def fill(fn):
        for y in range(32):
            for x in range(64): px[x, y] = fn(x, y)

    def faces(draw):                               # outer and inner face (mirrored) of the cape
        for fx, mirror in ((1, False), (12, True)):
            draw(fx, 1, mirror)

    if name == 'paw_print':
        fill(lambda x, y: hexc('#6A3FB5'))
        faces(lambda fx, fy, m: [stamp(px, PAW, fx + 3 if not m else fx + 2, fy + 3, hexc('#FFFFFF')),
                                 stamp(px, PAW, fx + (0 if not m else 5), fy + 10, hexc('#FFD1E3'))])
    elif name == 'bone':
        fill(lambda x, y: hexc('#2F5BD3'))
        def bone(fx, fy, m):
            for y in range(fy + 3, fy + 13): px[fx + 4, y] = px[fx + 5, y] = hexc('#F4EFE2')
            stamp(px, ["X..X", "XXXX"], fx + 3, fy + 2, hexc('#F4EFE2'))
            stamp(px, ["XXXX", "X..X"], fx + 3, fy + 13, hexc('#F4EFE2'))
        faces(bone)
    elif name == 'doglover':
        fill(lambda x, y: lerp(hexc('#7B3FE4'), hexc('#FF6FAE'), (y % 17) / 16))
        faces(lambda fx, fy, m: stamp(px, PAW, fx + 2 + (1 if m else 0), fy + 6, hexc('#FFFFFF')))
    elif name == 'galaxy':
        fill(lambda x, y: lerp(hexc('#0B0620'), hexc('#3A1C6E'), ((x * 7 + y * 13) % 17) / 40 + (y % 17) / 24))
        for _ in range(120): px[rnd.randrange(64), rnd.randrange(32)] = hexc(rnd.choice(['#FFFFFF', '#FFC8F0', '#BFE3FF', '#FFF1A8']))
    elif name == 'sunset':
        fill(lambda x, y: lerp(lerp(hexc('#FFB347'), hexc('#FF5E8A'), min(1, (y % 17) / 9)), hexc('#6A3FB5'), max(0, ((y % 17) - 9) / 8)))
        faces(lambda fx, fy, m: [px.__setitem__((fx + i, fy + 6 + j), hexc('#FFE27A')) for j in range(3) for i in range(3, 7) if not (j == 0 and i in (3, 6))])
    elif name == 'tennis_ball':
        fill(lambda x, y: hexc('#C8E64B') if (x * 3 + y * 5) % 7 else hexc('#B9D63E'))
        def seam(fx, fy, m):
            for y in range(16):
                dx = int(round(2.6 * math.sin(y / 15 * math.pi * 2)))
                px[fx + 4 + dx, fy + y] = hexc('#FFFFFF'); px[fx + 5 + dx, fy + y] = hexc('#F2F2F2')
        faces(seam)
    elif name == 'frost':
        fill(lambda x, y: lerp(hexc('#E6F7FF'), hexc('#7CC8F0'), (y % 17) / 16))
        flake = ["X.X.X", ".XXX.", "XXXXX", ".XXX.", "X.X.X"]
        faces(lambda fx, fy, m: [stamp(px, flake, fx + 2, fy + 2, hexc('#FFFFFF')), stamp(px, flake, fx + 3, fy + 10, hexc('#FFFFFF'))])
    elif name == 'royal':
        fill(lambda x, y: hexc('#9E1B32'))
        def trim(fx, fy, m):
            for y in range(16): px[fx, fy + y] = px[fx + 9, fy + y] = hexc('#F5C542')
            for x in range(10): px[fx + x, fy + 15] = hexc('#F5C542')
            stamp(px, PAW, fx + 3 if not m else fx + 2, fy + 5, hexc('#F5C542'))
        faces(trim)
    elif name == 'lava':
        def lava(x, y):
            v = math.sin(x * 0.9 + y * 0.35) + math.sin(y * 0.8 - x * 0.4) + rnd.random() * 0.8
            return hexc('#FFD040') if v > 1.6 else hexc('#FF6A00') if v > 0.8 else hexc('#B32200') if v > -0.2 else hexc('#3A0804')
        fill(lava)
    elif name == 'rainbow':
        fill(lambda x, y: hue((y % 17) / 16.0 * 0.85))
        faces(lambda fx, fy, m: stamp(px, PAW, fx + 2 + (1 if m else 0), fy + 6, hexc('#FFFFFF')))
    elif name == 'matrix':
        fill(lambda x, y: hexc('#020A04'))
        for x in range(64):
            head = rnd.randrange(32); ln = rnd.randrange(4, 12)
            for k in range(ln):
                y = (head - k) % 32
                px[x, y] = hexc('#D8FFD8') if k == 0 else lerp(hexc('#22FF55'), hexc('#06400F'), k / ln)
    elif name == 'pizza':
        fill(lambda x, y: hexc('#F4C04A') if (y % 17) > 2 else hexc('#B86A1E'))
        for _ in range(34):
            cx, cy = rnd.randrange(64), rnd.randrange(32)
            for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
                if (cy % 17) > 2 and 0 <= cx + dx < 64 and 0 <= cy + dy < 32: px[cx + dx, cy + dy] = hexc('#C0262A' if (dx + dy) % 2 == 0 else '#9C1A1E')
        for _ in range(40): px[rnd.randrange(64), rnd.randrange(32)] = hexc('#2E7A2A')
    elif name == 'camo':
        cols = [hexc('#4B5A2A'), hexc('#6E7B3A'), hexc('#3A2E1E'), hexc('#8A8A5A')]
        seeds = [(rnd.uniform(0, 64), rnd.uniform(0, 32), rnd.choice(cols)) for _ in range(46)]
        fill(lambda x, y: min(seeds, key=lambda s: (s[0] - x) ** 2 + ((s[1] - y) * 1.4) ** 2)[2])
    elif name == 'lightning':
        fill(lambda x, y: lerp(hexc('#141432'), hexc('#2A2A6A'), (y % 17) / 16))
        bolt = ["...XX", "..XX.", ".XX..", "XXXXX", "..XX.", ".XX..", "XX...", "X...."]
        faces(lambda fx, fy, m: [stamp(px, bolt, fx + 3, fy + 4, hexc('#FFE600')),
                                 stamp(px, ["X"], fx + 1, fy + 2, hexc('#FFFFFF')), stamp(px, ["X"], fx + 8, fy + 13, hexc('#FFFFFF'))])
    elif name == 'ocean':
        def wave(x, y):
            t = (y % 17) / 16 + 0.08 * math.sin(x * 0.8)
            c = lerp(hexc('#7FE8FF'), hexc('#0A3A8A'), max(0, min(1, t)))
            return hexc('#FFFFFF') if abs(((y % 17) - 4 - 1.5 * math.sin(x * 0.9))) < 0.5 else c
        fill(wave)
    elif name == 'checkered':
        fill(lambda x, y: hexc('#F2F2F2') if ((x // 2) + (y // 2)) % 2 else hexc('#151515'))
    elif name == 'watermelon':
        def melon(x, y):
            r = y % 17
            if r >= 14: return hexc('#2E9A3A')
            if r == 13: return hexc('#C8F2B0')
            return hexc('#FF4F6A')
        fill(melon)
        for _ in range(30):
            x, y = rnd.randrange(64), rnd.randrange(32)
            if y % 17 < 12: px[x, y] = hexc('#1A1010')
    elif name == 'neon':
        fill(lambda x, y: hexc('#0A0614'))
        for y in range(32):
            for x in range(64):
                if x % 4 == 0: px[x, y] = hexc('#FF2BD6')
                if (y % 17) % 4 == 0: px[x, y] = hexc('#21F0FF')
    return img


def main():
    tools = ['pickaxe', 'axe', 'shovel', 'hoe', 'sword']
    capes = ['paw_print', 'bone', 'doglover', 'galaxy', 'sunset', 'tennis_ball', 'frost', 'royal',
             'lava', 'rainbow', 'matrix', 'pizza', 'camo', 'lightning', 'ocean', 'checkered', 'watermelon', 'neon']
    for d in ('textures/item', 'textures/entity/dog_cape', 'models/item', 'items'):
        os.makedirs(os.path.join(OUT, d), exist_ok=True)
    sheet = Image.new('RGBA', (64 * len(SKINS), 64 * len(tools) + 8 + 64 * ((len(capes) + 3) // 4)), (40, 40, 48, 255))
    for ti, t in enumerate(tools):
        for si, s in enumerate(SKINS):
            n = 'dog_%s_%s' % (t, s); im = tool_png(t, s)
            im.save(os.path.join(OUT, 'textures/item', n + '.png'))
            json.dump({'parent': 'minecraft:item/handheld', 'textures': {'layer0': 'spectre:item/' + n}},
                      open(os.path.join(OUT, 'models/item', n + '.json'), 'w'), indent=2)
            json.dump({'model': {'type': 'minecraft:model', 'model': 'spectre:item/' + n}},
                      open(os.path.join(OUT, 'items', n + '.json'), 'w'), indent=2)
            sheet.alpha_composite(im.resize((64, 64), Image.NEAREST), (si * 64, ti * 64))
    for ci, c in enumerate(capes):
        im = cape_png(c); im.save(os.path.join(OUT, 'textures/entity/dog_cape', c + '.png'))
        sheet.alpha_composite(im.resize((128, 64), Image.NEAREST), ((ci % 4) * 128, 64 * len(tools) + 8 + (ci // 4) * 64))
    if len(sys.argv) > 1: sheet.save(sys.argv[1])
    print('wrote', len(tools) * len(SKINS), 'tool skins and', len(capes), 'capes')


main()
