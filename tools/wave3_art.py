"""Wave-3 Watershed-32 botanical textures (32x32), wildlife home blocks (bird nest, beaver lodge, burrow),
32x32 painterly food & prey-feed icons (15 items), and exact-UV entity skins for 11 new wildlife species."""
import math
import random


def generate_wave3(g):
    """Returns (block_art, item_art, entity_art) dicts using shared Watershed-32 primitives from module `g`."""
    rgba, shade, new_img, px = g.rgba, g.shade, g.new_img, g.px
    twig, leaf_dab, leaf_spray, floret = g.twig, g.leaf_dab, g.leaf_spray, g.floret
    lerp_col, add_colored_outline, shaded_sphere = g.lerp_col, g.add_colored_outline, g.shaded_sphere
    draw_leaf_32, paint_box, stem = g.draw_leaf_32, g.paint_box, g.stem

    # ------------------------------------------------------------
    # A. 10 NEW WATERSHED-32 REGIONAL PLANTS + 3 WILDLIFE HOME TEXTURES
    # ------------------------------------------------------------
    def draw_red_heliconia():
        """Hanging crimson-and-gold tropical lobster-claw flower bract with broad jungle leaves."""
        img = new_img(32, 32)
        rng = random.Random(501)
        gpal = [rgba("#1e3d21"), rgba("#2f5c30"), rgba("#467a42"), rgba("#669959")]
        crim_d, crim_m, gold = rgba("#781c1e"), rgba("#b5312c"), rgba("#d9a236")
        for lx, top, b in [(7, 9, -2.5), (25, 10, 2.5), (11, 14, -1.5), (21, 14, 1.5)]:
            twig(img, 16, 31, lx, top, gpal[0], gpal[2], b, rng, thick_base=True)
            leaf_spray(img, lx, top + 4, 3.4, 5.2, gpal, rng, fill=0.78)
        twig(img, 16, 31, 16, 4, gpal[0], gpal[1], 0.2, rng, thick_base=True)
        # Alternating scarlet-and-gold lobster-claw bracts!
        for i, y in enumerate(range(6, 21, 3)):
            side = -1 if i % 2 == 0 else 1
            for s in range(1, 6):
                cx = 16 + side * s
                cy = y - s * 0.45
                px(img, cx, cy, gold if s >= 4 else crim_m)
                px(img, cx, cy + 1, crim_d if s < 4 else crim_m)
        return img

    def draw_cloud_orchid():
        """Delicate misty lavender-white rainforest orchid arching above glossy dark foliage."""
        img = new_img(32, 32)
        rng = random.Random(502)
        gpal = [rgba("#1e3d26"), rgba("#305938"), rgba("#49754f"), rgba("#68946b")]
        pet = (rgba("#8a6ba3"), rgba("#ba9bd4"), rgba("#e8dff2"))
        lip = rgba("#c99838")
        for lx, ly in [(9, 25), (13, 23), (19, 24), (23, 26)]:
            twig(img, 16, 31, lx, ly, gpal[0], gpal[2], (lx - 16) * 0.16, rng, thick_base=True)
            leaf_spray(img, lx, ly, 3.0, 2.0, gpal, rng, fill=0.78)
        twig(img, 16, 30, 12, 8, gpal[0], gpal[2], -3.0, rng)
        twig(img, 16, 30, 21, 11, gpal[0], gpal[2], 2.5, rng)
        for fx, fy in [(11, 9), (14, 14), (21, 11), (18, 16)]:
            floret(img, fx, fy, 2.5, pet, rng, lip)
        return img

    def draw_wild_taro():
        """Lush tropical elephant-ear heart leaves with pale forked veins."""
        img = new_img(32, 32)
        rng = random.Random(503)
        gpal = [rgba("#1d3b21"), rgba("#2e5932"), rgba("#447845"), rgba("#6b9e63")]
        vein = rgba("#92ba82")
        for lx, ly, rx, ry in [(10, 14, 5.4, 6.2), (22, 15, 5.2, 6.0), (16, 9, 5.0, 5.6)]:
            twig(img, 16, 31, lx, ly + 3, gpal[0], gpal[1], (lx - 16) * 0.15, rng, thick_base=True)
            leaf_spray(img, lx, ly, rx, ry, gpal, rng, fill=0.86)
            twig(img, lx, ly + 4, lx, ly - 3, gpal[3], vein, 0, rng)
            twig(img, lx, ly, lx - 3, ly - 2, gpal[2], vein, 0, rng)
            twig(img, lx, ly, lx + 3, ly - 2, gpal[2], vein, 0, rng)
        return img

    def draw_arctic_willow():
        """Low tundra prostrate willow shrub with fuzzy silvery-white catkins."""
        img = new_img(32, 32)
        rng = random.Random(504)
        bark_d, bark_m = rgba("#473528"), rgba("#694f3c")
        gpal = [rgba("#3b4f41"), rgba("#536b58"), rgba("#728c75"), rgba("#9bb39b")]
        cat = [rgba("#c4ccc7"), rgba("#e8edea")]
        for x1, y1, b in [(7, 22, -1.5), (12, 19, -0.8), (20, 20, 0.8), (25, 23, 1.5)]:
            twig(img, 16, 31, x1, y1, bark_d, bark_m, b, rng, thick_base=True)
            leaf_spray(img, x1, y1 + 1, 3.8, 2.8, gpal, rng, fill=0.70)
        leaf_spray(img, 16, 24, 5.5, 3.4, gpal, rng, fill=0.70)
        for cx, cy in [(8, 20), (13, 17), (18, 19), (23, 21), (15, 22)]:
            px(img, cx, cy, cat[1]); px(img, cx, cy + 1, cat[0]); px(img, cx + 1, cy, cat[0])
        return img

    def draw_sea_oats():
        """Graceful wind-bent golden-tan coastal dune sea oats with nodding seed plumes."""
        img = new_img(32, 32)
        rng = random.Random(505)
        gpal = [rgba("#4f5c38"), rgba("#6e7d4c"), rgba("#919c63"), rgba("#b5b87c")]
        oat = (rgba("#8f7440"), rgba("#ba9b59"), rgba("#dec483"))
        for sx, top, b in [(6, 10, -3.5), (12, 5, -2.0), (18, 6, 1.8), (25, 11, 3.5), (15, 12, 0.2)]:
            twig(img, 16 + (sx - 16) * 0.25, 31, sx, top, gpal[0], gpal[2], b, rng)
            for k in range(5):
                px_x = sx + (-1 if sx < 16 else 1) * (k * 0.5)
                px_y = top + k * 1.4
                px(img, px_x, px_y, oat[2] if k % 2 == 0 else oat[1])
                px(img, px_x + 1, px_y + 1, oat[0])
        return img

    def draw_blooming_yucca():
        """Sculptural spiky desert yucca base crowned by a tall creamy-ivory bell flower spire."""
        img = new_img(32, 32)
        rng = random.Random(506)
        ypal = [rgba("#344f38"), rgba("#4a6e4b"), rgba("#668c61"), rgba("#87ab7e")]
        bell = (rgba("#b5ae93"), rgba("#ded9bf"), rgba("#f5f2e1"))
        # Spiky basal rosette
        for bx, by in [(5, 22), (8, 18), (11, 17), (21, 17), (24, 18), (27, 22), (9, 25), (23, 25)]:
            twig(img, 16, 31, bx, by, ypal[0], ypal[2], (bx - 16) * 0.1, rng, thick_base=True)
        # Tall central flower stalk with drooping ivory bells
        twig(img, 16, 30, 16, 3, ypal[0], ypal[1], 0.0, rng, thick_base=True)
        for y in range(4, 18, 2):
            span = 1 if y < 7 else (2 if y < 14 else 3)
            for ox in range(-span, span + 1):
                if abs(ox) == span and rng.random() < 0.25:
                    continue
                px(img, 16 + ox, y, bell[2] if ox <= 0 else bell[1])
                px(img, 16 + ox, y + 1, bell[1] if abs(ox) < span else bell[0])
        return img

    def draw_foxglove():
        """Tall woodland-edge spire of nodding rose-purple speckled tubular bells."""
        img = new_img(32, 32)
        rng = random.Random(507)
        gpal = [rgba("#274725"), rgba("#3c6634"), rgba("#568248"), rgba("#75a162")]
        bell = (rgba("#6e2954"), rgba("#a3467d"), rgba("#d47eb0"))
        for lx, ly in [(8, 25), (12, 23), (20, 23), (24, 25)]:
            twig(img, 16, 31, lx, ly, gpal[0], gpal[2], (lx - 16) * 0.12, rng, thick_base=True)
            leaf_spray(img, lx, ly, 3.0, 2.2, gpal, rng, fill=0.75)
        for sx, top, b in [(11, 8, -1.0), (16, 3, 0.3), (21, 10, 1.0)]:
            twig(img, 16, 31, sx, top, gpal[0], gpal[1], b, rng)
            for y in range(top + 1, 21, 2):
                px(img, sx - 1, y, bell[2]); px(img, sx, y, bell[1]); px(img, sx + 1, y, bell[0])
                px(img, sx - 1, y + 1, bell[1]); px(img, sx + 1, y + 1, bell[0])
        return img

    def draw_wild_garlic():
        """Woodland ramsons with glossy green leaves and airy white star-umbel blooms."""
        img = new_img(32, 32)
        rng = random.Random(508)
        gpal = [rgba("#234726"), rgba("#376938"), rgba("#50874c"), rgba("#70a667")]
        white = (rgba("#b8bfb8"), rgba("#dde3dd"), rgba("#f5faf5"))
        for lx, ly in [(7, 19), (12, 16), (20, 16), (25, 19)]:
            twig(img, 16, 31, lx, ly, gpal[0], gpal[2], (lx - 16) * 0.2, rng, thick_base=True)
            leaf_spray(img, lx, ly + 2, 2.8, 4.2, gpal, rng, fill=0.78)
        for fx, fy in [(10, 11), (16, 7), (22, 12)]:
            twig(img, 16, 30, fx, fy + 2, gpal[0], gpal[1], (fx - 16) * 0.1, rng)
            floret(img, fx, fy, 2.4, white, rng, rgba("#c7cf9b"))
        return img

    def draw_water_lotus_pad():
        """Top-down 32x32 notched Watershed-32 emerald lotus lily pad with radial veins."""
        img = new_img(32, 32)
        rng = random.Random(509)
        gpal = [rgba("#1e4223"), rgba("#2f6132"), rgba("#467d44"), rgba("#679e5e")]
        for y in range(2, 30):
            for x in range(2, 30):
                dx, dy = (x - 16.0) / 13.0, (y - 16.0) / 13.0
                r = math.hypot(dx, dy)
                ang = math.atan2(dy, dx)
                # Classic lily-pad V notch on right side
                if r <= 0.96 and not (-0.34 < ang < 0.34 and r > 0.2):
                    vein = abs(math.sin(ang * 6.0)) < 0.12 and r > 0.25
                    c = gpal[3] if vein else (gpal[0] if r > 0.84 else (gpal[2] if dx + dy < 0 else gpal[1]))
                    px(img, x, y, shade(c, 0.94 + rng.random() * 0.12))
        return img

    def draw_water_lotus_flower():
        """32x32 delicate rose-pink & ivory lotus blossom rising above the floating pad."""
        img = new_img(32, 32)
        rng = random.Random(510)
        p_d, p_m, p_h = rgba("#9c4465"), rgba("#cf7092"), rgba("#f2bfd0")
        gold = rgba("#deb53c")
        # Outer & inner layered lotus petals sitting cleanly at bottom (y 19..31)
        for ang_deg, r_len in [(-58, 9), (-32, 11), (-10, 12), (10, 12), (32, 11), (58, 9)]:
            rad = math.radians(ang_deg)
            tx = 16 + math.sin(rad) * r_len
            ty = 30 - math.cos(rad) * r_len
            draw_leaf_32(img, 16, 30, tx, ty, 2.6, p_d, p_m, p_h, rng)
        floret(img, 16, 25, 2.4, (rgba("#a37b1d"), gold, rgba("#f7df7c")), rng)
        return img

    # 3 Wildlife Home Block Textures (32x32)
    def draw_bird_nest_tex():
        img = new_img(32, 32)
        rng = random.Random(520)
        pal = [rgba("#3b2818"), rgba("#573d24"), rgba("#755433"), rgba("#947047"), rgba("#4a6335")]
        for y in range(32):
            for x in range(32):
                weave = (x * 3 + y * 5) % 11
                c = pal[4] if (weave == 0 and rng.random() < 0.4) else pal[(x // 3 + y // 2) % 4]
                px(img, x, y, shade(c, 0.90 + rng.random() * 0.20))
        return img

    def draw_beaver_lodge_tex():
        img = new_img(32, 32)
        rng = random.Random(521)
        bark = [rgba("#332215"), rgba("#4d3420"), rgba("#6b492c"), rgba("#85603e")]
        mud = rgba("#3d3126")
        for y in range(32):
            for x in range(32):
                log_band = ((x + (y // 4) * 3) % 7 == 0) or (y % 4 == 0)
                c = mud if log_band else bark[(y // 4 + x // 8) % 4]
                px(img, x, y, shade(c, 0.90 + rng.random() * 0.20))
        return img

    def draw_animal_burrow_tex():
        img = new_img(32, 32)
        rng = random.Random(522)
        soil = [rgba("#473422"), rgba("#634931"), rgba("#806143"), rgba("#3b542f")]
        hole = rgba("#1a130e")
        for y in range(32):
            for x in range(32):
                d = math.hypot((x - 16.0) / 8.5, (y - 16.0) / 8.5)
                if d < 0.85:
                    c = hole
                elif d < 1.05:
                    c = shade(soil[0], 0.85)
                else:
                    c = soil[3] if (d > 1.35 and rng.random() < 0.25) else soil[(x + y) % 3]
                px(img, x, y, shade(c, 0.92 + rng.random() * 0.16))
        return img

    # ------------------------------------------------------------
    # B. 15 NEW 32x32 WATERSHED-32 FOOD & PREY-FEED ICONS
    # ------------------------------------------------------------
    def draw_forage_fodder():
        """32x32 tied golden sheaf of wild oats, prairie sage & berries — universal herbivore feed bundle!"""
        img = new_img(32, 32)
        rng = random.Random(530)
        straw_d, straw_m, straw_h = rgba("#7d6229"), rgba("#bd9a48"), rgba("#e8cb76")
        sage_d, sage_m, sage_h = rgba("#3b593c"), rgba("#5c8258"), rgba("#8bb082")
        twine_d, twine_m, twine_h = rgba("#63371c"), rgba("#96562e"), rgba("#c47e4d")
        # Diagonal sheaf stalks from bottom-left (6,26) to top-right (26,6)
        for off in range(-5, 6):
            for t_i in range(42):
                t = t_i / 41.0
                splay = abs(t - 0.5) * 1.9 + 0.45
                cx = 7 + t * 18 + off * splay * 0.65
                cy = 25 - t * 18 + off * splay * 0.65
                is_sage = (off % 3 == 0)
                c = (sage_h if t > 0.7 else (sage_m if off < 0 else sage_d)) if is_sage else (
                    straw_h if t > 0.68 else (straw_m if off < 1 else straw_d)
                )
                px(img, cx, cy, shade(c, 0.94 + rng.random() * 0.12))
        # Tied twine band around middle
        for s in range(-6, 7):
            cx, cy = 16 + s * 0.72, 16 + s * 0.72
            px(img, cx, cy, twine_h if s < 0 else twine_m)
            px(img, cx + 1, cy - 1, twine_d)
            px(img, cx - 1, cy + 1, twine_m)
        # Jewel wild berries tucked into the knot!
        shaded_sphere(img, 14.5, 14.5, 2.2, rgba("#181e45"), rgba("#323d82"), rgba("#6273c4"), rgba("#b8c6ff"), rng)
        shaded_sphere(img, 18.0, 16.5, 2.1, rgba("#8f430c"), rgba("#d47d1e"), rgba("#f2b644"), rgba("#fff0a6"), rng)
        return add_colored_outline(img, 0.36)

    def draw_wild_egg():
        """32x32 speckled pale-olive/cream wild bird egg with glossy highlight."""
        img = new_img(32, 32)
        rng = random.Random(531)
        d, m, h, sp = rgba("#96947c"), rgba("#d1cfba"), rgba("#edece0"), rgba("#ffffff")
        for y in range(5, 28):
            for x in range(8, 25):
                t = (y - 5) / 22.0
                rx = 7.4 * (0.68 + 0.36 * math.sin(t * math.pi * 0.88))
                dx = (x - 16.0) / max(1.0, rx)
                dy = (y - 16.8) / 10.6
                d2 = dx * dx + dy * dy
                if d2 <= 1.0:
                    nz = math.sqrt(max(0.0, 1.0 - d2))
                    ndotl = max(0.0, -dx * 0.45 - dy * 0.50 + nz * 0.72)
                    sdx, sdy = dx + 0.32, dy + 0.34
                    sv = math.exp(-(sdx * sdx + sdy * sdy) * 8.5)
                    c = lerp_col(h, sp, (sv - 0.55) / 0.45) if sv > 0.55 else (
                        lerp_col(m, h, (ndotl - 0.55) / 0.45) if ndotl > 0.55 else lerp_col(d, m, ndotl / 0.55)
                    )
                    px(img, x, y, shade(c, 0.96 + rng.random() * 0.08))
        # Natural brown speckles!
        for sx, sy in [(13, 12), (18, 13), (15, 17), (19, 19), (12, 20), (17, 23), (14, 22)]:
            px(img, sx, sy, rgba("#6e563b")); px(img, sx + 1, sy, rgba("#8a7052"))
        return add_colored_outline(img, 0.38)

    def draw_fried_egg():
        """32x32 crispy-edged fried wild egg with glossy golden yolk & herb flecks."""
        img = new_img(32, 32)
        rng = random.Random(532)
        wd, wm, wh = rgba("#b8ad95"), rgba("#ebe6d8"), rgba("#ffffff")
        for y in range(6, 27):
            for x in range(5, 28):
                ang = math.atan2(y - 16.5, x - 16.0)
                rad = 9.5 + math.sin(ang * 3.0) * 1.4 + math.cos(ang * 5.0) * 0.8
                dist = math.hypot(x - 16.0, (y - 16.5) * 1.12)
                if dist <= rad:
                    c = wd if dist > rad - 1.5 else (wh if y < 16 else wm)
                    px(img, x, y, shade(c, 0.96 + rng.random() * 0.08))
        shaded_sphere(img, 16.0, 15.5, 4.8, rgba("#b86b0d"), rgba("#eb9d1e"), rgba("#f7c845"), rgba("#fff5b8"), rng)
        for hx, hy in [(11, 14), (21, 17), (14, 21)]:
            px(img, hx, hy, rgba("#3b6634"))
        return add_colored_outline(img, 0.38)

    def draw_taro_item(roasted=False):
        """32x32 starchy banded taro tuber (raw purple-brown skin or sliced golden roasted)."""
        img = new_img(32, 32)
        rng = random.Random(533 if not roasted else 534)
        if roasted:
            d, m, h, sp = rgba("#5e361a"), rgba("#9c5f2d"), rgba("#d49b57"), rgba("#f2d49b")
        else:
            d, m, h, sp = rgba("#3d2a29"), rgba("#6b4f4a"), rgba("#967972"), rgba("#c4ada6")
        shaded_sphere(img, 15.5, 17.5, 8.2, d, m, h, sp, rng)
        shaded_sphere(img, 17.5, 11.5, 5.2, d, m, h, sp, rng)
        # Characteristic taro root rings
        for ry in (13, 17, 21):
            for rx in range(9, 23):
                p = img.getpixel((rx, ry))
                if p[3] > 0:
                    px(img, rx, ry, shade(p, 0.78))
        if not roasted:
            draw_leaf_32(img, 17, 8, 22, 3, 2.4, rgba("#234726"), rgba("#3c6e3b"), rgba("#6ba162"), rng)
        return add_colored_outline(img, 0.35)

    def draw_wild_garlic_item():
        """32x32 pearly braided wild garlic bulb with green sprout & papery ribs."""
        img = new_img(32, 32)
        rng = random.Random(535)
        draw_leaf_32(img, 16, 12, 11, 4, 2.2, rgba("#234726"), rgba("#3c6e3b"), rgba("#72ab65"), rng)
        draw_leaf_32(img, 16, 12, 21, 5, 2.2, rgba("#234726"), rgba("#3c6e3b"), rgba("#72ab65"), rng)
        d, m, h, sp = rgba("#9e948c"), rgba("#dcd5cf"), rgba("#f2edea"), rgba("#ffffff")
        for cx, cy, r in [(12.5, 20.5, 5.2), (19.5, 20.5, 5.2), (16.0, 20.0, 6.0), (16.0, 14.5, 3.6)]:
            shaded_sphere(img, cx, cy, r, d, m, h, sp, rng)
        return add_colored_outline(img, 0.38)

    # ------------------------------------------------------------
    # C. 11 NEW EXACT-UV ENTITY SKINS
    # ------------------------------------------------------------
    def draw_jaguar_skin():
        img = new_img(64, 64)
        gold, dark, cream, spot, eye = "#c78b32", "#8f5d1a", "#ebd8b5", "#241a12", "#c9b334"
        paint_box(img, 0, 0, 8, 7, 15, gold, cream, cream, gold, gold, 601, 0.10)
        # Signature jaguar black-ringed rosettes (with central spot!)
        for rx, ry in [(17, 3), (20, 7), (17, 11), (3, 17), (8, 18), (12, 17), (26, 17), (31, 18), (35, 17)]:
            px(img, rx, ry, rgba(spot)); px(img, rx + 2, ry, rgba(spot))
            px(img, rx, ry + 2, rgba(spot)); px(img, rx + 2, ry + 2, rgba(spot))
            px(img, rx + 1, ry + 1, rgba(dark))
        paint_box(img, 0, 24, 6, 5, 6, gold, cream, gold, gold, gold, 602)
        px(img, 7, 31, rgba(eye)); px(img, 6, 31, rgba(spot))
        px(img, 10, 31, rgba(eye)); px(img, 11, 31, rgba(spot))
        paint_box(img, 26, 24, 4, 3, 3, cream, cream, cream, gold, cream, 603)
        px(img, 30, 27, rgba(spot)); px(img, 31, 27, rgba(spot))
        paint_box(img, 42, 24, 2, 2, 1, spot, gold, cream, spot, spot, 604)
        paint_box(img, 48, 0, 3, 9, 3, gold, spot, gold, gold, gold, 605)
        for sx, sy in [(49, 5), (52, 7), (56, 6)]: px(img, sx, sy, rgba(spot))
        paint_box(img, 0, 38, 2, 2, 6, gold, cream, gold, gold, gold, 606)
        paint_box(img, 18, 38, 2, 2, 6, gold, cream, gold, spot, gold, 607)
        for x in range(18, 34, 3): px(img, x, 44, rgba(spot)); px(img, x, 45, rgba(spot))
        return img

    def draw_capybara_skin():
        img = new_img(64, 64)
        fur, dark, light = "#7d593c", "#543a25", "#a37c58"
        paint_box(img, 0, 0, 8, 7, 13, fur, dark, fur, fur, fur, 611, 0.14)
        paint_box(img, 0, 22, 6, 6, 8, fur, dark, dark, fur, light, 612, 0.12)
        # Chill half-closed eyes & dark blocky snout
        px(img, 7, 31, rgba("#17120e")); px(img, 14, 31, rgba("#17120e"))
        px(img, 9, 31, rgba("#17120e")); px(img, 12, 31, rgba("#17120e"))
        paint_box(img, 30, 22, 1, 2, 1, dark, dark, dark, dark, dark, 613)
        paint_box(img, 44, 0, 2, 5, 2, dark, "#261b12", dark, dark, dark, 614)
        return img

    def draw_caribou_skin():
        img = new_img(64, 64)
        coat, mane, rump, antler, hoof = "#6e5c4d", "#dbd4c8", "#e8e3da", "#d9ccb4", "#241d18"
        paint_box(img, 0, 0, 9, 9, 17, coat, mane, mane, rump, coat, 621, 0.12)
        # Bright creamy neck ruff
        paint_box(img, 0, 27, 5, 8, 5, mane, mane, mane, coat, mane, 622)
        paint_box(img, 22, 27, 5, 5, 7, coat, mane, coat, coat, coat, 623)
        px(img, 29, 35, rgba("#171412")); px(img, 33, 35, rgba("#171412"))
        paint_box(img, 48, 27, 3, 3, 3, "#4d4036", mane, "#362c25", coat, coat, 624)
        paint_box(img, 48, 34, 2, 3, 1, coat, coat, mane, "#4a3d33", coat, 625)
        paint_box(img, 52, 0, 2, 11, 2, coat, hoof, coat, coat, coat, 626)
        for y in range(11, 13):
            for x in range(52, 60): px(img, x, y, rgba(hoof))
        paint_box(img, 52, 15, 3, 4, 2, coat, rump, rump, coat, rump, 627)
        for y in range(42, 56):
            for x in range(0, 16): px(img, x, y, rgba(antler))
        return img

    def draw_harbor_seal_skin():
        img = new_img(64, 32)
        grey, belly, spot = "#7b858a", "#bdc4c7", "#363d40"
        paint_box(img, 0, 0, 7, 6, 12, grey, belly, grey, grey, grey, 631, 0.12)
        for sx, sy in [(14, 3), (17, 7), (4, 14), (8, 15), (22, 14), (27, 15)]:
            px(img, sx, sy, rgba(spot)); px(img, sx + 1, sy, rgba(spot))
        paint_box(img, 0, 19, 5, 5, 5, grey, belly, grey, grey, grey, 632)
        px(img, 6, 25, rgba("#121414")); px(img, 8, 25, rgba("#121414"))
        paint_box(img, 22, 19, 3, 2, 2, belly, belly, belly, grey, belly, 633)
        px(img, 25, 21, rgba("#1f2224"))
        paint_box(img, 40, 0, 4, 1, 3, spot, spot, spot, spot, spot, 634)
        paint_box(img, 40, 6, 5, 4, 6, grey, belly, grey, grey, grey, 635)
        paint_box(img, 40, 18, 3, 1, 5, spot, spot, spot, spot, spot, 636)
        return img

    def draw_seagull_skin():
        img = new_img(64, 32)
        white, slate, black, bill = "#eef1f2", "#758591", "#24282b", "#e3a829"
        paint_box(img, 0, 0, 5, 4, 9, slate, white, white, white, white, 641, 0.06)
        paint_box(img, 30, 0, 4, 4, 4, white, white, white, white, white, 642, 0.04)
        px(img, 34, 5, rgba("#141414")); px(img, 37, 5, rgba("#141414"))
        paint_box(img, 48, 0, 2, 1, 3, bill, bill, "#c43929", bill, bill, 643)
        paint_box(img, 0, 15, 8, 1, 4, slate, white, slate, slate, slate, 644)
        paint_box(img, 26, 15, 8, 1, 3, black, white, black, black, black, 645)  # crisp black gull wingtips!
        paint_box(img, 0, 22, 5, 1, 5, white, white, white, black, white, 646)
        paint_box(img, 22, 22, 1, 4, 1, bill, bill, bill, bill, bill, 647)
        return img

    def draw_reef_shark_skin():
        img = new_img(64, 64)
        top, side, belly, dark, gill = "#475761", "#6b7d87", "#dce3e6", "#293338", "#354147"
        paint_box(img, 0, 0, 8, 7, 16, top, belly, top, top, side, 651, 0.08)
        # Sharp countershading white belly strip along lower flanks + gill slits
        for x in range(0, 48):
            for y in range(21, 23): px(img, x, y, rgba(belly))
        for gx in (12, 14, 26, 28):
            for gy in (18, 19, 20): px(img, gx, gy, rgba(gill))
        paint_box(img, 0, 24, 7, 5, 7, top, belly, top, top, side, 652)
        px(img, 6, 32, rgba("#121414")); px(img, 14, 32, rgba("#121414"))
        # Articulated lower jaw with pale inner teeth rim
        paint_box(img, 30, 24, 5, 2, 6, "#8a484c", belly, belly, side, belly, 653)
        for tx in range(36, 41, 2): px(img, tx, 30, rgba("#f2efe6"))
        paint_box(img, 50, 0, 1, 6, 5, top, top, dark, top, top, 654)
        paint_box(img, 0, 38, 7, 1, 4, top, belly, dark, top, dark, 655)
        paint_box(img, 24, 38, 5, 5, 8, top, belly, top, top, side, 656)
        paint_box(img, 0, 46, 1, 9, 6, top, top, dark, dark, top, 657)
        return img

    def draw_rattlesnake_skin():
        img = new_img(64, 32)
        sand, diamond, belly, rattle = "#a3875d", "#4d3822", "#d9cba9", "#c2b086"
        paint_box(img, 0, 0, 4, 2, 4, sand, belly, sand, sand, sand, 661)
        px(img, 4, 4, rgba("#d49b24")); px(img, 7, 4, rgba("#d49b24"))
        paint_box(img, 0, 8, 3, 2, 7, sand, belly, sand, sand, sand, 662)
        paint_box(img, 22, 8, 3, 2, 7, sand, belly, sand, sand, sand, 663)
        paint_box(img, 0, 19, 2, 2, 7, sand, belly, sand, sand, sand, 664)
        # Signature diamondback markings along top faces
        for dx, dy in [(8, 9), (8, 12), (30, 9), (30, 12), (7, 20), (7, 23)]:
            px(img, dx, dy, rgba(diamond)); px(img, dx + 1, dy, rgba(diamond))
            px(img, dx, dy + 1, rgba(diamond))
        # Segmented pale keratin tail rattle!
        paint_box(img, 20, 19, 2, 2, 5, rattle, rattle, rattle, rattle, rattle, 665)
        for y in range(20, 26, 2):
            for x in range(20, 34): px(img, x, y, rgba("#7a6b4e"))
        return img

    def draw_pronghorn_skin():
        img = new_img(64, 64)
        tan, white, dark, horn = "#b86d3b", "#f2eee6", "#2b211a", "#1f1c1a"
        paint_box(img, 0, 0, 7, 7, 15, tan, white, white, white, tan, 671, 0.08)
        # White lower flank bands + dazzling white rump patch
        for x in range(0, 44):
            for y in range(20, 22): px(img, x, y, rgba(white))
        paint_box(img, 0, 24, 4, 7, 4, tan, white, white, tan, tan, 672)
        paint_box(img, 18, 24, 5, 4, 6, tan, white, dark, tan, white, 673)
        px(img, 24, 31, rgba("#141210")); px(img, 28, 31, rgba("#141210"))
        paint_box(img, 42, 24, 3, 3, 3, dark, white, dark, tan, dark, 674)
        paint_box(img, 42, 31, 2, 3, 1, tan, tan, white, dark, tan, 675)
        paint_box(img, 46, 0, 2, 11, 2, tan, dark, white, tan, tan, 676)
        paint_box(img, 46, 15, 3, 3, 2, white, white, white, white, white, 677)
        for y in range(38, 46):
            for x in range(0, 8): px(img, x, y, rgba(horn))
        return img

    def draw_river_beaver_skin():
        img = new_img(64, 32)
        fur, dark, tail_c, tooth = "#5e3a22", "#3b2314", "#362b26", "#e3a544"
        paint_box(img, 0, 0, 7, 6, 11, fur, dark, fur, fur, fur, 681, 0.14)
        paint_box(img, 0, 18, 5, 5, 5, fur, dark, fur, fur, fur, 682, 0.10)
        px(img, 5, 24, rgba("#120f0d")); px(img, 9, 24, rgba("#120f0d"))
        px(img, 7, 25, rgba("#1f1612"))
        paint_box(img, 22, 18, 2, 2, 1, tooth, tooth, tooth, tooth, tooth, 683)
        # Scaly cross-hatched flat paddle tail!
        paint_box(img, 38, 0, 5, 1, 8, tail_c, tail_c, tail_c, tail_c, tail_c, 684)
        for y in range(0, 9):
            for x in range(46, 56):
                if (x + y) % 2 == 0: px(img, x, y, rgba("#241d19"))
        paint_box(img, 38, 11, 2, 3, 2, dark, "#1f1713", dark, dark, dark, 685)
        return img

    def draw_great_horned_owl_skin():
        img = new_img(64, 32)
        mottled, belly, disc, tuft, eye = "#5e4733", "#c9b89d", "#a6855d", "#33251a", "#e8b422"
        paint_box(img, 0, 0, 6, 6, 8, mottled, belly, belly, mottled, mottled, 691, 0.16)
        # Barred owl chest feathers (front 8..13, 8..13)
        for y in range(8, 14, 2):
            for x in range(8, 14): px(img, x, y, rgba("#473526"))
        paint_box(img, 30, 0, 6, 5, 5, mottled, belly, disc, mottled, mottled, 692, 0.12)
        # Big luminous yellow owl eyes + curved dark beak!
        px(img, 36, 6, rgba(eye)); px(img, 37, 6, rgba("#12100e"))
        px(img, 39, 6, rgba("#12100e")); px(img, 40, 6, rgba(eye))
        px(img, 38, 7, rgba("#241e19")); px(img, 38, 8, rgba("#241e19"))
        paint_box(img, 54, 0, 2, 3, 1, tuft, tuft, tuft, tuft, tuft, 693)
        paint_box(img, 0, 16, 8, 1, 6, mottled, belly, mottled, tuft, mottled, 694, 0.15)
        paint_box(img, 30, 16, 8, 1, 5, tuft, belly, tuft, tuft, tuft, 695, 0.14)
        paint_box(img, 0, 24, 5, 1, 5, mottled, belly, mottled, tuft, mottled, 696)
        paint_box(img, 22, 24, 1, 4, 1, "#c99f3c", "#c99f3c", "#c99f3c", "#c99f3c", "#c99f3c", 697)
        return img

    def draw_wild_boar_skin():
        img = new_img(64, 64)
        bristle, dark, snout, tusk = "#4d3426", "#2e1e16", "#6e4e3d", "#ebe4cf"
        paint_box(img, 0, 0, 9, 8, 14, bristle, dark, bristle, bristle, bristle, 701, 0.16)
        paint_box(img, 0, 23, 3, 2, 10, dark, dark, dark, dark, dark, 702)
        paint_box(img, 28, 23, 7, 6, 6, bristle, dark, bristle, bristle, bristle, 703, 0.14)
        px(img, 35, 31, rgba("#14100d")); px(img, 39, 31, rgba("#14100d"))
        paint_box(img, 0, 37, 4, 3, 3, snout, dark, "#825d4c", bristle, snout, 704)
        px(img, 4, 41, rgba("#241812")); px(img, 5, 41, rgba("#241812"))
        paint_box(img, 16, 37, 1, 3, 1, tusk, tusk, tusk, tusk, tusk, 705)
        paint_box(img, 22, 37, 2, 2, 1, dark, dark, snout, dark, dark, 706)
        paint_box(img, 48, 0, 3, 6, 3, dark, "#1c1410", dark, dark, dark, 707)
        paint_box(img, 48, 11, 1, 4, 1, dark, dark, dark, dark, dark, 708)
        return img

    block_art = {
        "red_heliconia": draw_red_heliconia(),
        "cloud_orchid": draw_cloud_orchid(),
        "wild_taro": draw_wild_taro(),
        "arctic_willow": draw_arctic_willow(),
        "sea_oats": draw_sea_oats(),
        "blooming_yucca": draw_blooming_yucca(),
        "foxglove": draw_foxglove(),
        "wild_garlic": draw_wild_garlic(),
        "water_lotus_pad": draw_water_lotus_pad(),
        "water_lotus_flower": draw_water_lotus_flower(),
        "bird_nest": draw_bird_nest_tex(),
        "beaver_lodge": draw_beaver_lodge_tex(),
        "animal_burrow": draw_animal_burrow_tex(),
    }
    for stage in range(4):
        block_art[f"crowberry_bush_stage{stage}"] = g.draw_berry_bush(
            stage, ("#1f3326", "#2f4a36", "#446348", "#618061"), ("#14111f", "#271f3b", "#504270"), seed=360
        )

    item_art = {
        "crowberry": g.draw_berry_cluster_item(("#14111f", "#2b2242", "#584880", "#a698c9"), ("#1f3326", "#33523a", "#587d5c"), 406),
        "taro_root": draw_taro_item(roasted=False),
        "roasted_taro": draw_taro_item(roasted=True),
        "wild_garlic": draw_wild_garlic_item(),
        "forage_fodder": draw_forage_fodder(),
        "wild_egg": draw_wild_egg(),
        "fried_wild_egg": draw_fried_egg(),
        "raw_caribou": g.draw_meat_cut(("#6e1a21", "#a62b35", "#d95d68"), ("#bfaba0", "#e3d3c8", "#f7efe8"), cooked=False, seed=457),
        "cooked_caribou": g.draw_meat_cut(("#401a0e", "#70331c", "#a35534"), ("#875b39", "#b88961", "#deb68c"), cooked=True, seed=458),
        "raw_boar_meat": g.draw_meat_cut(("#7d2b2b", "#ba4a4a", "#e68580"), ("#d4bfb2", "#f0e2d8", "#faf5f0"), cooked=False, seed=459),
        "cooked_boar_meat": g.draw_meat_cut(("#522612", "#8c4723", "#bd6f3e"), ("#9c6b3d", "#cc9864", "#ebd0a4"), cooked=True, seed=461),
        "raw_pronghorn": g.draw_meat_cut(("#751e26", "#ad333e", "#db6973"), ("#bfa595", "#e0cbbd", "#f5eae1"), cooked=False, seed=462),
        "cooked_pronghorn": g.draw_meat_cut(("#4a1f12", "#7d3a22", "#b05e3d"), ("#8a5d3b", "#ba8d65", "#dec097"), cooked=True, seed=463),
        "truffle_boar_roast": g.draw_bowl_food(("#452112", "#733a20", "#a35c39"), ["#8c4723", "#6e4d31", "#f2edea", "#db9a26", "#4f8548", "#ba8b4c"], 484),
        "hunter_feast": g.draw_bowl_food(("#3d1b0e", "#6b321a", "#9c5130"), ["#70331c", "#d49b57", "#6e4d31", "#f2edea", "#5bb570", "#eb9d1e"], 485),
    }

    entity_art = {
        "jaguar": draw_jaguar_skin(),
        "capybara": draw_capybara_skin(),
        "caribou": draw_caribou_skin(),
        "harbor_seal": draw_harbor_seal_skin(),
        "seagull": draw_seagull_skin(),
        "reef_shark": draw_reef_shark_skin(),
        "rattlesnake": draw_rattlesnake_skin(),
        "pronghorn": draw_pronghorn_skin(),
        "river_beaver": draw_river_beaver_skin(),
        "great_horned_owl": draw_great_horned_owl_skin(),
        "wild_boar": draw_wild_boar_skin(),
    }
    return block_art, item_art, entity_art
