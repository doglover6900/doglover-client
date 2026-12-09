# Doglover Client: paints the sunset dog park picture (dog_park_backdrop.png). It is no longer packed into the jar:
# since dog11 the menu / loading-screen backdrop is the website's night scene (dogui/gen_night.py).
# Usage: python gen_menu.py <newassets dir>
import math, random, sys
from PIL import Image, ImageDraw, ImageFilter

OUT = sys.argv[1]
W, H = 1920, 1080
S = 2                      # supersample
w, h = W * S, H * S
rnd = random.Random(26)

def hexc(s): return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5))
def lerp(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))

def gradient(stops):
    im = Image.new('RGB', (1, h))
    for y in range(h):
        t = y / (h - 1)
        for i in range(len(stops) - 1):
            if stops[i][0] <= t <= stops[i + 1][0]:
                f = (t - stops[i][0]) / (stops[i + 1][0] - stops[i][0])
                im.putpixel((0, y), lerp(hexc(stops[i][1]), hexc(stops[i + 1][1]), f)); break
    return im.resize((w, h)).convert('RGBA')

img = gradient([(0, '#24183f'), (.30, '#5a2e63'), (.52, '#b4516a'), (.66, '#f08a5a'), (.76, '#ffc27a'), (1, '#ffd99a')])
d = ImageDraw.Draw(img)

# a few early stars up top
for _ in range(140):
    x, y = rnd.random() * w, rnd.random() * h * .28
    r = rnd.choice([1.2, 1.6, 2.2]) * S
    a = int(255 * (1 - y / (h * .3)))
    d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 240, 220, a))

def layer(): return Image.new('RGBA', (w, h), (0, 0, 0, 0))

# sun with soft glow
sx, sy, sr = w * .66, h * .60, h * .17
glow = layer(); gd = ImageDraw.Draw(glow)
for k, a in ((3.2, 40), (2.3, 60), (1.6, 90)):
    gd.ellipse([sx - sr * k, sy - sr * k, sx + sr * k, sy + sr * k], fill=(255, 190, 110, a))
img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(h * .06)))
d = ImageDraw.Draw(img)
d.ellipse([sx - sr, sy - sr, sx + sr, sy + sr], fill=(255, 214, 140))
d.ellipse([sx - sr * .88, sy - sr * .88, sx + sr * .88, sy + sr * .88], fill=(255, 236, 180))

# puffy clouds
def cloud(cx, cy, s, col):
    c = layer(); cd = ImageDraw.Draw(c)
    for dx, dy, r in ((-1.1, .15, .5), (-.45, -.2, .7), (.3, -.3, .8), (1.0, .05, .55)):
        cd.ellipse([cx + (dx - r) * s, cy + (dy - r) * s, cx + (dx + r) * s, cy + (dy + r) * s], fill=col)
    cd.ellipse([cx - 1.6 * s, cy - .1 * s, cx + 1.55 * s, cy + .55 * s], fill=col)
    img.alpha_composite(c.filter(ImageFilter.GaussianBlur(s * .08)))
cloud(w * .16, h * .22, h * .07, (255, 190, 200, 150))
cloud(w * .46, h * .14, h * .05, (255, 200, 210, 120))
cloud(w * .86, h * .30, h * .06, (255, 205, 190, 150))
cloud(w * .34, h * .40, h * .045, (255, 215, 190, 120))

def hill_poly(base, amp, seed, freq=(2.6, 6.1, 11.0)):
    r = random.Random(seed); ph = [r.random() * 6.28 for _ in freq]
    pts = [(0, h)]
    for x in range(0, w + 16, 16):
        t = x / w
        y = base + amp * sum(math.sin(t * f * math.pi + p) * wt for f, p, wt in zip(freq, ph, (.6, .3, .1)))
        pts.append((x, y))
    pts.append((w, h)); return pts

def ytop(pts, x):
    for i in range(1, len(pts) - 2):
        if pts[i][0] <= x <= pts[i + 1][0]: return pts[i][1]
    return pts[-2][1]

