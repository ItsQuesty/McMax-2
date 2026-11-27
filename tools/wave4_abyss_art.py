"""Wave 4 art module: Watershed-32 freshwater, marine, abyssal bioluminescent & volcanic blocks,
32x32 saltwater/seafood/boss-relic icons, and exact-UV skins + emissive glow maps for all 7 new species
including The Abyssal Leviathan and The Abyssal Kraken."""
import math
import random


def _box_fill(img, u, v, w, h, d, col, mod, top=None, bottom=None, front=None, back=None, left=None, right=None, speckle=0.07, seed=1):
    rng = random.Random(seed)
    c_top = top or mod.shade(col, 1.12)
    c_bot = bottom or mod.shade(col, 0.78)
    c_front = front or col
    c_back = back or mod.shade(col, 0.90)
    c_left = left or mod.shade(col, 0.95)
    c_right = right or mod.shade(col, 0.95)
    faces = [
        (u + d, v, w, d, c_top),
        (u + d + w, v, w, d, c_bot),
        (u, v + d, d, h, c_right),
        (u + d, v + d, w, h, c_front),
        (u + d + w, v + d, d, h, c_left),
        (u + d + w + d, v + d, w, h, c_back),
    ]
    for fx, fy, fw, fh, fc in faces:
        for y in range(fy, fy + fh):
            for x in range(fx, fx + fw):
                f = 1.0 + (rng.random() - 0.5) * 2 * speckle
                mod.px(img, x, y, mod.shade(fc, f))


def _glow_rect(img, x0, y0, w, h, col, mod):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            mod.px(img, x, y, col)


