#!/usr/bin/env python3
"""
Wave-6 Botanical & Culinary Watershed-32 texture generator (32x32 strict binary alpha 0/255):
- 6 ornamental wildflowers (wild_lavender, alpine_gentian, golden_goldenrod, desert_ocotillo,
  lady_slipper_orchid, glacier_lily)
- 4 edible/farmable forage plants (porcini_mushroom, wild_onion, wild_mint, fiddlehead_fern)
- 2 multi-stage berry shrubs x 4 stages (elderberry_bush_stage0..3, cranberry_bush_stage0..3)
- 16 food & drink item icons (elderberry, cranberry, porcini, wild_onion, wild_mint, fiddlehead,
  roasted_porcini, sauteed_fiddleheads, herb_flatbread, cranberry_glaze_fowl, elderberry_cordial,
  mint_herbal_tea, porcini_garlic_risotto, sailors_fish_pie, spiced_fig_pastry, woodland_harvest_platter)
Syncs all outputs into src/main/resources/assets/mcmax2/textures/ AND McMax-Watershed-32.zip.
"""
from __future__ import annotations

import importlib.util
import math
import random
import zipfile
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES_TEX = ROOT / "src" / "main" / "resources" / "assets" / "mcmax2" / "textures"
PACK_ZIP = ROOT / "pack" / "overrides" / "resourcepacks" / "McMax-Watershed-32.zip"