# far hills (dusky purple), mid hills (green) with round trees and a dog house
far = hill_poly(h * .66, h * .05, 4)
d = ImageDraw.Draw(img); d.polygon(far, fill=(122, 70, 110))
mid = hill_poly(h * .74, h * .045, 9)
ml = layer(); md = ImageDraw.Draw(ml)

def tree(x, base, s, leaf, trunk):
    md.rectangle([x - s * .07, base - s * .55, x + s * .07, base + s * .05], fill=trunk)
    for dx, dy, r in ((0, -.95, .42), (-.28, -.70, .32), (.28, -.70, .32)):
        md.ellipse([x + (dx - r) * s, base + (dy - r) * s, x + (dx + r) * s, base + (dy + r) * s], fill=leaf)
for tx, ts in ((.08, .16), (.13, .12), (.40, .10), (.47, .13), (.83, .14), (.90, .11), (.97, .15)):
    x = w * tx; tree(x, ytop(mid, x) + h * .01, h * ts, (58, 102, 62), (70, 44, 34))
md.polygon(mid, fill=(76, 128, 70))

# dog house on the mid hill
hx = w * .58; hb = ytop(mid, hx) + h * .015; hs = h * .11
md.rectangle([hx - hs * .55, hb - hs * .75, hx + hs * .55, hb], fill=(196, 120, 72))
md.polygon([(hx - hs * .72, hb - hs * .70), (hx, hb - hs * 1.25), (hx + hs * .72, hb - hs * .70)], fill=(178, 52, 52))
md.ellipse([hx - hs * .24, hb - hs * .52, hx + hs * .24, hb - hs * .04], fill=(60, 30, 24))
md.rectangle([hx - hs * .24, hb - hs * .28, hx + hs * .24, hb], fill=(60, 30, 24))
md.rectangle([hx - hs * .30, hb - hs * .92, hx + hs * .30, hb - hs * .76], fill=(255, 226, 170))
img.alpha_composite(ml)

# near meadow with grass tufts, paw-print trail, fence, bone and ball
near = hill_poly(h * .86, h * .025, 17, (1.8, 4.2, 9.0))
nl = layer(); nd = ImageDraw.Draw(nl)
nd.polygon(near, fill=(92, 150, 76))
for _ in range(420):
    x = rnd.random() * w; y = ytop(near, x) + rnd.random() * (h - ytop(near, x))
    s = h * rnd.uniform(.006, .014); c = rnd.choice([(110, 172, 88), (78, 132, 64), (124, 184, 96)])
    nd.polygon([(x - s, y), (x - s * .3, y - s * 2.2), (x, y), (x + s * .4, y - s * 2.6), (x + s, y)], fill=c)

# picket fence on the right
fy = h * .865
for i in range(11):
    x = w * .70 + i * h * .045
    top = ytop(near, x) - h * .085
    nd.polygon([(x, top + h * .012), (x + h * .012, top), (x + h * .024, top + h * .012), (x + h * .024, ytop(near, x) + h * .01), (x, ytop(near, x) + h * .01)], fill=(250, 238, 220))
for k in (.62, .30):
    y0 = ytop(near, w * .70) - h * .085 * k
    nd.rectangle([w * .695, y0, w, y0 + h * .010], fill=(236, 220, 200))

# paw-print trail across the meadow
def paw(x, y, s, a, col):
    ca, sa = math.cos(a), math.sin(a)
    def R(dx, dy): return (x + dx * ca - dy * sa, y + dx * sa + dy * ca)
    px, py = R(0, 0); nd.ellipse([px - s * .55, py - s * .45, px + s * .55, py + s * .45], fill=col)
    for dx, dy in ((-.6, -.65), (-.2, -.95), (.2, -.95), (.6, -.65)):
        tx, ty = R(dx * s, dy * s); nd.ellipse([tx - s * .2, ty - s * .24, tx + s * .2, ty + s * .24], fill=col)
for i in range(9):
    t = i / 8; x = w * (.34 + t * .30); y = h * (.95 - t * .05) + (h * .012 if i % 2 else -h * .012)
    paw(x, y, h * .014, -1.2, (70, 118, 58))