# ------------------------------------------------------------------
# 1. WAVE 4 BLOCK TEXTURES (32x32 crisp cutout Watershed-32)
# ------------------------------------------------------------------
def _draw_river_pondweed(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(701)
    pal = [mod.rgba("#1c4028"), mod.rgba("#2a5e39"), mod.rgba("#3e7d4b"), mod.rgba("#63a668")]
    for sx, top_y, bend in [(7, 5, 2.4), (13, 3, -2.2), (19, 4, 2.6), (25, 7, -2.0)]:
        mod.twig(img, sx, 31, sx + bend * 0.4, top_y, pal[0], pal[1], bend=bend, rng=rng, thick_base=True)
        for y in range(top_y + 2, 29, 3):
            t = (31 - y) / max(1.0, 31 - top_y)
            cx = sx + math.sin(t * math.pi) * bend
            side = -1 if ((y + sx) % 2 == 0) else 1
            for k in range(4):
                mod.px(img, cx + side * (k + 1), y - k * 0.45, pal[min(3, 1 + k // 2)])
                mod.px(img, cx + side * (k + 1), y - k * 0.45 + 1, pal[0 if k == 0 else 2])
    return img


def _draw_duckweed(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(702)
    pal = [mod.rgba("#2c5424"), mod.rgba("#457834"), mod.rgba("#649c46"), mod.rgba("#8bc261")]
    for _ in range(38):
        cx = rng.uniform(3, 28)
        cy = rng.uniform(3, 28)
        rx = rng.uniform(1.4, 2.6)
        ry = rng.uniform(1.2, 2.2)
        mod.blob(img, cx, cy, rx, ry, rng.choice(pal[1:3]), outline=pal[0], highlight=pal[3])
    return img


def _draw_sea_anemone(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(703)
    base_d, base_m, base_l = mod.rgba("#5c2640"), mod.rgba("#87395c"), mod.rgba("#b5577f")
    tip_m, tip_h = mod.rgba("#e6789c"), mod.rgba("#7df5e6")
    mod.blob(img, 16, 27, 8.5, 4.5, base_m, outline=base_d, highlight=base_l)
    for i in range(13):
        ang = -1.25 + i * 0.21
        x0 = 16 + math.sin(ang) * 5.5
        y0 = 25 + rng.uniform(-1, 1)
        x1 = 16 + math.sin(ang) * rng.uniform(10.5, 13.5)
        y1 = rng.uniform(6, 13)
        mod.twig(img, x0, y0, x1, y1, base_m, tip_m, bend=rng.uniform(-2.2, 2.2), rng=rng, thick_base=True)
        mod.blob(img, x1, y1, 1.4, 1.4, tip_h, outline=tip_m)
    return img


def _draw_luminous_sea_fan(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(704)
    c0, c1, c2, c3 = mod.rgba("#0f495e"), mod.rgba("#19859e"), mod.rgba("#34d9e8"), mod.rgba("#a8ffff")
    mod.twig(img, 16, 31, 16, 19, c0, c1, rng=rng, thick_base=True)
    branches = [(16, 23, 6, 11, -2.5), (16, 23, 26, 11, 2.5), (16, 19, 10, 5, -1.5), (16, 19, 22, 5, 1.5), (16, 19, 16, 3, 0.5)]
    for x0, y0, x1, y1, bend in branches:
        mod.twig(img, x0, y0, x1, y1, c1, c2, bend=bend, rng=rng, thick_base=True)
        mx, my = (x0 + x1) * 0.5, (y0 + y1) * 0.5
        mod.twig(img, mx, my, mx + rng.uniform(-5, 5), my - rng.uniform(3, 6), c1, c3, rng=rng)
        mod.blob(img, x1, y1, 1.5, 1.5, c3, outline=c2)
    for _ in range(18):
        px_x, px_y = rng.randint(5, 26), rng.randint(4, 22)
        if img.getpixel((px_x, px_y))[3] > 0:
            mod.px(img, px_x, px_y, c3)
    return img


def _draw_abyssal_tube_worm(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(705)
    stalk_d, stalk_m, stalk_h = mod.rgba("#787366"), mod.rgba("#b5afa0"), mod.rgba("#ded9cc")
    plume_d, plume_m, plume_h = mod.rgba("#8a1528"), mod.rgba("#d92942"), mod.rgba("#ff7a6b")
    tubes = [(7, 13, -1.4), (12, 8, -0.8), (17, 6, 0.6), (22, 10, 1.3), (26, 16, 1.6)]
    for tx, ty, bend in tubes:
        for y in range(ty + 3, 32):
            t = (31 - y) / max(1.0, 31 - ty)
            x = tx + math.sin(t * math.pi) * bend
            mod.px(img, x - 1, y, stalk_d)
            mod.px(img, x, y, stalk_h if y % 3 != 0 else stalk_m)
            mod.px(img, x + 1, y, stalk_m)
        # Crimson glowing gill plume
        mod.blob(img, tx, ty, 2.6, 3.2, plume_m, outline=plume_d, highlight=plume_h)
        mod.px(img, tx, ty - 2, plume_h)
        mod.px(img, tx - 1, ty - 1, plume_h)
    return img


def _draw_abyssal_kelp(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(706)
    s0, s1, g0, g1 = mod.rgba("#11263b"), mod.rgba("#1c4a6b"), mod.rgba("#24c8db"), mod.rgba("#8cfcff")
    for sx, bend in [(10, 2.5), (17, -2.8), (23, 2.2)]:
        mod.twig(img, sx, 31, sx, 2, s0, s1, bend=bend, rng=rng, thick_base=True)
        for y in range(4, 29, 4):
            t = (31 - y) / 29.0
            cx = sx + math.sin(t * math.pi) * bend
            side = -1 if ((y // 4) % 2 == 0) else 1
            for k in range(1, 5):
                mod.px(img, cx + side * k, y - k * 0.4, s1 if k < 3 else g0)
                mod.px(img, cx + side * k, y - k * 0.4 + 1, s0 if k < 3 else g0)
            mod.px(img, cx + side * 4, y - 2, g1)
    return img


def _draw_vent_rock(mod, magma_col, sulfur_col, seed):
    img = mod.new_img(32, 32)
    rng = random.Random(seed)
    base = [mod.rgba("#1f2126"), mod.rgba("#2b2e36"), mod.rgba("#3a3e47"), mod.rgba("#16181c")]
    for y in range(32):
        for x in range(32):
            c = rng.choice(base)
            # Basalt vertical ribs
            if (x + rng.randint(-1, 1)) % 5 == 0:
                c = mod.shade(c, 0.80)
            elif x % 5 == 2:
                c = mod.shade(c, 1.15)
            mod.px(img, x, y, c)
    # Glowing mineral veins & top rim glow
    for cx in [7, 16, 24]:
        x = cx
        for y in range(2, 28):
            x += rng.choice([-1, 0, 0, 1])
            if y < 9 or rng.random() < 0.35:
                mod.px(img, x, y, magma_col if y < 14 else sulfur_col)
                if y < 6:
                    mod.px(img, x + 1, y, sulfur_col)
    return img


def _draw_salt_crust(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(709)
    pal = [mod.rgba("#cfc8bd"), mod.rgba("#e3ded5"), mod.rgba("#f2efe9"), mod.rgba("#ffffff")]
    for y in range(32):
        for x in range(32):
            band = math.sin((y + math.sin(x * 0.35) * 1.8) * 0.45)
            idx = 0 if band < -0.45 else (1 if band < 0.1 else (2 if band < 0.65 else 3))
            c = mod.shade(pal[idx], 0.96 + rng.random() * 0.08)
            mod.px(img, x, y, c)
    # Sparkling salt crystal facets
    for _ in range(32):
        x, y = rng.randint(1, 30), rng.randint(1, 30)
        mod.px(img, x, y, mod.rgba("#ffffff"))
        mod.px(img, x + 1, y + 1, mod.rgba("#bdb5a8"))
    return img


def _draw_volcanic_ash(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(710)
    pal = [mod.rgba("#212124"), mod.rgba("#2d2e33"), mod.rgba("#3b3c42"), mod.rgba("#4d4c52")]
    for y in range(32):
        for x in range(32):
            c = mod.shade(rng.choice(pal), 0.92 + rng.random() * 0.16)
            mod.px(img, x, y, c)
    # Occasional warm charcoal ember flecks
    for _ in range(14):
        mod.px(img, rng.randint(1, 30), rng.randint(1, 30), mod.rgba("#6e5e56"))
    return img


# ------------------------------------------------------------------
# 2. WAVE 4 32x32 ITEM ICONS (Crisp Watershed-32)
# ------------------------------------------------------------------
def _draw_saltwater_bottle(mod):
    img = mod.new_img(32, 32)
    glass_d, glass_m, glass_h = mod.rgba("#698799"), mod.rgba("#a7c8d9"), mod.rgba("#e3f5ff")
    cork_d, cork_m = mod.rgba("#6e4c2b"), mod.rgba("#9e7346")
    sea_d, sea_m, sea_h = mod.rgba("#124873"), mod.rgba("#1e72ab"), mod.rgba("#4eb0e0")
    salt = mod.rgba("#f5f5f2")
    # Cork & bottle neck
    for y in range(4, 8):
        for x in range(13, 19):
            mod.px(img, x, y, cork_d if x in (13, 18) else cork_m)
    for y in range(8, 13):
        for x in range(12, 20):
            if x in (12, 19) or y == 8:
                mod.px(img, x, y, glass_d)
            else:
                mod.px(img, x, y, glass_h if x == 14 else glass_m)
    # Rounded bottle body filled with deep saltwater + sparkling salt crystals
    mod.blob(img, 16, 21, 7.5, 8.5, glass_m, outline=glass_d, highlight=glass_h)
    mod.blob(img, 16, 22, 6.0, 6.5, sea_m, outline=sea_d, highlight=sea_h)
    for sx, sy in [(13, 25), (15, 26), (17, 25), (19, 26), (16, 24), (14, 16)]:
        mod.px(img, sx, sy, salt)
    mod.px(img, 12, 18, glass_h)
    mod.px(img, 12, 19, glass_h)
    return img


def _draw_sea_salt(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(720)
    p = [mod.rgba("#bab2a8"), mod.rgba("#dbd7d0"), mod.rgba("#f0eee9"), mod.rgba("#ffffff")]
    for y in range(11, 27):
        span = int((y - 10) * 0.72) if y < 23 else int((27 - y) * 2.1)
        for x in range(16 - span, 16 + span + 1):
            dist = abs(x - 16) / max(1, span)
            idx = 3 if (dist < 0.35 and y < 20) else (2 if dist < 0.65 else (1 if dist < 0.88 else 0))
            mod.px(img, x, y, mod.shade(p[idx], 0.95 + rng.random() * 0.1))
    for _ in range(16):
        mod.px(img, rng.randint(9, 23), rng.randint(14, 24), p[3])
    return img


def _draw_calamari(mod, cooked=False):
    img = mod.new_img(32, 32)
    if cooked:
        d, m, h, cr = mod.rgba("#703614"), mod.rgba("#b86625"), mod.rgba("#eba34b"), mod.rgba("#ffe29e")
    else:
        d, m, h, cr = mod.rgba("#856d75"), mod.rgba("#d9c5cb"), mod.rgba("#f5ebee"), mod.rgba("#ffffff")
    # Three crisp overlapping calamari rings
    for cx, cy, r in [(12, 14, 5.5), (20, 17, 5.5), (14, 22, 5.2)]:
        for y in range(int(cy - r - 1), int(cy + r + 2)):
            for x in range(int(cx - r - 1), int(cx + r + 2)):
                dist = math.hypot(x - cx, y - cy)
                if 2.1 <= dist <= r:
                    c = d if (dist > r - 1.1 or dist < 2.8) else (cr if (x < cx and y < cy) else (h if y < cy else m))
                    mod.px(img, x, y, c)
    return img


def _draw_salted_item(mod, base_img):
    img = base_img.copy()
    rng = random.Random(725)
    salt_pts = []
    for y in range(4, 28):
        for x in range(4, 28):
            if img.getpixel((x, y))[3] > 0:
                salt_pts.append((x, y))
    rng.shuffle(salt_pts)
    for x, y in salt_pts[:36]:
        mod.px(img, x, y, mod.rgba("#ffffff") if rng.random() < 0.65 else mod.rgba("#e6e2d8"))
    return img


def _draw_leviathan_scale(mod):
    img = mod.new_img(32, 32)
    d, m, h = mod.rgba("#0a1930"), mod.rgba("#143b61"), mod.rgba("#1d6b8f")
    glow, core = mod.rgba("#2cf0e6"), mod.rgba("#bafffc")
    for y in range(4, 29):
        t = (y - 4) / 24.0
        half = int(math.sin(t * math.pi) * 10.5) if t < 0.65 else int((1.0 - t) * 26.0)
        for x in range(16 - half, 16 + half + 1):
            edge = abs(x - 16) >= half - 1 or y in (4, 28)
            c = glow if (edge and y > 10) else (d if edge else (h if x < 16 else m))
            if abs(x - 16) <= 1 and 8 <= y <= 23:
                c = core if y % 2 == 0 else glow
            mod.px(img, x, y, c)
    return img


def _draw_kraken_eye(mod):
    img = mod.new_img(32, 32)
    rim, mid, gold, hi = mod.rgba("#2c1238"), mod.rgba("#632559"), mod.rgba("#ff9f24"), mod.rgba("#fff08a")
    pupil = mod.rgba("#0f0514")
    mod.blob(img, 16, 16, 11.5, 11.5, mid, outline=rim)
    mod.blob(img, 16, 16, 8.2, 8.2, gold, outline=mod.rgba("#b85314"), highlight=hi)
    # Horizontal cephalopod slit pupil
    for y in range(14, 19):
        for x in range(10, 23):
            if abs(y - 16) <= (1 if abs(x - 16) > 3 else 2):
                mod.px(img, x, y, pupil)
    mod.blob(img, 13, 12, 1.8, 1.5, mod.rgba("#ffffff"))
    return img


def _draw_leviathan_fang(mod):
    img = mod.new_img(32, 32)
    grip_d, grip_m = mod.rgba("#1f1b2b"), mod.rgba("#453a54")
    guard = mod.rgba("#24b8b0")
    blade_d, blade_m, blade_h = mod.rgba("#0f2b4a"), mod.rgba("#1c6085"), mod.rgba("#42e8e0")
    core = mod.rgba("#c9ffff")
    # Diagonal pommel & hilt (bottom-left) to curved fang blade (top-right)
    for i in range(4, 10):
        x, y = i, 31 - i
        mod.px(img, x, y, grip_m)
        mod.px(img, x + 1, y, grip_d)
        mod.px(img, x, y - 1, grip_d)
    # Crossguard
    for k in range(-3, 4):
        mod.px(img, 10 + k, 21 + k, guard)
        mod.px(img, 10 + k, 22 + k, blade_d)
    # Sweeping curved serrated fang blade
    for i in range(11, 28):
        t = (i - 11) / 16.0
        cx = i
        cy = 31 - i - math.sin(t * math.pi) * 2.2
        w = 2.6 - t * 1.5
        for oy in range(-3, 4):
            for ox in range(-2, 3):
                if math.hypot(ox, oy) <= w:
                    c = core if (ox == 0 and oy == 0) else (blade_h if oy < 0 else (blade_m if ox <= 0 else blade_d))
                    mod.px(img, cx + ox, cy + oy, c)
    return img


def _draw_eye_of_the_abyss(mod):
    img = mod.new_img(32, 32)
    frame_d, frame_m, frame_h = mod.rgba("#103b4a"), mod.rgba("#1f7d8a"), mod.rgba("#52f2e8")
    gold, hi, pupil = mod.rgba("#ff9f24"), mod.rgba("#fff29c"), mod.rgba("#14061a")
    # Ornate diamond-oval prismarine & leviathan-scale relic frame
    for y in range(4, 29):
        for x in range(4, 29):
            d = abs(x - 16) * 0.9 + abs(y - 16) * 1.05
            if 9.2 <= d <= 13.0:
                mod.px(img, x, y, frame_h if d < 10.4 else (frame_m if d < 11.8 else frame_d))
    # Glowing Kraken Eye nestled at center
    mod.blob(img, 16, 16, 7.2, 6.2, gold, outline=mod.rgba("#994012"), highlight=hi)
    for y in range(15, 18):
        for x in range(11, 22):
            mod.px(img, x, y, pupil)
    mod.px(img, 13, 13, mod.rgba("#ffffff"))
    mod.px(img, 14, 13, mod.rgba("#ffffff"))
    return img


# ------------------------------------------------------------------
# 3. WAVE 4 EXACT-UV ENTITY SKINS + BIOLUMINESCENT GLOW OVERLAYS
# ------------------------------------------------------------------
def _draw_river_sturgeon_skin(mod):
    img = mod.new_img(64, 64)
    olive = mod.rgba("#4e5c52")
    belly = mod.rgba("#c4ccc2")
    scute = mod.rgba("#d9ded4")
    fin = mod.rgba("#3a4740")
    _box_fill(img, 0, 0, 6, 5, 16, olive, mod, top=mod.rgba("#3b4a41"), bottom=belly, seed=801)
    _box_fill(img, 0, 22, 2, 2, 14, scute, mod, seed=802)
    _box_fill(img, 30, 0, 4, 3, 6, olive, mod, bottom=belly, seed=803)
    _box_fill(img, 30, 10, 5, 2, 1, scute, mod, seed=804)
    _box_fill(img, 30, 14, 5, 1, 4, fin, mod, seed=805)
    _box_fill(img, 30, 20, 5, 1, 4, fin, mod, seed=806)
    _box_fill(img, 0, 40, 2, 4, 7, olive, mod, seed=807)
    _box_fill(img, 20, 40, 1, 6, 5, fin, mod, seed=808)
    _box_fill(img, 34, 40, 1, 3, 4, fin, mod, seed=809)
    # Eyes on snout sides
    mod.px(img, 32, 7, mod.rgba("#111412"))
    mod.px(img, 42, 7, mod.rgba("#111412"))
    return img


def _draw_manta_ray_skin(mod):
    img = mod.new_img(128, 64)
    navy = mod.rgba("#21344d")
    chevron = mod.rgba("#b5cad9")
    belly = mod.rgba("#e1ebf2")
    _box_fill(img, 0, 0, 14, 4, 14, navy, mod, top=navy, bottom=belly, seed=811)
    # Iconic pale shoulder chevrons on manta back
    for y in range(2, 8):
        for x in range(16, 26):
            if abs(x - 21) >= 2 and abs(x - 21) <= 4:
                mod.px(img, x, y, chevron)
    _box_fill(img, 0, 20, 3, 2, 5, navy, mod, bottom=belly, seed=812)
    _box_fill(img, 18, 20, 3, 2, 5, navy, mod, bottom=belly, seed=813)
    _box_fill(img, 44, 0, 12, 2, 12, navy, mod, bottom=belly, seed=814)
    _box_fill(img, 44, 16, 11, 1, 8, mod.rgba("#19293d"), mod, bottom=belly, seed=815)
    _box_fill(img, 44, 28, 12, 2, 12, navy, mod, bottom=belly, seed=816)
    _box_fill(img, 44, 44, 11, 1, 8, mod.rgba("#19293d"), mod, bottom=belly, seed=817)
    _box_fill(img, 0, 30, 1, 1, 16, mod.rgba("#172436"), mod, seed=818)
    return img


def _draw_abyssal_jellyfish_skins(mod):
    img = mod.new_img(64, 64)
    glow = mod.new_img(64, 64)
    bell_col = mod.rgba("#283075")
    frill_col = mod.rgba("#4c3799")
    core_col = mod.rgba("#3be8ff")
    tent_col = mod.rgba("#6b4fc4")
    _box_fill(img, 0, 0, 10, 7, 10, bell_col, mod, top=mod.rgba("#4254b8"), seed=821)
    _box_fill(img, 0, 18, 12, 3, 12, frill_col, mod, seed=822)
    _box_fill(img, 0, 34, 6, 5, 6, core_col, mod, seed=823)
    _box_fill(img, 44, 0, 2, 12, 2, tent_col, mod, seed=824)
    # Emissive glow on inner core, bell edge dots & tentacle beads
    _box_fill(glow, 0, 34, 6, 5, 6, mod.rgba("#5ef7ff"), mod, speckle=0.05, seed=825)
    for x in range(10, 20, 2):
        mod.px(glow, x, 15, mod.rgba("#ff75f8"))
        mod.px(glow, x, 31, mod.rgba("#45f2ff"))
    for y in range(2, 14, 3):
        _glow_rect(glow, 46, y, 2, 1, mod.rgba("#73f8ff"), mod)
    return img, glow


def _draw_abyssal_anglerfish_skins(mod):
    img = mod.new_img(64, 64)
    glow = mod.new_img(64, 64)
    body_c = mod.rgba("#261e29")
    jaw_c = mod.rgba("#382b3b")
    fin_c = mod.rgba("#1c1521")
    lure_c = mod.rgba("#87faff")
    _box_fill(img, 0, 0, 10, 9, 12, body_c, mod, bottom=mod.rgba("#3d3240"), seed=831)
    _box_fill(img, 34, 14, 1, 4, 6, fin_c, mod, seed=832)
    _box_fill(img, 0, 22, 10, 4, 9, jaw_c, mod, seed=833)
    # Needle fangs along jaw top rim!
    for x in range(9, 19, 2):
        mod.px(img, x, 31, mod.rgba("#f0ece4"))
        mod.px(img, x, 32, mod.rgba("#d9d4c7"))
    _box_fill(img, 36, 36, 1, 7, 1, fin_c, mod, seed=834)
    _box_fill(img, 40, 36, 1, 1, 6, fin_c, mod, seed=835)
    _box_fill(img, 44, 44, 3, 3, 3, lure_c, mod, seed=836)
    _box_fill(img, 44, 0, 2, 7, 6, fin_c, mod, seed=837)
    _box_fill(img, 0, 38, 4, 2, 4, fin_c, mod, seed=838)
    _box_fill(img, 18, 38, 4, 2, 4, fin_c, mod, seed=839)
    # Ghostly eyes & blindingly bright esca lure bulb in glow overlay!
    _glow_rect(img, 13, 14, 2, 2, mod.rgba("#9efcff"), mod)
    _glow_rect(img, 19, 14, 2, 2, mod.rgba("#9efcff"), mod)
    _glow_rect(glow, 13, 14, 2, 2, mod.rgba("#9efcff"), mod)
    _glow_rect(glow, 19, 14, 2, 2, mod.rgba("#9efcff"), mod)
    _box_fill(glow, 44, 44, 3, 3, 3, mod.rgba("#b8ffff"), mod, speckle=0.04, seed=840)
    return img, glow


def _draw_giant_nautilus_skin(mod):
    img = mod.new_img(64, 64)
    cream = mod.rgba("#e6d2b8")
    rust = mod.rgba("#8f4431")
    flesh = mod.rgba("#c99982")
    _box_fill(img, 0, 0, 8, 12, 12, cream, mod, seed=841)
    # Iconic tiger-stripe shell bands across both sides of the spiral shell
    for fx in [0, 20]:
        for y in range(12, 24):
            for x in range(fx, fx + 12):
                if ((x - fx) + (y - 12) // 2) % 4 < 2:
                    mod.px(img, x, y, rust)
    _box_fill(img, 0, 26, 9, 6, 7, rust, mod, top=mod.rgba("#a8543d"), seed=842)
    _box_fill(img, 38, 0, 6, 5, 5, flesh, mod, seed=843)
    _box_fill(img, 38, 14, 1, 1, 6, mod.rgba("#b37f69"), mod, seed=844)
    # Wide marine eyes on sides of head
    _glow_rect(img, 39, 6, 2, 2, mod.rgba("#141214"), mod)
    _glow_rect(img, 51, 6, 2, 2, mod.rgba("#141214"), mod)
    return img


def _draw_leviathan_skins(mod):
    img = mod.new_img(256, 128)
    glow = mod.new_img(256, 128)
    armor = mod.rgba("#12233d")
    deep = mod.rgba("#0a1426")
    belly = mod.rgba("#284a6b")
    fin_c = mod.rgba("#163954")
    cyan = mod.rgba("#2bf5e8")
    bright = mod.rgba("#b8ffff")

    # Head (0,0, 14x10x18), horns, jaw, gill frills
    _box_fill(img, 0, 0, 14, 10, 18, armor, mod, top=deep, bottom=belly, seed=851)
    _box_fill(img, 66, 0, 3, 3, 12, deep, mod, top=mod.rgba("#234e70"), seed=852)
    _box_fill(img, 98, 0, 3, 3, 12, deep, mod, top=mod.rgba("#234e70"), seed=853)
    _box_fill(img, 0, 30, 12, 5, 16, armor, mod, top=mod.rgba("#3a1929"), bottom=belly, seed=854)
    _box_fill(img, 66, 18, 8, 9, 2, fin_c, mod, seed=855)
    _box_fill(img, 88, 18, 8, 9, 2, fin_c, mod, seed=856)

    # Articulated serpentine body segments (seg1..seg4) + dorsal crest + pectoral fins + fluke
    _box_fill(img, 0, 54, 15, 12, 16, armor, mod, top=deep, bottom=belly, seed=857)
    _box_fill(img, 64, 54, 2, 6, 12, fin_c, mod, seed=858)
    _box_fill(img, 96, 54, 14, 2, 8, fin_c, mod, seed=859)
    _box_fill(img, 96, 66, 14, 2, 8, fin_c, mod, seed=860)
    _box_fill(img, 0, 84, 13, 11, 16, armor, mod, top=deep, bottom=belly, seed=861)
    _box_fill(img, 64, 84, 11, 9, 15, armor, mod, top=deep, bottom=belly, seed=862)
    _box_fill(img, 120, 84, 8, 7, 14, armor, mod, top=deep, bottom=belly, seed=863)
    _box_fill(img, 170, 84, 2, 16, 16, fin_c, mod, seed=864)

    # Razor pale fangs along jaw front & sides
    for x in range(16, 28, 2):
        mod.px(img, x, 46, mod.rgba("#e6f2f5"))
        mod.px(img, x, 47, mod.rgba("#c2dce3"))

    # Bioluminescent eyes, gill veins, dorsal spines, and lateral abyssal runes!
    for gx, gy in [(4, 21), (42, 21)]:
        _glow_rect(img, gx, gy, 4, 2, bright, mod)
        _glow_rect(glow, gx, gy, 4, 2, bright, mod)
    # Glowing gill frill stripes
    for base_u in (68, 90):
        for y in range(21, 28, 2):
            _glow_rect(img, base_u, y, 7, 1, cyan, mod)
            _glow_rect(glow, base_u, y, 7, 1, cyan, mod)
    # Glowing dorsal crest tips & lateral runes down every segment
    _glow_rect(glow, 76, 66, 12, 2, cyan, mod)
    for sx, sy in [(2, 74), (36, 74), (2, 104), (32, 104), (66, 102), (92, 102), (122, 100), (144, 100)]:
        for k in range(0, 10, 3):
            _glow_rect(img, sx + k, sy, 2, 2, cyan, mod)
            _glow_rect(glow, sx + k, sy, 2, 2, cyan, mod)
    _glow_rect(glow, 188, 102, 14, 12, mod.rgba("#1ed1cc"), mod)
    return img, glow


def _draw_kraken_skins(mod):
    img = mod.new_img(256, 128)
    glow = mod.new_img(256, 128)
    mantle = mod.rgba("#36173d")
    dark = mod.rgba("#1f0c26")
    crimson = mod.rgba("#63203d")
    sucker = mod.rgba("#cfa9b8")
    beak = mod.rgba("#1a161c")
    amber = mod.rgba("#ff9f24")
    bright = mod.rgba("#fff299")

    # Towering mantle, crown crest, lateral spear fins
    _box_fill(img, 0, 0, 18, 24, 18, mantle, mod, top=crimson, bottom=dark, seed=871)
    _box_fill(img, 74, 16, 12, 7, 12, crimson, mod, seed=872)
    _box_fill(img, 74, 0, 14, 3, 10, crimson, mod, seed=873)
    _box_fill(img, 124, 0, 14, 3, 10, crimson, mod, seed=874)

    # Head, bulging eyes, central beak
    _box_fill(img, 0, 44, 16, 10, 16, mantle, mod, bottom=dark, seed=875)
    _box_fill(img, 66, 44, 4, 4, 4, amber, mod, seed=876)
    _box_fill(img, 84, 44, 4, 4, 4, amber, mod, seed=877)
    _box_fill(img, 66, 54, 6, 4, 6, beak, mod, seed=878)

    # Upper & lower tentacle textures with rows of pale suckers!
    _box_fill(img, 0, 74, 4, 18, 4, crimson, mod, back=sucker, seed=879)
    _box_fill(img, 20, 74, 3, 16, 3, mod.rgba("#4f1a33"), mod, back=sucker, seed=880)

    # Colossal glowing amber eyes (with horizontal dark slit pupil)
    _box_fill(glow, 66, 44, 4, 4, 4, amber, mod, speckle=0.05, seed=881)
    _box_fill(glow, 84, 44, 4, 4, 4, amber, mod, speckle=0.05, seed=882)
    for ex in (70, 88):
        _glow_rect(img, ex, 49, 4, 1, mod.rgba("#120514"), mod)
        _glow_rect(glow, ex, 49, 4, 1, mod.rgba("#000000", 0), mod)
        mod.px(glow, ex + 1, 48, bright)
    # Bioluminescent mantle spots & glowing tentacle sucker rings
    for mx in range(20, 36, 4):
        for my in range(22, 38, 5):
            _glow_rect(img, mx, my, 2, 2, amber, mod)
            _glow_rect(glow, mx, my, 2, 2, amber, mod)
    for y in range(79, 95, 3):
        _glow_rect(glow, 13, y, 2, 1, mod.rgba("#ff75c3"), mod)
        _glow_rect(glow, 30, y, 2, 1, mod.rgba("#ff75c3"), mod)
    return img, glow


def generate_wave4(mod):
    blocks = {
        "river_pondweed": _draw_river_pondweed(mod),
        "duckweed": _draw_duckweed(mod),
        "sea_anemone": _draw_sea_anemone(mod),
        "luminous_sea_fan": _draw_luminous_sea_fan(mod),
        "abyssal_tube_worm": _draw_abyssal_tube_worm(mod),
        "abyssal_kelp": _draw_abyssal_kelp(mod),
        "hydrothermal_vent": _draw_vent_rock(mod, mod.rgba("#ff6a1a"), mod.rgba("#ffbe3b"), seed=707),
        "volcanic_fumarole": _draw_vent_rock(mod, mod.rgba("#ff4d1a"), mod.rgba("#d9c236"), seed=708),
        "salt_crust": _draw_salt_crust(mod),
        "volcanic_ash": _draw_volcanic_ash(mod),
    }

    raw_sturg = mod.draw_meat_cut(("#758c8a", "#a3bab5", "#d4e3df"), ("#b8c7c4", "#dce6e3", "#f2f7f5"), cooked=False, seed=730)
    cooked_sturg = mod.draw_meat_cut(("#7a451a", "#b87330", "#e3a65b"), ("#ad7f47", "#d6ae72", "#f5d7a6"), cooked=True, seed=731)
    cooked_ven = mod.draw_meat_cut(("#451d10", "#753820", "#a65938"), ("#8a5d3b", "#b88a63", "#dbb58f"), cooked=True, seed=732)

    items = {
        "saltwater_bottle": _draw_saltwater_bottle(mod),
        "sea_salt": _draw_sea_salt(mod),
        "raw_sturgeon": raw_sturg,
        "cooked_sturgeon": cooked_sturg,
        "raw_calamari": _draw_calamari(mod, cooked=False),
        "cooked_calamari": _draw_calamari(mod, cooked=True),
        "salted_fish": _draw_salted_item(mod, mod.draw_trout_item(cooked=True)),
        "salted_game": _draw_salted_item(mod, cooked_ven),
        "abyssal_chowder": mod.draw_bowl_food(("#135263", "#1e8396", "#42c6d4"), ["#eba34b", "#f0eee9", "#2cf0e6", "#d9c5cb", "#63a668", "#ffffff"], 739),
        "leviathan_scale": _draw_leviathan_scale(mod),
        "kraken_eye": _draw_kraken_eye(mod),
        "leviathan_fang": _draw_leviathan_fang(mod),
        "eye_of_the_abyss": _draw_eye_of_the_abyss(mod),
    }

    jelly, jelly_glow = _draw_abyssal_jellyfish_skins(mod)
    angler, angler_glow = _draw_abyssal_anglerfish_skins(mod)
    lev, lev_glow = _draw_leviathan_skins(mod)
    krak, krak_glow = _draw_kraken_skins(mod)

    entities = {
        "river_sturgeon": _draw_river_sturgeon_skin(mod),
        "manta_ray": _draw_manta_ray_skin(mod),
        "abyssal_jellyfish": jelly,
        "abyssal_jellyfish_glow": jelly_glow,
        "abyssal_anglerfish": angler,
        "abyssal_anglerfish_glow": angler_glow,
        "giant_nautilus": _draw_giant_nautilus_skin(mod),
        "abyssal_leviathan": lev,
        "abyssal_leviathan_glow": lev_glow,
        "abyssal_kraken": krak,
        "abyssal_kraken_glow": krak_glow,
    }
    return blocks, items, entities
