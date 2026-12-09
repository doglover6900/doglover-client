# Draws the module-workspace backdrop and copies the dog mascot. Usage: python gen_gui.py <newassets-dir>
import sys, os, math, random
from PIL import Image, ImageDraw, ImageFilter

out = sys.argv[1]
W, H = 1600, 1000
rnd = random.Random(6900)

# warm dusk gradient matching the Doglover theme (#1C1420 -> #140E1A, amber glow bottom-right)
bg = Image.new('RGB', (W, H))
px = bg.load()
for y in range(H):
    for x in range(W):
        t = y / H
        r = 28 + (20 - 28) * t; g = 20 + (14 - 20) * t; b = 32 + (26 - 32) * t
        d = math.hypot((x - W * 0.82) / W, (y - H * 1.05) / H)
        glow = max(0.0, 1 - d / 0.75) ** 2
        px[x, y] = (int(r + 70 * glow), int(g + 34 * glow), int(b + 6 * glow))
img = bg.convert('RGBA')

def paw(d, cx, cy, s, ang, col):
    def rot(dx, dy):
        c, si = math.cos(ang), math.sin(ang)
        return cx + (dx * c - dy * si) * s, cy + (dx * si + dy * c) * s
    def e(dx, dy, rx, ry):
        x, y = rot(dx, dy); d.ellipse([x - rx * s, y - ry * s, x + rx * s, y + ry * s], fill=col)
    e(0, 0.14, 0.24, 0.19)
    e(-0.29, -0.03, 0.09, 0.125); e(-0.13, -0.23, 0.10, 0.14); e(0.13, -0.23, 0.10, 0.14); e(0.29, -0.03, 0.09, 0.125)

def bone(d, cx, cy, s, ang, col):
    c, si = math.cos(ang), math.sin(ang)
    pts = []
    for dx, dy in ((-0.5, -0.07), (0.5, -0.07), (0.5, 0.07), (-0.5, 0.07)):
        pts.append((cx + (dx * c - dy * si) * s, cy + (dx * si + dy * c) * s))
    d.polygon(pts, fill=col)
    for ex in (-0.5, 0.5):
        for ey in (-0.09, 0.09):
            x = cx + (ex * c - ey * si) * s; y = cy + (ex * si + ey * c) * s
            r = 0.1 * s; d.ellipse([x - r, y - r, x + r, y + r], fill=col)

# trail of paw prints wandering across, plus scattered paws and bones
layer = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(layer)
x, y, a = -40, 760, -0.35
for i in range(26):
    side = 1 if i % 2 else -1
    px_, py_ = x + math.cos(a + math.pi / 2) * 18 * side, y + math.sin(a + math.pi / 2) * 18 * side
    paw(d, px_, py_, 46, a + math.pi / 2, (255, 179, 71, 34))
    x += math.cos(a) * 64; y += math.sin(a) * 64; a += rnd.uniform(-0.12, 0.10)
for _ in range(34):
    paw(d, rnd.uniform(0, W), rnd.uniform(0, H * 0.8), rnd.uniform(22, 44), rnd.uniform(-0.6, 0.6), (255, 205, 150, rnd.randint(10, 20)))
for _ in range(10):
    bone(d, rnd.uniform(0, W), rnd.uniform(0, H * 0.75), rnd.uniform(50, 80), rnd.uniform(-1, 1), (255, 233, 207, rnd.randint(10, 18)))
img.alpha_composite(layer.filter(ImageFilter.GaussianBlur(0.6)))

# low hills and sitting-dog silhouettes along the bottom
hill = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(hill)
for base, amp, col, ph in ((H - 110, 26, (58, 34, 44, 150), 0.0), (H - 60, 18, (40, 24, 34, 210), 1.7)):
    pts = [(0, H)] + [(xx, base - amp * math.sin(xx / 210 + ph) - amp * 0.5 * math.sin(xx / 90 + ph)) for xx in range(0, W + 10, 10)] + [(W, H)]
    d.polygon(pts, fill=col)

def sit(d, cx, base, s, col, pointy):
    P = lambda x, y: (cx + x * s, base + y * s)
    e = lambda x0, y0, x1, y1: d.ellipse([*P(x0, y0), *P(x1, y1)], fill=col)
    e(-0.42, -0.62, 0.22, 0.0)                                         # haunch
    d.polygon([P(-0.20, -0.55), P(0.10, -1.02), P(0.30, -0.95), P(0.24, -0.30), P(0.02, -0.30)], fill=col)  # chest
    d.rectangle([*P(0.08, -0.42), *P(0.22, 0.0)], fill=col)           # front leg
    e(0.04, -0.06, 0.34, 0.02)                                         # front paw
    e(-0.02, -1.30, 0.40, -0.90)                                       # head
    e(0.22, -1.12, 0.62, -0.94)                                        # snout
    if pointy:
        d.polygon([P(0.04, -1.18), P(0.10, -1.52), P(0.22, -1.24)], fill=col)
    else:
        d.polygon([P(0.02, -1.20), P(-0.10, -0.98), P(-0.02, -0.86), P(0.12, -1.12)], fill=col)
    d.line([P(-0.40, -0.10), P(-0.66, -0.26), P(-0.72, -0.52)], fill=col, width=max(3, int(0.08 * s)), joint='curve')  # tail
for cx, s, pointy in ((230, 92, False), (1250, 110, True), (1400, 74, False)):
    sit(d, cx, H - 64, s, (24, 14, 22, 235), pointy)
img.alpha_composite(hill)

img.convert('RGB').save(os.path.join(out, 'dog_workspace_bg.png'), optimize=True)

m = Image.open(os.path.join(out, 'ghost_idle.png')).convert('RGBA')
bb = m.getbbox(); side = max(bb[2] - bb[0], bb[3] - bb[1]); pad = int(side * 0.06)
cx, cy = (bb[0] + bb[2]) // 2, (bb[1] + bb[3]) // 2; half = side // 2 + pad
m = m.crop((cx - half, cy - half, cx + half, cy + half)).resize((512, 512), Image.LANCZOS)
m.save(os.path.join(out, 'dog_mascot.png'), optimize=True)
print('wrote dog_workspace_bg.png, dog_mascot.png')
