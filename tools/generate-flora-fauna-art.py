"""Generate Watershed-32-unified botanical textures (32x32 painterly pixel art, 0 semi-alpha),
rustic food item icons (16x16), and exact-UV 3D entity skins for all 12 McMax 2 wildlife species,
and sync both McMax-Watershed-32.zip and McMax-Watershed-Light.zip."""
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo
import math
import random
import re
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/mcmax2/textures"
BLOCK_DIR = ASSETS / "block"
ITEM_DIR = ASSETS / "item"
ENTITY_DIR = ASSETS / "entity"


def rgba(hex_str, a=255):
    h = hex_str.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def shade(col, factor):
    r, g, b, a = col
    return (
        max(0, min(255, int(r * factor))),
        max(0, min(255, int(g * factor))),
        max(0, min(255, int(b * factor))),
        a,
    )


def new_img(w, h):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def px(img, x, y, col):
    x, y = int(round(x)), int(round(y))
    if 0 <= x < img.width and 0 <= y < img.height:
        # Enforce crisp hard-cutout alpha (0 or 255) matching Watershed 32
        img.putpixel((x, y), (col[0], col[1], col[2], 255 if col[3] >= 128 else 0))


def blob(img, cx, cy, rx, ry, col, outline=None, highlight=None):
    for y in range(int(cy - ry - 1), int(cy + ry + 2)):
        for x in range(int(cx - rx - 1), int(cx + rx + 2)):
            dx = (x - cx) / max(0.5, rx)
            dy = (y - cy) / max(0.5, ry)
            d = dx * dx + dy * dy
            if d <= 1.0:
                c = col
                if highlight and dx < -0.15 and dy < -0.15 and d < 0.55:
                    c = highlight
                elif outline and d > 0.65:
                    c = outline
                px(img, x, y, c)


def stem(img, x0, y0, x1, y1, col, thickness=1, bend=0.0):
    steps = max(int(math.ceil(abs(y1 - y0))), int(math.ceil(abs(x1 - x0))), 1) * 2
    for i in range(steps + 1):
        t = i / steps
        x = x0 + (x1 - x0) * t + math.sin(t * math.pi) * bend
        y = y0 + (y1 - y0) * t
        for ox in range(thickness):
            px(img, x + ox, y, col)


# ------------------------------------------------------------------
# WATERSHED 32 / OZOCRAFT BOTANICAL PAINTING PRIMITIVES (32x32)
# Crisp hard-cutout alpha, earthy desaturated greens, airy ragged
# pixel brushwork (no smooth geometric circles or thick outlines).
# ------------------------------------------------------------------
def twig(img, x0, y0, x1, y1, col_d, col_m, bend=0.0, rng=None, thick_base=False):
    rng = rng or random.Random(1)
    steps = max(int(math.ceil(abs(y1 - y0))), int(math.ceil(abs(x1 - x0))), 1) * 2
    for i in range(steps + 1):
        t = i / steps
        x = x0 + (x1 - x0) * t + math.sin(t * math.pi) * bend
        y = y0 + (y1 - y0) * t
        c = col_d if (i % 3 == 0 or rng.random() < 0.35) else col_m
        px(img, x, y, shade(c, 0.94 + rng.random() * 0.12))
        if thick_base and t < 0.42:
            px(img, x + 1, y, shade(col_d, 0.90 + rng.random() * 0.14))


def leaf_dab(img, x, y, dx, dy, pal, rng):
    """Draw an organic 2-4px angled leaf-let without geometric borders."""
    c_mid = pal[min(len(pal) - 1, rng.choice([1, 2, 2, 3]))]
    c_tip = pal[-1]
    c_sh = pal[0]
    px(img, x, y, shade(c_sh, 0.95 + rng.random() * 0.10))
    px(img, x + dx, y + dy, shade(c_mid, 0.94 + rng.random() * 0.12))
    if rng.random() < 0.8:
        px(img, x + dx * 1.8, y + dy * 1.4, shade(c_tip, 0.93 + rng.random() * 0.12))
    if rng.random() < 0.45:
        px(img, x + dx * 0.8, y + dy - 1, shade(c_mid, 0.95 + rng.random() * 0.10))


def leaf_spray(img, cx, cy, rx, ry, pal, rng, fill=0.64):
    """Watershed-32-style airy, ragged pixel foliage cluster (matches sweet_berry_bush_stage3)."""
    for y in range(int(cy - ry - 1), int(cy + ry + 2)):
        for x in range(int(cx - rx - 1), int(cx + rx + 2)):
            dx = (x - cx) / max(0.7, rx)
            dy = (y - cy) / max(0.7, ry)
            dist = dx * dx + dy * dy
            # Organic noisy edge so silhouette is ragged leaves, never a circle
            edge_noise = (rng.random() - 0.5) * 0.52
            if dist + edge_noise <= 0.96:
                # Airy micro-gaps like real bush twigs
                if dist > 0.45 and rng.random() > fill:
                    continue
                if dist < 0.25 and rng.random() > 0.82:
                    continue
                # Natural directional lighting (upper-left warm highlight, lower-right mossy shadow)
                light = (-dx * 0.45 - dy * 0.55) + (rng.random() - 0.5) * 0.48
                if light < -0.22:
                    c = pal[0]
                elif light < 0.06:
                    c = pal[1]
                elif light < 0.34:
                    c = pal[2]
                else:
                    c = pal[3]
                px(img, x, y, shade(c, 0.94 + rng.random() * 0.12))


def floret(img, cx, cy, radius, cols, rng, center_col=None):
    """Delicate naturalistic flower head with uneven pixel petals."""
    d, m, h = cols
    for y in range(int(cy - radius - 1), int(cy + radius + 2)):
        for x in range(int(cx - radius - 1), int(cx + radius + 2)):
            dx, dy = (x - cx) / max(0.6, radius), (y - cy) / max(0.6, radius)
            dist = dx * dx + dy * dy
            if dist + (rng.random() - 0.5) * 0.48 <= 0.92:
                c = h if (dy < -0.15 and rng.random() < 0.65) else (d if dy > 0.22 else m)
                px(img, x, y, shade(c, 0.95 + rng.random() * 0.10))
    if center_col:
        px(img, cx, cy, center_col)
        if radius >= 2.3:
            px(img, cx + 1, cy, shade(center_col, 0.85))


def berry_drupe(img, bx, by, bcols, rng):
    """Small 2-3px hanging wild berry tucked cleanly into bush foliage."""
    bd, bm, bh = bcols
    px(img, bx, by, bh)
    px(img, bx + 1, by, bm)
    px(img, bx, by + 1, bm)
    px(img, bx + 1, by + 1, bd)
    if rng.random() < 0.55:
        px(img, bx, by + 2, bd)


# ------------------------------------------------------------------
# 1. UNIFIED WATERSHED 32 WILD PLANT TEXTURES (32x32, 0 semi-alpha)
# ------------------------------------------------------------------
def draw_prairie_sage():
    img = new_img(32, 32)
    rng = random.Random(101)
    pal = [rgba("#465948"), rgba("#617863"), rgba("#819982"), rgba("#a6baa4")]
    bud = rgba("#c4cab3")
    stems = [(10, 9, -2.2), (16, 6, 0.4), (22, 10, 2.2), (13, 13, -1.2), (19, 14, 1.3)]
    for sx, top, bend in stems:
        twig(img, 16 + (sx - 16) * 0.22, 31, sx, top, pal[0], pal[1], bend, rng)
        for y in range(top + 1, 27, 2):
            t = (31 - y) / max(1, 31 - top)
            cx = 16 + (sx - 16) * (0.22 + 0.78 * t) + math.sin(t * math.pi) * bend
            leaf_dab(img, cx, y, -1.1, -0.7, pal, rng)
            leaf_dab(img, cx, y + 1, 1.1, -0.6, pal, rng)
            if y < top + 9 and rng.random() < 0.65:
                px(img, cx + rng.choice([-1, 0, 1]), y, bud)
    return img


def draw_desert_marigold():
    img = new_img(32, 32)
    rng = random.Random(102)
    gpal = [rgba("#425438"), rgba("#5b7048"), rgba("#768a5d"), rgba("#94a374")]
    fcols = (rgba("#9e6b1d"), rgba("#c9942a"), rgba("#e0bc56"))
    ctr = rgba("#6e4618")
    for lx, ly in [(8, 25), (12, 23), (20, 24), (24, 26), (15, 25)]:
        twig(img, 16, 31, lx, ly, gpal[0], gpal[1], (lx - 16) * 0.18, rng)
        leaf_dab(img, lx, ly, -1 if lx < 16 else 1, -0.6, gpal, rng)
    for fx, fy, bend in [(9, 14, -2.0), (16, 9, 0.4), (23, 15, 2.0), (13, 19, -1.0)]:
        twig(img, 16, 31, fx, fy + 2, gpal[0], gpal[2], bend, rng)
        floret(img, fx, fy, 2.5, fcols, rng, ctr)
    return img


def draw_sea_thrift():
    img = new_img(32, 32)
    rng = random.Random(103)
    gpal = [rgba("#2f4c39"), rgba("#44694d"), rgba("#5e8564"), rgba("#7fa17f")]
    fcols = (rgba("#8c445c"), rgba("#b86680"), rgba("#d998ad"))
    # Fine coastal sedge cushion
    for x in range(5, 28, 2):
        h = 22 + int(abs(x - 16) * 0.45) + rng.randint(-1, 1)
        twig(img, 16 + (x - 16) * 0.45, 31, x, h, gpal[0], gpal[2], (x - 16) * 0.12, rng)
        px(img, x, h, gpal[3])
    for fx, fy in [(9, 15), (16, 11), (23, 16), (13, 19), (20, 19)]:
        twig(img, 16 + (fx - 16) * 0.35, 28, fx, fy + 2, gpal[1], gpal[2], 0.5, rng)
        floret(img, fx, fy, 2.2, fcols, rng)
    return img


def draw_cattail():
    img = new_img(32, 32)
    rng = random.Random(104)
    gpal = [rgba("#2f4c28"), rgba("#466936"), rgba("#5f8246"), rgba("#7c9c5c")]
    cat_d, cat_m, cat_h = rgba("#3d2618"), rgba("#5c3a23"), rgba("#784f32")
    # Graceful arching reed blades (thin Watershed-32 strokes)
    for bx, top, bend in [(5, 11, -3.2), (9, 5, -2.0), (14, 10, -0.8), (19, 8, 1.0), (24, 6, 2.5), (27, 13, 3.0)]:
        twig(img, 16 + (bx - 16) * 0.30, 31, bx, top, gpal[0], gpal[2], bend, rng, thick_base=True)
        px(img, bx, top, gpal[3])
    # Two dark-velvet cattail heads
    for cx, top in [(12, 4), (20, 7)]:
        twig(img, cx, 31, cx, top - 3, gpal[1], gpal[2], 0, rng)
        for y in range(top, top + 8):
            px(img, cx - 1, y, cat_d)
            px(img, cx, y, cat_h if y % 3 == 0 else cat_m)
            px(img, cx + 1, y, cat_d)
        px(img, cx, top - 2, rgba("#a89b6e"))
    return img