def load_base_art_module():
    spec = importlib.util.spec_from_file_location("flora_base", ROOT / "tools" / "generate-flora-fauna-art.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def enforce_binary_alpha(img: Image.Image) -> Image.Image:
    px = img.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            px[x, y] = (r, g, b, 255) if a >= 128 else (0, 0, 0, 0)
    return img


def generate_wave6(g):
    rgba, shade, new_img, px = g.rgba, g.shade, g.new_img, g.px
    twig, leaf_spray, floret = g.twig, g.leaf_spray, g.floret
    lerp_col, add_colored_outline, shaded_sphere = g.lerp_col, g.add_colored_outline, g.shaded_sphere

    def fill_ellipse(img, cx, cy, rx, ry, col_dark, col_mid, col_hi, rng, outline=None):
        for y in range(max(0, int(cy - ry - 1)), min(32, int(cy + ry + 2))):
            for x in range(max(0, int(cx - rx - 1)), min(32, int(cx + rx + 2))):
                nx = (x - cx) / max(0.5, rx)
                ny = (y - cy) / max(0.5, ry)
                d = nx * nx + ny * ny
                if d <= 1.0:
                    lit = (-nx * 0.45 - ny * 0.55) + (rng.random() - 0.5) * 0.25
                    if lit > 0.22:
                        c = col_hi
                    elif lit > -0.22:
                        c = col_mid
                    else:
                        c = col_dark
                    px(img, x, y, c)
        if outline is not None:
            add_colored_outline(img)

    def draw_bowl(img, cx, cy, rx, ry, rim_y, rng):
        wood_d, wood_m, wood_h = rgba("#472c18"), rgba("#6e4628"), rgba("#8f603a")
        for y in range(rim_y, min(31, int(cy + ry + 2))):
            for x in range(max(1, int(cx - rx - 1)), min(31, int(cx + rx + 2))):
                nx = (x - cx) / rx
                ny = (y - cy) / ry
                if nx * nx + ny * ny <= 1.0:
                    lit = -nx * 0.45 - ny * 0.2 + (rng.random() - 0.5) * 0.18
                    c = wood_h if lit > 0.25 else (wood_m if lit > -0.2 else wood_d)
                    if y == rim_y:
                        c = wood_h
                    px(img, x, y, c)
        # Inner dark broth rim
        for x in range(int(cx - rx + 2), int(cx + rx - 1)):
            px(img, x, rim_y + 1, rgba("#332012"))

    # ------------------------------------------------------------
    # A. 6 ORNAMENTAL WILDFLOWERS (32x32)
    # ------------------------------------------------------------
    def draw_wild_lavender():
        img = new_img(32, 32)
        rng = random.Random(601)
        gpal = [rgba("#3b5244"), rgba("#53705d"), rgba("#72917b"), rgba("#96b39d")]
        lav = (rgba("#4f2f78"), rgba("#7a4eb0"), rgba("#b086e0"))
        # Silvery-green tufted basal foliage
        for lx, ly in [(8, 25), (12, 23), (16, 24), (20, 23), (24, 25)]:
            twig(img, 16, 31, lx, ly, gpal[0], gpal[2], (lx - 16) * 0.14, rng, thick_base=True)
            leaf_spray(img, lx, ly, 2.6, 3.0, gpal, rng, fill=0.72)
        # Tall fragrant purple flower spikes
        for sx, top, b in [(7, 9, -2.0), (11, 5, -1.0), (16, 3, 0.2), (21, 6, 1.0), (25, 10, 2.0)]:
            twig(img, 16 + (sx - 16) * 0.3, 31, sx, top + 2, gpal[0], gpal[2], b, rng)
            for y in range(top, top + 11, 2):
                px(img, sx, y, lav[2] if y == top else lav[1])
                px(img, sx - 1, y + 1, lav[1])
                px(img, sx + 1, y + 1, lav[0])
                px(img, sx, y + 1, lav[2] if rng.random() < 0.45 else lav[1])
        return img

    def draw_alpine_gentian():
        img = new_img(32, 32)
        rng = random.Random(602)
        gpal = [rgba("#234729"), rgba("#346338"), rgba("#4b804b"), rgba("#6fa368")]
        blu = (rgba("#142f7a"), rgba("#1f53c4"), rgba("#4a8cff"))
        star = rgba("#d9ecff")
        for lx, ly in [(8, 26), (13, 25), (19, 25), (24, 26)]:
            twig(img, 16, 31, lx, ly, gpal[0], gpal[2], (lx - 16) * 0.15, rng, thick_base=True)
            leaf_spray(img, lx, ly, 3.0, 2.0, gpal, rng, fill=0.80)
        for fx, fy, b in [(9, 17, -1.6), (16, 13, 0.0), (23, 18, 1.6)]:
            twig(img, 16, 30, fx, fy + 3, gpal[0], gpal[2], b, rng)
            # Upright cobalt trumpet petals
            for dy in range(4):
                w = 2 if dy <= 1 else 1
                for dx in range(-w, w + 1):
                    px(img, fx + dx, fy + dy, blu[2] if dy == 0 else (blu[1] if dx <= 0 else blu[0]))
            px(img, fx, fy + 1, star)
        return img

    def draw_golden_goldenrod():
        img = new_img(32, 32)
        rng = random.Random(603)
        gpal = [rgba("#2c4a24"), rgba("#426932"), rgba("#5d8744"), rgba("#80a85d")]
        gold = (rgba("#9e6f14"), rgba("#d9a324"), rgba("#fae052"))
        for sx, top, b in [(9, 7, -2.5), (16, 4, 0.3), (23, 8, 2.5)]:
            twig(img, 16, 31, sx, top + 3, gpal[0], gpal[2], b, rng, thick_base=True)
            leaf_spray(img, (sx + 16) / 2, 22, 2.8, 3.8, gpal, rng, fill=0.72)
            # Arching feathery golden plumes
            side = -1 if sx < 16 else 1
            for k in range(6):
                cx = sx + side * (k * 0.55)
                cy = top + k * 1.3
                floret(img, cx, cy, 2.0 - k * 0.12, gold, rng)
        return img

    def draw_desert_ocotillo():
        img = new_img(32, 32)
        rng = random.Random(604)
        cane_d, cane_m, cane_l = rgba("#474a34"), rgba("#64694a"), rgba("#858a64")
        flame = (rgba("#9e1f18"), rgba("#db3b1f"), rgba("#ff7a2e"))
        wands = [(6, 6, -3.2), (11, 4, -1.4), (16, 3, 0.2), (21, 5, 1.5), (26, 8, 3.0)]
        for tx, ty, b in wands:
            twig(img, 16, 31, tx, ty + 3, cane_d, cane_m, b, rng, thick_base=True)
            # Small desert spines along wand
            for t in (0.35, 0.58, 0.78):
                mx = int(16 + (tx - 16) * t)
                my = int(31 + (ty + 3 - 31) * t)
                px(img, mx - 1, my, cane_l)
                px(img, mx + 1, my, cane_l)
            # Scarlet flame-tip blossoms
            for k in range(4):
                px(img, tx, ty + k, flame[2] if k == 0 else flame[1])
                px(img, tx - 1, ty + k + 1, flame[0])
                px(img, tx + 1, ty + k, flame[1] if k < 2 else flame[0])
        return img

    def draw_lady_slipper_orchid():
        img = new_img(32, 32)
        rng = random.Random(605)
        gpal = [rgba("#1d4022"), rgba("#2f5e32"), rgba("#497d47"), rgba("#6ea165")]
        pouch = (rgba("#992954"), rgba("#d14b7d"), rgba("#f593b6"))
        petal = (rgba("#6e3e1c"), rgba("#9c5d2c"), rgba("#c4864b"))
        for lx, ly in [(9, 25), (13, 22), (19, 22), (23, 25)]:
            twig(img, 16, 31, lx, ly, gpal[0], gpal[2], (lx - 16) * 0.16, rng, thick_base=True)
            leaf_spray(img, lx, ly, 3.2, 4.0, gpal, rng, fill=0.80)
        twig(img, 16, 30, 15, 10, gpal[0], gpal[2], -0.6, rng, thick_base=True)
        # Sweeping bronze lateral petals + iconic pink slipper pouch!
        twig(img, 15, 10, 9, 8, petal[0], petal[2], -1.0, rng)
        twig(img, 15, 10, 22, 8, petal[0], petal[2], 1.0, rng)
        twig(img, 15, 10, 15, 5, petal[1], petal[2], 0.0, rng)
        fill_ellipse(img, 15.5, 13.5, 3.2, 3.8, pouch[0], pouch[1], pouch[2], rng)
        px(img, 15, 11, rgba("#f7dc6f"))
        px(img, 16, 11, rgba("#f7dc6f"))
        return img

    def draw_glacier_lily():
        img = new_img(32, 32)
        rng = random.Random(606)
        gpal = [rgba("#284d31"), rgba("#3c6e45"), rgba("#588f5c"), rgba("#7cb37a")]
        yel = (rgba("#b58416"), rgba("#e8be28"), rgba("#fff06e"))
        for lx, ly in [(9, 24), (23, 24)]:
            twig(img, 16, 31, lx, ly, gpal[0], gpal[2], (lx - 16) * 0.25, rng, thick_base=True)
            leaf_spray(img, lx, ly, 3.4, 4.4, gpal, rng, fill=0.82)
        for sx, fy, side in [(13, 9, -1), (20, 12, 1)]:
            twig(img, 16, 31, sx, fy, gpal[0], gpal[2], side * 1.4, rng)
            # Nodding reflexed golden lily petals
            px(img, sx, fy, gpal[2])
            for dx, dy in [(-2, -1), (-1, 0), (0, 1), (1, 0), (2, -1), (-1, 2), (1, 2), (0, 3)]:
                px(img, sx + dx, fy + dy + 1, yel[2] if dy <= 0 else (yel[1] if dy < 2 else yel[0]))
            px(img, sx, fy + 4, rgba("#b54b1b"))
        return img

    # ------------------------------------------------------------
    # B. 4 EDIBLE FORAGE PLANTS (32x32)
    # ------------------------------------------------------------
    def draw_porcini_mushroom():
        img = new_img(32, 32)
        rng = random.Random(607)
        cap_d, cap_m, cap_h = rgba("#542d17"), rgba("#824824"), rgba("#ad693b")
        st_d, st_m, st_h = rgba("#9e8b70"), rgba("#d1bfa2"), rgba("#f0e4cd")
        moss = [rgba("#1e3b1b"), rgba("#2b4f26"), rgba("#447038"), rgba("#639150")]
        # Moss tuft at base
        leaf_spray(img, 16, 29, 7.0, 2.0, moss, rng, fill=0.72)
        # Main plump king porcini + side baby bolete
        for cx, by, rx, ry, sh in [(14, 29, 6.2, 4.0, 8), (23, 29, 3.4, 2.4, 5)]:
            # Swollen pale cream stipe
            fill_ellipse(img, cx, by - sh * 0.45, rx * 0.56, sh * 0.58, st_d, st_m, st_h, rng)
            # Rich chestnut-brown dome cap
            fill_ellipse(img, cx, by - sh - 1, rx, ry, cap_d, cap_m, cap_h, rng)
            # Pale sponge pores visible along underside rim
            for x in range(int(cx - rx + 2), int(cx + rx - 1)):
                px(img, x, int(by - sh + ry * 0.55), st_m)
        return img

    def draw_wild_onion():
        img = new_img(32, 32)
        rng = random.Random(608)
        gpal = [rgba("#234a26"), rgba("#386b38"), rgba("#538c4e"), rgba("#74ab68")]
        bloom = (rgba("#7a458c"), rgba("#ab6cc2"), rgba("#e0aef0"))
        # Slender hollow chive/onion shoots
        for lx, top, b in [(7, 13, -2.2), (11, 10, -1.0), (21, 11, 1.2), (25, 14, 2.2), (16, 15, 0.2)]:
            twig(img, 16, 31, lx, top, gpal[0], gpal[2], b, rng, thick_base=True)
        # Spherical lilac allium flower globes
        for fx, fy, rad in [(11, 11, 2.8), (17, 7, 3.4), (22, 13, 2.5)]:
            twig(img, 16, 30, fx, fy + 2, gpal[0], gpal[1], (fx - 16) * 0.1, rng)
            floret(img, fx, fy, rad, bloom, rng, rgba("#f7e3ff"))
        return img

    def draw_wild_mint():
        img = new_img(32, 32)
        rng = random.Random(609)
        gpal = [rgba("#1d4f38"), rgba("#2d7552"), rgba("#469c6f"), rgba("#72c494")]
        tip = (rgba("#9274b5"), rgba("#bfa3de"), rgba("#e5d4f7"))
        for sx, top, b in [(9, 13, -1.8), (16, 9, 0.2), (23, 14, 1.8)]:
            twig(img, 16, 31, sx, top + 2, gpal[0], gpal[1], b, rng, thick_base=True)
            for y in range(top + 4, 28, 4):
                leaf_spray(img, sx - 2, y, 2.5, 1.6, gpal, rng, fill=0.84)
                leaf_spray(img, sx + 2, y + 1, 2.5, 1.6, gpal, rng, fill=0.84)
            # Soft pale lilac mint flower spire
            for y in range(top, top + 4):
                px(img, sx, y, tip[2] if y == top else tip[1])
                px(img, sx - 1, y + 1, tip[0])
                px(img, sx + 1, y + 1, tip[1])
        return img

    def draw_fiddlehead_fern():
        img = new_img(32, 32)
        rng = random.Random(610)
        gpal = [rgba("#1c4521"), rgba("#2f6b30"), rgba("#4b9444"), rgba("#7bc265")]
        brn = rgba("#5c4427")
        # Three spiraling coiled crosier fiddlehead shoots!
        coils = [(9, 13, -1), (16, 8, 1), (23, 14, 1)]
        for cx, cy, side in coils:
            twig(img, 16, 31, cx, cy + 4, gpal[0], gpal[2], side * 1.4, rng, thick_base=True)
            # Draw crisp logarithmic spiral fiddlehead head
            for step in range(22):
                ang = step * 0.42
                r = max(0.4, 3.6 - step * 0.15)
                sx = cx + side * math.cos(ang) * r
                sy = cy + math.sin(ang) * r
                c = gpal[3] if step > 11 else (gpal[2] if step > 5 else gpal[1])
                px(img, sx, sy, c)
                if step % 5 == 0:
                    px(img, sx, sy + 1, brn)
        leaf_spray(img, 16, 28, 6.0, 2.5, gpal, rng, fill=0.72)
        return img

    # ------------------------------------------------------------
    # C. 2 MULTI-STAGE HARVESTABLE BERRY SHRUBS (stage0..3)
    # ------------------------------------------------------------
    def draw_berry_shrub(seed, leaf_pal, berry_pal, stage, woody_col, low_bog=False):
        img = new_img(32, 32)
        rng = random.Random(seed + stage * 31)
        height = [11, 18, 24, 26][stage] if not low_bog else [9, 14, 18, 20][stage]
        spread = [4, 7, 10, 11][stage]
        top_y = 31 - height
        # Woody stems
        for bx in (-spread // 2, 0, spread // 2):
            twig(img, 16, 31, 16 + bx, top_y + 4, woody_col[0], woody_col[1], bx * 0.15, rng, thick_base=True)
        # Lush multi-lobe shrub canopy
        blobs = [
            (16, top_y + height * 0.45, spread * 0.82, height * 0.42),
            (16 - spread * 0.45, top_y + height * 0.60, spread * 0.55, height * 0.34),
            (16 + spread * 0.45, top_y + height * 0.60, spread * 0.55, height * 0.34),
        ]
        if stage >= 2:
            blobs.append((16, top_y + 3, spread * 0.62, height * 0.30))
        for cx, cy, rx, ry in blobs:
            leaf_spray(img, cx, cy, rx, ry, leaf_pal, rng, fill=0.82)
        # Stage 2 = ripening berries; Stage 3 = abundant ripe clusters
        if stage >= 2:
            count = 7 if stage == 2 else 15
            for _ in range(count):
                bx = int(16 + (rng.random() - 0.5) * spread * 1.55)
                by = int(top_y + 2 + rng.random() * (height * 0.68))
                if 2 <= bx < 30 and 2 <= by < 30:
                    px(img, bx, by, berry_pal[2])
                    px(img, bx + 1, by, berry_pal[1])
                    px(img, bx, by + 1, berry_pal[1])
                    px(img, bx + 1, by + 1, berry_pal[0])
        return img

    elder_leaves = [rgba("#1d3d1f"), rgba("#2e5c2e"), rgba("#467d41"), rgba("#679e5d")]
    elder_berries = (rgba("#1f0f30"), rgba("#47206b"), rgba("#7c49ab"))
    cran_leaves = [rgba("#294726"), rgba("#426934"), rgba("#648540"), rgba("#8fa34e")]
    cran_berries = (rgba("#78111c"), rgba("#bf1f2c"), rgba("#f0545c"))
    woody = (rgba("#3d291a"), rgba("#61432c"))

    # ------------------------------------------------------------
    # D. 16 NEW 32x32 FOOD & DRINK ITEM ICONS
    # ------------------------------------------------------------
    def draw_elderberry_item():
        img = new_img(32, 32)
        rng = random.Random(701)
        twig(img, 16, 4, 16, 13, rgba("#473020"), rgba("#6e4c34"), 0.4, rng, thick_base=True)
        twig(img, 16, 11, 10, 17, rgba("#572438"), rgba("#7d3851"), -0.8, rng)
        twig(img, 16, 11, 22, 17, rgba("#572438"), rgba("#7d3851"), 0.8, rng)
        for bx, by in [(10, 18), (14, 16), (18, 16), (22, 18), (12, 22), (16, 21), (20, 22), (14, 26), (18, 26)]:
            shaded_sphere(img, bx, by, 2.8, rgba("#1e0d30"), rgba("#492170"), rgba("#8752ba"), rgba("#d5b8f5"), rng)
        add_colored_outline(img)
        return img

    def draw_cranberry_item():
        img = new_img(32, 32)
        rng = random.Random(702)
        gpal = [rgba("#193819"), rgba("#234723"), rgba("#3a6e34"), rgba("#5b964e")]
        leaf_spray(img, 12, 9, 4.5, 2.5, gpal, rng, fill=0.85)
        leaf_spray(img, 20, 9, 4.5, 2.5, gpal, rng, fill=0.85)
        for bx, by, r in [(11, 17, 4.2), (20, 16, 4.4), (16, 23, 4.6)]:
            shaded_sphere(img, bx, by, r, rgba("#6e0d17"), rgba("#ba1c2b"), rgba("#f25c68"), rgba("#ffbdc4"), rng)
        add_colored_outline(img)
        return img

    def draw_porcini_item(roasted=False):
        img = new_img(32, 32)
        rng = random.Random(703 if not roasted else 704)
        cap = (rgba("#42200e"), rgba("#6e391a"), rgba("#9c582b")) if not roasted else (rgba("#301508"), rgba("#592910"), rgba("#8a471f"))
        st = (rgba("#948064"), rgba("#ccb899"), rgba("#f0e3cc")) if not roasted else (rgba("#7a5a38"), rgba("#b08654"), rgba("#dbaf74"))
        fill_ellipse(img, 16, 22, 5.2, 6.6, st[0], st[1], st[2], rng)
        fill_ellipse(img, 16, 12, 10.5, 6.2, cap[0], cap[1], cap[2], rng)
        if roasted:
            # Golden seared herb-butter flecks
            for hx, hy in [(12, 10), (16, 9), (20, 11), (15, 13)]:
                px(img, hx, hy, rgba("#559e48"))
                px(img, hx + 1, hy, rgba("#f2d06b"))
        add_colored_outline(img)
        return img

    def draw_wild_onion_item():
        img = new_img(32, 32)
        rng = random.Random(705)
        gpal = [rgba("#255227"), rgba("#3d7a3c"), rgba("#63a658")]
        for lx, top in [(13, 4), (16, 3), (19, 5)]:
            twig(img, 16, 17, lx, top, gpal[0], gpal[2], (lx - 16) * 0.25, rng, thick_base=True)
        fill_ellipse(img, 16, 22, 6.4, 6.8, rgba("#7a3e6b"), rgba("#b3689f"), rgba("#e8b5db"), rng)
        # Fine white roots at bottom
        for rx in (14, 16, 18):
            px(img, rx, 29, rgba("#d9d0c1"))
            px(img, rx, 30, rgba("#b5aa98"))
        add_colored_outline(img)
        return img

    def draw_wild_mint_item():
        img = new_img(32, 32)
        rng = random.Random(706)
        gpal = [rgba("#194a33"), rgba("#297550"), rgba("#45a373"), rgba("#79d4a2")]
        twig(img, 11, 27, 21, 7, gpal[0], gpal[1], -1.2, rng, thick_base=True)
        for lx, ly, rx, ry in [(11, 20, 4.4, 3.0), (19, 21, 4.4, 3.0), (13, 13, 4.6, 3.0), (21, 14, 4.4, 3.0), (19, 7, 3.6, 2.8)]:
            fill_ellipse(img, lx, ly, rx, ry, gpal[0], gpal[2], gpal[3], rng)
        add_colored_outline(img)
        return img

    def draw_fiddlehead_item(cooked=False):
        img = new_img(32, 32)
        rng = random.Random(707 if not cooked else 708)
        gpal = [rgba("#1a451f"), rgba("#2e7030"), rgba("#4fa347"), rgba("#84d46e")] if not cooked else [rgba("#2b4a1a"), rgba("#4b7826"), rgba("#7aa638"), rgba("#b8cf5b")]
        twig(img, 11, 27, 17, 15, gpal[0], gpal[2], -1.5, rng, thick_base=True)
        twig(img, 12, 27, 18, 16, gpal[1], gpal[2], -1.5, rng)
        for step in range(34):
            ang = step * 0.34
            r = max(0.5, 6.2 - step * 0.17)
            sx = 17 + math.cos(ang) * r
            sy = 12 + math.sin(ang) * r
            c = gpal[3] if step > 18 else (gpal[2] if step > 8 else gpal[1])
            for ox, oy in ((0, 0), (1, 0), (0, 1)):
                px(img, sx + ox, sy + oy, c)
        if cooked:
            # Sizzling golden garlic butter gleam
            for gx, gy in [(15, 11), (19, 13), (14, 16), (20, 9)]:
                px(img, gx, gy, rgba("#fae078"))
        add_colored_outline(img)
        return img

    def draw_herb_flatbread():
        img = new_img(32, 32)
        rng = random.Random(709)
        fill_ellipse(img, 16, 17, 11.5, 7.6, rgba("#8c5824"), rgba("#c4863d"), rgba("#e8b668"), rng)
        # Golden blistered crust marks + green mint & onion flecks
        for bx, by in [(10, 15), (15, 13), (21, 16), (13, 20), (19, 20)]:
            px(img, bx, by, rgba("#6e3e14"))
            px(img, bx + 1, by, rgba("#6e3e14"))
        for hx, hy in [(11, 17), (16, 15), (18, 18), (22, 14), (14, 18)]:
            px(img, hx, hy, rgba("#3e8749"))
            px(img, hx + 1, hy + 1, rgba("#f0e6d2"))
        add_colored_outline(img)
        return img

    def draw_cranberry_glaze_fowl():
        img = new_img(32, 32)
        rng = random.Random(710)
        # Wooden serving trencher + glazed roast bird + ruby cranberry sauce + mint sprig
        fill_ellipse(img, 16, 20, 12.2, 6.8, rgba("#52341d"), rgba("#784e2c"), rgba("#96683f"), rng)
        fill_ellipse(img, 15, 16, 7.5, 5.2, rgba("#7a3714"), rgba("#b5571e"), rgba("#de833c"), rng)
        # Ruby cranberry glaze sheen & berries
        fill_ellipse(img, 15, 14, 4.8, 2.5, rgba("#80101e"), rgba("#c21b30"), rgba("#f04d60"), rng)
        for bx, by in [(22, 18), (24, 19), (21, 20), (8, 19)]:
            shaded_sphere(img, bx, by, 1.8, rgba("#6e0d17"), rgba("#ba1c2b"), rgba("#f25c68"), rgba("#ffbdc4"), rng)
        px(img, 10, 14, rgba("#3ea162")); px(img, 9, 13, rgba("#68cc89")); px(img, 11, 13, rgba("#2b7a48"))
        add_colored_outline(img)
        return img

    def draw_bottle_drink(seed, liquid_d, liquid_m, liquid_h, garnish_col):
        img = new_img(32, 32)
        rng = random.Random(seed)
        glass_d, glass_l = rgba("#89a6b5"), rgba("#d7edf7")
        cork_d, cork_l = rgba("#704c2c"), rgba("#a67648")
        # Cork + bottle neck
        for y in range(4, 8):
            for x in range(14, 18):
                px(img, x, y, cork_l if x < 16 else cork_d)
        for y in range(8, 13):
            px(img, 13, y, glass_l); px(img, 18, y, glass_d)
            for x in range(14, 18):
                px(img, x, y, rgba("#b8d4e0"))
        # Rounded potion/cordial body filled with luminous liquid
        fill_ellipse(img, 16, 21, 7.5, 7.8, liquid_d, liquid_m, liquid_h, rng)
        # Glass specular highlight arc
        for y in range(16, 24):
            px(img, 11, y, glass_l)
            if y < 21:
                px(img, 12, y, rgba("#eff9ff"))
        # Botanical sprig/berry tag on neck
        px(img, 19, 11, garnish_col); px(img, 20, 12, garnish_col); px(img, 18, 12, rgba("#538c4e"))
        add_colored_outline(img)
        return img

    def draw_porcini_risotto():
        img = new_img(32, 32)
        rng = random.Random(713)
        draw_bowl(img, 16, 19, 11.2, 8.2, 16, rng)
        # Creamy golden risotto mound
        fill_ellipse(img, 16, 15, 9.2, 4.4, rgba("#baa679"), rgba("#e0cf9f"), rgba("#f7edd0"), rng)
        # Roasted porcini slices & green garlic/onion herbs
        for mx, my in [(11, 14), (16, 13), (20, 15), (14, 16)]:
            fill_ellipse(img, mx, my, 2.2, 1.3, rgba("#4f2711"), rgba("#824520"), rgba("#b06838"), rng)
        for hx, hy in [(13, 13), (18, 13), (17, 16), (10, 16)]:
            px(img, hx, hy, rgba("#3c8544"))
        add_colored_outline(img)
        return img

    def draw_sailors_fish_pie():
        img = new_img(32, 32)
        rng = random.Random(714)
        # Deep nautical tin/ceramic crust rim + flaky golden lattice pie top + peeking fish tail!
        fill_ellipse(img, 16, 19, 11.2, 7.6, rgba("#6b4a26"), rgba("#a67437"), rgba("#d9a457"), rng)
        fill_ellipse(img, 16, 16, 9.6, 5.4, rgba("#9e692b"), rgba("#cf9140"), rgba("#f0bf6c"), rng)
        # Lattice score lines + leek green flecks
        for x in range(9, 24, 4):
            twig(img, x, 12, x + 2, 19, rgba("#7a4a18"), rgba("#8f5a20"), 0.0, rng)
        for hx, hy in [(12, 15), (16, 14), (20, 16), (14, 18)]:
            px(img, hx, hy, rgba("#488c4b"))
        # Crisp fish tail peeking playfully out of the crust (traditional Stargazy / Sailor's Fish Pie!)
        for dx, dy in [(0, 0), (1, -1), (2, -2), (1, -2), (2, -3), (3, -2), (3, -1)]:
            px(img, 19 + dx, 13 + dy, rgba("#7aa3bd") if dy > -2 else rgba("#b5d6eb"))
        add_colored_outline(img)
        return img

    def draw_spiced_fig_pastry():
        img = new_img(32, 32)
        rng = random.Random(715)
        # Flaky golden galette pastry with ruby-purple sliced figs & ginger glaze
        fill_ellipse(img, 16, 17, 10.6, 8.2, rgba("#8c5620"), rgba("#c48235"), rgba("#ebba6a"), rng)
        fill_ellipse(img, 16, 16, 7.4, 5.4, rgba("#4d173a"), rgba("#8a2858"), rgba("#d65178"), rng)
        # Crimson fig seeds & golden ginger drizzle
        for sx, sy in [(13, 15), (16, 14), (19, 16), (15, 18), (18, 18), (14, 16)]:
            px(img, sx, sy, rgba("#f7d58b"))
        add_colored_outline(img)
        return img

    def draw_woodland_harvest_platter():
        img = new_img(32, 32)
        rng = random.Random(716)
        draw_bowl(img, 16, 20, 12.0, 7.8, 17, rng)
        # Seared game roast + porcini + curled green fiddleheads + ruby cranberries!
        fill_ellipse(img, 13, 15, 5.6, 4.0, rgba("#5c2612"), rgba("#964120"), rgba("#c46539"), rng)
        fill_ellipse(img, 20, 14, 3.6, 2.8, rgba("#4a2410"), rgba("#7d421e"), rgba("#ad6738"), rng)
        for gx, gy in [(19, 17), (20, 16), (21, 16), (22, 17), (21, 18), (10, 17), (11, 18)]:
            px(img, gx, gy, rgba("#53a649"))
        for bx, by in [(16, 18), (18, 19), (23, 18), (9, 16)]:
            px(img, bx, by, rgba("#e63547"))
            px(img, bx + 1, by, rgba("#9c1524"))
        add_colored_outline(img)
        return img

    blocks = {
        "wild_lavender": draw_wild_lavender(),
        "alpine_gentian": draw_alpine_gentian(),
        "golden_goldenrod": draw_golden_goldenrod(),
        "desert_ocotillo": draw_desert_ocotillo(),
        "lady_slipper_orchid": draw_lady_slipper_orchid(),
        "glacier_lily": draw_glacier_lily(),
        "porcini_mushroom": draw_porcini_mushroom(),
        "wild_onion": draw_wild_onion(),
        "wild_mint": draw_wild_mint(),
        "fiddlehead_fern": draw_fiddlehead_fern(),
    }
    for stage in range(4):
        blocks[f"elderberry_bush_stage{stage}"] = draw_berry_shrub(620, elder_leaves, elder_berries, stage, woody, low_bog=False)
        blocks[f"cranberry_bush_stage{stage}"] = draw_berry_shrub(640, cran_leaves, cran_berries, stage, woody, low_bog=True)

    items = {
        "elderberry": draw_elderberry_item(),
        "cranberry": draw_cranberry_item(),
        "porcini": draw_porcini_item(roasted=False),
        "roasted_porcini": draw_porcini_item(roasted=True),
        "wild_onion": draw_wild_onion_item(),
        "wild_mint": draw_wild_mint_item(),
        "fiddlehead": draw_fiddlehead_item(cooked=False),
        "sauteed_fiddleheads": draw_fiddlehead_item(cooked=True),
        "herb_flatbread": draw_herb_flatbread(),
        "cranberry_glaze_fowl": draw_cranberry_glaze_fowl(),
        "elderberry_cordial": draw_bottle_drink(711, rgba("#2b0f47"), rgba("#5e2294"), rgba("#a35be0"), rgba("#7c49ab")),
        "mint_herbal_tea": draw_bottle_drink(712, rgba("#1e6146"), rgba("#399e6e"), rgba("#7ae0a8"), rgba("#b086e0")),
        "porcini_garlic_risotto": draw_porcini_risotto(),
        "sailors_fish_pie": draw_sailors_fish_pie(),
        "spiced_fig_pastry": draw_spiced_fig_pastry(),
        "woodland_harvest_platter": draw_woodland_harvest_platter(),
    }
    return blocks, items


def sync_pack_zip(written_entries: dict[str, bytes]):
    if not PACK_ZIP.exists():
        return
    existing = {}
    with zipfile.ZipFile(PACK_ZIP, "r") as zin:
        for info in zin.infolist():
            existing[info.filename] = zin.read(info.filename)
    existing.update(written_entries)
    with zipfile.ZipFile(PACK_ZIP, "w", compression=zipfile.ZIP_DEFLATED) as zout:
        for name, data in sorted(existing.items()):
            zout.writestr(name, data)


def main():
    g = load_base_art_module()
    blocks, items = generate_wave6(g)
    zip_entries: dict[str, bytes] = {}
    (RES_TEX / "block").mkdir(parents=True, exist_ok=True)
    (RES_TEX / "item").mkdir(parents=True, exist_ok=True)

    for name, img in blocks.items():
        img = enforce_binary_alpha(img)
        out = RES_TEX / "block" / f"{name}.png"
        img.save(out)
        zip_entries[f"assets/mcmax2/textures/block/{name}.png"] = out.read_bytes()

    for name, img in items.items():
        img = enforce_binary_alpha(img)
        out = RES_TEX / "item" / f"{name}.png"
        img.save(out)
        zip_entries[f"assets/mcmax2/textures/item/{name}.png"] = out.read_bytes()

    sync_pack_zip(zip_entries)
    print(f"Generated {len(blocks)} block textures and {len(items)} item textures and synced McMax-Watershed-32.zip.")


if __name__ == "__main__":
    main()
