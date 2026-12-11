# Frost Client: makes the "Frost Sight PvP Pack" used by the Frost Sight module (new files, made by this script).
# Usage: python gen_frostsight.py <minecraft client jar> <out dir>
# Writes <out dir>/frostsight_pvp/, which becomes resourcepacks/frostsight_pvp/ inside the mod jar. What it changes:
#  - lower fire: the top half of the fire_1 / soul_fire_1 frames is cleared, so the burning overlay covers less of the screen
#  - smaller, lower held items and a smaller shield in first person (display transforms of item/handheld,
#    item/generated and item/shield)
#  - clear glass (only the frame is left) and an almost clear pumpkin view and underwater overlay
import io, json, os, shutil, sys, zipfile
from PIL import Image, ImageDraw

MC, OUT = sys.argv[1], sys.argv[2]
jar = zipfile.ZipFile(MC)
A = 'assets/minecraft/'
PACK = os.path.join(OUT, 'frostsight_pvp')


def read_json(path):
    return json.loads(jar.read(A + path))


def read_png(path):
    return Image.open(io.BytesIO(jar.read(A + path))).convert('RGBA')


def write(path, data):
    p = os.path.join(PACK, *('assets/minecraft/' + path).split('/'))
    os.makedirs(os.path.dirname(p), exist_ok=True)
    if isinstance(data, Image.Image):
        data.save(p)
    else:
        with open(p, 'w') as f:
            json.dump(data, f, indent=2)


def low_fire(name):
    im = read_png('textures/block/' + name)
    w = im.width
    px = im.load()
    for y in range(im.height):
        fy = y % w  # row inside its 16x16 frame
        for x in range(w):
            r, g, b, a = px[x, y]
            if fy < w // 2:
                px[x, y] = (r, g, b, 0)
            elif fy < w // 2 + 2:  # soft edge
                px[x, y] = (r, g, b, a // 2)
    write('textures/block/' + name, im)


def first_person(model, scale, lower):
    j = read_json('models/item/' + model + '.json')
    for key in ('firstperson_righthand', 'firstperson_lefthand'):
        d = j.get('display', {}).get(key)
        if not d:
            continue
        d['scale'] = [round(s * scale, 3) for s in d.get('scale', [1, 1, 1])]
        t = d.get('translation', [0, 0, 0])
        d['translation'] = [t[0], round(t[1] - lower, 3), t[2]]
    write('models/item/' + model + '.json', j)


def clear_glass(name):
    im = read_png('textures/block/' + name)
    w, h = im.size
    px = im.load()
    for y in range(h):
        for x in range(w):
            if 0 < x < w - 1 and 0 < y < h - 1:
                r, g, b, a = px[x, y]
                px[x, y] = (r, g, b, 0)
    write('textures/block/' + name, im)


def fade(path, keep):
    im = read_png(path)
    r, g, b, a = im.split()
    im = Image.merge('RGBA', (r, g, b, a.point(lambda v: int(v * keep))))
    write(path, im)


def icon():
    S = 256
    im = Image.new('RGBA', (S, S), (24, 18, 34, 255))
    d = ImageDraw.Draw(im)
    # an eye with a snowflake for the pupil, on a sword-red ring
    d.ellipse([18, 18, S - 18, S - 18], outline=(214, 52, 52, 255), width=14)
    d.ellipse([40, 78, S - 40, S - 78], fill=(250, 240, 222, 255))
    d.ellipse([86, 86, S - 86, S - 86], fill=(127, 212, 255, 255))
    import math
    for i in range(6):
        a = i * math.pi / 3
        d.line([(128, 128), (128 + math.cos(a) * 34, 128 + math.sin(a) * 34)], fill=(16, 40, 72, 255), width=7)
    d.ellipse([118, 118, 138, 138], fill=(16, 40, 72, 255))
    im.resize((64, 64), Image.LANCZOS).save(os.path.join(PACK, 'pack.png'))


if __name__ == '__main__':
    shutil.rmtree(OUT, ignore_errors=True)
    os.makedirs(PACK)
    with open(os.path.join(PACK, 'pack.mcmeta'), 'w') as f:
        json.dump({'pack': {'description': 'Frost Sight PvP pack: low fire, small held items and shield, clear glass',
                            'min_format': 88, 'max_format': 100}}, f, indent=2)
    icon()
    low_fire('fire_1.png'); low_fire('soul_fire_1.png')
    first_person('handheld', 0.78, 1.4)
    first_person('handheld_rod', 0.78, 1.4)
    first_person('handheld_mace', 0.78, 1.4)
    first_person('generated', 0.8, 1.0)
    first_person('shield', 0.7, 2.5)
    first_person('shield_blocking', 0.75, 1.5)
    clear_glass('glass.png'); clear_glass('glass_pane_top.png')
    fade('textures/misc/pumpkinblur.png', 0.12)
    fade('textures/misc/underwater.png', 0.35)
    n = sum(len(fs) for _, _, fs in os.walk(PACK))
    print('frost sight pvp pack: %d files' % n)
