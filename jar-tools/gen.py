import math, random, numpy as np
from PIL import Image, ImageDraw, ImageFilter
import sys
SRC = sys.argv[1]   # extracted jar dir
OUT = sys.argv[2]
G = SRC + '/assets/spectre/textures/gui/'
random.seed(7)

def lerp(a, b, t): return tuple(int(a[i] + (b[i]-a[i])*t) for i in range(3))
def hexc(h): return tuple(int(h[i:i+2], 16) for i in (1, 3, 5))

# ---------- scene layers ----------
def sky(w, h):
    stops = [(0, hexc('#0b0a1c')), (.45, hexc('#2a1630')), (.75, hexc('#6b2f3a')), (1, hexc('#d0703c'))]
    a = np.zeros((h, w, 3), np.uint8)
    for y in range(h):
        t = y / (h-1)
        for i in range(len(stops)-1):
            if stops[i][0] <= t <= stops[i+1][0]:
                f = (t-stops[i][0])/(stops[i+1][0]-stops[i][0]); a[y, :] = lerp(stops[i][1], stops[i+1][1], f); break
    im = Image.fromarray(a, 'RGB'); d = ImageDraw.Draw(im)
    for _ in range(int(w*h/9000)):
        x = random.random()*w; y = random.random()*h*.6; r = random.choice([1, 1, 1.5, 2.2]) * w/1672
        al = random.randint(120, 255)
        d.ellipse([x-r, y-r, x+r, y+r], fill=(255, 233, 207))
    return im

def sun(s):
    im = Image.new('RGBA', (s, s), (0, 0, 0, 0))
    glow = Image.new('RGBA', (s, s), (0, 0, 0, 0)); gd = ImageDraw.Draw(glow)
    c = s/2
    for r, a in ((.48, 40), (.40, 70), (.33, 110)):
        gd.ellipse([c-r*s, c-r*s, c+r*s, c+r*s], fill=(255, 150, 70, a))
    glow = glow.filter(ImageFilter.GaussianBlur(s*.04)); im.alpha_composite(glow)
    d = ImageDraw.Draw(im); r = .27*s
    d.ellipse([c-r, c-r, c+r, c+r], fill=(255, 205, 130, 255))
    d.ellipse([c-r*.86, c-r*.86, c+r*.86, c+r*.86], fill=(255, 224, 166, 255))
    return im

def pine(d, x, base, h, w, col):
    for k in range(5):
        top = base - h + k*h*.17; half = w*(.35 + k*.16)
        d.polygon([(x, top), (x-half, top+h*.30), (x+half, top+h*.30)], fill=col)
    d.rectangle([x-w*.05, base-h*.12, x+w*.05, base], fill=col)

def hills(W, H, ybase, amp, col, seed):
    rnd = random.Random(seed); ph = [rnd.random()*6.28 for _ in range(3)]
    pts = [(0, H)]
    for x in range(0, W+8, 8):
        y = ybase + amp*(math.sin(x/W*3.1+ph[0]) * .6 + math.sin(x/W*7.3+ph[1]) * .3 + math.sin(x/W*13+ph[2]) * .1)
        pts.append((x, y))
    pts.append((W, H)); return pts

def dog_sit(d, cx, base, s, col):
    # simple sitting dog silhouette, facing right toward the sun
    P = lambda x, y: (cx + x*s, base - y*s)
    d.polygon([P(-.30, 0), P(-.25, .55), P(-.10, .85), P(.05, .92), P(.12, .60), P(.28, .0)], fill=col)   # body
    d.ellipse([cx+.02*s, base-1.28*s, cx+.46*s, base-.84*s], fill=col)                                   # head
    d.polygon([P(.40, 1.0), P(.70, .95), P(.72, .86), P(.42, .84)], fill=col)                               # snout
    d.polygon([P(.08, 1.22), P(.04, 1.52), P(.22, 1.32)], fill=col)                                          # ear
    d.polygon([P(.24, 1.30), P(.24, 1.56), P(.36, 1.34)], fill=col)                                          # ear 2
    d.polygon([P(-.30, .10), P(-.62, .12), P(-.78, .30), P(-.70, .32), P(-.55, .20), P(-.28, .24)], fill=col)  # tail

def near_layer(W, H):
    im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    col = (20, 11, 24, 255)
    d.polygon(hills(W, H, H*.84, H*.035, col, 3), fill=col)
    rnd = random.Random(11)
    for x in (.04, .10, .90, .96, .84):
        pine(d, x*W, H*.9, H*rnd.uniform(.36, .52), H*.17, col)
    dog_sit(d, W*.30, H*.835, H*.22, col)
    d.rectangle([0, H*.93, W, H], fill=col)
    return im

def mid_layer(W, H):
    im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    col = (52, 24, 40, 255)
    d.polygon(hills(W, H, H*.72, H*.05, col, 5), fill=col)
    rnd = random.Random(2)
    for i in range(26):
        x = rnd.uniform(0, 1)*W; base = H*.76 + rnd.uniform(-.02, .03)*H
        pine(d, x, base, H*rnd.uniform(.13, .24), H*.07, col)
    d.rectangle([0, H*.85, W, H], fill=col)
    return im

