# Frost Client: paints the main-menu scene layers (menu/bg_sky.jpg, bg_sun.png, bg_mid.png, bg_near.png) as a snowy night
# and replaces Spectre's four ghost mascot poses (ghost_idle/active/freecam/roles.png) with snowmen in the same spots.
# Usage: python -I gen.py <extracted Spectre jar dir> <newassets dir>
import math, random, numpy as np
from PIL import Image, ImageDraw, ImageFilter
import sys
SRC = sys.argv[1]   # extracted jar dir
OUT = sys.argv[2]
G = SRC + '/assets/spectre/textures/gui/'
random.seed(1225)

def lerp(a, b, t): return tuple(int(a[i] + (b[i]-a[i])*t) for i in range(3))
def hexc(h): return tuple(int(h[i:i+2], 16) for i in (1, 3, 5))

# ---------- scene layers ----------
def sky(w, h):
    stops = [(0, hexc('#040816')), (.45, hexc('#0b1d3a')), (.75, hexc('#16406a')), (1, hexc('#3f88b0'))]
    a = np.zeros((h, w, 3), np.uint8)
    for y in range(h):
        t = y / (h-1)
        for i in range(len(stops)-1):
            if stops[i][0] <= t <= stops[i+1][0]:
                f = (t-stops[i][0])/(stops[i+1][0]-stops[i][0]); a[y, :] = lerp(stops[i][1], stops[i+1][1], f); break
    im = Image.fromarray(a, 'RGB').convert('RGBA')
    au = Image.new('RGBA', (w, h), (0, 0, 0, 0)); ad = ImageDraw.Draw(au)
    for i in range(0, w, 4):
        u = i / w; yc = h * (.24 + .07 * math.sin(u * 6.5) + .03 * math.sin(u * 17))
        L = h * (.10 + .08 * (math.sin(u * 11) * .5 + .5))
        c = lerp(hexc('#3dffb0'), hexc('#b07bff'), math.sin(u * 4) * .5 + .5)
        ad.line([(i, yc - L * .2), (i, yc + L)], fill=c + (int(255 * (.12 + .1 * (math.sin(u * 23) * .5 + .5))),), width=4)
    im.alpha_composite(au.filter(ImageFilter.GaussianBlur(w / 300)))
    d = ImageDraw.Draw(im)
    for _ in range(int(w*h/9000)):
        x = random.random()*w; y = random.random()*h*.6; r = random.choice([1, 1, 1.5, 2.2]) * w/1672
        d.ellipse([x-r, y-r, x+r, y+r], fill=(230, 244, 255, random.randint(120, 255)))
    return im.convert('RGB')

def sun(s):
    """The menu's 'sun' layer becomes a pale moon with a cold blue glow."""
    im = Image.new('RGBA', (s, s), (0, 0, 0, 0))
    glow = Image.new('RGBA', (s, s), (0, 0, 0, 0)); gd = ImageDraw.Draw(glow)
    c = s/2
    for r, a in ((.48, 30), (.40, 55), (.33, 90)):
        gd.ellipse([c-r*s, c-r*s, c+r*s, c+r*s], fill=(140, 200, 255, a))
    glow = glow.filter(ImageFilter.GaussianBlur(s*.04)); im.alpha_composite(glow)
    d = ImageDraw.Draw(im); r = .25*s
    d.ellipse([c-r, c-r, c+r, c+r], fill=(236, 246, 255, 255))
    for cx, cy, cr in ((-.3, -.2, .18), (.25, .15, .12), (-.05, .35, .1)):
        d.ellipse([c+cx*r-cr*r, c+cy*r-cr*r, c+cx*r+cr*r, c+cy*r+cr*r], fill=(206, 224, 242, 255))
    return im

def pine(d, x, base, h, w, col, snow=None):
    for k in range(5):
        top = base - h + k*h*.17; half = w*(.35 + k*.16)
        d.polygon([(x, top), (x-half, top+h*.30), (x+half, top+h*.30)], fill=col)
        if snow: d.polygon([(x, top), (x-half*.45, top+h*.12), (x+half*.45, top+h*.12)], fill=snow)
    d.rectangle([x-w*.05, base-h*.12, x+w*.05, base], fill=col)

def hills(W, H, ybase, amp, col, seed):
    rnd = random.Random(seed); ph = [rnd.random()*6.28 for _ in range(3)]
    pts = [(0, H)]
    for x in range(0, W+8, 8):
        y = ybase + amp*(math.sin(x/W*3.1+ph[0]) * .6 + math.sin(x/W*7.3+ph[1]) * .3 + math.sin(x/W*13+ph[2]) * .1)
        pts.append((x, y))
    pts.append((W, H)); return pts