# bone and ball
bx, by, bs = w * .47, h * .93, h * .035
nd.rounded_rectangle([bx - bs, by - bs * .18, bx + bs, by + bs * .18], radius=int(bs * .18), fill=(255, 248, 236))
for ex in (-1, 1):
    for ey in (-1, 1):
        nd.ellipse([bx + ex * bs - bs * .26, by + ey * bs * .2 - bs * .26, bx + ex * bs + bs * .26, by + ey * bs * .2 + bs * .26], fill=(255, 248, 236))
cx, cy, cr = w * .62, h * .915, h * .028
nd.ellipse([cx - cr, cy - cr, cx + cr, cy + cr], fill=(206, 232, 70))
nd.arc([cx - cr * 1.6, cy - cr * .7, cx + cr * .4, cy + cr * .9], 280, 80, fill=(255, 255, 255), width=int(S * 3))
img.alpha_composite(nl)

# the dog: sitting, tan with brown ears, facing the viewer
dl = layer(); dd = ImageDraw.Draw(dl)
OL = (52, 30, 20); TAN = (232, 168, 84); EAR = (150, 88, 42); CRM = (255, 238, 210); TONGUE = (240, 110, 130)
gx, gb, gs = w * .20, h * .935, h * .30
def E(cx, cy, rx, ry, col, ol=True):
    if ol: dd.ellipse([cx - rx - S * 4, cy - ry - S * 4, cx + rx + S * 4, cy + ry + S * 4], fill=OL)
    dd.ellipse([cx - rx, cy - ry, cx + rx, cy + ry], fill=col)
# shadow
dd.ellipse([gx - gs * .55, gb - gs * .05, gx + gs * .55, gb + gs * .06], fill=(40, 70, 36, 120))
# tail (wagging up)
dd.line([(gx + gs * .30, gb - gs * .12), (gx + gs * .52, gb - gs * .30), (gx + gs * .58, gb - gs * .52)], fill=OL, width=int(gs * .10), joint='curve')
dd.line([(gx + gs * .30, gb - gs * .12), (gx + gs * .52, gb - gs * .30), (gx + gs * .58, gb - gs * .52)], fill=TAN, width=int(gs * .065), joint='curve')
# body, chest, paws
E(gx, gb - gs * .30, gs * .36, gs * .32, TAN)
E(gx, gb - gs * .30, gs * .17, gs * .24, CRM, False)
E(gx - gs * .16, gb - gs * .04, gs * .11, gs * .06, CRM)
E(gx + gs * .16, gb - gs * .04, gs * .11, gs * .06, CRM)
# collar + tag
dd.rounded_rectangle([gx - gs * .22, gb - gs * .58, gx + gs * .22, gb - gs * .51], radius=int(gs * .03), fill=(214, 64, 64), outline=OL, width=S * 3)
E(gx, gb - gs * .47, gs * .035, gs * .035, (255, 205, 80))
# head
hy = gb - gs * .82
E(gx - gs * .29, hy + gs * .04, gs * .10, gs * .21, EAR)
E(gx + gs * .29, hy + gs * .04, gs * .10, gs * .21, EAR)
E(gx, hy, gs * .30, gs * .27, TAN)
E(gx, hy + gs * .12, gs * .17, gs * .12, CRM)
E(gx, hy + gs * .05, gs * .06, gs * .042, (40, 24, 20), False)
for ex in (-1, 1):
    E(gx + ex * gs * .11, hy - gs * .06, gs * .042, gs * .048, (30, 20, 20), False)
    E(gx + ex * gs * .11 + gs * .012, hy - gs * .078, gs * .014, gs * .014, (255, 255, 255), False)
dd.arc([gx - gs * .11, hy + gs * .08, gx, hy + gs * .20], 20, 160, fill=OL, width=S * 4)
dd.arc([gx, hy + gs * .08, gx + gs * .11, hy + gs * .20], 20, 160, fill=OL, width=S * 4)
E(gx, hy + gs * .23, gs * .045, gs * .055, TONGUE)
img.alpha_composite(dl)

img.convert('RGB').resize((W, H), Image.LANCZOS).save(OUT + '/dog_park_backdrop.png', optimize=True)
print('menu backdrop done')
