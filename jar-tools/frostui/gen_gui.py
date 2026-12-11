# Draws the module-workspace backdrop (a frozen lake at night) and crops the snowman mascot out of ghost_idle.png
# (painted by gen.py). Usage: python gen_gui.py <newassets-dir>
import sys, os, math, random
from PIL import Image, ImageDraw, ImageFilter

out = sys.argv[1]
W, H = 1600, 1000
rnd = random.Random(1225)

# cold navy gradient matching the Frost theme (#101C2C -> #0A1220) with an icy glow bottom-right
bg = Image.new('RGB', (W, H))
px = bg.load()
for y in range(H):
    for x in range(W):
        t = y / H
        r = 16 + (10 - 16) * t; g = 28 + (18 - 28) * t; b = 44 + (32 - 44) * t
        d = math.hypot((x - W * 0.82) / W, (y - H * 1.05) / H)
        glow = max(0.0, 1 - d / 0.75) ** 2
        px[x, y] = (int(r + 20 * glow), int(g + 60 * glow), int(b + 90 * glow))
img = bg.convert('RGBA')


def flake(d, cx, cy, s, ang, col, width):
    for i in range(6):
        a = ang + i * math.pi / 3
        ex, ey = cx + math.cos(a) * s, cy + math.sin(a) * s
        d.line([(cx, cy), (ex, ey)], fill=col, width=width)
        for k in (.5, .75):
            bx, by = cx + math.cos(a) * s * k, cy + math.sin(a) * s * k
            for sd in (-1, 1):
                b2 = a + sd * .7
                d.line([(bx, by), (bx + math.cos(b2) * s * .25, by + math.sin(b2) * s * .25)], fill=col, width=width)


# scattered faint snowflakes of different sizes
layer = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(layer)
for _ in range(60):
    s = rnd.uniform(8, 34)
    flake(d, rnd.uniform(0, W), rnd.uniform(0, H * 0.85), s, rnd.uniform(0, 1), (210, 236, 255, rnd.randint(14, 30)), max(1, int(s / 12)))
for _ in range(400):
    x, y, r = rnd.uniform(0, W), rnd.uniform(0, H), rnd.uniform(.6, 2)
    d.ellipse([x - r, y - r, x + r, y + r], fill=(235, 246, 255, rnd.randint(20, 60)))
img.alpha_composite(layer.filter(ImageFilter.GaussianBlur(0.6)))

# snowy hills, a frozen lake strip and pine silhouettes along the bottom
hill = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(hill)
for base, amp, col, ph in ((H - 120, 26, (60, 96, 130, 140), 0.0), (H - 64, 18, (150, 190, 222, 120), 1.7)):
    pts = [(0, H)] + [(xx, base - amp * math.sin(xx / 210 + ph) - amp * 0.5 * math.sin(xx / 90 + ph)) for xx in range(0, W + 10, 10)] + [(W, H)]
    d.polygon(pts, fill=col)
d.rectangle([0, H - 34, W, H], fill=(120, 180, 220, 70))
for x in range(0, W, 60):
    d.line([(x, H - 30), (x + 40, H - 30)], fill=(220, 240, 255, 60), width=2)
for cx, s in ((120, 120), (190, 90), (1380, 140), (1470, 100)):
    for k in range(3):
        top = H - 64 - s + k * s * .25; half = s * (.22 + k * .1)
        d.polygon([(cx, top), (cx - half, top + s * .4), (cx + half, top + s * .4)], fill=(18, 40, 54, 220))
img.alpha_composite(hill)

img.convert('RGB').save(os.path.join(out, 'frost_workspace_bg.png'), optimize=True)

m = Image.open(os.path.join(out, 'ghost_idle.png')).convert('RGBA')
bb = m.getbbox(); side = max(bb[2] - bb[0], bb[3] - bb[1]); pad = int(side * 0.06)
cx, cy = (bb[0] + bb[2]) // 2, (bb[1] + bb[3]) // 2; half = side // 2 + pad
m = m.crop((cx - half, cy - half, cx + half, cy + half)).resize((512, 512), Image.LANCZOS)
m.save(os.path.join(out, 'snowman_mascot.png'), optimize=True)
print('wrote frost_workspace_bg.png, snowman_mascot.png')
