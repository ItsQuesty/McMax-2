"""Wave 5 art module: 6 new aquatic plants, 6 new fish/bucket 32x32 item icons,
and exact-UV entity skins for Bluefin Tuna, Emperor Angelfish, Northern Pike,
Orca, Ocean Sunfish, Reef Octopus, Field Mouse, and Woodland Raccoon."""
import math
import random


def _box(img, u, v, w, h, d, col, mod, top=None, bottom=None, front=None, back=None, speckle=0.07, seed=1):
    rng = random.Random(seed)
    c_top = top or mod.shade(col, 1.12)
    c_bot = bottom or mod.shade(col, 0.78)
    c_front = front or col
    c_back = back or mod.shade(col, 0.90)
    c_side = mod.shade(col, 0.95)
    faces = [
        (u + d, v, w, d, c_top),
        (u + d + w, v, w, d, c_bot),
        (u, v + d, d, h, c_side),
        (u + d, v + d, w, h, c_front),
        (u + d + w, v + d, d, h, c_side),
        (u + d + w + d, v + d, w, h, c_back),
    ]
    for fx, fy, fw, fh, fc in faces:
        for y in range(fy, fy + fh):
            for x in range(fx, fx + fw):
                mod.px(img, x, y, mod.shade(fc, 1.0 + (rng.random() - 0.5) * 2 * speckle))


def _rect(img, x0, y0, w, h, col, mod):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            mod.px(img, x, y, col)


# ------------------------------------------------------------------
# 1. WAVE 5 BLOCK TEXTURES (32x32 crisp cutout)
# ------------------------------------------------------------------
def _draw_hyacinth_pad(mod):
    img = mod.new_img(32, 32)
    pal = [mod.rgba("#1d4528"), mod.rgba("#2f6939"), mod.rgba("#498a4d"), mod.rgba("#6eb065")]
    for cx, cy, rx, ry in [(10, 11, 7.5, 6.5), (21, 13, 7.2, 6.2), (14, 21, 7.5, 6.5), (22, 22, 6.0, 5.5)]:
        mod.blob(img, cx, cy, rx, ry, pal[1], outline=pal[0], highlight=pal[3])
    return img


