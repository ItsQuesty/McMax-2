"""
Generates src/main/resources/assets/mcmax2/textures/environment/weather_fx.png (512x256, 4x2 grid of 128x128 sprites)
and syncs it into pack/overrides/resourcepacks/McMax-Watershed-32.zip.

Sprite layout (4 columns x 2 rows, each 128x128 RGBA):
  Row 0 (0..3): Four distinct turbulent, softly lit volumetric cloud/vortex puffs (zero hard edges!)
  Row 1, Col 0 (4): Crisp feathered velocity-stretched rain sheet / streak bundle
  Row 1, Col 1 (5): Organic swirling snow & blizzard spindrift cluster
  Row 1, Col 2 (6): Churning earthy ground debris & haboob dust billow
  Row 1, Col 3 (7): Bright rain-splash ring / waterspout spray & hailstone burst
"""
import math
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import numpy as np
from PIL import Image

SIZE = 128
W, H = SIZE * 4, SIZE * 2


def hash2(ix, iy, seed):
    h = (ix * 374761393 + iy * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFFFF) / float(0x1000000)


def value_noise(x, y, freq, seed):
    fx = x * freq
    fy = y * freq
    ix = np.floor(fx).astype(np.int64)
    iy = np.floor(fy).astype(np.int64)
    tx = fx - ix
    ty = fy - iy
    ux = tx * tx * (3.0 - 2.0 * tx)
    uy = ty * ty * (3.0 - 2.0 * ty)

    def h_grid(gx, gy):
        h = (gx * 374761393 + gy * 668265263 + seed * 1442695041) & 0xFFFFFFFF
        h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
        return ((h ^ (h >> 16)) & 0xFFFFFF).astype(np.float64) / float(0x1000000)

    v00 = h_grid(ix, iy)
    v10 = h_grid(ix + 1, iy)
    v01 = h_grid(ix, iy + 1)
    v11 = h_grid(ix + 1, iy + 1)
    return (v00 * (1 - ux) + v10 * ux) * (1 - uy) + (v01 * (1 - ux) + v11 * ux) * uy


def fbm(x, y, seed, octaves=4):
    val = np.zeros_like(x)
    amp = 0.52
    freq = 3.2
    for o in range(octaves):
        val += amp * value_noise(x + 17.3 * o, y + 31.7 * o, freq, seed + o * 97)
        freq *= 2.08
        amp *= 0.50
    return val