W, H = 1672, 941
sk = sky(2880, 1620); sk.save(OUT + '/menu/bg_sky.jpg', quality=92)
sn = sun(1024); sn.save(OUT + '/menu/bg_sun.png')
mid = mid_layer(W, H); mid.save(OUT + '/menu/bg_mid.png')
near = near_layer(W, H); near.save(OUT + '/menu/bg_near.png')
comp = sk.resize((W, H)).convert('RGBA'); comp.alpha_composite(sn.resize((600, 600)), (1000, 150)); comp.alpha_composite(mid); comp.alpha_composite(near)
comp.convert('RGB').save(OUT + '/spectre_backdrop.png')

# ---------- dog mascot ----------
def ell(cx, cy, rx, ry, rot=0, n=48):
    pts = []
    for i in range(n):
        a = i/n*6.2832; x = rx*math.cos(a); y = ry*math.sin(a)
        pts.append((cx + x*math.cos(rot) - y*math.sin(rot), cy + x*math.sin(rot) + y*math.cos(rot)))
    return pts

def dog(size, expr='happy', hat=False):
    S = 3; N = size*S; im = Image.new('RGBA', (N, N), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    U = lambda v: v*N
    OL = (42, 24, 14, 255); TAN = (232, 168, 84, 255); EAR = (140, 84, 40, 255); CRM = (255, 238, 210, 255)
    def shape(pts, col, w=.018):
        d.polygon([(U(x), U(y)) for x, y in pts], fill=col, outline=None)
    def outlined(pts, col):
        big = []
        cx = sum(p[0] for p in pts)/len(pts); cy = sum(p[1] for p in pts)/len(pts)
        for x, y in pts:
            dx, dy = x-cx, y-cy; L = math.hypot(dx, dy) or 1
            big.append((x+dx/L*.016, y+dy/L*.016))
        shape(big, OL); shape(pts, col)
    outlined(ell(.20, .50, .10, .22, .25), EAR); outlined(ell(.80, .50, .10, .22, -.25), EAR)
    outlined(ell(.5, .52, .33, .30), TAN)
    outlined(ell(.5, .67, .19, .14), CRM)
    outlined(ell(.5, .575, .065, .045), (40, 24, 20, 255))
    d.line([(U(.5), U(.62)), (U(.5), U(.70))], fill=OL, width=int(N*.012))
    if expr == 'happy':
        d.arc([U(.38), U(.62), U(.5), U(.78)], 20, 160, fill=OL, width=int(N*.014)); d.arc([U(.5), U(.62), U(.62), U(.78)], 20, 160, fill=OL, width=int(N*.014))
        outlined(ell(.5, .79, .05, .06), (240, 110, 130, 255))
    else:
        d.polygon([(U(.36), U(.70)), (U(.64), U(.70)), (U(.58), U(.80)), (U(.42), U(.80))], fill=OL)
        outlined(ell(.5, .79, .05, .05), (240, 110, 130, 255))
    for ex in (.38, .62):
        d.ellipse([U(ex-.045), U(.42-.05), U(ex+.045), U(.42+.05)], fill=(30, 20, 20, 255))
        d.ellipse([U(ex-.015), U(.42-.03), U(ex+.01), U(.42-.005)], fill=(255, 255, 255, 255))
    if expr == 'angry':
        d.line([(U(.31), U(.33)), (U(.44), U(.38))], fill=OL, width=int(N*.02)); d.line([(U(.69), U(.33)), (U(.56), U(.38))], fill=OL, width=int(N*.02))
    if hat:
        d.pieslice([U(.28), U(.12), U(.72), U(.52)], 180, 360, fill=(250, 205, 40, 255), outline=OL, width=int(N*.012))
        d.rectangle([U(.24), U(.31), U(.76), U(.35)], fill=(250, 205, 40, 255), outline=OL, width=int(N*.01))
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
    d.ellipse([x1-w*.17, y0+w*.03, x1-w*.05, y0+w*.14], fill=(80, 215, 235, 255))

for name, expr in (('ghost_idle', 'happy'), ('ghost_active', 'angry'), ('ghost_freecam', 'angry'), ('ghost_roles', 'angry')):
    src = Image.open(G + name + '.png').convert('RGBA'); a = np.array(src)
    out = Image.new('RGBA', src.size, (0, 0, 0, 0))
    for (x0, y0, x1, y1) in comps(a[..., 3]):
        cw, ch = x1-x0, y1-y0
        if name == 'ghost_freecam' and cw > ch*1.2: pass
        sub = a[y0:y1, x0:x1]
        yellow = ((sub[..., 0] > 220) & (sub[..., 1] > 170) & (sub[..., 2] < 90) & (sub[..., 3] > 200)).sum() > 200
        side = int(min(cw, ch*1.15)) if name != 'ghost_freecam' else int(min(cw*.78, ch))
        side = max(side, 40)
        d = dog(side, expr if name != 'ghost_roles' else 'angry', hat=bool(yellow))
        px = x0 + (0 if name == 'ghost_freecam' else (cw-side)//2); py = y0 + max(0, (ch-side)//2) + (int(ch*.1) if name == 'ghost_freecam' else 0)
        out.alpha_composite(d, (px, py))
        if name == 'ghost_freecam': camera(out, (x0, y0, x1, y1))
    out.save(OUT + '/' + name + '.png')
print('done')