def _draw_hyacinth_flower(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(901)
    stem_c = (mod.rgba("#234f2c"), mod.rgba("#3c7844"))
    petals = (mod.rgba("#573694"), mod.rgba("#8b61d4"), mod.rgba("#c9a8ff"))
    gold = mod.rgba("#ffe054")
    mod.twig(img, 16, 30, 16, 7, stem_c[0], stem_c[1], rng=rng, thick_base=True)
    for cx, cy, r in [(16, 8, 3.0), (12, 13, 2.8), (20, 13, 2.8), (13, 18, 2.8), (19, 18, 2.8), (16, 15, 3.0)]:
        mod.floret(img, cx, cy, r, petals, rng, center_col=gold)
    return img


def _draw_river_moss_mat(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(902)
    pal = [mod.rgba("#1b4229"), mod.rgba("#2c663b"), mod.rgba("#448a4f"), mod.rgba("#6ab36d")]
    for sx in range(5, 28, 4):
        mod.twig(img, sx, 31, sx + rng.uniform(-2, 2), rng.randint(14, 21), pal[0], pal[2], bend=rng.uniform(-2, 2), rng=rng, thick_base=True)
        mod.leaf_spray(img, sx, rng.randint(20, 26), 4.0, 4.5, pal, rng, fill=0.72)
    return img


def _draw_red_kelp(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(903)
    pal = [mod.rgba("#4f111c"), mod.rgba("#851e30"), mod.rgba("#bd354b"), mod.rgba("#e66a78")]
    for sx, bend in [(10, 2.6), (17, -2.8), (23, 2.2)]:
        mod.twig(img, sx, 31, sx, 3, pal[0], pal[1], bend=bend, rng=rng, thick_base=True)
        for y in range(5, 29, 4):
            t = (31 - y) / 28.0
            cx = sx + math.sin(t * math.pi) * bend
            side = -1 if ((y // 4) % 2 == 0) else 1
            for k in range(1, 5):
                mod.px(img, cx + side * k, y - k * 0.4, pal[min(3, 1 + k // 2)])
                mod.px(img, cx + side * k, y - k * 0.4 + 1, pal[0 if k < 2 else 2])
    return img


def _draw_starfish_cluster(mod):
    img = mod.new_img(32, 32)
    def draw_star(cx, cy, r, col_d, col_m, col_h):
        for a_idx in range(5):
            ang = -math.pi * 0.5 + a_idx * (2 * math.pi / 5.0)
            for t_i in range(int(r * 2) + 1):
                t = t_i / max(1.0, r * 2)
                px_x = cx + math.cos(ang) * r * t
                px_y = cy + math.sin(ang) * r * t
                rad = 2.1 * (1.0 - t * 0.65)
                mod.blob(img, px_x, px_y, rad, rad, col_m, outline=col_d, highlight=col_h)
        mod.blob(img, cx, cy, 2.2, 2.2, col_h, outline=col_m)
    draw_star(12, 20, 8.5, mod.rgba("#943412"), mod.rgba("#de5f26"), mod.rgba("#ffaa5c"))
    draw_star(22, 13, 6.2, mod.rgba("#183978"), mod.rgba("#2b66c4"), mod.rgba("#78b5ff"))
    return img


def _draw_brain_sponge(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(905)
    d, m, h, hi = mod.rgba("#7a5512"), mod.rgba("#b88823"), mod.rgba("#e6b83e"), mod.rgba("#ffdf7a")
    for cx, cy, rx, ry in [(11, 22, 6.5, 7.5), (20, 21, 7.0, 8.5), (15, 16, 5.5, 6.0)]:
        mod.blob(img, cx, cy, rx, ry, m, outline=d, highlight=h)
    for _ in range(20):
        x, y = rng.randint(7, 25), rng.randint(12, 27)
        if img.getpixel((x, y))[3] > 0:
            mod.px(img, x, y, d)
            mod.px(img, x, y - 1, hi)
    return img


def _draw_glowing_sea_pen(mod):
    img = mod.new_img(32, 32)
    rng = random.Random(906)
    s0, s1 = mod.rgba("#3a1e63"), mod.rgba("#7242b8")
    g0, g1 = mod.rgba("#3ce8f5"), mod.rgba("#c2ffff")
    mod.twig(img, 16, 31, 16, 4, s0, s1, bend=1.5, rng=rng, thick_base=True)
    for y in range(6, 25, 2):
        span = int(math.sin((y - 5) / 20.0 * math.pi) * 9.0) + 1
        for side in (-1, 1):
            for k in range(1, span + 1):
                c = g1 if k == span else (g0 if k > span * 0.5 else s1)
                mod.px(img, 16 + side * k, y - k * 0.25, c)
    return img


# ------------------------------------------------------------------
# 2. WAVE 5 32x32 ITEM ICONS
# ------------------------------------------------------------------
def _draw_fish_item(mod, body_c, belly_c, fin_c, stripe_c=None, cooked=False):
    img = mod.new_img(32, 32)
    if cooked:
        body_c = mod.rgba("#6e3914")
        belly_c = mod.rgba("#c98944")
        fin_c = mod.rgba("#4a250d")
        stripe_c = mod.rgba("#381b09")
    # Diagonal fish body
    for i in range(6, 25):
        t = (i - 6) / 18.0
        cx, cy = i, 29 - i
        w = math.sin(t * math.pi) * 5.2 + 1.2
        for oy in range(-6, 7):
            for ox in range(-6, 7):
                if math.hypot(ox, oy) <= w:
                    c = body_c if (ox + oy < 0) else belly_c
                    if stripe_c and (i % 4 == 0) and abs(ox + oy) < w * 0.6:
                        c = stripe_c
                    mod.px(img, cx + ox, cy + oy, c)
    # Tail & fins
    for k in range(4):
        mod.px(img, 6 - k, 23 + k, fin_c)
        mod.px(img, 7 - k, 24 + k, fin_c)
        mod.px(img, 5 - k, 22, fin_c)
    mod.px(img, 22, 8, mod.rgba("#111214"))
    return img


def _draw_fish_bucket(mod, fish_c, accent_c):
    img = mod.draw_trout_bucket().copy()
    for y in range(6, 15):
        for x in range(10, 22):
            r, g, b, a = img.getpixel((x, y))
            if a > 0 and r > 120 and g < 150 and b < 150:
                mod.px(img, x, y, accent_c if (x + y) % 3 == 0 else fish_c)
    return img


# ------------------------------------------------------------------
# 3. WAVE 5 EXACT-UV ENTITY SKINS
# ------------------------------------------------------------------
def _draw_bluefin_tuna_skin(mod):
    img = mod.new_img(64, 32)
    navy, silver, fin = mod.rgba("#173a6b"), mod.rgba("#d2dfe8"), mod.rgba("#214c7a")
    _box(img, 0, 0, 5, 6, 12, mod.rgba("#3a6a9c"), mod, top=navy, bottom=silver, seed=911)
    _box(img, 24, 0, 4, 4, 3, navy, mod, bottom=silver, seed=912)
    _box(img, 0, 18, 1, 3, 6, fin, mod, seed=913)
    _box(img, 24, 10, 4, 1, 3, fin, mod, seed=914)
    _box(img, 24, 15, 4, 1, 3, fin, mod, seed=915)
    _box(img, 38, 0, 2, 3, 4, navy, mod, seed=916)
    _box(img, 38, 9, 1, 9, 4, mod.rgba("#d9b836"), mod, seed=917)
    mod.px(img, 25, 4, mod.rgba("#0d1014"))
    mod.px(img, 32, 4, mod.rgba("#0d1014"))
    return img


def _draw_angelfish_skin(mod):
    img = mod.new_img(32, 32)
    royal, gold, mask = mod.rgba("#1848a8"), mod.rgba("#f5ce33"), mod.rgba("#11172b")
    _box(img, 0, 0, 3, 8, 9, royal, mod, seed=921)
    # Iconic horizontal gold-and-blue emperor stripes on both flanks
    for fx in (0, 12):
        for y in range(9, 17):
            if y % 2 == 0:
                _rect(img, fx, y, 9, 1, gold, mod)
        _rect(img, fx + 1, 10, 2, 5, mask, mod)
    _box(img, 0, 18, 1, 3, 7, gold, mod, seed=922)
    _box(img, 16, 18, 1, 3, 6, royal, mod, seed=923)
    _box(img, 22, 0, 1, 5, 3, gold, mod, seed=924)
    return img


def _draw_northern_pike_skin(mod):
    img = mod.new_img(64, 32)
    green, spot, belly = mod.rgba("#3a5433"), mod.rgba("#b5c787"), mod.rgba("#d8dec8")
    _box(img, 0, 0, 4, 4, 14, green, mod, top=mod.rgba("#283d23"), bottom=belly, seed=931)
    for fx in (0, 18):
        for x in range(fx + 2, fx + 13, 3):
            mod.px(img, x, 15, spot)
            mod.px(img, x + 1, 16, spot)
    _box(img, 24, 0, 3, 3, 5, green, mod, bottom=belly, seed=932)
    _box(img, 0, 18, 1, 2, 4, mod.rgba("#85472a"), mod, seed=933)
    _box(img, 36, 0, 2, 3, 5, green, mod, seed=934)
    _box(img, 36, 10, 1, 7, 4, mod.rgba("#85472a"), mod, seed=935)
    return img


def _draw_orca_skin(mod):
    img = mod.new_img(128, 64)
    black, white, saddle = mod.rgba("#15181f"), mod.rgba("#f2f6fa"), mod.rgba("#6e7885")
    _box(img, 0, 0, 13, 12, 24, black, mod, top=black, bottom=white, seed=941)
    # Grey saddle patch behind dorsal fin + white flank swoops
    _rect(img, 26, 14, 9, 6, saddle, mod)
    _rect(img, 14, 31, 10, 5, white, mod)
    _rect(img, 40, 31, 10, 5, white, mod)
    # Blunt head with iconic crisp white eye patches!
    _box(img, 52, 0, 10, 9, 8, black, mod, bottom=white, seed=942)
    _rect(img, 54, 10, 4, 2, white, mod)
    _rect(img, 72, 10, 4, 2, white, mod)
    # Tall curved dorsal fin, flippers, tail, flukes
    _box(img, 0, 38, 2, 11, 7, black, mod, seed=943)
    _box(img, 52, 20, 9, 2, 7, black, mod, seed=944)
    _box(img, 52, 32, 9, 2, 7, black, mod, seed=945)
    _box(img, 86, 0, 8, 8, 12, black, mod, bottom=white, seed=946)
    _box(img, 86, 22, 20, 2, 8, black, mod, bottom=white, seed=947)
    return img


def _draw_ocean_sunfish_skin(mod):
    img = mod.new_img(64, 64)
    slate, silver = mod.rgba("#5d7080"), mod.rgba("#c3cfd9")
    _box(img, 0, 0, 6, 18, 16, slate, mod, top=mod.rgba("#445463"), bottom=silver, seed=951)
    _box(img, 0, 36, 4, 14, 4, mod.rgba("#768999"), mod, seed=952)
    _box(img, 36, 36, 2, 12, 5, mod.rgba("#4a5a69"), mod, seed=953)
    _box(img, 50, 36, 2, 12, 5, mod.rgba("#4a5a69"), mod, seed=954)
    _rect(img, 3, 21, 2, 2, mod.rgba("#14171c"), mod)
    _rect(img, 24, 21, 2, 2, mod.rgba("#14171c"), mod)
    return img


def _draw_reef_octopus_skin(mod):
    img = mod.new_img(64, 64)
    coral, spot, sucker = mod.rgba("#bf492a"), mod.rgba("#f0a868"), mod.rgba("#f5d7b8")
    _box(img, 0, 0, 9, 7, 9, coral, mod, top=mod.rgba("#d95b34"), seed=961)
    _box(img, 0, 18, 7, 4, 7, mod.rgba("#9e3920"), mod, seed=962)
    _box(img, 36, 0, 2, 2, 10, coral, mod, bottom=sucker, seed=963)
    # Expressive golden eyes + warm spots
    _rect(img, 11, 12, 2, 2, mod.rgba("#ffdf59"), mod)
    _rect(img, 15, 12, 2, 2, mod.rgba("#ffdf59"), mod)
    mod.px(img, 12, 13, mod.rgba("#140d0a"))
    mod.px(img, 16, 13, mod.rgba("#140d0a"))
    for sx, sy in [(10, 4), (14, 6), (22, 11), (4, 12)]:
        mod.px(img, sx, sy, spot)
    return img


def _draw_field_mouse_skin(mod):
    img = mod.new_img(32, 32)
    fur, belly, pink = mod.rgba("#7d644c"), mod.rgba("#d6c7b4"), mod.rgba("#d99c98")
    _box(img, 0, 0, 4, 4, 6, fur, mod, bottom=belly, seed=971)
    _box(img, 0, 12, 3, 3, 4, fur, mod, bottom=belly, seed=972)
    _box(img, 14, 12, 2, 2, 1, pink, mod, seed=973)
    _box(img, 19, 12, 2, 2, 1, pink, mod, seed=974)
    _box(img, 0, 20, 1, 1, 7, pink, mod, seed=975)
    _box(img, 22, 0, 1, 2, 1, pink, mod, seed=976)
    _box(img, 22, 4, 1, 2, 1, pink, mod, seed=977)
    mod.px(img, 4, 16, mod.rgba("#120e0b"))
    mod.px(img, 6, 16, mod.rgba("#120e0b"))
    return img


def _draw_raccoon_skin(mod):
    img = mod.new_img(64, 64)
    grey, dark, light, mask = mod.rgba("#66686e"), mod.rgba("#222329"), mod.rgba("#d9dce0"), mod.rgba("#15161a")
    _box(img, 0, 0, 8, 7, 11, grey, mod, top=mod.rgba("#4d4f54"), bottom=mod.rgba("#8e9196"), seed=981)
    # Head with iconic black bandit eye-mask & white eyebrows!
    _box(img, 0, 20, 7, 6, 6, grey, mod, seed=982)
    _rect(img, 6, 27, 7, 2, mask, mod)     # Bandit mask across front of face
    _rect(img, 7, 26, 5, 1, light, mod)    # Pale brow above mask
    mod.px(img, 7, 28, mod.rgba("#f5f5f5"))
    mod.px(img, 11, 28, mod.rgba("#f5f5f5"))
    _box(img, 28, 20, 4, 3, 3, light, mod, front=mask, seed=983)
    _box(img, 28, 28, 2, 2, 1, light, mod, seed=984)
    _box(img, 36, 28, 2, 2, 1, light, mod, seed=985)
    # Ringed bushy tail (alternating dark & silver bands!)
    _box(img, 0, 36, 5, 5, 11, grey, mod, seed=986)
    for z in range(1, 11, 3):
        _rect(img, 11, 36 + z, 5, 2, mask, mod)
        _rect(img, z, 47, 2, 5, mask, mod)
        _rect(img, 16 + z, 47, 2, 5, mask, mod)
    # Dark paws
    _box(img, 40, 0, 3, 6, 3, dark, mod, seed=987)
    _box(img, 40, 10, 3, 6, 3, dark, mod, seed=988)
    return img


def generate_wave5(mod):
    blocks = {
        "water_hyacinth_pad": _draw_hyacinth_pad(mod),
        "water_hyacinth_flower": _draw_hyacinth_flower(mod),
        "river_moss_mat": _draw_river_moss_mat(mod),
        "red_kelp": _draw_red_kelp(mod),
        "starfish_cluster": _draw_starfish_cluster(mod),
        "brain_sponge": _draw_brain_sponge(mod),
        "glowing_sea_pen": _draw_glowing_sea_pen(mod),
    }
    items = {
        "raw_tuna": _draw_fish_item(mod, mod.rgba("#1d457a"), mod.rgba("#d2dfe8"), mod.rgba("#e6c235"), cooked=False),
        "cooked_tuna": _draw_fish_item(mod, mod.rgba("#1d457a"), mod.rgba("#d2dfe8"), mod.rgba("#e6c235"), cooked=True),
        "raw_pike": _draw_fish_item(mod, mod.rgba("#3a5934"), mod.rgba("#d5dcc4"), mod.rgba("#85472a"), mod.rgba("#b5c787"), cooked=False),
        "cooked_pike": _draw_fish_item(mod, mod.rgba("#3a5934"), mod.rgba("#d5dcc4"), mod.rgba("#85472a"), cooked=True),
        "bluefin_tuna_bucket": _draw_fish_bucket(mod, mod.rgba("#1d457a"), mod.rgba("#e6c235")),
        "emperor_angelfish_bucket": _draw_fish_bucket(mod, mod.rgba("#1848a8"), mod.rgba("#f5ce33")),
    }
    entities = {
        "bluefin_tuna": _draw_bluefin_tuna_skin(mod),
        "emperor_angelfish": _draw_angelfish_skin(mod),
        "northern_pike": _draw_northern_pike_skin(mod),
        "orca": _draw_orca_skin(mod),
        "ocean_sunfish": _draw_ocean_sunfish_skin(mod),
        "reef_octopus": _draw_reef_octopus_skin(mod),
        "field_mouse": _draw_field_mouse_skin(mod),
        "raccoon": _draw_raccoon_skin(mod),
    }
    return blocks, items, entities