def smoothstep(e0, e1, x):
    t = np.clip((x - e0) / max(1e-6, e1 - e0), 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def make_volumetric_puff(seed, swirl=0.35, gritty=False):
    lin = np.linspace(-1.0, 1.0, SIZE)
    xx, yy = np.meshgrid(lin, lin)
    rr = np.sqrt(xx * xx + yy * yy)
    ang = np.arctan2(yy, xx) + swirl * (1.0 - np.clip(rr, 0.0, 1.0)) * 2.2
    sx = rr * np.cos(ang)
    sy = rr * np.sin(ang)

    n_main = fbm(sx * 0.85, sy * 0.85, seed, octaves=4)
    n_fine = fbm(sx * 2.1, sy * 2.1, seed + 409, octaves=3)
    # Multi-lobed billowy cloud mask with guaranteed zero alpha on border
    edge = 1.0 - smoothstep(0.28, 0.96, rr + (n_main - 0.5) * 0.44)
    density = np.clip(edge * (0.62 + 0.58 * n_main + 0.20 * (n_fine - 0.5)), 0.0, 1.0)
    density *= (1.0 - smoothstep(0.84, 0.99, rr))

    # Directional volumetric self-shading (bright upper-left rim, brooding core/underside)
    light_n = fbm((sx - 0.14) * 0.85, (sy - 0.16) * 0.85, seed, octaves=3)
    shade = 0.54 + 0.36 * np.clip(0.55 - (light_n - n_main) * 1.8 - yy * 0.28 - xx * 0.14, 0.0, 1.0)
    if gritty:
        # Grittier dust-bowl texture with dark clumpy debris pockets
        speck = smoothstep(0.62, 0.88, value_noise(xx, yy, 14.0, seed + 881))
        shade = shade * (0.86 - 0.28 * speck) + 0.06 * n_fine
    shade = np.clip(shade, 0.25, 1.0)

    rgba = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
    rgba[..., 0] = np.clip(shade * 255, 0, 255).astype(np.uint8)
    rgba[..., 1] = np.clip(shade * 255, 0, 255).astype(np.uint8)
    rgba[..., 2] = np.clip(shade * (255 if not gritty else 245), 0, 255).astype(np.uint8)
    rgba[..., 3] = np.clip(np.power(density, 0.85) * 242, 0, 255).astype(np.uint8)
    return rgba


def make_rain_sheet():
    lin = np.linspace(0.0, 1.0, SIZE)
    xx, yy = np.meshgrid(lin, lin)
    # Multi-streak rain curtain: 9 crisp velocity-blurred raindrop streaks of varied length & brightness
    alpha = np.zeros((SIZE, SIZE), dtype=np.float64)
    bright = np.zeros((SIZE, SIZE), dtype=np.float64)
    rng = np.random.default_rng(202611)
    for _ in range(13):
        cx = rng.uniform(0.08, 0.92)
        cy = rng.uniform(0.18, 0.82)
        half_w = rng.uniform(0.011, 0.022)
        half_h = rng.uniform(0.16, 0.42)
        intensity = rng.uniform(0.55, 1.0)
        dx = np.abs(xx - cx) / half_w
        dy = np.abs(yy - cy) / half_h
        streak = np.exp(-dx * dx * 2.2) * np.clip(1.0 - dy * dy, 0.0, 1.0)
        # Slightly brighter leading (bottom) tip of falling raindrop
        tip = 0.72 + 0.35 * smoothstep(cy - half_h, cy + half_h, yy)
        alpha = np.maximum(alpha, streak * intensity)
        bright = np.maximum(bright, streak * tip)

    # Soft vertical edge fade so stacked rain sheets tile seamlessly without hard seams
    v_fade = smoothstep(0.0, 0.12, yy) * smoothstep(1.0, 0.88, yy)
    h_fade = smoothstep(0.0, 0.06, xx) * smoothstep(1.0, 0.94, xx)
    alpha *= v_fade * h_fade

    rgba = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
    rgba[..., 0] = np.clip((0.80 + 0.20 * bright) * 255, 0, 255).astype(np.uint8)
    rgba[..., 1] = np.clip((0.88 + 0.12 * bright) * 255, 0, 255).astype(np.uint8)
    rgba[..., 2] = np.clip((0.96 + 0.04 * bright) * 255, 0, 255).astype(np.uint8)
    rgba[..., 3] = np.clip(alpha * 235, 0, 255).astype(np.uint8)
    return rgba


def make_snow_cluster():
    lin = np.linspace(0.0, 1.0, SIZE)
    xx, yy = np.meshgrid(lin, lin)
    alpha = np.zeros((SIZE, SIZE), dtype=np.float64)
    rng = np.random.default_rng(90210)
    for _ in range(28):
        cx = rng.uniform(0.10, 0.90)
        cy = rng.uniform(0.10, 0.90)
        rad = rng.uniform(0.022, 0.055)
        dist = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / rad
        flake = np.exp(-dist * dist * 2.4) * rng.uniform(0.55, 1.0)
        alpha = np.maximum(alpha, flake)
    # Soft spindrift veil connecting flakes
    veil = fbm(xx * 2.4, yy * 2.4, 717, octaves=3) * 0.22
    radial = 1.0 - smoothstep(0.32, 0.49, np.sqrt((xx - 0.5) ** 2 + (yy - 0.5) ** 2))
    alpha = np.clip(alpha + veil * radial, 0.0, 1.0) * (1.0 - smoothstep(0.42, 0.50, np.sqrt((xx - 0.5) ** 2 + (yy - 0.5) ** 2)))

    rgba = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
    rgba[..., 0] = 246
    rgba[..., 1] = 250
    rgba[..., 2] = 255
    rgba[..., 3] = np.clip(alpha * 240, 0, 255).astype(np.uint8)
    return rgba


def make_splash_spray():
    lin = np.linspace(-1.0, 1.0, SIZE)
    xx, yy = np.meshgrid(lin, lin)
    rr = np.sqrt(xx * xx + yy * yy)
    ang = np.arctan2(yy, xx)
    rays = 0.55 + 0.45 * np.sin(ang * 9.0) * np.cos(ang * 5.0 + 0.7)
    n = fbm(xx * 2.5, yy * 2.5, 555, octaves=3)
    ring = np.exp(-((rr - 0.46) / 0.20) ** 2) * (0.55 + 0.45 * rays)
    core = np.exp(-(rr / 0.34) ** 2) * 0.75
    density = np.clip((ring + core) * (0.65 + 0.50 * n), 0.0, 1.0) * (1.0 - smoothstep(0.75, 0.98, rr))

    rgba = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
    rgba[..., 0] = 235
    rgba[..., 1] = 246
    rgba[..., 2] = 255
    rgba[..., 3] = np.clip(density * 235, 0, 255).astype(np.uint8)
    return rgba


def main():
    atlas = np.zeros((H, W, 4), dtype=np.uint8)
    sprites = [
        make_volumetric_puff(101, swirl=0.38, gritty=False),
        make_volumetric_puff(202, swirl=-0.32, gritty=False),
        make_volumetric_puff(303, swirl=0.45, gritty=False),
        make_volumetric_puff(404, swirl=-0.40, gritty=False),
        make_rain_sheet(),
        make_snow_cluster(),
        make_volumetric_puff(606, swirl=0.55, gritty=True),
        make_splash_spray(),
    ]
    for idx, sp in enumerate(sprites):
        col = idx % 4
        row = idx // 4
        atlas[row * SIZE:(row + 1) * SIZE, col * SIZE:(col + 1) * SIZE] = sp

    out = Path("src/main/resources/assets/mcmax2/textures/environment/weather_fx.png")
    out.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(atlas, "RGBA").save(out)
    print(f"Wrote {out} ({W}x{H})")

    # Sync into McMax-Watershed-32.zip
    pack = Path("pack/overrides/resourcepacks/McMax-Watershed-32.zip")
    with ZipFile(pack, "r") as z:
        files = {n: z.read(n) for n in z.namelist() if not n.endswith("/")}
    files["assets/mcmax2/textures/environment/weather_fx.png"] = out.read_bytes()
    with ZipFile(pack, "w") as z:
        for n, data in sorted(files.items()):
            z.writestr(ZipInfo(n, date_time=(2026, 11, 27, 0, 0, 0)), data, ZIP_DEFLATED)
    print("Synced weather_fx.png into McMax-Watershed-32.zip")


if __name__ == "__main__":
    main()