def snowman_sil(d, cx, base, s, col):
    """Snowman silhouette with a top hat and stick arms."""
    for r, y in ((.34, .30), (.26, .82), (.19, 1.24)):
        d.ellipse([cx - r*s, base - (y + r)*s, cx + r*s, base - (y - r)*s], fill=col)
    d.rectangle([cx - .24*s, base - 1.44*s, cx + .24*s, base - 1.40*s], fill=col)
    d.rectangle([cx - .15*s, base - 1.74*s, cx + .15*s, base - 1.42*s], fill=col)
    for side in (-1, 1):
        d.line([(cx + side*.22*s, base - .9*s), (cx + side*.55*s, base - 1.15*s)], fill=col, width=max(2, int(s*.03)))

def near_layer(W, H):
    im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    col = (214, 234, 250, 255)
    d.polygon(hills(W, H, H*.84, H*.035, col, 3), fill=col)
    rnd = random.Random(11)
    for x in (.04, .10, .90, .96, .84):
        pine(d, x*W, H*.9, H*rnd.uniform(.36, .52), H*.17, (16, 44, 56, 255), (236, 246, 255, 255))
    snowman_sil(d, W*.30, H*.86, H*.22, (16, 30, 48, 255))
    d.rectangle([0, H*.93, W, H], fill=col)
    return im

def mid_layer(W, H):
    im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    col = (96, 140, 182, 255)
    d.polygon(hills(W, H, H*.72, H*.05, col, 5), fill=col)
    rnd = random.Random(2)
    for i in range(26):
        x = rnd.uniform(0, 1)*W; base = H*.76 + rnd.uniform(-.02, .03)*H
        pine(d, x, base, H*rnd.uniform(.13, .24), H*.07, (34, 74, 96, 255), (190, 220, 240, 255))
    d.rectangle([0, H*.85, W, H], fill=col)
    return im

W, H = 1672, 941
sk = sky(2880, 1620); sk.save(OUT + '/menu/bg_sky.jpg', quality=92)
sn = sun(1024); sn.save(OUT + '/menu/bg_sun.png')
mid = mid_layer(W, H); mid.save(OUT + '/menu/bg_mid.png')
near = near_layer(W, H); near.save(OUT + '/menu/bg_near.png')
comp = sk.resize((W, H)).convert('RGBA'); comp.alpha_composite(sn.resize((600, 600)), (1000, 150)); comp.alpha_composite(mid); comp.alpha_composite(near)
comp.convert('RGB').save(OUT + '/spectre_backdrop.png')

# ---------- snowman mascot ----------
def ell(cx, cy, rx, ry, rot=0, n=48):
    pts = []
    for i in range(n):
        a = i/n*6.2832; x = rx*math.cos(a); y = ry*math.sin(a)
        pts.append((cx + x*math.cos(rot) - y*math.sin(rot), cy + x*math.sin(rot) + y*math.cos(rot)))
    return pts

