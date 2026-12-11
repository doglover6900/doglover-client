# Frost Client: paints the main-menu / loading-screen backdrop (spectre_backdrop.png): a snowy winter night. Heavy snow`n# clouds lit by a hidden moon, layers of falling snow (far, mid and big soft flakes up close), misty snow-covered hills and`n# snowy pines. Usage: python gen_night.py <newassets dir>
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


# sky gradient: deep slate blue at the top to a misty, snow-lit blue near the horizon
stops = [(0, hexc('#081430')), (.40, hexc('#15305a')), (.70, hexc('#2d5888')), (1, hexc('#7fa8cf'))]
col = Image.new('RGB', (1, h))
for y in range(h):
    t = y / (h - 1)
    for i in range(len(stops) - 1):
        if stops[i][0] <= t <= stops[i + 1][0]:
            col.putpixel((0, y), lerp(stops[i][1], stops[i + 1][1], (t - stops[i][0]) / (stops[i + 1][0] - stops[i][0])))
            break
img = col.resize((w, h)).convert('RGBA')

# the moon hides behind the clouds on the right: a wide soft glow
mx, my = w * .72, h * .2
for rad, a in ((.42, 70), (.24, 100), (.11, 140)):
    g = layer(); ImageDraw.Draw(g).ellipse([mx - w * rad, my - w * rad * .7, mx + w * rad, my + w * rad * .7], fill=(190, 215, 240, a))
    img.alpha_composite(g.filter(ImageFilter.GaussianBlur(w * rad * .35)))
g = layer(); ImageDraw.Draw(g).ellipse([mx - 30 * S, my - 30 * S, mx + 30 * S, my + 30 * S], fill=(240, 248, 255, 210))
img.alpha_composite(g.filter(ImageFilter.GaussianBlur(14 * S)))

# heavy snow clouds: many soft blobs in bands, darker underneath, lit from the moon side
def cloud_band(yc, spread, count, size, tint, alpha, blur, seed):
    r = random.Random(seed); l = layer(); d = ImageDraw.Draw(l)
    for _ in range(count):
        x = r.uniform(-.1, 1.1) * w; y = yc * h + r.gauss(0, spread * h)
        rw = r.uniform(.6, 1.4) * size * w; rh = rw * r.uniform(.28, .45)
        lit = max(0.0, 1 - math.hypot((x - mx) / w, (y - my) / h) * 1.6)
        c = lerp(tint, (200, 220, 240), lit * .6)
        d.ellipse([x - rw, y - rh, x + rw, y + rh], fill=c + (int(alpha * r.uniform(.6, 1)),))
    return l.filter(ImageFilter.GaussianBlur(blur * S))
img.alpha_composite(cloud_band(.10, .06, 60, .10, (52, 76, 116), 140, 30, 1))
img.alpha_composite(cloud_band(.26, .05, 70, .08, (74, 102, 142), 120, 24, 2))
img.alpha_composite(cloud_band(.42, .05, 80, .07, (98, 130, 168), 110, 20, 3))
img.alpha_composite(cloud_band(.58, .03, 70, .06, (128, 160, 196), 100, 16, 4))

# a few stars in the gaps between clouds
st = layer(); sd = ImageDraw.Draw(st)
for _ in range(160):
    x, y = rnd.random() * w, rnd.random() * h * .45
    r = rnd.uniform(.4, 1.1) * S
    sd.ellipse([x - r, y - r, x + r, y + r], fill=(230, 244, 255, int(255 * rnd.uniform(.15, .45))))
img.alpha_composite(st)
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

# mist rising off the snow along the horizon
mist = layer(); ImageDraw.Draw(mist).rectangle([0, h * .70, w, h * .86], fill=(200, 222, 242, 70))
img.alpha_composite(mist.filter(ImageFilter.GaussianBlur(30 * S)))

# falling snow in three depths: fine far flakes, mid flakes with a short fall streak, big soft flakes up close
for count, sizes, blur, alpha, streak, seed in ((2200, (.6, .9, 1.2), .4, (.3, .7), 0, 21), (700, (1.4, 1.9, 2.5), .8, (.45, .85), 2.5, 22), (70, (5, 7, 10), 4, (.25, .5), 0, 23)):
    r = random.Random(seed); fl = layer(); fd = ImageDraw.Draw(fl)
    for _ in range(count):
        x, y = r.random() * w, r.random() * h
        rad = r.choice(sizes) * S; a = int(255 * r.uniform(*alpha))
        if streak: fd.line([(x - rad * .6, y - rad * streak), (x, y)], fill=(245, 250, 255, a // 2), width=max(1, int(rad)))
        fd.ellipse([x - rad, y - rad, x + rad, y + rad], fill=(245, 250, 255, a))
    img.alpha_composite(fl.filter(ImageFilter.GaussianBlur(blur * S)))
# light veil so the menu blur and dim don't turn it black
img.alpha_composite(Image.new('RGBA', (w, h), (4, 8, 20, int(.14 * 255))))
img.convert('RGB').resize((W, H), Image.LANCZOS).save(OUT + '/spectre_backdrop.png', optimize=True)
print('frost snowy backdrop done')
