# Doglover Client: paints the main-menu / loading-screen backdrop (spectre_backdrop.png) as the night scene
# from the Doglover website background: dusk sky gradient, twinkling stars, a glowing amber moon, dark pine
# silhouettes along the bottom, soft coloured mist and faint glowing paw prints and bones, under the same dark veil.
# Usage: python gen_night.py <newassets dir>
import math, random, sys
from PIL import Image, ImageDraw, ImageFilter

OUT = sys.argv[1]
W, H = 1920, 1080
S = 2                      # supersample
w, h = W * S, H * S
rnd = random.Random(6900)


def hexc(s): return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5))
def lerp(a, b, t): return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(len(a)))
def layer(): return Image.new('RGBA', (w, h), (0, 0, 0, 0))


# sky: the website's canvas gradient
stops = [(0, hexc('#0b0a1c')), (.5, hexc('#2a1630')), (.8, hexc('#6b2f3a')), (1, hexc('#c2603a'))]
col = Image.new('RGB', (1, h))
for y in range(h):
    t = y / (h - 1)
    for i in range(len(stops) - 1):
        if stops[i][0] <= t <= stops[i + 1][0]:
            col.putpixel((0, y), lerp(stops[i][1], stops[i + 1][1], (t - stops[i][0]) / (stops[i + 1][0] - stops[i][0])))
            break
img = col.resize((w, h)).convert('RGBA')

# stars in the top 80%
st = layer(); sd = ImageDraw.Draw(st)
for _ in range(W * H // 5500):
    x, y = rnd.random() * w, rnd.random() * h * .8
    r = rnd.uniform(.4, 1.5) * S
    a = int(255 * rnd.uniform(.35, 1))
    sd.ellipse([x - r, y - r, x + r, y + r], fill=(255, 233, 207, a))
img.alpha_composite(st)


def radial(cx, cy, radius, stops):
    """Radial glow: stops are (t, (r, g, b, alpha 0..1)) like a canvas radial gradient."""
    size = 512
    g = Image.new('RGBA', (size, size))
    px = g.load()
    for yy in range(size):
        for xx in range(size):
            t = min(1.0, math.hypot(xx - size / 2 + .5, yy - size / 2 + .5) / (size / 2))
            for i in range(len(stops) - 1):
                if stops[i][0] <= t <= stops[i + 1][0]:
                    f = (t - stops[i][0]) / (stops[i + 1][0] - stops[i][0])
                    c = [stops[i][1][k] + (stops[i + 1][1][k] - stops[i][1][k]) * f for k in range(4)]
                    px[xx, yy] = (int(c[0]), int(c[1]), int(c[2]), int(c[3] * 255))
                    break
    d = int(radius * 2)
    out = layer()
    out.alpha_composite(g.resize((d, d), Image.BICUBIC), (int(cx - radius), int(cy - radius)))
    return out


# moon glow and moon (top right)
mx, my = w * .8, h * .16
img.alpha_composite(radial(mx, my, max(w, h) * .32, [(0, (255, 190, 110, .38)), (.25, (255, 140, 90, .12)), (1, (0, 0, 0, 0))]))
mr = min(W, H) * .05 * S + 14 * S
halo = layer(); ImageDraw.Draw(halo).ellipse([mx - mr, my - mr, mx + mr, my + mr], fill=(255, 158, 90, 200))
img.alpha_composite(halo.filter(ImageFilter.GaussianBlur(20 * S)))
moon = layer(); ImageDraw.Draw(moon).ellipse([mx - mr, my - mr, mx + mr, my + mr], fill=hexc('#ffd9a0') + (255,))
img.alpha_composite(moon)

# pine silhouettes along the bottom
tr = layer(); td = ImageDraw.Draw(tr)
fill = (18, 10, 22, int(.92 * 255))
for i in range(28):
    x = (i / 27 + rnd.uniform(-.015, .015)) * w
    th = rnd.uniform(.12, .34) * h * .75
    tw = rnd.uniform(.012, .03) * w * 1.4
    td.polygon([(x - tw, h), (x, h - th), (x + tw, h)], fill=fill)
    td.polygon([(x - tw * .8, h - th * .45), (x, h - th * 1.05), (x + tw * .8, h - th * .45)], fill=fill)
img.alpha_composite(tr)

# soft coloured mist (amber and green), like the site's drifting fog
for i in range(6):
    hue = (255, 170, 90) if i % 2 else (110, 230, 140)
    fx, fy, fr = rnd.uniform(0, 1) * w, rnd.uniform(.35, 1) * h, rnd.uniform(.25, .5) * max(w, h)
    img.alpha_composite(radial(fx, fy, fr, [(0, hue + (.13,)), (1, hue + (0,))]))

# faint glowing paw prints and bones
pl = layer(); pd = ImageDraw.Draw(pl)


def paw(x, y, s, rot, bone, a):
    pts = []
    if bone:
        shapes = [('rect', -.7, -.12, .7, .12)] + [('dot', cx, cy, .2) for cx, cy in ((-.7, -.2), (-.7, .2), (.7, -.2), (.7, .2))]
    else:
        shapes = [('ell', 0, .25, .45, .38)] + [('ell', cx, cy, r, r * 1.3) for cx, cy, r in
                                               ((-.55, -.15, .16), (-.2, -.5, .17), (.2, -.5, .17), (.55, -.15, .16))]
    ca, sa = math.cos(rot), math.sin(rot)

    def P(dx, dy): return (x + (dx * ca - dy * sa) * s, y + (dx * sa + dy * ca) * s)
    c = hexc('#ffd9a0') + (a,)
    for sh in shapes:
        if sh[0] == 'rect':
            pd.polygon([P(sh[1], sh[2]), P(sh[3], sh[2]), P(sh[3], sh[4]), P(sh[1], sh[4])], fill=c)
        else:
            _, cx, cy, rx, ry = (sh + (sh[3],))[:5] if sh[0] == 'dot' else sh
            poly = [P(cx + rx * math.cos(k / 24 * 6.283), cy + ry * math.sin(k / 24 * 6.283)) for k in range(24)]
            pd.polygon(poly, fill=c)


for i in range(11):
    paw(rnd.uniform(.04, .96) * w, rnd.uniform(.1, .92) * h, rnd.uniform(14, 34) * .8 * S,
        rnd.uniform(-1, 1), i % 3 == 2, int(255 * rnd.uniform(.13, .35)))
img.alpha_composite(pl.filter(ImageFilter.GaussianBlur(6 * S)))
img.alpha_composite(pl)

# the site's dark veil, lighter in game: the menu blur and dim already darken it, and at full strength the
# connecting / loading screens looked black
img.alpha_composite(Image.new('RGBA', (w, h), (8, 5, 12, int(.18 * 255))))

img.convert('RGB').resize((W, H), Image.LANCZOS).save(OUT + '/spectre_backdrop.png', optimize=True)
print('night backdrop done')