def draw_alpine_edelweiss():
    img = new_img(32, 32)
    rng = random.Random(105)
    gpal = [rgba("#415447"), rgba("#5b7361"), rgba("#7c9481"), rgba("#9eb3a1")]
    felt, white, gold = rgba("#bcc4c0"), rgba("#e6ebe7"), rgba("#bfa347")
    for x in range(7, 26, 2):
        twig(img, 16 + (x - 16) * 0.35, 31, x, 24 + abs(x - 16) // 3, gpal[0], gpal[2], 0, rng)
    for fx, fy in [(10, 18), (16, 13), (22, 19)]:
        twig(img, 16 + (fx - 16) * 0.3, 29, fx, fy + 1, gpal[1], gpal[2], 0, rng)
        # Star-like felted white bracts
        for a in range(0, 360, 45):
            r = 3.6 if a % 90 == 0 else 2.8
            ex = fx + math.cos(math.radians(a)) * r
            ey = fy + math.sin(math.radians(a)) * r
            twig(img, fx, fy, ex, ey, felt, white, 0, rng)
        px(img, fx, fy, gold)
        px(img, fx + 1, fy, shade(gold, 0.82))
        px(img, fx, fy - 1, rgba("#d9c26c"))
    return img


def draw_arctic_poppy():
    img = new_img(32, 32)
    rng = random.Random(106)
    gpal = [rgba("#3b523c"), rgba("#547052"), rgba("#728f6b"), rgba("#90ab85")]
    fcols = (rgba("#bda855"), rgba("#d9cb7c"), rgba("#ede6b2"))
    ctr = rgba("#8a6d28")
    for x in range(7, 26, 3):
        twig(img, 16, 31, x, 23 + abs(x - 16) // 3, gpal[0], gpal[2], (x - 16) * 0.15, rng)
        leaf_dab(img, x, 25, -1 if x < 16 else 1, -0.5, gpal, rng)
    for fx, fy, bend in [(10, 13, -1.8), (17, 9, 0.8), (23, 16, 1.8)]:
        twig(img, 16, 30, fx, fy + 2, gpal[0], gpal[1], bend, rng)
        floret(img, fx, fy, 2.5, fcols, rng, ctr)
    return img


def draw_golden_chanterelle():
    img = new_img(32, 32)
    rng = random.Random(107)
    st_d, st_m = rgba("#8c5e20"), rgba("#ba8532")
    c_d, c_m, c_h = rgba("#9c631c"), rgba("#cc912f"), rgba("#e3b95b")
    for cx, base_y, h, w in [(10, 31, 9, 4.2), (17, 31, 12, 5.2), (23, 31, 8, 3.6)]:
        top_y = base_y - h
        for y in range(top_y + 3, base_y + 1):
            t = (y - top_y) / max(1, h)
            half = max(1, int((1 - t * 0.5) * (w * 0.38)))
            for x in range(cx - half, cx + half + 1):
                px(img, x, y, shade(st_d if x == cx + half else st_m, 0.92 + rng.random() * 0.14))
        # Wavy funnel cap
        for x in range(int(cx - w), int(cx + w) + 1):
            dx = (x - cx) / max(1.0, w)
            wave = math.sin(x * 0.9) * 0.7
            cap_y = top_y + 2 + dx * dx * 1.4 + wave
            px(img, x, cap_y - 1, c_h if dx < 0.2 else c_m)
            px(img, x, cap_y, c_m if abs(dx) < 0.7 else c_d)
            px(img, x, cap_y + 1, c_d)
    return img


def draw_wild_ginger():
    img = new_img(32, 32)
    rng = random.Random(108)
    gpal = [rgba("#234224"), rgba("#345c33"), rgba("#4a7844"), rgba("#68945c")]
    blossom = (rgba("#5e222e"), rgba("#823242"), rgba("#a64d5e"))
    for lx, ly, rx, ry in [(10, 19, 4.2, 3.4), (21, 18, 4.4, 3.4), (15, 13, 4.6, 3.6)]:
        twig(img, 16, 31, lx, ly + 2, gpal[0], gpal[1], 0, rng)
        leaf_spray(img, lx, ly, rx, ry, gpal, rng, fill=0.82)
        # Pale midrib vein
        twig(img, lx, ly + 2, lx, ly - 2, gpal[2], gpal[3], 0, rng)
    floret(img, 16, 28, 1.8, blossom, rng)
    return img


def draw_wild_leek():
    img = new_img(32, 32)
    rng = random.Random(109)
    bulb_d, bulb_m = rgba("#aba693"), rgba("#d6d2c0")
    rose = rgba("#994b5d")
    gpal = [rgba("#284f2b"), rgba("#3d6e3c"), rgba("#568c50"), rgba("#75ab68")]
    for cx, lean in [(11, -3), (16, 0), (21, 3)]:
        px(img, cx - 1, 30, bulb_d); px(img, cx, 30, bulb_m); px(img, cx + 1, 30, bulb_d)
        px(img, cx, 29, bulb_m); px(img, cx, 28, bulb_d)
        twig(img, cx, 27, cx + lean * 0.3, 22, shade(rose, 0.8), rose, 0, rng)
        # Arching broad twin blades
        twig(img, cx, 23, cx + lean - 3, 9, gpal[0], gpal[2], -1.6, rng, thick_base=True)
        twig(img, cx + 1, 23, cx + lean - 2, 10, gpal[1], gpal[3], -1.6, rng)
        twig(img, cx, 23, cx + lean + 3, 11, gpal[0], gpal[2], 1.5, rng, thick_base=True)
        twig(img, cx - 1, 23, cx + lean + 2, 12, gpal[2], gpal[3], 1.5, rng)
    return img


def draw_sea_lettuce():
    img = new_img(32, 32)
    rng = random.Random(110)
    epal = [rgba("#225937"), rgba("#327a4b"), rgba("#4a9960"), rgba("#70b87d")]
    for cx, top, amp in [(9, 10, 2.2), (16, 5, 2.8), (23, 11, 2.2), (13, 15, 1.8)]:
        for y in range(top, 32):
            wave = math.sin(y * 0.42 + cx) * amp
            w = 2.0 + math.sin(y * 0.38) * 1.1
            for dx in range(-int(w), int(w) + 1):
                if abs(dx) == int(w) and rng.random() < 0.35:
                    continue
                c = epal[0] if abs(dx) >= int(w) else (epal[3] if dx < 0 and (y + dx) % 3 == 0 else epal[2])
                px(img, cx + wave + dx, y, shade(c, 0.94 + rng.random() * 0.12))
    return img


# ---- 8 BRAND-NEW WAVE 2 BOTANICALS ----
def draw_silver_lupine():
    """Tall alpine & meadow violet-blue raceme spikes with silvery-sage palmate foliage."""
    img = new_img(32, 32)
    rng = random.Random(201)
    gpal = [rgba("#3b5446"), rgba("#53705e"), rgba("#728f7b"), rgba("#96b09d")]
    fcols = (rgba("#4d437a"), rgba("#6e63a6"), rgba("#9d94cf"))
    # Basal palmate leaves
    for lx, ly in [(7, 25), (11, 22), (21, 22), (25, 25), (16, 23)]:
        twig(img, 16, 31, lx, ly, gpal[0], gpal[2], (lx - 16) * 0.14, rng)
        leaf_dab(img, lx, ly, -1.2, -0.7, gpal, rng)
        leaf_dab(img, lx, ly, 1.2, -0.7, gpal, rng)
    # 3 dense conical flowering spires
    for sx, top, bend in [(10, 9, -1.2), (16, 3, 0.2), (22, 10, 1.2)]:
        twig(img, 16, 31, sx, top + 2, gpal[0], gpal[1], bend, rng)
        bot = 20 if sx == 16 else 21
        for y in range(top, bot):
            t = (y - top) / max(1, bot - top)
            half = 0 if t < 0.12 else (1 if t < 0.55 else 2)
            cx = sx + math.sin((1 - t) * math.pi) * (bend * 0.35)
            for ox in range(-half, half + 1):
                if abs(ox) == half and (y % 2 == 1) and rng.random() < 0.35:
                    continue
                c = fcols[2] if (t < 0.32 or ox < 0) else (fcols[1] if ox == 0 else fcols[0])
                px(img, cx + ox, y, shade(c, 0.94 + rng.random() * 0.12))
    return img


def draw_meadowsweet():
    """Airy creamy-ivory plumes on russet-green stems along rivers and damp meadows."""
    img = new_img(32, 32)
    rng = random.Random(202)
    gpal = [rgba("#334f2d"), rgba("#496b3d"), rgba("#648752"), rgba("#84a36e")]
    stem_r = rgba("#6b4c3b")
    cream = [rgba("#a8a085"), rgba("#cfc8ae"), rgba("#e6e0c8"), rgba("#f5f1e0")]
    for sx, top, bend in [(9, 10, -2.0), (16, 6, 0.4), (23, 11, 2.0)]:
        twig(img, 16, 31, sx, top + 3, stem_r, gpal[1], bend, rng)
        for y in range(18, 28, 3):
            t = (31 - y) / 24.0
            cx = 16 + (sx - 16) * t + math.sin(t * math.pi) * bend
            leaf_dab(img, cx, y, -1.4, -0.5, gpal, rng)
            leaf_dab(img, cx, y, 1.4, -0.5, gpal, rng)
        # Cohesive feathery ivory-cream umbel plumes
        leaf_spray(img, sx, top + 2, 3.6, 2.8, cream, rng, fill=0.76)
        leaf_spray(img, sx + (-1 if sx < 16 else 1), top, 2.4, 2.0, cream, rng, fill=0.72)
    return img


def draw_bog_myrtle():
    """Aromatic woody peatland shrub with dusty olive-bronze leaves and warm amber catkins."""
    img = new_img(32, 32)
    rng = random.Random(203)
    bark_d, bark_m = rgba("#3d2d20"), rgba("#594230")
    gpal = [rgba("#364a30"), rgba("#4d633e"), rgba("#687d4f"), rgba("#879968")]
    catkin = [rgba("#8a5c2c"), rgba("#b07b3c")]
    branches = [(16, 31, 9, 13, -1.8), (16, 31, 16, 8, 0.4), (16, 31, 23, 14, 1.8),
                (16, 26, 7, 19, -1.2), (16, 26, 25, 20, 1.2)]
    for x0, y0, x1, y1, b in branches:
        twig(img, x0, y0, x1, y1, bark_d, bark_m, b, rng, thick_base=True)
    for cx, cy, rx, ry in [(10, 16, 4.0, 3.5), (16, 12, 4.5, 4.0), (22, 16, 4.0, 3.5), (16, 21, 5.0, 3.5)]:
        leaf_spray(img, cx, cy, rx, ry, gpal, rng, fill=0.62)
    for bx, by in [(9, 13), (15, 9), (22, 14), (12, 17), (19, 12)]:
        px(img, bx, by, catkin[1]); px(img, bx, by + 1, catkin[0])
    return img


def draw_sword_fern():
    """Tall, graceful arching woodland fern fronds with crisp serrated pinnae."""
    img = new_img(32, 32)
    rng = random.Random(204)
    gpal = [rgba("#234221"), rgba("#345e2e"), rgba("#4a7a3e"), rgba("#699954")]
    fronds = [(4, 11, -3.5), (9, 5, -2.5), (15, 3, -0.5), (22, 6, 2.5), (28, 12, 3.5), (12, 12, -1.8), (20, 13, 1.8)]
    for fx, top, bend in fronds:
        twig(img, 16, 31, fx, top, gpal[0], gpal[1], bend, rng)
        steps = 11
        for i in range(1, steps):
            t = i / steps
            cx = 16 + (fx - 16) * t + math.sin(t * math.pi) * bend
            cy = 31 + (top - 31) * t
            span = (1.0 - abs(t - 0.45) * 1.4) * 3.0
            if span > 0.6:
                c1 = gpal[2] if t > 0.4 else gpal[1]
                c2 = gpal[3] if t > 0.55 else gpal[2]
                px(img, cx - span, cy, c1)
                px(img, cx + span, cy, c2)
                if span > 1.6:
                    px(img, cx - span * 0.5, cy, gpal[1])
                    px(img, cx + span * 0.5, cy, c1)
    return img


def draw_desert_agave():
    """Sculptural blue-sage desert rosette with pale spines and dark terminal tips."""
    img = new_img(32, 32)
    rng = random.Random(205)
    apal = [rgba("#344f4a"), rgba("#496e66"), rgba("#638c82"), rgba("#86a89e")]
    tip = rgba("#47382b")
    blades = [(4, 21, -2.0), (7, 14, -1.6), (11, 9, -1.0), (16, 7, 0.0),
              (21, 9, 1.0), (25, 14, 1.6), (28, 21, 2.0), (8, 25, -1.5), (24, 25, 1.5)]
    for bx, by, bend in blades:
        steps = 44
        for i in range(steps + 1):
            t = i / steps
            cx = 16 + (bx - 16) * t + math.sin(t * math.pi) * bend
            cy = 31 + (by - 31) * t
            half = max(0, int((1.0 - t * 0.88) * 2.2))
            for ox in range(-half, half + 1):
                c = apal[0] if ox == half and half > 0 else (apal[3] if ox == -half and half > 0 else apal[2 if t > 0.35 else 1])
                px(img, cx + ox, cy, shade(c, 0.94 + rng.random() * 0.12))
        px(img, bx, by, tip)
    return img


def draw_rock_lichen():
    """Low crusty alpine & tundra sage-gold lichen rosette clinging to stone and scree."""
    img = new_img(32, 32)
    rng = random.Random(206)
    lpal = [rgba("#5c6648"), rgba("#7c875e"), rgba("#9fa879"), rgba("#c2c799")]
    gold = rgba("#b89c4d")
    for cx, cy, rx, ry in [(10, 27, 4.5, 2.6), (17, 25, 5.2, 3.2), (23, 28, 4.0, 2.4), (14, 28, 4.8, 2.4)]:
        leaf_spray(img, cx, cy, rx, ry, lpal, rng, fill=0.72)
    for gx, gy in [(11, 26), (16, 24), (19, 25), (22, 27), (14, 27)]:
        px(img, gx, gy, gold)
    return img


def draw_morel_mushroom():
    """Distinctive honeycombed brown-ochre spring woodland morel cluster."""
    img = new_img(32, 32)
    rng = random.Random(207)
    st_d, st_m = rgba("#aba089"), rgba("#d6ccb6")
    cap_pit, cap_m, cap_r = rgba("#3d2b1c"), rgba("#694c33"), rgba("#967452")
    for cx, base_y, h, w in [(10, 31, 10, 2.8), (17, 31, 14, 3.6), (23, 31, 9, 2.5)]:
        stem_h = h // 2
        for y in range(base_y - stem_h, base_y + 1):
            for x in range(cx - 1, cx + 2):
                px(img, x, y, st_d if x == cx + 1 else st_m)
        # Conical pitted honeycomb cap
        cap_top = base_y - h
        cap_bot = base_y - stem_h + 1
        for y in range(cap_top, cap_bot):
            t = (y - cap_top) / max(1, cap_bot - cap_top)
            rad = max(1, int(math.sin(t * math.pi * 0.78) * w + 0.5))
            for x in range(cx - rad, cx + rad + 1):
                pit = ((x + y * 2) % 3 == 0) and abs(x - cx) < rad
                c = cap_pit if pit else (cap_r if (x - cx) <= 0 and (x + y) % 2 == 0 else cap_m)
                px(img, x, y, shade(c, 0.94 + rng.random() * 0.12))
    return img


def draw_berry_bush(stage, leaf_cols, berry_cols, seed=300, prickly=False):
    """Watershed-32-unified bush generator: airy ragged pixel leaf sprays + woody twigs + organic berries."""
    img = new_img(32, 32)
    rng = random.Random(seed + stage * 17)
    pal = [rgba(c) for c in leaf_cols]
    bcols = [rgba(c) for c in berry_cols]

    if prickly:
        # Organic desert prickly pear pads with pale spines (muted Watershed desert greens)
        pads = [(16, 26, 3.8, 4.8)]
        if stage >= 1:
            pads += [(10, 19, 3.4, 4.4), (22, 20, 3.4, 4.2)]
        if stage >= 2:
            pads += [(16, 13, 3.8, 4.6), (7, 14, 2.8, 3.4), (25, 15, 2.8, 3.4)]
        for cx, cy, rx, ry in pads:
            leaf_spray(img, cx, cy, rx, ry, pal, rng, fill=0.92)
            for sx, sy in [(cx - 1, cy - 1), (cx + 1, cy + 1), (cx, cy - 2), (cx - 2, cy + 1)]:
                px(img, sx, sy, rgba("#d4ccb2"))
        if stage >= 2:
            fruits = [(16, 8), (10, 14), (22, 15)] if stage == 2 else [
                (16, 7), (10, 14), (22, 14), (7, 10), (25, 11), (14, 9)
            ]
            for fx, fy in fruits:
                berry_drupe(img, fx, fy, bcols, rng)
        return img

    # Woody branches first
    bark_d, bark_m = rgba("#3d2b1d"), rgba("#59412d")
    if stage == 0:
        twig(img, 16, 31, 16, 22, bark_d, bark_m, 0.3, rng)
        twig(img, 16, 28, 12, 24, bark_d, bark_m, -0.5, rng)
        twig(img, 16, 28, 20, 24, bark_d, bark_m, 0.5, rng)
        leaf_spray(img, 16, 24, 5.2, 4.4, pal, rng, fill=0.66)
        return img

    twig(img, 16, 31, 16, 14 if stage >= 2 else 18, bark_d, bark_m, 0.2, rng, thick_base=True)
    twig(img, 16, 28, 9, 18 if stage >= 2 else 21, bark_d, bark_m, -1.2, rng)
    twig(img, 16, 28, 23, 18 if stage >= 2 else 21, bark_d, bark_m, 1.2, rng)
    if stage >= 2:
        twig(img, 16, 22, 7, 13, bark_d, bark_m, -1.0, rng)
        twig(img, 16, 22, 25, 13, bark_d, bark_m, 1.0, rng)

    clusters = [(16, 24, 6.2, 4.8), (11, 21, 4.8, 4.2), (21, 21, 4.8, 4.2), (16, 17, 5.5, 4.5)]
    if stage >= 2:
        clusters += [(9, 15, 5.2, 4.4), (23, 15, 5.2, 4.4), (16, 11, 5.8, 4.6), (7, 22, 4.2, 3.8), (25, 22, 4.2, 3.8)]
    if stage == 3:
        clusters += [(11, 9, 4.4, 3.8), (21, 9, 4.4, 3.8), (16, 7, 4.6, 3.4)]

    for cx, cy, rx, ry in clusters:
        leaf_spray(img, cx, cy, rx, ry, pal, rng, fill=0.64)

    if stage >= 2:
        berries = [(10, 17), (19, 15), (15, 23), (22, 21), (12, 12)] if stage == 2 else [
            (8, 15), (14, 10), (21, 13), (11, 21), (18, 18), (24, 20), (14, 25), (19, 9), (9, 24), (22, 16)
        ]
        for bx, by in berries:
            berry_drupe(img, bx, by, bcols, rng)
    return img


# ------------------------------------------------------------------
# 2. WATERSHED-32 PAINTERLY ITEM TEXTURES (32x32, colored outlines,
#    3D directional shading, spoons in bowls, thick isometric meats)
# ------------------------------------------------------------------
def lerp_col(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return (
        int(c1[0] + (c2[0] - c1[0]) * t),
        int(c1[1] + (c2[1] - c1[1]) * t),
        int(c1[2] + (c2[2] - c1[2]) * t),
        255,
    )


def add_colored_outline(img, darkness=0.38):
    """Watershed-32 / Ozocraft signature 1px rich tinted dark outline around opaque pixels."""
    src = img.copy()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            if src.getpixel((x, y))[3] > 0:
                continue
            r_sum = g_sum = b_sum = cnt = 0
            for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = x + ox, y + oy
                if 0 <= nx < w and 0 <= ny < h:
                    p = src.getpixel((nx, ny))
                    if p[3] > 0:
                        r_sum += p[0]; g_sum += p[1]; b_sum += p[2]; cnt += 1
            if cnt > 0:
                img.putpixel((x, y), (
                    max(12, int((r_sum / cnt) * darkness)),
                    max(10, int((g_sum / cnt) * darkness)),
                    max(10, int((b_sum / cnt) * darkness)),
                    255,
                ))
    return img


def shaded_sphere(img, cx, cy, r, col_d, col_m, col_h, spec, rng):
    """Glossy 3D berry/fruit sphere with Phong specular & subtle rim bounce."""
    for y in range(int(cy - r - 1), int(cy + r + 2)):
        for x in range(int(cx - r - 1), int(cx + r + 2)):
            dx = (x - cx) / max(0.5, r)
            dy = (y - cy) / max(0.5, r)
            d2 = dx * dx + dy * dy
            if d2 <= 1.0:
                nz = math.sqrt(max(0.0, 1.0 - d2))
                # Light from upper-left (-0.48, -0.52, 0.70)
                ndotl = max(0.0, -dx * 0.48 - dy * 0.52 + nz * 0.70)
                # Specular peak
                sdx, sdy = dx + 0.34, dy + 0.36
                spec_v = math.exp(-(sdx * sdx + sdy * sdy) * 9.0)
                if spec_v > 0.58:
                    c = lerp_col(col_h, spec, (spec_v - 0.58) / 0.42)
                elif ndotl > 0.62:
                    c = lerp_col(col_m, col_h, (ndotl - 0.62) / 0.38)
                else:
                    c = lerp_col(col_d, col_m, ndotl / 0.62)
                # Subtle organic grain
                px(img, x, y, shade(c, 0.96 + rng.random() * 0.08))


def draw_leaf_32(img, x0, y0, x1, y1, width, l_d, l_m, l_h, rng):
    """Sculpted pointed serrated leaf for 32x32 botanical food icons."""
    vx, vy = x1 - x0, y1 - y0
    length = max(1.0, math.hypot(vx, vy))
    ux, uy = vx / length, vy / length
    nx, ny = -uy, ux
    steps = int(length * 3) + 1
    for i in range(steps):
        t = i / max(1, steps - 1)
        w = math.sin(t * math.pi) * width * (1.0 - 0.15 * t)
        cx, cy = x0 + vx * t, y0 + vy * t
        for s in range(-int(math.ceil(w)) - 1, int(math.ceil(w)) + 2):
            if abs(s) <= w:
                f = (s + w) / max(0.5, 2 * w)
                c = l_h if f < 0.32 else (l_d if f > 0.72 else l_m)
                if abs(s) < 0.65:
                    c = lerp_col(c, l_h, 0.25)  # center vein
                px(img, cx + nx * s, cy + ny * s, shade(c, 0.95 + rng.random() * 0.10))


def draw_berry_cluster_item(cols, leaf_cols, seed=401):
    """Matches Watershed-32 sweet_berries.png: diagonal woody twig, two sculpted leaves, 3 glossy berries."""
    img = new_img(32, 32)
    rng = random.Random(seed)
    d, m, h, sp = [rgba(c) for c in cols]
    ld, lm, lh = [rgba(c) for c in leaf_cols]
    bark_d, bark_m = rgba("#3d2616"), rgba("#6b4426")
    # Leaves behind twig
    draw_leaf_32(img, 12, 16, 4, 11, 3.6, ld, lm, lh, rng)
    draw_leaf_32(img, 18, 17, 25, 24, 3.6, ld, lm, lh, rng)
    draw_leaf_32(img, 19, 13, 25, 8, 2.5, ld, lm, lh, rng)
    # Woody diagonal twig
    for t_i in range(44):
        t = t_i / 43.0
        tx = 5 + t * 18
        ty = 24 - t * 12 + math.sin(t * math.pi) * 1.2
        px(img, tx, ty, bark_m if t_i % 2 == 0 else bark_d)
        px(img, tx, ty + 1, bark_d)
    # Short berry stems
    stem(img, 14, 15, 14, 10, bark_d, 1)
    stem(img, 16, 17, 15, 22, bark_d, 1)
    stem(img, 21, 13, 25, 13, bark_d, 1)
    # 3 plump jewel-like berries
    shaded_sphere(img, 14.5, 9.5, 4.6, d, m, h, sp, rng)
    shaded_sphere(img, 24.5, 13.0, 3.9, d, m, h, sp, rng)
    shaded_sphere(img, 15.0, 22.5, 4.8, d, m, h, sp, rng)
    return add_colored_outline(img, 0.36)


def draw_blackberry_item():
    """32x32 wild blackberry sprig with glossy clustered dark-indigo drupelets and bramble leaves."""
    img = new_img(32, 32)
    rng = random.Random(405)
    d, m, h, sp = rgba("#150f21"), rgba("#2c2042"), rgba("#5b4682"), rgba("#a696c9")
    ld, lm, lh = rgba("#223d1e"), rgba("#3c6632"), rgba("#689452")
    bark = rgba("#47301e")
    draw_leaf_32(img, 15, 11, 5, 9, 3.8, ld, lm, lh, rng)
    draw_leaf_32(img, 17, 11, 27, 9, 3.8, ld, lm, lh, rng)
    stem(img, 16, 4, 16, 12, bark, 2)
    # Tight aggregate blackberry drupelets
    drupes = [
        (13, 13, 2.8), (19, 13, 2.8), (16, 12, 2.9),
        (11.5, 17, 2.8), (16, 16.5, 3.0), (20.5, 17, 2.8),
        (12.5, 21.5, 2.7), (16, 21.5, 2.9), (19.5, 21.5, 2.7),
        (14.5, 25.2, 2.5), (17.5, 25.2, 2.5), (16, 26.8, 2.2),
    ]
    for bx, by, br in drupes:
        shaded_sphere(img, bx, by, br, d, m, h, sp, rng)
    return add_colored_outline(img, 0.32)


def draw_fruit_item(cols, leaf_cols, kind="fig"):
    """32x32 painterly wild fruit: teardrop wild fig with split ruby seed center, or crimson prickly pear."""
    img = new_img(32, 32)
    rng = random.Random(410 if kind == "fig" else 411)
    d, m, h, sp = [rgba(c) for c in cols]
    ld, lm, lh = [rgba(c) for c in leaf_cols]
    stem(img, 16, 4, 16, 9, rgba("#4f3822"), 2)
    draw_leaf_32(img, 16, 7, 25, 5, 3.0, ld, lm, lh, rng)
    if kind == "fig":
        # Teardrop neck + plump body
        shaded_sphere(img, 16, 12.5, 4.2, d, m, h, sp, rng)
        shaded_sphere(img, 16, 19.5, 7.8, d, m, h, sp, rng)
        # Subtle vertical fig ribs
        for ox in (-4, 0, 4):
            for y in range(14, 26):
                p = img.getpixel((16 + ox, y))
                if p[3] > 0:
                    px(img, 16 + ox, y, shade(p, 0.88))
        # Tiny rosy-amber eye at base
        shaded_sphere(img, 16, 25.5, 1.8, rgba("#8a2b3d"), rgba("#cc5464"), rgba("#eba08a"), rgba("#fff0d4"), rng)
    else:
        # Prickly pear cactus fruit (oval tuna with pale spine areoles & juicy rose shine)
        for y in range(7, 28):
            for x in range(8, 25):
                dx = (x - 16.0) / 6.8
                dy = (y - 17.5) / 9.2
                if dx * dx + dy * dy <= 1.0:
                    nz = math.sqrt(max(0.0, 1.0 - dx * dx - dy * dy))
                    ndotl = max(0.0, -dx * 0.45 - dy * 0.50 + nz * 0.72)
                    sdx, sdy = dx + 0.32, dy + 0.35
                    sv = math.exp(-(sdx * sdx + sdy * sdy) * 8.0)
                    c = lerp_col(h, sp, (sv - 0.55) / 0.45) if sv > 0.55 else (
                        lerp_col(m, h, (ndotl - 0.55) / 0.45) if ndotl > 0.55 else lerp_col(d, m, ndotl / 0.55)
                    )
                    px(img, x, y, shade(c, 0.95 + rng.random() * 0.10))
        # Characteristic tiny prickly pear spine dots
        for ax, ay in [(13, 12), (18, 13), (12, 18), (17, 19), (21, 17), (15, 23), (19, 23)]:
            px(img, ax, ay, rgba("#6e2724"))
            px(img, ax, ay - 1, rgba("#e6dab8"))
    return add_colored_outline(img, 0.36)


def draw_chanterelle_item(roasted=False):
    """32x32 sculptural fluted golden chanterelle (raw or seared roasted)."""
    img = new_img(32, 32)
    rng = random.Random(420 if not roasted else 421)
    d = rgba("#5e2c0e" if roasted else "#9e5c14")
    m = rgba("#9c521c" if roasted else "#db9a26")
    h = rgba("#cc7d35" if roasted else "#f5cb56")
    sp = rgba("#e8ad68" if roasted else "#fff0a8")
    # Curved fleshy stem with decurrent gill ridges
    for y in range(12, 28):
        t = (y - 12) / 16.0
        cx = 16.0 - math.sin(t * math.pi * 0.7) * 2.2
        half = int(round(5.0 - t * 2.6))
        for x in range(int(cx - half), int(cx + half + 1)):
            f = (x - (cx - half)) / max(1.0, 2 * half)
            ridge = 0.08 if ((x + y // 3) % 2 == 0 and y < 19) else 0.0
            c = lerp_col(h, d, f * 0.85) if f > 0.4 else lerp_col(sp, m, f / 0.4)
            px(img, x, y, shade(c, 0.95 + ridge + rng.random() * 0.08))
    # Wavy trumpet cap
    for y in range(7, 17):
        for x in range(5, 28):
            dx = (x - 16.0) / 10.5
            wave = math.sin(x * 0.75) * 0.18
            dy = (y - (11.5 + wave * 3.0)) / 4.2
            d2 = dx * dx + dy * dy
            if d2 <= 1.0:
                if d2 < 0.32 and dy < 0.15:
                    c = lerp_col(d, m, 0.45)  # concave trumpet dimple
                elif dy < -0.1:
                    c = lerp_col(m, sp, max(0.0, 0.8 - dx * 0.5))
                else:
                    c = lerp_col(m, d, max(0.0, dy * 0.85 + dx * 0.25))
                px(img, x, y, shade(c, 0.95 + rng.random() * 0.10))
    return add_colored_outline(img, 0.36)


def draw_morel_item(roasted=False):
    """32x32 deeply honeycombed woodland morel mushroom (raw or butter-seared)."""
    img = new_img(32, 32)
    rng = random.Random(425 if not roasted else 426)
    st_d = rgba("#785c3e" if roasted else "#9e927c")
    st_m = rgba("#b08c63" if roasted else "#d4c9b2")
    st_h = rgba("#d9b98c" if roasted else "#ede6d5")
    pit = rgba("#1f1108" if roasted else "#362314")
    mid = rgba("#543018" if roasted else "#6e4d31")
    ridge = rgba("#945e32" if roasted else "#ab875e")
    hi = rgba("#c48a52" if roasted else "#d4b58c")
    # Pale hollow-looking stem
    for y in range(19, 28):
        t = (y - 19) / 9.0
        half = 3.2 + t * 0.8
        for x in range(int(16 - half), int(16 + half + 1)):
            f = (x - (16 - half)) / (2 * half)
            c = lerp_col(st_h, st_m, f * 1.4) if f < 0.5 else lerp_col(st_m, st_d, (f - 0.5) * 2.0)
            px(img, x, y, shade(c, 0.96 + rng.random() * 0.08))
    # Sculpted conical honeycomb cap with dark oval pits & raised warm ridges
    pits = [
        (15, 8, 1.3), (17.5, 9.5, 1.3), (13.5, 11.5, 1.5), (16.5, 12.5, 1.5),
        (19.5, 12.0, 1.3), (12.5, 15.5, 1.6), (15.5, 16.0, 1.6), (18.8, 15.8, 1.5),
        (14.0, 18.8, 1.4), (17.5, 18.8, 1.4), (20.2, 18.2, 1.2),
    ]
    for y in range(4, 21):
        t = (y - 4) / 16.5
        rad = math.sin(t * math.pi * 0.82) * 7.2 + 0.8
        for x in range(int(16 - rad), int(16 + rad + 1)):
            f = (x - (16 - rad)) / max(1.0, 2 * rad)
            min_p = min(math.hypot((x - px0) / pr, (y - py0) / (pr * 1.15)) for px0, py0, pr in pits)
            if min_p < 0.72:
                c = pit
            elif min_p < 1.05:
                c = mid
            else:
                c = lerp_col(hi, ridge, f) if f < 0.55 else lerp_col(ridge, mid, (f - 0.55) / 0.45)
            px(img, x, y, shade(c, 0.94 + rng.random() * 0.12))
    return add_colored_outline(img, 0.34)


def draw_leek_item():
    """32x32 fresh diagonal wild leek with pearly bulb, rosy neck, and layered green ribbon leaves."""
    img = new_img(32, 32)
    rng = random.Random(430)
    # Diagonal axis from bottom-left (7,25) to top-right (26,6)
    for t_i in range(60):
        t = t_i / 59.0
        cx = 7.0 + t * 18.5
        cy = 25.0 - t * 18.5
        if t < 0.28:
            # Plump pearly white bulb
            w = 3.2 * math.sin(max(0.15, t / 0.28) * math.pi * 0.85) + 1.2
            c_l, c_m, c_d = rgba("#faf7eb"), rgba("#ded9c3"), rgba("#a69f86")
        elif t < 0.46:
            # Rosy-purple ramp neck
            w = 2.4
            c_l, c_m, c_d = rgba("#d98494"), rgba("#a84d60"), rgba("#6e2d3c")
        else:
            # Splaying layered leek leaves
            spread = (t - 0.46) * 5.2
            for leaf_off, shade_mul in ((-spread * 0.55, 1.05), (0.0, 1.0), (spread * 0.65, 0.86)):
                lx = cx + leaf_off * 0.7
                ly = cy + leaf_off * 0.7
                lw = max(1.0, 2.2 - (t - 0.46) * 1.6)
                for s in range(-int(lw) - 1, int(lw) + 2):
                    if abs(s) <= lw:
                        f = (s + lw) / max(0.5, 2 * lw)
                        c = lerp_col(rgba("#85bf6e"), rgba("#3c6e3b"), f)
                        px(img, lx + s * 0.7, ly + s * 0.7, shade(c, shade_mul * (0.95 + rng.random() * 0.1)))
            continue
        for s in range(-int(w) - 1, int(w) + 2):
            if abs(s) <= w:
                f = (s + w) / max(0.5, 2 * w)
                c = lerp_col(c_l, c_m, f * 2) if f < 0.5 else lerp_col(c_m, c_d, (f - 0.5) * 2)
                px(img, cx + s * 0.7, cy + s * 0.7, shade(c, 0.96 + rng.random() * 0.08))
    # Tiny pale root hairs
    for rx, ry in [(5, 27), (6, 28), (8, 27)]:
        px(img, rx, ry, rgba("#bfb69b"))
    return add_colored_outline(img, 0.36)


def draw_ginger_item():
    """32x32 knobby golden-ochre wild ginger rhizome with papery skin rings."""
    img = new_img(32, 32)
    rng = random.Random(435)
    d, m, h, sp = rgba("#7d5628"), rgba("#ba8b4c"), rgba("#deb676"), rgba("#f5dfa8")
    lobes = [(14, 19, 6.2), (21, 16, 4.8), (9.5, 13.5, 4.2), (18, 11, 3.8), (22.5, 21.5, 3.8), (8.5, 22, 3.4)]
    for lx, ly, lr in lobes:
        shaded_sphere(img, lx, ly, lr, d, m, h, sp, rng)
    # Subtle transverse papery rhizome rings
    for rx, ry in [(13, 18), (19, 15), (10, 14), (20, 21)]:
        for k in range(-2, 3):
            p = img.getpixel((rx + k, ry + k // 2))
            if p[3] > 0:
                px(img, rx + k, ry + k // 2, shade(p, 0.80))
    return add_colored_outline(img, 0.38)


def draw_sea_lettuce_item(dried=False):
    """32x32 ruffled fresh sea lettuce frond or crisp folded dark-emerald toasted nori sheet."""
    img = new_img(32, 32)
    rng = random.Random(440 if not dried else 441)
    if dried:
        # Stacked crispy roasted nori sheets in isometric diamond tilt
        d, m, h = rgba("#142b1a"), rgba("#22472b"), rgba("#3c6e46")
        for layer, oy in ((0, 3), (1, 0)):
            for y in range(8 + oy, 24 + oy):
                for x in range(6, 26):
                    # Slight natural wave on sheet edges
                    if 7 <= x + int(math.sin(y * 0.4) * 1.0) <= 25:
                        tex = (x * 3 + y * 5) % 7
                        c = h if tex == 0 else (d if (y == 23 + oy or x == 25) else m)
                        px(img, x, y, shade(c, (0.82 if layer == 0 else 1.0) * (0.94 + rng.random() * 0.12)))
        return add_colored_outline(img, 0.42)
    d, m, h, sp = rgba("#1c5934"), rgba("#32874e"), rgba("#5bb570"), rgba("#9ce0a3")
    for cx, cy, r in [(12, 18, 6.2), (18, 14, 6.5), (21, 19, 5.5), (14, 11, 4.8), (16, 22, 5.0)]:
        shaded_sphere(img, cx, cy, r, d, m, h, sp, rng)
    return add_colored_outline(img, 0.36)


def draw_meat_cut(meat_cols, rim_cols, cooked=False, fowl=False, seed=450):
    """32x32 Watershed-32 thick isometric meat slab (modeled directly on ref_beef.png!)."""
    img = new_img(32, 32)
    rng = random.Random(seed)
    md, mm, mh = [rgba(c) for c in meat_cols]
    rd, rm, rh = [rgba(c) for c in rim_cols]

    if fowl:
        # Plump roast/raw wild fowl drumstick + breast cut with protruding bone
        bone_d, bone_m, bone_h = rgba("#b8ad95"), rgba("#e0d8c5"), rgba("#faf6eb")
        for t_i in range(28):
            t = t_i / 27.0
            bx, by = 22 + t * 6.5, 22 + t * 5.0
            shaded_sphere(img, bx, by, 1.7, bone_d, bone_m, bone_h, rgba("#ffffff"), rng)
        shaded_sphere(img, 27.5, 26.0, 2.2, bone_d, bone_m, bone_h, rgba("#ffffff"), rng)
        shaded_sphere(img, 25.5, 27.5, 2.1, bone_d, bone_m, bone_h, rgba("#ffffff"), rng)
        shaded_sphere(img, 14.0, 14.0, 8.8, md, mm, mh, rh, rng)
        shaded_sphere(img, 18.5, 18.5, 5.8, md, mm, mh, rh, rng)
        if cooked:
            # Crispy roasted skin glaze & herb flecks
            for hx, hy in [(12, 12), (15, 11), (11, 15), (16, 16)]:
                px(img, hx, hy, rgba("#3b5c2c"))
        return add_colored_outline(img, 0.34)

    # Organic thick steak polygon (matches ref_beef.png silhouette)
    def in_slab(x, y):
        d1 = ((x - 12.5) / 8.5) ** 2 + ((y - 12.5) / 6.8) ** 2
        d2 = ((x - 20.0) / 7.8) ** 2 + ((y - 11.5) / 6.2) ** 2
        d3 = ((x - 13.0) / 6.5) ** 2 + ((y - 19.5) / 6.2) ** 2
        return min(d1, d2, d3) <= 1.0

    # 1. Draw shaded 3D bottom thickness wall (shifted +0, +3.5)
    for y in range(4, 30):
        for x in range(3, 29):
            if in_slab(x, y - 3.5):
                px(img, x, y, shade(rd, 0.70 + rng.random() * 0.12))
    # 2. Draw top face: outer fat/crust rim + rich inner seared/marbled meat
    for y in range(3, 27):
        for x in range(3, 29):
            if not in_slab(x, y):
                continue
            # Check distance from edge for fat/crust rim
            inner = in_slab(x - 2.3, y) and in_slab(x + 2.3, y) and in_slab(x, y - 2.2) and in_slab(x, y + 2.2)
            if not inner:
                c = rh if (x + y < 28) else rm
                px(img, x, y, shade(c, 0.94 + rng.random() * 0.12))
            else:
                if cooked:
                    # Diagonal char grill marks (signature of ref_beef.png!)
                    grill = ((x + y) % 5) in (0, 1)
                    c = md if grill else (mh if (x + y) % 5 == 3 else mm)
                else:
                    # Rich raw marbling veins
                    marble = ((x * 2 - y) % 9 == 0) and rng.random() < 0.55
                    c = rh if marble else (mh if (x + y < 26) else (md if y > 18 else mm))
                px(img, x, y, shade(c, 0.93 + rng.random() * 0.14))
    return add_colored_outline(img, 0.34)


def draw_honey_berry_tart():
    """32x32 Watershed-32 golden tart wedge slice (modeled on ref_pie.png) with berry filling & honey glaze."""
    img = new_img(32, 32)
    rng = random.Random(460)
    cr_d, cr_m, cr_h, cr_sp = rgba("#7d4c1c"), rgba("#bd8036"), rgba("#e3ad59"), rgba("#f7d68b")
    jam_d, jam_m, jam_h = rgba("#471738"), rgba("#7a285a"), rgba("#ad477c")
    honey = rgba("#f0b029")
    # 3D side crust wall below wedge
    for x in range(5, 27):
        t = (x - 5) / 22.0
        bot_y = int(25 - math.sin(t * math.pi * 0.65) * 4)
        top_y = int(17 - t * 3 + (t * t) * 4)
        for y in range(top_y, bot_y + 1):
            c = cr_d if y > bot_y - 2 else (jam_d if (x < 21 and y < top_y + 4) else cr_m)
            px(img, x, y, shade(c, 0.92 + rng.random() * 0.14))
    # Top triangular tart face (pointing left-down to curved golden crust on upper-right)
    for y in range(5, 23):
        for x in range(5, 27):
            # Wedge geometry: apex at (6, 17), arc from (12, 6) to (26, 17)
            dx, dy = x - 6.0, y - 17.0
            r = math.hypot(dx, dy)
            ang = math.atan2(-dy, dx)
            if 0.0 <= ang <= 1.18 and r <= 19.8:
                if r >= 15.8:
                    # Crimped golden flaky crust rim!
                    crimp = math.sin(ang * 14.0) * 0.5 + 0.5
                    c = lerp_col(cr_m, cr_sp, crimp) if r < 18.6 else cr_d
                else:
                    # Glossy berry jam + diagonal golden honey drizzle
                    drizzle = ((x - y) % 5 == 0)
                    c = honey if drizzle else (jam_h if r < 10 and ang > 0.5 else (jam_d if ang < 0.25 else jam_m))
                px(img, x, y, shade(c, 0.94 + rng.random() * 0.12))
    # Two jewel berries nestled on top
    shaded_sphere(img, 14.5, 13.0, 2.4, rgba("#1a1329"), rgba("#352754"), rgba("#6b5499"), rgba("#bfb0e0"), rng)
    shaded_sphere(img, 18.5, 15.2, 2.2, rgba("#8f4810"), rgba("#cf7d1d"), rgba("#f0b043"), rgba("#ffe299"), rng)
    return add_colored_outline(img, 0.35)


def draw_trout_item(cooked=False):
    """32x32 Watershed-32 arched river trout (modeled on ref_salmon.png) with fins, scales & rainbow stripe."""
    img = new_img(32, 32)
    rng = random.Random(470 if not cooked else 471)
    back = rgba("#633a1b" if cooked else "#2d4c42")
    mid = rgba("#9e6333" if cooked else "#5d877a")
    belly = rgba("#d6a367" if cooked else "#c8d9cf")
    stripe = rgba("#bd7a3e" if cooked else "#d47985")
    fin_d, fin_m = rgba("#472a14" if cooked else "#324740"), rgba("#7d4f28" if cooked else "#607d73")
    # Forked tail fin (top-right around 24..28, 5..12)
    draw_leaf_32(img, 22, 10, 26, 4, 2.6, fin_d, fin_m, belly, rng)
    draw_leaf_32(img, 22, 11, 28, 12, 2.6, fin_d, fin_m, belly, rng)
    # Dorsal fin (upper-left ridge)
    draw_leaf_32(img, 11, 14, 15, 8, 2.8, fin_d, fin_m, belly, rng)
    # Fish body along diagonal from head (6,25) to tail base (23,9)
    for t_i in range(64):
        t = t_i / 63.0
        cx = 6.5 + t * 16.5
        cy = 24.5 - t * 15.0 + math.sin(t * math.pi) * 1.8
        # Plump curved trout profile
        w = math.sin(max(0.05, t) ** 0.78 * math.pi) * 5.8 + 0.8
        for s in range(-int(math.ceil(w)) - 1, int(math.ceil(w)) + 2):
            if abs(s) <= w:
                f = (s + w) / max(0.5, 2 * w)  # 0 = dorsal back, 1 = belly
                if 0.42 <= f <= 0.60 and 0.14 < t < 0.88:
                    c = stripe
                elif f < 0.35:
                    c = lerp_col(back, mid, f / 0.35)
                else:
                    c = lerp_col(mid, belly, (f - 0.35) / 0.65)
                # Subtle diamond scale sparkle & dark trout speckles along back
                if f < 0.40 and (int(cx) + int(cy)) % 3 == 0 and rng.random() < 0.45:
                    c = shade(c, 0.72)
                elif (int(cx) + int(cy)) % 4 == 0:
                    c = shade(c, 1.09)
                px(img, cx + s * 0.70, cy + s * 0.70, shade(c, 0.96 + rng.random() * 0.08))
    # Pectoral fin + bright eye
    draw_leaf_32(img, 14, 19, 19, 17, 2.0, fin_d, fin_m, belly, rng)
    px(img, 8, 22, rgba("#121414")); px(img, 9, 22, rgba("#121414"))
    px(img, 8, 21, rgba("#d9e3dc"))
    return add_colored_outline(img, 0.34)


def draw_bowl_food(broth_cols, garnish_cols, seed=480):
    """32x32 Watershed-32 turned wooden bowl with diagonal wooden spoon (modeled on ref_stew.png!)."""
    img = new_img(32, 32)
    rng = random.Random(seed)
    wd, wm, wh, wsp = rgba("#472a15"), rgba("#7a4d28"), rgba("#a66e3c"), rgba("#cc935a")
    bd, bm, bh = [rgba(c) for c in broth_cols]

    # 1. Back rim of bowl (y 9..16)
    for y in range(8, 28):
        for x in range(4, 28):
            # Rounded wooden bowl silhouette
            dx = (x - 16.0) / 11.2
            if y < 15:
                dy = (y - 14.5) / 5.5
                if dx * dx + dy * dy <= 1.0:
                    px(img, x, y, shade(wd if y > 10 else wm, 0.94 + rng.random() * 0.12))
            else:
                # Curved lower belly tapering to flat base
                t = (y - 15.0) / 12.0
                max_dx = math.sqrt(max(0.0, 1.0 - t * t * 0.82))
                if abs(dx) <= max_dx:
                    light = -dx * 0.55 - (t - 0.25) * 0.55
                    if y <= 17:
                        c = lerp_col(wh, wsp, max(0.0, 0.6 - abs(dx)))  # bright lip highlight
                    elif light > 0.15:
                        c = lerp_col(wm, wh, min(1.0, light * 1.4))
                    elif light > -0.25:
                        c = lerp_col(wd, wm, (light + 0.25) / 0.40)
                    else:
                        c = shade(wd, 0.78)
                    # Horizontal wood grain streak
                    if y % 3 == 0:
                        c = shade(c, 0.92)
                    px(img, x, y, shade(c, 0.95 + rng.random() * 0.10))

    # 2. Rich stew / berry medley filling inside rim ellipse (cx=16, cy=14.2, rx=9.4, ry=4.2)
    for y in range(10, 19):
        for x in range(6, 26):
            dx = (x - 16.0) / 9.2
            dy = (y - 14.0) / 3.9
            if dx * dx + dy * dy <= 1.0:
                c = bh if (dy < 0 and (x + y) % 3 == 0) else (bd if dy < -0.45 else bm)
                px(img, x, y, shade(c, 0.92 + rng.random() * 0.16))

    # 3. Layered chunky garnishes (chanterelles, berries, herbs, seared venison)
    spots = [(11, 13.5, 2.0), (15.5, 13.0, 2.2), (19.5, 14.2, 1.9), (13.5, 15.5, 2.0), (17.5, 15.5, 1.8), (9.5, 15.0, 1.6)]
    for (gx, gy, gr), ghex in zip(spots, garnish_cols + garnish_cols):
        gc = rgba(ghex)
        shaded_sphere(img, gx, gy, gr, shade(gc, 0.65), gc, shade(gc, 1.25), shade(gc, 1.45), rng)

    # 4. Iconic carved wooden spoon sticking out top-right (just like ref_stew.png!)
    for t_i in range(28):
        t = t_i / 27.0
        sx = 18.5 + t * 8.5
        sy = 14.0 - t * 8.5
        w = 1.6 + t * 0.6
        for s in range(-int(w) - 1, int(w) + 2):
            if abs(s) <= w:
                f = (s + w) / max(0.5, 2 * w)
                c = lerp_col(wsp, wm, f) if f < 0.6 else lerp_col(wm, wd, (f - 0.6) / 0.4)
                px(img, sx + s * 0.7, sy + s * 0.7, shade(c, 0.95 + rng.random() * 0.10))
    return add_colored_outline(img, 0.34)


def draw_trout_bucket():
    """32x32 riveted iron bucket filled with glistening mountain water and a speckled river trout."""
    img = new_img(32, 32)
    rng = random.Random(490)
    id_, im, ih, isp = rgba("#474f57"), rgba("#7c8791"), rgba("#b5c0c9"), rgba("#e3ebf2")
    # Bucket handle arc behind rim
    for a in range(190, 355, 4):
        hx = 16 + math.cos(math.radians(a)) * 8.5
        hy = 12 + math.sin(math.radians(a)) * 6.5
        px(img, hx, hy, im)
    # Iron bucket body
    for y in range(11, 29):
        t = (y - 11) / 17.0
        half = 9.5 - t * 2.2
        for x in range(int(16 - half), int(16 + half + 1)):
            f = (x - (16 - half)) / max(1.0, 2 * half)
            if f < 0.28:
                c = lerp_col(im, isp, f / 0.28)
            elif f < 0.65:
                c = lerp_col(ih, im, (f - 0.28) / 0.37)
            else:
                c = lerp_col(im, id_, (f - 0.65) / 0.35)
            if y in (12, 22, 27):
                c = shade(c, 0.85)  # iron hoops
            px(img, x, y, shade(c, 0.96 + rng.random() * 0.08))
    # Water ellipse inside rim
    for y in range(9, 15):
        for x in range(7, 25):
            dx = (x - 16.0) / 8.2
            dy = (y - 12.0) / 2.6
            if dx * dx + dy * dy <= 1.0:
                c = rgba("#63b3d1") if (dx < 0 and dy < 0.2) else rgba("#357c9c")
                px(img, x, y, shade(c, 0.94 + rng.random() * 0.12))
    # Trout curving out of the water
    shaded_sphere(img, 15.0, 9.8, 4.0, rgba("#2d4c42"), rgba("#5d877a"), rgba("#9ec2b5"), rgba("#d9ebe4"), rng)
    px(img, 14, 10, rgba("#d47985")); px(img, 15, 10, rgba("#d47985"))
    px(img, 17, 9, rgba("#121414"))
    return add_colored_outline(img, 0.36)


# ------------------------------------------------------------------
# 3. ENTITY TEXTURES (12 species, exact UV coordinates)
# ------------------------------------------------------------------
def paint_box(img, u, v, dx, dy, dz, top, bottom, front, back, side, noise_seed=1, jitter_amt=0.10):
    rng = random.Random(noise_seed)
    dx, dy, dz = int(round(dx)), int(round(dy)), int(round(dz))

    def fill(x0, y0, w, h, col):
        c = rgba(col) if isinstance(col, str) else col
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                jitter = 1.0 + (rng.random() - 0.5) * jitter_amt
                px(img, x, y, shade(c, jitter))

    fill(u + dz, v, dx, dz, top)
    fill(u + dz + dx, v, dx, dz, bottom)
    fill(u, v + dz, dz, dy, side)
    fill(u + dz, v + dz, dx, dy, front)
    fill(u + dz + dx, v + dz, dz, dy, side)
    fill(u + dz + dx + dz, v + dz, dx, dy, back)


def draw_red_deer_skin():
    img = new_img(64, 64)
    coat, dark, belly, rump = "#8c522b", "#66391c", "#c9ad85", "#ebe3d5"
    antler, hoof = "#d4c39e", "#2b211a"
    paint_box(img, 0, 0, 8, 8, 16, coat, belly, coat, rump, coat, 11)
    for sx, sy in [(18, 4), (21, 7), (19, 11), (22, 13), (8, 19), (12, 18), (34, 19), (38, 18)]:
        px(img, sx, sy, rgba("#b88a5e"))
    paint_box(img, 0, 24, 4, 8, 4, coat, belly, belly, coat, coat, 12)
    paint_box(img, 16, 24, 5, 5, 6, coat, belly, coat, coat, coat, 13)
    for ex, ey in [(22, 31), (26, 31), (21, 31), (27, 31)]:
        px(img, ex, ey, rgba("#171412"))
    paint_box(img, 38, 24, 3, 3, 3, dark, belly, dark, coat, coat, 14)
    px(img, 42, 28, rgba("#1a1512"))
    paint_box(img, 38, 30, 2, 3, 1, coat, coat, "#c9a893", dark, coat, 15)
    paint_box(img, 44, 30, 2, 3, 1, coat, coat, "#c9a893", dark, coat, 16)
    for y in range(38, 48):
        for x in range(0, 12):
            px(img, x, y, rgba(antler))
    paint_box(img, 48, 0, 2, 11, 2, coat, hoof, coat, coat, coat, 17)
    for y in range(11, 13):
        for x in range(48, 56):
            px(img, x, y, rgba(hoof))
    paint_box(img, 48, 14, 3, 4, 2, coat, rump, rump, coat, rump, 18)
    return img


def draw_mallard_duck_skin():
    img = new_img(64, 32)
    grey, chest, emerald, white, bill, wing = "#8f8a82", "#6e3e29", "#176642", "#f0eee9", "#e8a52a", "#524943"
    paint_box(img, 0, 0, 6, 5, 9, "#6e655c", "#b5afa5", chest, "#2e2b29", grey, 21)
    paint_box(img, 30, 0, 4, 2, 3, "#2b2927", white, grey, white, "#2b2927", 22)
    paint_box(img, 0, 14, 3, 5, 3, emerald, chest, emerald, emerald, emerald, 23)
    for x in range(0, 12):
        px(img, x, 21, rgba(white))
    paint_box(img, 12, 14, 4, 4, 4, emerald, emerald, emerald, emerald, emerald, 24)
    for ex in (15, 16, 19, 20):
        px(img, ex, 19, rgba("#121212"))
    paint_box(img, 28, 14, 3, 2, 3, bill, bill, bill, bill, bill, 25)
    paint_box(img, 40, 10, 1, 4, 7, wing, wing, wing, wing, wing, 26)
    for x in (42, 43, 44, 50, 51, 52):
        px(img, x, 19, rgba("#2c58a6"))
        px(img, x, 20, rgba("#f0eee9"))
    for y in range(24, 30):
        for x in range(0, 16):
            px(img, x, y, rgba(bill))
    return img


def draw_river_otter_skin():
    img = new_img(64, 32)
    fur, dark, cream = "#5c3f2c", "#3e291c", "#d6c3a8"
    paint_box(img, 0, 0, 6, 5, 12, fur, cream, cream, fur, fur, 31)
    paint_box(img, 0, 17, 5, 4, 5, fur, cream, cream, fur, fur, 32)
    px(img, 5, 23, rgba("#121010")); px(img, 9, 23, rgba("#121010"))
    paint_box(img, 20, 17, 3, 2, 2, cream, cream, cream, fur, cream, 33)
    px(img, 23, 19, rgba("#1c1714"))
    paint_box(img, 30, 17, 1, 2, 1, dark, dark, dark, dark, dark, 34)
    paint_box(img, 34, 17, 1, 2, 1, dark, dark, dark, dark, dark, 35)
    paint_box(img, 36, 0, 3, 3, 8, dark, fur, fur, dark, fur, 36)
    paint_box(img, 36, 12, 2, 3, 2, dark, dark, dark, dark, dark, 37)
    return img


def draw_ptarmigan_skin():
    img = new_img(64, 32)
    mottled, snow, dark, comb, beak = "#8a7258", "#ebeae4", "#473b2f", "#cc332b", "#2e2824"
    paint_box(img, 0, 0, 6, 5, 8, mottled, snow, snow, dark, mottled, 41)
    for sx, sy in [(10, 2), (12, 5), (9, 6), (3, 10), (5, 11), (17, 10), (19, 11)]:
        px(img, sx, sy, rgba(snow))
    paint_box(img, 28, 0, 4, 2, 3, dark, snow, dark, snow, dark, 42)
    paint_box(img, 0, 14, 4, 5, 4, mottled, snow, snow, mottled, mottled, 43)
    px(img, 4, 19, rgba("#121212")); px(img, 7, 19, rgba("#121212"))
    paint_box(img, 16, 14, 2, 2, 2, beak, beak, beak, beak, beak, 44)
    paint_box(img, 24, 14, 4, 1, 2, comb, comb, comb, comb, comb, 45)
    paint_box(img, 40, 10, 1, 4, 6, mottled, snow, snow, snow, snow, 46)
    for y in range(24, 30):
        for x in range(0, 8):
            px(img, x, y, rgba(snow))
    return img


def draw_fennec_fox_skin():
    img = new_img(64, 32)
    sand, cream, ear_in, dark = "#ddb67c", "#f5e8ce", "#d49b8c", "#2b221c"
    paint_box(img, 0, 0, 5, 5, 10, sand, cream, cream, sand, sand, 51)
    paint_box(img, 0, 15, 5, 4, 5, sand, cream, cream, sand, sand, 52)
    px(img, 5, 21, rgba("#141010")); px(img, 9, 21, rgba("#141010"))
    paint_box(img, 20, 15, 3, 2, 3, cream, cream, cream, sand, cream, 53)
    px(img, 24, 18, rgba(dark))
    paint_box(img, 30, 14, 3, 6, 1, sand, sand, ear_in, sand, sand, 54)
    paint_box(img, 38, 14, 3, 6, 1, sand, sand, ear_in, sand, sand, 55)
    paint_box(img, 32, 0, 3, 3, 8, sand, cream, sand, dark, sand, 56)
    paint_box(img, 54, 0, 2, 5, 2, cream, dark, cream, cream, cream, 57)
    return img


def draw_river_trout_skin():
    img = new_img(32, 32)
    back, flank, belly, rose, fin = "#3c5e52", "#7ca395", "#d9e3dc", "#d9828d", "#527065"
    paint_box(img, 0, 0, 3, 4, 9, back, belly, flank, back, flank, 61)
    for x in range(1, 8):
        px(img, x, 10, rgba(rose)); px(img, 12 + x, 10, rgba(rose))
        if x % 2 == 0:
            px(img, x, 9, rgba("#25362f")); px(img, 12 + x, 9, rgba("#25362f"))
    px(img, 7, 10, rgba("#121414")); px(img, 13, 10, rgba("#121414"))
    for y in range(14, 24):
        for x in range(0, 12):
            px(img, x, y, rgba(fin))
        for x in range(16, 28):
            px(img, x, y, rgba(fin))
    return img


# ---- 6 NEW WILDLIFE SKINS ----
def draw_cougar_skin():
    """Mountain Cougar (64x64): tawny ochre coat, pale chest/belly, dark ear-backs, amber predator eyes, black tail tip."""
    img = new_img(64, 64)
    tawny, dark, cream, nose, eye = "#b58652", "#7a542f", "#e3cfb0", "#38241c", "#d9a22b"
    # Body (0,0) 7x7x15
    paint_box(img, 0, 0, 7, 7, 15, tawny, cream, cream, tawny, tawny, 71)
    # Subtle darker dorsal spine stripe
    for z in range(1, 14):
        px(img, 18, z, rgba("#9c6f3e"))
    # Head (0,24) 6x5x6 (front at 6..11, 30..34)
    paint_box(img, 0, 24, 6, 5, 6, tawny, cream, tawny, tawny, tawny, 72)
    # Piercing golden-amber eyes with dark pupils
    px(img, 7, 31, rgba(eye)); px(img, 6, 31, rgba("#1c140e"))
    px(img, 10, 31, rgba(eye)); px(img, 11, 31, rgba("#1c140e"))
    # Muzzle (26,24) 4x3x3 (front at 29..32, 27..29)
    paint_box(img, 26, 24, 4, 3, 3, cream, cream, cream, tawny, cream, 73)
    px(img, 30, 27, rgba(nose)); px(img, 31, 27, rgba(nose))
    px(img, 29, 28, rgba("#2e211a")); px(img, 32, 28, rgba("#2e211a"))  # dark whisker marks
    # Ears (42,24) & (42,28) 2x2x1 — dark backs, warm inner ear
    paint_box(img, 42, 24, 2, 2, 1, dark, tawny, cream, "#2b2018", dark, 74)
    paint_box(img, 42, 28, 2, 2, 1, dark, tawny, cream, "#2b2018", dark, 75)
    # Muscular legs (46,0) 3x9x3 with pale paws
    paint_box(img, 46, 0, 3, 9, 3, tawny, "#33241c", tawny, tawny, tawny, 76)
    for y in range(10, 12):
        for x in range(46, 58):
            px(img, x, y, rgba(cream))
    # 2-segment tail: base (0,38) 2x2x7, tip (20,38) 2x2x7 with signature black tip
    paint_box(img, 0, 38, 2, 2, 7, tawny, cream, tawny, tawny, tawny, 77)
    paint_box(img, 20, 38, 2, 2, 7, tawny, cream, tawny, "#241b15", tawny, 78)
    for y in range(44, 47):
        for x in range(20, 38):
            if (x - 20) in (0, 1, 2, 7, 8, 13, 14, 15, 16, 17):
                px(img, x, y, rgba("#241b15"))
    return img


def draw_grizzly_bear_skin():
    """Grizzly Bear (64x64): seamless broad-shouldered deep chestnut-umber fur (no awkward grey hump!), tan muzzle, dark claws."""
    img = new_img(64, 64)
    fur, dark, warm, snout, claw = "#593b25", "#3b2517", "#6b492f", "#8f6b4a", "#211914"
    # Barrel torso (0,0) 11x10x15
    paint_box(img, 0, 0, 11, 10, 15, fur, dark, fur, fur, fur, 81, 0.14)
    # Seamless muscular fore-chest & broad shoulders (0,26) 12x10x7 — same cohesive umber fur with subtle grizzled highlights!
    paint_box(img, 0, 26, 12, 10, 7, warm, dark, warm, fur, fur, 82, 0.16)
    for gx, gy in [(8, 28), (11, 29), (14, 28), (16, 30), (10, 31), (15, 31)]:
        px(img, gx, gy, rgba("#7d5c40"))
    # Head (0,44) 8x7x7 (front at 7..14, 51..57)
    paint_box(img, 0, 44, 8, 7, 7, fur, dark, warm, fur, fur, 83, 0.12)
    px(img, 8, 53, rgba("#14100d")); px(img, 13, 53, rgba("#14100d"))
    px(img, 9, 53, rgba("#33261d")); px(img, 12, 53, rgba("#33261d"))
    # Snout (32,44) 4x4x4 (front at 36..39, 48..51)
    paint_box(img, 32, 44, 4, 4, 4, snout, dark, snout, fur, snout, 84)
    px(img, 37, 48, rgba("#1c1511")); px(img, 38, 48, rgba("#1c1511"))
    px(img, 37, 49, rgba("#1c1511")); px(img, 38, 49, rgba("#1c1511"))
    # Round ears (40,26) 2x2x1
    paint_box(img, 40, 26, 2, 2, 1, dark, dark, snout, dark, dark, 85)
    # Thick muscular legs (40,30) 4x9x4 with pale grizzly claws
    paint_box(img, 40, 30, 4, 9, 4, dark, claw, dark, dark, dark, 86)
    for x in (44, 46, 47):
        px(img, x, 42, rgba("#b5a693"))
    # Stubby tail (50,44) 3x3x2
    paint_box(img, 50, 44, 3, 3, 2, dark, dark, dark, dark, dark, 87)
    return img


def draw_snow_leopard_skin():
    """Snow Leopard (64x64): smoky pearl-grey alpine coat, charcoal rosettes, plush banded tail, pale ice-green eyes."""
    img = new_img(64, 64)
    rng = random.Random(91)
    coat, white, spot, ring, eye = "#cfd4d6", "#ecefed", "#363c40", "#697175", "#9ec4b0"
    # Body (0,0) 7x6x14
    paint_box(img, 0, 0, 7, 6, 14, coat, white, white, coat, coat, 91, 0.08)
    # Paint distinctive snow leopard rosettes across body top and flanks
    for rx, ry in [(16, 3), (19, 6), (16, 10), (19, 12), (3, 15), (7, 17), (11, 16), (24, 16), (28, 17), (32, 15)]:
        px(img, rx, ry, rgba(spot)); px(img, rx + 1, ry, rgba(ring))
        px(img, rx, ry + 1, rgba(ring)); px(img, rx + 1, ry + 1, rgba(spot))
    # Head (0,22) 6x5x6 (front 6..11, 28..32)
    paint_box(img, 0, 22, 6, 5, 6, coat, white, coat, coat, coat, 92)
    for sx, sy in [(7, 25), (10, 24), (8, 28), (9, 28)]:
        px(img, sx, sy, rgba(spot))
    px(img, 7, 29, rgba(eye)); px(img, 6, 29, rgba("#1b1f21"))
    px(img, 10, 29, rgba(eye)); px(img, 11, 29, rgba("#1b1f21"))
    # Muzzle (26,22) 4x3x3 (front 29..32, 25..27)
    paint_box(img, 26, 22, 4, 3, 3, white, white, white, coat, white, 93)
    px(img, 30, 25, rgba("#383436")); px(img, 31, 25, rgba("#383436"))
    # Ears (42,22) 2x2x1
    paint_box(img, 42, 22, 2, 2, 1, spot, coat, white, spot, spot, 94)
    # Legs (46,0) 3x8x3
    paint_box(img, 46, 0, 3, 8, 3, coat, "#3c4042", coat, coat, coat, 95)
    for sx, sy in [(47, 5), (50, 7), (53, 5), (56, 8)]:
        px(img, sx, sy, rgba(spot))
    # Plush thick counterbalance tail: base (0,36) 3x3x8, tip (24,36) 3x3x8 with bold charcoal rings
    paint_box(img, 0, 36, 3, 3, 8, coat, white, coat, coat, coat, 96)
    paint_box(img, 24, 36, 3, 3, 8, coat, white, coat, spot, coat, 97)
    for x in range(0, 22, 3):
        for y in range(44, 47):
            px(img, x, y, rgba(spot))
    for x in range(24, 46, 3):
        for y in range(44, 47):
            px(img, x, y, rgba(spot))
    return img


def draw_marsh_crocodile_skin():
    """Marsh Crocodile (64x64): mossy olive-slate scales, ridged scutes, ochre belly, ivory teeth, amber slit eyes."""
    img = new_img(64, 64)
    scale_d, scale_m, scale_h, belly, tooth, eye = "#2f3d29", "#46593b", "#647852", "#a3a67c", "#e6e0cc", "#d49b2a"
    # Body (0,0) 10x5x16
    paint_box(img, 0, 0, 10, 5, 16, scale_d, belly, scale_m, scale_d, scale_m, 101, 0.16)
    # Armored scale banding across body sides & back
    for z in range(1, 15, 3):
        for x in range(16, 26):
            px(img, x, z, rgba(scale_h if (x + z) % 2 == 0 else scale_d))
    # Tail base (0,22) 6x4x8 & tip (30,22) 4x3x9
    paint_box(img, 0, 22, 6, 4, 8, scale_d, belly, scale_m, scale_d, scale_m, 102, 0.15)
    paint_box(img, 30, 22, 4, 3, 9, scale_d, belly, scale_m, scale_d, scale_m, 103, 0.15)
    # Cranium (0,35) 8x4x6 (front 6..13, 41..44) — raised yellow predator eyes
    paint_box(img, 0, 35, 8, 4, 6, scale_d, belly, scale_m, scale_d, scale_m, 104)
    px(img, 7, 41, rgba(eye)); px(img, 7, 42, rgba("#14120c"))
    px(img, 12, 41, rgba(eye)); px(img, 12, 42, rgba("#14120c"))
    # Upper snout (30,35) 6x2x8 — white teeth along lower rim of sides (30..37, 44 & 44..51, 44)
    paint_box(img, 30, 35, 6, 2, 8, scale_d, "#734242", scale_m, scale_d, scale_m, 105)
    for tx in range(31, 38, 2):
        px(img, tx, 44, rgba(tooth))
    for tx in range(45, 52, 2):
        px(img, tx, 44, rgba(tooth))
    # Lower jaw (0,47) 6x2x9 — pinkish mouth interior on top, pale underside, ivory teeth along upper rim
    paint_box(img, 0, 47, 6, 2, 9, "#7d4547", belly, scale_m, scale_d, scale_m, 106)
    for tx in range(1, 9, 2):
        px(img, tx, 56, rgba(tooth))
    for tx in range(16, 24, 2):
        px(img, tx, 56, rgba(tooth))
    # Sprawling legs (34,47) 3x4x3
    paint_box(img, 34, 47, 3, 4, 3, scale_m, "#242e1f", scale_m, scale_d, scale_m, 107)
    # Dorsal osteoderm scutes (48,47) 2x1x3
    paint_box(img, 48, 47, 2, 1, 3, "#24301f", scale_d, scale_h, scale_d, scale_d, 108)
    return img


def draw_golden_eagle_skin():
    """Golden Eagle (64x32): deep umber raptor plumage, golden-amber nape, barred broad wings, yellow hooked beak."""
    img = new_img(64, 32)
    umber, dark, gold, wing_bar, beak = "#4d3623", "#2e2015", "#c49442", "#75593c", "#e0a828"
    # Body (0,0) 6x5x10
    paint_box(img, 0, 0, 6, 5, 10, umber, dark, umber, dark, umber, 111, 0.14)
    # Head (34,0) 4x4x5 with luminous golden crown & nape feathers (top at 39..42, 0..4; front at 39..42, 5..8)
    paint_box(img, 34, 0, 4, 4, 5, gold, umber, umber, gold, gold, 112)
    px(img, 39, 6, rgba("#14110e")); px(img, 42, 6, rgba("#14110e"))
    px(img, 38, 6, rgba("#e0a828")); px(img, 43, 6, rgba("#e0a828"))
    # Hooked yellow beak (54,0) 2x2x3
    paint_box(img, 54, 0, 2, 2, 3, beak, "#a87918", "#362b1f", beak, beak, 113)
    # Inner wing (0,16) 9x1x6 & Outer primaries (32,16) 9x1x5
    paint_box(img, 0, 16, 9, 1, 6, umber, wing_bar, umber, dark, dark, 114, 0.14)
    paint_box(img, 32, 16, 9, 1, 5, dark, wing_bar, dark, "#1f160f", "#1f160f", 115, 0.12)
    for x in range(38, 46, 2):
        px(img, x, 17, rgba(wing_bar)); px(img, x, 19, rgba(wing_bar))
    # Tail fan (0,24) 6x1x6 with pale golden-grey band
    paint_box(img, 0, 24, 6, 1, 6, dark, wing_bar, dark, "#1c140e", dark, 116)
    for x in range(6, 12):
        px(img, x, 26, rgba(wing_bar))
    # Yellow talons (26,24) 1x4x1
    paint_box(img, 26, 24, 1, 4, 1, umber, beak, beak, beak, beak, 117)
    return img


def draw_bighorn_sheep_skin():
    """Bighorn Sheep (64x64): weathered taupe alpine fleece, creamy rump/muzzle, ribbed honey-ochre spiral ram horns."""
    img = new_img(64, 64)
    coat, dark, cream, horn_m, horn_d, hoof = "#7d6b5a", "#524539", "#e0d5c3", "#b89667", "#7d5f3b", "#26201b"
    # Body (0,0) 9x8x15 — distinctive pale rump patch on back face
    paint_box(img, 0, 0, 9, 8, 15, coat, cream, coat, cream, coat, 121, 0.12)
    # Neck (0,24) 5x6x5
    paint_box(img, 0, 24, 5, 6, 5, coat, cream, coat, coat, coat, 122)
    # Head (22,24) 6x5x7 (front at 29..34, 31..35)
    paint_box(img, 22, 24, 6, 5, 7, coat, cream, cream, coat, coat, 123)
    px(img, 29, 32, rgba("#1a1612")); px(img, 34, 32, rgba("#1a1612"))
    px(img, 31, 34, rgba("#332a23")); px(img, 32, 34, rgba("#332a23"))
    # Ears (50,24) 2x1x1
    paint_box(img, 50, 24, 2, 1, 1, coat, coat, cream, dark, coat, 124)
    # Legs (50,0) 3x9x3 with dark hooves
    paint_box(img, 50, 0, 3, 9, 3, dark, hoof, dark, dark, dark, 125)
    for y in range(10, 12):
        for x in range(50, 62):
            px(img, x, y, rgba(hoof))
    # Tail (50,14) 3x3x2
    paint_box(img, 50, 14, 3, 3, 2, dark, cream, cream, dark, cream, 126)
    # Sweeping ribbed ram horns: base (0,38) 2x3x3, curl (12,38) 2x4x3, tip (24,38) 2x2x4
    paint_box(img, 0, 38, 2, 3, 3, horn_m, horn_d, horn_m, horn_d, horn_m, 127)
    paint_box(img, 12, 38, 2, 4, 3, horn_m, horn_d, horn_m, horn_d, horn_m, 128)
    paint_box(img, 24, 38, 2, 2, 4, horn_m, horn_d, horn_m, horn_d, horn_m, 129)
    # Growth ridges across horns
    for y in range(38, 45, 2):
        for x in range(0, 36):
            if img.getpixel((x, y))[3] > 0:
                px(img, x, y, shade(img.getpixel((x, y)), 0.80))
    return img


def draw_sluice_gate_frame():
    img = new_img(32, 32)
    rng = random.Random(701)
    stone_d, stone_m, stone_h = rgba("#54585c"), rgba("#72777c"), rgba("#8e949a")
    iron_d, iron_m, iron_h = rgba("#3c4147"), rgba("#5b636b"), rgba("#88929c")
    for y in range(32):
        for x in range(32):
            border = x < 3 or x >= 29 or y < 3 or y >= 29
            mortar = (y % 8 == 0) or ((x + (y // 8) * 6) % 12 == 0)
            if border:
                c = iron_d if (x in (0, 31) or y in (0, 31)) else (iron_h if (x == 1 or y == 1) else iron_m)
            elif mortar:
                c = stone_d
            else:
                j = 1.0 + (rng.random() - 0.5) * 0.12
                c = shade(stone_h if (x + y) % 5 == 0 else stone_m, j)
            px(img, x, y, c)
    for rx, ry in [(1, 1), (30, 1), (1, 30), (30, 30), (1, 16), (30, 16)]:
        px(img, rx, ry, rgba("#b5c0c9"))
    return img


def draw_sluice_gate_closed():
    img = draw_sluice_gate_frame()
    wood_d, wood_m, wood_h = rgba("#47301c"), rgba("#6e4c2e"), rgba("#8c6540")
    iron_d, iron_m, iron_h = rgba("#363b40"), rgba("#525961"), rgba("#7f8994")
    for y in range(4, 28):
        for x in range(4, 28):
            band = y in (8, 9, 10, 21, 22, 23)
            seam = (x - 4) % 6 == 0
            if band:
                c = iron_d if y in (10, 23) else (iron_h if y in (8, 21) else iron_m)
                if (x - 6) % 6 == 0 and y in (9, 22):
                    c = rgba("#b8c2cc")
            elif seam:
                c = wood_d
            else:
                c = wood_h if ((x + y * 3) % 7 == 0) else wood_m
            px(img, x, y, c)
    for y in range(13, 19):
        for x in range(13, 19):
            if (x in (13, 18) or y in (13, 18)) and not (x in (13, 18) and y in (13, 18)):
                px(img, x, y, iron_h if y < 16 else iron_d)
    return img


def sync_resource_pack(block_names, item_names):
    """Inject all unified 32x32 custom plant & food item PNGs into McMax-Watershed-32.zip."""
    zip_path = ROOT / "pack/overrides/resourcepacks/McMax-Watershed-32.zip"
    if not zip_path.exists():
        return
    with ZipFile(zip_path, "r") as zin:
        files = {name: zin.read(name) for name in zin.namelist() if not name.endswith("/")}
    for name in block_names:
        files[f"assets/mcmax2/textures/block/{name}.png"] = (BLOCK_DIR / f"{name}.png").read_bytes()
    for name in item_names:
        files[f"assets/mcmax2/textures/item/{name}.png"] = (ITEM_DIR / f"{name}.png").read_bytes()
    with ZipFile(zip_path, "w") as zout:
        for name, data in sorted(files.items()):
            zout.writestr(ZipInfo(name, date_time=(2026, 11, 22, 0, 0, 0)), data, ZIP_DEFLATED)


def update_shader_zip():
    zip_path = ROOT / "pack/overrides/shaderpacks/McMax-Watershed-Light.zip"
    if not zip_path.exists():
        return
    with ZipFile(zip_path, "r") as zin:
        files = {name: zin.read(name) for name in zin.namelist() if not name.endswith("/")}

    props_key = "shaders/block.properties"
    props = files[props_key].decode("utf-8").replace("\r\n", "\n")
    tall_mcmax = (
        "mcmax2:little_bluestem mcmax2:wild_oats mcmax2:cottongrass mcmax2:fireweed "
        "mcmax2:woodland_bluebell mcmax2:prairie_sage mcmax2:cattail mcmax2:wild_leek "
        "mcmax2:wild_ginger mcmax2:arctic_poppy mcmax2:sea_lettuce mcmax2:silver_lupine "
        "mcmax2:meadowsweet mcmax2:sword_fern mcmax2:red_heliconia mcmax2:sea_oats "
        "mcmax2:blooming_yucca mcmax2:foxglove mcmax2:wild_taro mcmax2:wild_garlic "
        "mcmax2:river_pondweed mcmax2:abyssal_kelp mcmax2:luminous_sea_fan "
        "mcmax2:red_kelp mcmax2:glowing_sea_pen"
    )
    low_mcmax = (
        "mcmax2:heather mcmax2:tufted_saxifrage mcmax2:marsh_marigold mcmax2:desert_marigold "
        "mcmax2:sea_thrift mcmax2:alpine_edelweiss mcmax2:golden_chanterelle mcmax2:morel_mushroom "
        "mcmax2:bog_myrtle mcmax2:desert_agave mcmax2:rock_lichen mcmax2:cloud_orchid "
        "mcmax2:arctic_willow mcmax2:cloudberry_bush mcmax2:bilberry_bush mcmax2:prickly_pear "
        "mcmax2:wild_fig_bush mcmax2:wild_blackberry_bush mcmax2:crowberry_bush "
        "mcmax2:sea_anemone mcmax2:abyssal_tube_worm mcmax2:river_moss_mat mcmax2:brain_sponge"
    )
    props = re.sub(r"(?m)^(block\.10031 = )(?:mcmax2:\S+ )*", rf"\g<1>{tall_mcmax} ", props)
    props = re.sub(r"(?m)^(block\.10032 = )(?:mcmax2:\S+ )*", rf"\g<1>{low_mcmax} ", props)
    files[props_key] = props.encode("utf-8")

    with ZipFile(zip_path, "w") as zout:
        for name, data in sorted(files.items()):
            zout.writestr(ZipInfo(name, date_time=(2026, 11, 22, 0, 0, 0)), data, ZIP_DEFLATED)


def main():
    BLOCK_DIR.mkdir(parents=True, exist_ok=True)
    ITEM_DIR.mkdir(parents=True, exist_ok=True)
    ENTITY_DIR.mkdir(parents=True, exist_ok=True)

    # 1. Unified Watershed 32 Blocks
    block_art = {
        "prairie_sage": draw_prairie_sage(),
        "desert_marigold": draw_desert_marigold(),
        "sea_thrift": draw_sea_thrift(),
        "cattail": draw_cattail(),
        "alpine_edelweiss": draw_alpine_edelweiss(),
        "arctic_poppy": draw_arctic_poppy(),
        "golden_chanterelle": draw_golden_chanterelle(),
        "wild_ginger": draw_wild_ginger(),
        "wild_leek": draw_wild_leek(),
        "sea_lettuce": draw_sea_lettuce(),
        # Wave 2 new flora
        "silver_lupine": draw_silver_lupine(),
        "meadowsweet": draw_meadowsweet(),
        "bog_myrtle": draw_bog_myrtle(),
        "sword_fern": draw_sword_fern(),
        "desert_agave": draw_desert_agave(),
        "rock_lichen": draw_rock_lichen(),
        "morel_mushroom": draw_morel_mushroom(),
        # Waterworks
        "sluice_gate_frame": draw_sluice_gate_frame(),
        "sluice_gate_closed": draw_sluice_gate_closed(),
    }
    # 5 harvestable bushes (4 stages each) in earthy Watershed 32 foliage palettes
    for stage in range(4):
        block_art[f"cloudberry_bush_stage{stage}"] = draw_berry_bush(
            stage, ("#263f22", "#395930", "#517340", "#719155"), ("#9e5416", "#cf8124", "#eba94d"), seed=310
        )
        block_art[f"bilberry_bush_stage{stage}"] = draw_berry_bush(
            stage, ("#1e3828", "#30523a", "#466e4e", "#638c67"), ("#1d2247", "#36407a", "#6674b8"), seed=320
        )
        block_art[f"prickly_pear_stage{stage}"] = draw_berry_bush(
            stage, ("#2d4a2f", "#436941", "#5c8553", "#7ba16c"), ("#751e30", "#a8334a", "#cf6377"), seed=330, prickly=True
        )
        block_art[f"wild_fig_bush_stage{stage}"] = draw_berry_bush(
            stage, ("#1f3d23", "#315933", "#477544", "#64915b"), ("#3e2040", "#613363", "#8c578f"), seed=340
        )
        block_art[f"wild_blackberry_bush_stage{stage}"] = draw_berry_bush(
            stage, ("#1e361e", "#304f2c", "#466b3c", "#648a52"), ("#161121", "#2d2140", "#594678"), seed=350
        )

    for name, img in block_art.items():
        img.save(BLOCK_DIR / f"{name}.png")

    # 2. Watershed-32 Painterly 32x32 Food & Utility Items (25 foods + trout bucket)
    item_art = {
        "cloudberry": draw_berry_cluster_item(("#8f430c", "#d47d1e", "#f2b644", "#fff0a6"), ("#243d1e", "#3d6332", "#668f4d"), 401),
        "bilberry": draw_berry_cluster_item(("#181e45", "#323d82", "#6273c4", "#b8c6ff"), ("#1c3828", "#325c42", "#5a8c69"), 402),
        "prickly_pear_fruit": draw_fruit_item(("#661325", "#ad2b47", "#de5d77", "#ffbfd0"), ("#2b4a2c", "#477045", "#729e68"), kind="pear"),
        "wild_fig": draw_fruit_item(("#2e1330", "#59285c", "#8a4d8e", "#cca0cf"), ("#1e3b21", "#345e36", "#5c8c58"), kind="fig"),
        "blackberry": draw_blackberry_item(),
        "chanterelle": draw_chanterelle_item(roasted=False),
        "roasted_chanterelle": draw_chanterelle_item(roasted=True),
        "morel": draw_morel_item(roasted=False),
        "roasted_morel": draw_morel_item(roasted=True),
        "wild_leek": draw_leek_item(),
        "ginger_root": draw_ginger_item(),
        "sea_lettuce": draw_sea_lettuce_item(dried=False),
        "dried_sea_lettuce": draw_sea_lettuce_item(dried=True),
        "raw_venison": draw_meat_cut(("#69181e", "#a32a33", "#d45962"), ("#b89c88", "#decab8", "#f7ede1"), cooked=False, seed=451),
        "cooked_venison": draw_meat_cut(("#451d10", "#753820", "#a65938"), ("#8a5d3b", "#b88a63", "#dbb58f"), cooked=True, seed=452),
        "raw_prime_cut": draw_meat_cut(("#591118", "#94212b", "#cc4c57"), ("#c4aa95", "#e6d5c3", "#faf2e6"), cooked=False, seed=453),
        "cooked_prime_cut": draw_meat_cut(("#36150b", "#632a16", "#96482a"), ("#7d5232", "#b0825b", "#d9b186"), cooked=True, seed=454),
        "raw_fowl": draw_meat_cut(("#9c524b", "#cf8178", "#ebb0a6"), ("#c9b7a6", "#e6d8c8", "#f7efe4"), cooked=False, fowl=True, seed=455),
        "cooked_fowl": draw_meat_cut(("#6b3614", "#a85c24", "#d98f4a"), ("#8c5526", "#c48445", "#e8b679"), cooked=True, fowl=True, seed=456),
        "raw_trout": draw_trout_item(cooked=False),
        "cooked_trout": draw_trout_item(cooked=True),
        "honey_berry_tart": draw_honey_berry_tart(),
        "wild_berry_medley": draw_bowl_food(("#4a1b3c", "#782e5f", "#a85289"), ["#d47d1e", "#323d82", "#ad2b47", "#f2b644", "#2c2042", "#59285c"], 481),
        "forager_stew": draw_bowl_food(("#5c3f18", "#8f672c", "#ba8f49"), ["#db9a26", "#4f8548", "#ba8b4c", "#6e4d31", "#f5cb56", "#85bf6e"], 482),
        "spiced_venison_stew": draw_bowl_food(("#471d10", "#75331d", "#a34e31"), ["#632a16", "#db9a26", "#4f8548", "#ba8b4c", "#8f4428", "#6e4d31"], 483),
        "river_trout_bucket": draw_trout_bucket(),
    }
    for name, img in item_art.items():
        img.save(ITEM_DIR / f"{name}.png")

    # 3. Wildlife Entity Skins (all 12 species)
    entity_art = {
        "red_deer": draw_red_deer_skin(),
        "mallard_duck": draw_mallard_duck_skin(),
        "river_otter": draw_river_otter_skin(),
        "ptarmigan": draw_ptarmigan_skin(),
        "fennec_fox": draw_fennec_fox_skin(),
        "river_trout": draw_river_trout_skin(),
        "cougar": draw_cougar_skin(),
        "grizzly_bear": draw_grizzly_bear_skin(),
        "snow_leopard": draw_snow_leopard_skin(),
        "marsh_crocodile": draw_marsh_crocodile_skin(),
        "golden_eagle": draw_golden_eagle_skin(),
        "bighorn_sheep": draw_bighorn_sheep_skin(),
    }
    # Merge Wave-3 botanicals, home blocks, 32x32 foods, and 11 new wildlife skins
    import sys
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    import wave3_art
    import wave4_abyss_art
    import wave5_art
    w3_blocks, w3_items, w3_entities = wave3_art.generate_wave3(sys.modules[__name__])
    block_art.update(w3_blocks)
    item_art.update(w3_items)
    entity_art.update(w3_entities)

    w4_blocks, w4_items, w4_entities = wave4_abyss_art.generate_wave4(sys.modules[__name__])
    block_art.update(w4_blocks)
    item_art.update(w4_items)
    entity_art.update(w4_entities)

    w5_blocks, w5_items, w5_entities = wave5_art.generate_wave5(sys.modules[__name__])
    block_art.update(w5_blocks)
    item_art.update(w5_items)
    entity_art.update(w5_entities)

    for name, img in block_art.items():
        img.save(BLOCK_DIR / f"{name}.png")
    for name, img in item_art.items():
        img.save(ITEM_DIR / f"{name}.png")
    for name, img in entity_art.items():
        img.save(ENTITY_DIR / f"{name}.png")

    # 4. Sync Watershed 32 resource pack & Watershed Light shader pack
    sync_resource_pack(
        list(block_art.keys()) + ["fireweed", "marsh_marigold", "tufted_saxifrage", "woodland_bluebell"],
        list(item_art.keys()),
    )
    update_shader_zip()
    print(f"Generated {len(block_art)} block textures, {len(item_art)} item textures, {len(entity_art)} entity textures, and synced Watershed 32 + Watershed Light!")


if __name__ == "__main__":
    main()
