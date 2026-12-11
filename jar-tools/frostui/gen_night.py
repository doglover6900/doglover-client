# Frost Client: paints the main-menu / loading-screen backdrop (spectre_backdrop.png): a snowy winter night with green and
# violet northern lights, stars, a pale moon, snow-covered hills, snowy pines, a snowman with a red scarf on the right,
# and falling snow, under a light dark veil. Usage: python gen_night.py <newassets dir>
import math, random, sys
from PIL import Image, ImageDraw, ImageFilter

OUT = sys.argv[1]
W, H = 1920, 1080
S = 2                      # supersample
w, h = W * S, H * S
rnd = random.Random(1225)


def hexc(s): return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5))
def lerp(a, b, t): return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(len(a)))
def layer(): return Image.new('RGBA', (w, h), (0, 0, 0, 0))


# sky gradient: deep navy to icy teal at the horizon
stops = [(0, hexc('#040816')), (.45, hexc('#0b1d3a')), (.75, hexc('#16406a')), (1, hexc('#3f88b0'))]
col = Image.new('RGB', (1, h))
for y in range(h):
    t = y / (h - 1)
    for i in range(len(stops) - 1):
        if stops[i][0] <= t <= stops[i + 1][0]:
            col.putpixel((0, y), lerp(stops[i][1], stops[i + 1][1], (t - stops[i][0]) / (stops[i + 1][0] - stops[i][0])))
            break
img = col.resize((w, h)).convert('RGBA')

# stars
st = layer(); sd = ImageDraw.Draw(st)
for _ in range(W * H // 4500):
    x, y = rnd.random() * w, rnd.random() * h * .7
    r = rnd.uniform(.4, 1.6) * S
    sd.ellipse([x - r, y - r, x + r, y + r], fill=(230, 244, 255, int(255 * rnd.uniform(.3, 1))))
img.alpha_composite(st)

# northern lights: soft curtains drawn as many thin vertical strokes along two wavy bands
au = layer(); ad = ImageDraw.Draw(au)
for band, (c1, c2, y0, amp, ph) in enumerate(((hexc('#3dffb0'), hexc('#7fd4ff'), .22, .07, 0.0),
                                              (hexc('#b07bff'), hexc('#3dffb0'), .32, .05, 2.1))):
    for i in range(0, w, 3 * S):
        u = i / w
        yc = h * (y0 + amp * math.sin(u * 6.5 + ph) + amp * .4 * math.sin(u * 17 + ph * 2))
        length = h * (.10 + .08 * (math.sin(u * 11 + ph) * .5 + .5))
        c = lerp(c1, c2, (math.sin(u * 4 + ph) * .5 + .5))
        a = int(255 * (.10 + .12 * (math.sin(u * 23 + ph) * .5 + .5)))
        ad.line([(i, yc - length * .2), (i, yc + length)], fill=c + (a,), width=3 * S)
img.alpha_composite(au.filter(ImageFilter.GaussianBlur(10 * S)))
img.alpha_composite(au.filter(ImageFilter.GaussianBlur(3 * S)))

# pale moon, top left
mx, my, mr = w * .16, h * .17, 44 * S
glow = layer(); ImageDraw.Draw(glow).ellipse([mx - mr * 3, my - mr * 3, mx + mr * 3, my + mr * 3], fill=(150, 200, 255, 60))
img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(40 * S)))
moon = layer(); md = ImageDraw.Draw(moon)
md.ellipse([mx - mr, my - mr, mx + mr, my + mr], fill=(236, 246, 255, 255))
for cx, cy, cr in ((-.3, -.2, .18), (.25, .15, .12), (-.05, .35, .1)):
    md.ellipse([mx + cx * mr - cr * mr, my + cy * mr - cr * mr, mx + cx * mr + cr * mr, my + cy * mr + cr * mr], fill=(208, 226, 244, 255))
img.alpha_composite(moon)


def hills(ybase, amp, colour, seed, snowcap=None):
    r = random.Random(seed); ph = [r.random() * 6.28 for _ in range(3)]
    pts = [(0, h)]
    for x in range(0, w + 8 * S, 8 * S):
        y = ybase + amp * (math.sin(x / w * 3.1 + ph[0]) * .6 + math.sin(x / w * 7.3 + ph[1]) * .3 + math.sin(x / w * 13 + ph[2]) * .1)
        pts.append((x, y))
    pts.append((w, h))
    l = layer(); ImageDraw.Draw(l).polygon(pts, fill=colour)
    return l


