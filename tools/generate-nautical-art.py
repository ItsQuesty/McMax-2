#!/usr/bin/env python3
"""
Generates crisp 32x32 Watershed-32 nautical textures (binary alpha 0/255 only)
for McMax 2 custom shipbuilding blocks and ocean navigation tools, and syncs
them into pack/overrides/resourcepacks/McMax-Watershed-32.zip.
"""
from __future__ import annotations

import math
import os
import zipfile
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES_TEX = ROOT / "src" / "main" / "resources" / "assets" / "mcmax2" / "textures"
PACK_ZIP = ROOT / "pack" / "overrides" / "resourcepacks" / "McMax-Watershed-32.zip"


def clamp(v: float, lo: int = 0, hi: int = 255) -> int:
    return max(lo, min(hi, int(round(v))))


def noise2(x: int, y: int, seed: int) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def make_canvas_sail() -> Image.Image:
    """Warm cream-linen maritime sailcloth with stitched horizontal panels & hemp seams."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    px = img.load()
    for y in range(32):
        for x in range(32):
            # Subtle woven linen grain (warp & weft)
            weave = ((x + y) % 2) * 5 - 2
            n = (noise2(x, y, 11) - 0.5) * 10
            # Horizontal sailcloth panel seams at y=8, 16, 24 + subtle vertical hem at borders
            seam = (y in (8, 16, 24)) or (x in (0, 31))
            stitch = (y in (7, 9, 15, 17, 23, 25)) and (x % 3 == 1)
            # Soft cloth billowing shade top-to-bottom across each panel
            panel_y = (y % 8) / 7.0
            billow = math.sin(panel_y * math.pi) * 8.0
            r = 236 + weave + n + billow
            g = 224 + weave + n + billow * 0.9
            b = 198 + weave + n + billow * 0.7
            if seam:
                r -= 36
                g -= 38
                b -= 42
            elif stitch:
                r -= 20
                g -= 22
                b -= 26
            # Corner rope grommets (eyelets) for authentic maritime rigging
            for gx, gy in ((3, 3), (28, 3), (3, 28), (28, 28)):
                d = math.hypot(x - gx, y - gy)
                if 1.1 <= d <= 2.3:
                    r, g, b = 158, 128, 72  # brass grommet ring
                elif d < 1.1:
                    r, g, b = 82, 68, 48    # rope eyelet shadow
            px[x, y] = (clamp(r), clamp(g), clamp(b), 255)
    return img


def make_ship_helm_wood() -> Image.Image:
    """Polished weathered oak & brass trim for the Ship's Helm binnacle & pedestal."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    px = img.load()
    for y in range(32):
        for x in range(32):
            grain = math.sin(y * 0.55 + noise2(x // 2, y, 21) * 2.2) * 9.0
            n = (noise2(x, y, 23) - 0.5) * 12.0
            plank_seam = (x in (0, 15, 16, 31))
            brass_band = y in (2, 3, 28, 29)
            r = 126 + grain + n
            g = 86 + grain * 0.75 + n * 0.8
            b = 50 + grain * 0.5 + n * 0.6
            if plank_seam:
                r -= 28; g -= 22; b -= 16
            if brass_band:
                shine = math.sin((x / 31.0) * math.pi) * 26.0
                r = 186 + shine + n * 0.4
                g = 150 + shine * 0.8 + n * 0.4
                b = 68 + shine * 0.3
                if x % 6 == 3 and y in (2, 28):
                    r -= 45; g -= 40; b -= 20  # brass rivet
            px[x, y] = (clamp(r), clamp(g), clamp(b), 255)
    return img


def make_ship_helm_wheel() -> Image.Image:
    """Crisp 32x32 binary-alpha cutout of an 8-spoke oak & brass ship's steering wheel."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    cx, cy = 15.5, 15.5
    for y in range(32):
        for x in range(32):
            dx, dy = x - cx, y - cy
            r_dist = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            # 8 evenly spaced spokes (every 45 deg)
            nearest_spoke = round(ang / (math.pi / 4.0)) * (math.pi / 4.0)
            ang_diff = abs(ang - nearest_spoke)
            perp_dist = r_dist * math.sin(ang_diff)

            in_hub = r_dist <= 3.7
            in_rim = 9.2 <= r_dist <= 12.2
            in_spoke = (3.4 <= r_dist <= 15.1) and (perp_dist <= 1.15)
            in_grip = (12.2 < r_dist <= 15.3) and (perp_dist <= 1.35)

            if not (in_hub or in_rim or in_spoke or in_grip):
                continue

            n = (noise2(x, y, 31) - 0.5) * 14.0
            # Light from upper-left
            lit = (-dx * 0.45 - dy * 0.55) * 1.4
            if r_dist <= 2.1:
                # Brass center hub cap
                r, g, b = 212 + lit + n * 0.4, 174 + lit * 0.8, 76 + lit * 0.3
            elif in_hub or (10.3 <= r_dist <= 11.1):
                # Brass inlay ring on wheel rim & hub collar
                r, g, b = 198 + lit * 0.8 + n * 0.4, 160 + lit * 0.7, 68 + lit * 0.3
            elif in_rim:
                # Dark varnished mahogany wheel rim
                r, g, b = 122 + lit + n, 76 + lit * 0.7 + n * 0.7, 42 + lit * 0.4 + n * 0.4
            elif in_grip:
                # Turned oak handle grips
                r, g, b = 156 + lit + n, 108 + lit * 0.7 + n * 0.7, 62 + lit * 0.4
            else:
                # Oak spokes
                r, g, b = 138 + lit + n, 92 + lit * 0.7 + n * 0.7, 50 + lit * 0.4
            px[x, y] = (clamp(r), clamp(g), clamp(b), 255)
    return img


def make_ship_anchor() -> Image.Image:
    """Forged weathered dark marine iron with rivets & subtle salt patina."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    px = img.load()
    for y in range(32):
        for x in range(32):
            n = (noise2(x, y, 41) - 0.5) * 18.0
            hammer = math.sin(x * 0.8) * math.cos(y * 0.8) * 5.0
            edge = (x in (0, 31)) or (y in (0, 31))
            bevel = (x in (1, 30)) or (y in (1, 30))
            r = 68 + n + hammer
            g = 73 + n + hammer
            b = 80 + n + hammer
            if edge:
                r -= 20; g -= 20; b -= 20
            elif bevel:
                r += 14; g += 16; b += 18
            # Forged corner rivets
            for rx, ry in ((4, 4), (27, 4), (4, 27), (27, 27), (15, 15)):
                if math.hypot(x - rx, y - ry) <= 1.6:
                    r += 24; g += 26; b += 28
            px[x, y] = (clamp(r), clamp(g), clamp(b), 255)
    return img


def make_mariners_sextant() -> Image.Image:
    """Crisp 32x32 binary-alpha brass Mariner's Sextant item icon."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    # Pivot near upper-left (10, 8), graduated arc sweeps down-right
    piv_x, piv_y = 10.0, 8.0
    for y in range(32):
        for x in range(32):
            dx, dy = x - piv_x, y - piv_y
            dist = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)  # radians, 0=right, pi/2=down

            # 72-degree brass graduated arc limb (from 12 deg to 84 deg)
            a_deg = math.degrees(ang)
            in_arc = (15.5 <= dist <= 19.6) and (10.0 <= a_deg <= 86.0)
            # Left & right frame struts from pivot to arc ends
            in_strut_a = (1.5 <= dist <= 19.2) and abs(a_deg - 15.0) <= 6.5 and (dist * math.sin(math.radians(abs(a_deg - 15.0))) <= 1.25)
            in_strut_b = (1.5 <= dist <= 19.2) and abs(a_deg - 80.0) <= 6.5 and (dist * math.sin(math.radians(abs(a_deg - 80.0))) <= 1.25)
            # Sweeping index arm (at ~50 deg)
            in_arm = (1.0 <= dist <= 20.8) and (abs(a_deg - 50.0) <= 12.0) and (dist * math.sin(math.radians(abs(a_deg - 50.0))) <= 1.1)
            # Pivot mirror housing
            in_pivot = dist <= 3.1
            # Sighting telescope tube across upper frame (horizontal-ish bar near y=13..16, x=3..18)
            in_scope = (4 <= x <= 17) and (13 <= y <= 16)
            # Horizon glass (turquoise glint near x=18..21, y=13..16)
            in_glass = (18 <= x <= 21) and (13 <= y <= 16)
            # Handle grip under arc
            in_handle = (5 <= x <= 9) and (16 <= y <= 23)

            if not (in_arc or in_strut_a or in_strut_b or in_arm or in_pivot or in_scope or in_glass or in_handle):
                continue

            lit = (16 - x) * 0.8 + (14 - y) * 0.9
            n = (noise2(x, y, 51) - 0.5) * 10.0
            if in_glass:
                r, g, b = 72 + lit, 206 + lit * 0.8, 224 + lit * 0.5
            elif in_handle:
                # Rosewood grip
                r, g, b = 116 + lit * 0.7 + n, 58 + lit * 0.4, 38 + lit * 0.3
            elif in_scope:
                # Dark bronze/blued spyglass barrel with brass rings
                if x in (4, 5, 16, 17):
                    r, g, b = 220 + lit, 180 + lit * 0.8, 72 + lit * 0.3
                else:
                    r, g, b = 78 + lit * 0.6, 86 + lit * 0.6, 98 + lit * 0.7
            elif in_pivot:
                if dist <= 1.6:
                    r, g, b = 128 + lit, 232 + lit * 0.5, 245  # index mirror glint
                else:
                    r, g, b = 228 + lit, 188 + lit * 0.8, 78
            elif in_arc:
                # Graduated degree tick marks on outer arc edge
                tick = (dist >= 17.8) and (int(round(a_deg)) % 9 < 3)
                if tick:
                    r, g, b = 128, 96, 36
                else:
                    r, g, b = 222 + lit + n, 182 + lit * 0.8 + n, 76 + lit * 0.3
            elif in_arm:
                r, g, b = 238 + lit * 0.8, 202 + lit * 0.7, 94 + lit * 0.3
            else:
                r, g, b = 196 + lit + n, 154 + lit * 0.8 + n, 60 + lit * 0.3
            px[x, y] = (clamp(r), clamp(g), clamp(b), 255)
    return img


def make_wayfinder_compass() -> Image.Image:
    """Crisp 32x32 binary-alpha ornate brass & aquamarine Wayfinder Compass icon."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    cx, cy = 15.5, 16.5
    for y in range(32):
        for x in range(32):
            dx, dy = x - cx, y - cy
            r_dist = math.hypot(dx, dy)
            # Top brass suspension ring (around y=2..6, x=13..18)
            ring_d = math.hypot(x - 15.5, y - 4.0)
            in_ring = (1.6 <= ring_d <= 3.1) and (y <= 6)
            in_bezel = 10.6 <= r_dist <= 13.4
            in_dial = r_dist < 10.6

            if not (in_ring or in_bezel or in_dial):
                continue

            lit = (-dx * 0.6 - dy * 0.7) * 1.4
            n = (noise2(x, y, 61) - 0.5) * 8.0

            if in_ring or in_bezel:
                # Polished nautical brass casing with cardinal notches
                cardinal = (abs(dx) <= 1.2 or abs(dy) <= 1.2) and (r_dist >= 11.4)
                r = 216 + lit + n
                g = 176 + lit * 0.8 + n
                b = 70 + lit * 0.3
                if cardinal:
                    r += 26; g += 24; b += 18
                if r_dist >= 12.6:
                    r -= 48; g -= 42; b -= 22  # crisp dark gold outline
                px[x, y] = (clamp(r), clamp(g), clamp(b), 255)
            else:
                # Deep ocean-navy dial face
                r, g, b = 18 + n * 0.4, 38 + n * 0.5, 68 + n * 0.6
                # Subtle brass compass rose crosshair
                if (abs(dx) <= 0.75 or abs(dy) <= 0.75) and r_dist >= 2.2:
                    r, g, b = 84, 114, 140
                elif abs(abs(dx) - abs(dy)) <= 0.85 and 2.5 <= r_dist <= 8.0:
                    r, g, b = 52, 84, 114
                # Glowing aquamarine & crimson compass needle tilted NE (wayfinder bearing!)
                # Rotate coordinates by -35 deg so needle points toward upper-right landfall
                ang = math.radians(35.0)
                nx = dx * math.cos(ang) - dy * math.sin(ang)
                ny = dx * math.sin(ang) + dy * math.cos(ang)
                # Diamond needle: |nx| / 2.2 + |ny| / 9.2 <= 1.0
                if (abs(nx) / 2.2 + abs(ny) / 9.2) <= 1.0:
                    if ny < 0:
                        # Wayfinder glowing aquamarine tip (north / landfall pointer)
                        r, g, b = 74, 242, 228
                        if nx < 0:
                            r, g, b = 148, 255, 248
                    else:
                        # Counterweight ruby-red tail
                        r, g, b = 198, 56, 56
                        if nx > 0:
                            r, g, b = 148, 36, 36
                # Brass center pin
                if r_dist <= 1.6:
                    r, g, b = 236, 202, 92
                px[x, y] = (clamp(r), clamp(g), clamp(b), 255)
    return img


def verify_binary_alpha(img: Image.Image, label: str) -> None:
    assert img.size == (32, 32), f"{label}: expected 32x32, got {img.size}"
    px = img.load()
    opaque = 0
    for y in range(32):
        for x in range(32):
            a = px[x, y][3]
            assert a in (0, 255), f"{label}: semi-transparent pixel ({x},{y}) alpha={a}"
            if a == 255:
                opaque += 1
    assert opaque >= 25, f"{label}: too sparse ({opaque} opaque px)"


def main() -> None:
    assets = {
        "block/canvas_sail.png": make_canvas_sail(),
        "block/ship_helm.png": make_ship_helm_wood(),
        "block/ship_helm_wheel.png": make_ship_helm_wheel(),
        "block/ship_anchor.png": make_ship_anchor(),
        "item/mariners_sextant.png": make_mariners_sextant(),
        "item/wayfinder_compass.png": make_wayfinder_compass(),
    }
    for rel, img in assets.items():
        verify_binary_alpha(img, rel)
        target = RES_TEX / rel
        target.parent.mkdir(parents=True, exist_ok=True)
        img.save(target, format="PNG")
        print(f"Wrote {target.relative_to(ROOT)}")

    # Sync into McMax-Watershed-32.zip if present (preserving all existing entries)
    if PACK_ZIP.exists():
        tmp_zip = PACK_ZIP.with_suffix(".zip.tmp")
        new_zip_paths = {f"assets/mcmax2/textures/{rel}": (RES_TEX / rel).read_bytes() for rel in assets}
        with zipfile.ZipFile(PACK_ZIP, "r") as zin, zipfile.ZipFile(tmp_zip, "w", zipfile.ZIP_DEFLATED) as zout:
            for item in zin.infolist():
                if item.filename not in new_zip_paths:
                    zout.writestr(item, zin.read(item.filename))
            for zpath, data in new_zip_paths.items():
                zout.writestr(zpath, data)
        os.replace(tmp_zip, PACK_ZIP)
        print(f"Synced {len(new_zip_paths)} nautical textures into {PACK_ZIP.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