def snowman(size, expr='happy', hat=False):
    """Snowman head and shoulders: snowball head, coal eyes and smile, carrot nose, red scarf, top hat
    (or a yellow hard hat where Spectre's ghost wore one)."""
    S = 3; N = size*S; im = Image.new('RGBA', (N, N), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    U = lambda v: v*N
    OL = (28, 52, 84, 255); SNOW = (246, 251, 255, 255); SHADE = (204, 224, 242, 255); COAL = (26, 33, 48, 255)
    RED = (216, 48, 58, 255); CARROT = (255, 138, 42, 255)
    def shape(pts, col):
        d.polygon([(U(x), U(y)) for x, y in pts], fill=col)
    def outlined(pts, col):
        cx = sum(p[0] for p in pts)/len(pts); cy = sum(p[1] for p in pts)/len(pts); big = []
        for x, y in pts:
            dx, dy = x-cx, y-cy; L = math.hypot(dx, dy) or 1
            big.append((x+dx/L*.016, y+dy/L*.016))
        shape(big, OL); shape(pts, col)
    outlined(ell(.5, .98, .40, .22), SNOW)                       # shoulders (body snowball)
    shape(ell(.5, 1.02, .34, .14), SHADE)
    outlined(ell(.5, .56, .30, .29), SNOW)                       # head
    shape(ell(.56, .62, .22, .2), (236, 245, 253, 255))
    outlined([(.22, .78), (.78, .78), (.80, .86), (.20, .86)], RED)   # scarf
    outlined([(.64, .80), (.74, .80), (.80, .98), (.68, .99)], RED)
    for ex in (.40, .60):                                         # coal eyes
        d.ellipse([U(ex-.04), U(.48-.045), U(ex+.04), U(.48+.045)], fill=COAL)
        d.ellipse([U(ex-.018), U(.48-.03), U(ex+.004), U(.48-.008)], fill=(255, 255, 255, 255))
    if expr == 'angry':
        d.line([(U(.32), U(.38)), (U(.45), U(.43))], fill=COAL, width=int(N*.022)); d.line([(U(.68), U(.38)), (U(.55), U(.43))], fill=COAL, width=int(N*.022))
    outlined([(.5, .55), (.5, .62), (.74, .60)], CARROT)          # carrot nose
    for i in range(-2, 3):                                        # coal smile (frown when angry)
        dy = i*i*.008 if expr != 'angry' else -i*i*.008
        y = .70 + dy if expr != 'angry' else .72 + dy
        d.ellipse([U(.5+i*.055-.018), U(y-.018), U(.5+i*.055+.018), U(y+.018)], fill=COAL)
    if hat:
        d.pieslice([U(.26), U(.10), U(.74), U(.52)], 180, 360, fill=(250, 205, 40, 255), outline=OL, width=int(N*.012))
        d.rectangle([U(.22), U(.29), U(.78), U(.33)], fill=(250, 205, 40, 255), outline=OL, width=int(N*.01))
    else:
        d.rectangle([U(.28), U(.27), U(.72), U(.31)], fill=COAL)  # top hat brim, red band, crown
        d.rectangle([U(.36), U(.04), U(.64), U(.28)], fill=COAL)
        d.rectangle([U(.36), U(.21), U(.64), U(.26)], fill=RED)
    return im.resize((size, size), Image.LANCZOS)

def comps(a):
    # bounding boxes of connected alpha regions (coarse, via downsample + flood)
    sm = (np.array(Image.fromarray(a).resize((a.shape[1]//6, a.shape[0]//6))) > 30)
    from collections import deque
    seen = np.zeros_like(sm); out = []
    for y in range(sm.shape[0]):
        for x in range(sm.shape[1]):
            if sm[y, x] and not seen[y, x]:
                q = deque([(y, x)]); seen[y, x] = 1; ys = [y]; xs = [x]
                while q:
                    cy, cx = q.popleft()
                    for ny, nx in ((cy+1, cx), (cy-1, cx), (cy, cx+1), (cy, cx-1)):
                        if 0 <= ny < sm.shape[0] and 0 <= nx < sm.shape[1] and sm[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = 1; q.append((ny, nx)); ys.append(ny); xs.append(nx)
                if len(ys) > 40: out.append((min(xs)*6, min(ys)*6, (max(xs)+1)*6, (max(ys)+1)*6))
    return out

def camera(im, box):
    d = ImageDraw.Draw(im); x0, y0, x1, y1 = box; w = x1-x0
    d.line([(x0+w*.78, y0+(y1-y0)*.62), (x1-w*.05, y0+(y1-y0)*.12)], fill=(60, 60, 70, 255), width=int(w*.025))
    d.rounded_rectangle([x1-w*.22, y0, x1, y0+w*.17], radius=int(w*.02), fill=(50, 50, 62, 255), outline=(20, 20, 26, 255), width=3)
    d.ellipse([x1-w*.17, y0+w*.03, x1-w*.05, y0+w*.14], fill=(127, 212, 255, 255))

for name, expr in (('ghost_idle', 'happy'), ('ghost_active', 'angry'), ('ghost_freecam', 'angry'), ('ghost_roles', 'angry')):
    src = Image.open(G + name + '.png').convert('RGBA'); a = np.array(src)
    out = Image.new('RGBA', src.size, (0, 0, 0, 0))
    for (x0, y0, x1, y1) in comps(a[..., 3]):
        cw, ch = x1-x0, y1-y0
        sub = a[y0:y1, x0:x1]
        yellow = ((sub[..., 0] > 220) & (sub[..., 1] > 170) & (sub[..., 2] < 90) & (sub[..., 3] > 200)).sum() > 200
        side = int(min(cw, ch*1.15)) if name != 'ghost_freecam' else int(min(cw*.78, ch))
        side = max(side, 40)
        d = snowman(side, expr if name != 'ghost_roles' else 'angry', hat=bool(yellow))
        px = x0 + (0 if name == 'ghost_freecam' else (cw-side)//2); py = y0 + max(0, (ch-side)//2) + (int(ch*.1) if name == 'ghost_freecam' else 0)
        out.alpha_composite(d, (px, py))
        if name == 'ghost_freecam': camera(out, (x0, y0, x1, y1))
    out.save(OUT + '/' + name + '.png')
print('done')