def pine(d, x, base, th, tw, green, snow):
    for k in range(4):
        top = base - th + k * th * .2; half = tw * (.35 + k * .2)
        d.polygon([(x, top), (x - half, top + th * .32), (x + half, top + th * .32)], fill=green)
        d.polygon([(x, top), (x - half * .5, top + th * .14), (x + half * .5, top + th * .14)], fill=snow)
    d.rectangle([x - tw * .06, base - th * .1, x + tw * .06, base], fill=(40, 30, 30, 255))


img.alpha_composite(hills(h * .72, h * .05, (120, 160, 200, 255), 5))
far = layer(); fd = ImageDraw.Draw(far)
for i in range(30):
    x = rnd.uniform(0, 1) * w
    pine(fd, x, h * .76 + rnd.uniform(-.02, .02) * h, h * rnd.uniform(.10, .17), h * .06, (34, 74, 96, 255), (190, 220, 240, 255))
img.alpha_composite(far)
img.alpha_composite(hills(h * .82, h * .035, (196, 222, 242, 255), 3))
near = layer(); nd = ImageDraw.Draw(near)
for x in (.03, .09, .93, .985):
    pine(nd, x * w, h * .9, h * rnd.uniform(.32, .44), h * .15, (20, 56, 64, 255), (236, 246, 255, 255))
img.alpha_composite(near)
img.alpha_composite(hills(h * .9, h * .02, (232, 244, 255, 255), 9))

# snowman on the right
sn = layer(); s = ImageDraw.Draw(sn)
cx, base, u = w * .78, h * .9, h * .012
snow, shade, coal = (246, 251, 255, 255), (200, 222, 240, 255), (26, 33, 48, 255)
for r, y in ((7.5, 6.8), (5.6, 18.6), (4.2, 27.8)):
    s.ellipse([cx - r * u + u * .6, base - (y + r) * u + u * .6, cx + r * u + u * .6, base - (y - r) * u + u * .6], fill=shade)
    s.ellipse([cx - r * u, base - (y + r) * u, cx + r * u, base - (y - r) * u], fill=snow)
s.rectangle([cx - 5.2 * u, base - 31.6 * u, cx + 5.2 * u, base - 30.6 * u], fill=coal)
s.rectangle([cx - 3.4 * u, base - 38.6 * u, cx + 3.4 * u, base - 31 * u], fill=coal)
s.rectangle([cx - 3.4 * u, base - 32.8 * u, cx + 3.4 * u, base - 31.6 * u], fill=(216, 48, 58, 255))
for ex in (-1.5, 1.5): s.ellipse([cx + ex * u - .6 * u, base - 29 * u, cx + ex * u + .6 * u, base - 27.8 * u], fill=coal)
s.polygon([(cx, base - 27.2 * u), (cx, base - 26.0 * u), (cx + 5.5 * u, base - 26.4 * u)], fill=(255, 138, 42, 255))
for i in range(-2, 3): s.ellipse([cx + i * 1.1 * u - .45 * u, base - (24.8 - i * i * .25) * u, cx + i * 1.1 * u + .45 * u, base - (23.9 - i * i * .25) * u], fill=coal)
for by in (21, 18.5, 16): s.ellipse([cx - .6 * u, base - by * u - .6 * u, cx + .6 * u, base - by * u + .6 * u], fill=coal)
s.rectangle([cx - 4.4 * u, base - 24 * u, cx + 4.4 * u, base - 22.6 * u], fill=(216, 48, 58, 255))
s.polygon([(cx + 2.4 * u, base - 23 * u), (cx + 4 * u, base - 23 * u), (cx + 4.6 * u, base - 17.5 * u), (cx + 3 * u, base - 17.5 * u)], fill=(216, 48, 58, 255))
for side in (-1, 1):
    s.line([(cx + side * 5 * u, base - 20 * u), (cx + side * 11.5 * u, base - 25 * u)], fill=(90, 60, 40, 255), width=int(.7 * u))
    s.line([(cx + side * 10 * u, base - 23.8 * u), (cx + side * 11 * u, base - 26.6 * u)], fill=(90, 60, 40, 255), width=int(.5 * u))
img.alpha_composite(sn)

# falling snow
fl = layer(); fdr = ImageDraw.Draw(fl)
for _ in range(900):
    x, y = rnd.random() * w, rnd.random() * h
    r = rnd.choice([.8, 1.1, 1.5, 2.2, 3.0]) * S
    fdr.ellipse([x - r, y - r, x + r, y + r], fill=(245, 250, 255, int(255 * rnd.uniform(.35, .9))))
img.alpha_composite(fl.filter(ImageFilter.GaussianBlur(.6 * S)))

# light veil so the menu blur and dim don't turn it black
img.alpha_composite(Image.new('RGBA', (w, h), (4, 8, 20, int(.14 * 255))))
img.convert('RGB').resize((W, H), Image.LANCZOS).save(OUT + '/spectre_backdrop.png', optimize=True)
print('frost backdrop done')
