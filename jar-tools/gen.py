# Frost Client: paints the main-menu scene layers (menu/bg_sky.jpg, bg_sun.png, bg_mid.png, bg_near.png) as a snowy night
# and replaces Spectre's four ghost mascot poses (ghost_idle/active/freecam/roles.png) with crystal snowflakes in the same spots.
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

def near_layer(W, H):
    im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    col = (214, 234, 250, 255)
    d.polygon(hills(W, H, H*.84, H*.035, col, 3), fill=col)
    rnd = random.Random(11)
    for x in (.04, .10, .90, .96, .84):
        pine(d, x*W, H*.9, H*rnd.uniform(.36, .52), H*.17, (16, 44, 56, 255), (236, 246, 255, 255))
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

# ---------- crystal snowflake mascot ----------
def crystal(size, bright=False):
    """Frost's mascot: a crystalline six-armed snowflake with tapered arms, three pairs of branches, diamond tips,
    a hexagon core and a soft icy glow."""
    S = 4; N = size*S; c = N/2; r = N*.40
    im = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    glow = Image.new('RGBA', (N, N), (0, 0, 0, 0)); gd = ImageDraw.Draw(glow)
    gd.ellipse([c-r*.9, c-r*.9, c+r*.9, c+r*.9], fill=(127, 212, 255, 120 if bright else 80))
    im.alpha_composite(glow.filter(ImageFilter.GaussianBlur(N*.08)))
    d = ImageDraw.Draw(im)
    ICE = (127, 212, 255, 255); FROST = (236, 248, 255, 255); DEEP = (30, 92, 150, 255); OL = (20, 60, 104, 255)
    def arm_pts(ang, w0, tip):
        ux, uy = math.cos(ang), math.sin(ang); px, py = -uy, ux
        return [(c + ux*r*.08 + px*w0, c + uy*r*.08 + py*w0), (c + ux*tip, c + uy*tip), (c + ux*r*.08 - px*w0, c + uy*r*.08 - py*w0)]
    for layer, (col, grow) in enumerate(((OL, 1.0), (FROST, 0.0))):
        for i in range(6):
            ang = -math.pi/2 + i*math.pi/3
            d.polygon(arm_pts(ang, r*.09 + grow*N*.012, r + grow*N*.012), fill=col)
            for at, ln, wd in ((.36, .30, .055), (.58, .24, .045), (.78, .15, .035)):
                bx, by = c + math.cos(ang)*r*at, c + math.sin(ang)*r*at
                for sd in (-1, 1):
                    b = ang + sd*1.0
                    d.line([(bx, by), (bx + math.cos(b)*r*ln, by + math.sin(b)*r*ln)], fill=col, width=max(1, int(r*wd + grow*N*.02)))
            tx, ty = c + math.cos(ang)*r, c + math.sin(ang)*r; dd = r*.08 + grow*N*.01
            ux, uy = math.cos(ang), math.sin(ang)
            d.polygon([(tx+ux*dd, ty+uy*dd), (tx-uy*dd*.7, ty+ux*dd*.7), (tx-ux*dd, ty-uy*dd), (tx+uy*dd*.7, ty-ux*dd*.7)], fill=col if layer == 0 else ICE)
    for i in range(6):   # icy centre line on each arm
        ang = -math.pi/2 + i*math.pi/3
        d.line([(c, c), (c + math.cos(ang)*r*.95, c + math.sin(ang)*r*.95)], fill=ICE, width=max(1, int(r*.03)))
    hexa = lambda rr: [(c + math.cos(math.pi/6 + k*math.pi/3)*rr, c + math.sin(math.pi/6 + k*math.pi/3)*rr) for k in range(6)]
    d.polygon(hexa(r*.22), fill=DEEP, outline=FROST, width=max(1, int(r*.03)))
    d.polygon(hexa(r*.1), fill=FROST)
    if bright:
        for sx, sy, ss in ((.78, .2, .05), (.2, .3, .035), (.82, .74, .03)):
            x, y, q = N*sx, N*sy, N*ss
            d.polygon([(x, y-q), (x+q*.25, y-q*.25), (x+q, y), (x+q*.25, y+q*.25), (x, y+q), (x-q*.25, y+q*.25), (x-q, y), (x-q*.25, y-q*.25)], fill=FROST)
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
        side = int(min(cw, ch*1.15)) if name != 'ghost_freecam' else int(min(cw*.78, ch))
        side = max(side, 40)
        d = crystal(side, bright=(expr == 'angry'))
        px = x0 + (0 if name == 'ghost_freecam' else (cw-side)//2); py = y0 + max(0, (ch-side)//2) + (int(ch*.1) if name == 'ghost_freecam' else 0)
        out.alpha_composite(d, (px, py))
        if name == 'ghost_freecam': camera(out, (x0, y0, x1, y1))
    out.save(OUT + '/' + name + '.png')
print('done')
