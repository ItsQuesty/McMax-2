#!/usr/bin/env python3
"""
Wave 6 Wildlife Exact-UV Watershed-32 Entity Skin Generator (12 new bespoke species):
plains_bison, moose, red_squirrel, blue_heron, arctic_fox, wolverine,
roadrunner, coyote, jungle_tapir, toucan, emperor_penguin, shore_crab.
Writes crisp hard-cutout PNGs to src/main/resources/assets/mcmax2/textures/entity/
and syncs them into pack/overrides/resourcepacks/McMax-Watershed-32.zip.
"""
from __future__ import annotations

import importlib.util
import random
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ENTITY_DIR = ROOT / "src" / "main" / "resources" / "assets" / "mcmax2" / "textures" / "entity"
PACK_ZIP = ROOT / "pack" / "overrides" / "resourcepacks" / "McMax-Watershed-32.zip"


def load_base():
    spec = importlib.util.spec_from_file_location("flora_base", ROOT / "tools" / "generate-flora-fauna-art.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def box(img, u, v, w, h, d, col, mod, top=None, bottom=None, front=None, back=None, speckle=0.07, seed=1):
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
                mod.px(img, x, y, mod.shade(fc, 1.0 + (rng.random() - 0.5) * 2.0 * speckle))


def rect(img, x0, y0, w, h, col, mod):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            mod.px(img, x, y, col)


def generate_skins(m):
    rgba = m.rgba
    skins = {}

    # 1. Plains Bison (64x64)
    img = m.new_img(64, 64)
    bison_brown, shag_dark, horn_c, hoof = rgba("#593a24"), rgba("#2e1d12"), rgba("#2a292b"), rgba("#1b1715")
    box(img, 0, 0, 11, 10, 18, bison_brown, m, top=rgba("#69462d"), bottom=rgba("#3b2516"), seed=601)
    box(img, 0, 28, 12, 6, 9, shag_dark, m, top=rgba("#3d2718"), seed=602)
    box(img, 34, 28, 8, 8, 7, shag_dark, m, front=rgba("#362216"), seed=603)
    # Eyes & broad dark nose on head front (u=34+7=41, v=28+7=35, w=8, h=8)
    m.px(img, 42, 37, rgba("#120c08")); m.px(img, 47, 37, rgba("#120c08"))
    rect(img, 43, 40, 4, 2, rgba("#1f1612"), m)
    box(img, 0, 44, 5, 4, 4, rgba("#21140c"), m, seed=604)
    box(img, 20, 44, 2, 3, 2, horn_c, m, top=rgba("#4f4c4a"), seed=605)
    box(img, 46, 0, 4, 9, 4, rgba("#3b2517"), m, bottom=hoof, seed=606)
    rect(img, 46, 11, 16, 2, hoof, m)
    box(img, 46, 14, 2, 7, 2, rgba("#472e1c"), m, bottom=shag_dark, seed=607)
    skins["plains_bison"] = img

    # 2. Bull Moose (64x64)
    img = m.new_img(64, 64)
    moose_d, moose_m, antler_c, leg_pale = rgba("#332319"), rgba("#4a3324"), rgba("#d1c0a3"), rgba("#b5a58d")
    box(img, 0, 0, 9, 9, 18, moose_m, m, top=moose_d, bottom=rgba("#2e1e15"), seed=611)
    box(img, 0, 27, 9, 3, 7, moose_d, m, seed=612)
    box(img, 36, 27, 5, 7, 5, moose_d, m, seed=613)
    box(img, 0, 38, 6, 5, 9, rgba("#573d2c"), m, front=rgba("#422d20"), seed=614)
    m.px(img, 10, 48, rgba("#110d0a")); m.px(img, 13, 48, rgba("#110d0a"))
    box(img, 30, 38, 2, 4, 2, rgba("#2b1c14"), m, seed=615)
    box(img, 40, 38, 2, 3, 2, moose_m, m, front=rgba("#8c7058"), seed=616)
    box(img, 0, 52, 9, 2, 6, antler_c, m, top=rgba("#e3d5bc"), seed=617)
    box(img, 30, 52, 2, 3, 2, antler_c, m, top=rgba("#e8dcc5"), seed=618)
    box(img, 52, 0, 3, 13, 3, leg_pale, m, top=moose_d, bottom=rgba("#1f1a17"), seed=619)
    box(img, 52, 16, 3, 3, 2, moose_d, m, seed=620)
    skins["moose"] = img

    # 3. Red Squirrel (64x32)
    img = m.new_img(64, 32)
    rust, rust_h, cream = rgba("#b54d1f"), rgba("#d46a33"), rgba("#efe0c9")
    box(img, 0, 0, 4, 4, 7, rust, m, top=rust_h, bottom=cream, seed=621)
    box(img, 0, 12, 4, 4, 4, rust_h, m, bottom=cream, seed=622)
    m.px(img, 4, 17, rgba("#110c0a")); m.px(img, 7, 17, rgba("#110c0a"))
    m.px(img, 5, 18, rgba("#2e1812")); m.px(img, 6, 18, rgba("#2e1812"))
    box(img, 16, 12, 1, 2, 1, rgba("#8c3312"), m, seed=623)
    box(img, 24, 0, 4, 7, 4, rust, m, top=rust_h, back=cream, seed=624)
    box(img, 40, 0, 4, 3, 4, rust_h, m, top=cream, seed=625)
    box(img, 24, 14, 1, 3, 1, rgba("#8f3a15"), m, seed=626)
    skins["red_squirrel"] = img

    # 4. Great Blue Heron (64x64)
    img = m.new_img(64, 64)
    slate, slate_l, white, black, bill_gold = rgba("#637991"), rgba("#8fa4b8"), rgba("#e8edf0"), rgba("#1c222b"), rgba("#d9a938")
    box(img, 0, 0, 6, 6, 11, slate, m, top=slate_l, bottom=white, seed=631)
    box(img, 0, 18, 2, 11, 2, white, m, front=rgba("#cfd9e0"), back=slate_l, seed=632)
    box(img, 12, 18, 4, 3, 5, white, m, top=black, seed=633)
    m.px(img, 17, 24, rgba("#f2d44b")); m.px(img, 20, 24, rgba("#f2d44b"))
    box(img, 30, 18, 1, 1, 7, bill_gold, m, top=rgba("#f0c454"), seed=634)
    box(img, 12, 26, 2, 1, 4, black, m, seed=635)
    box(img, 36, 0, 1, 6, 10, slate, m, bottom=rgba("#3b4959"), seed=636)
    box(img, 0, 34, 1, 11, 1, rgba("#666e56"), m, seed=637)
    skins["blue_heron"] = img

    # 5. Arctic Fox (64x32)
    img = m.new_img(64, 32)
    snow_w, ice_tint, nose_c = rgba("#eef3f7"), rgba("#cfdde8"), rgba("#1b1d21")
    box(img, 0, 0, 6, 5, 11, snow_w, m, top=rgba("#f7fbff"), bottom=ice_tint, speckle=0.04, seed=641)
    box(img, 0, 16, 6, 5, 5, snow_w, m, bottom=ice_tint, speckle=0.04, seed=642)
    m.px(img, 6, 22, rgba("#211f24")); m.px(img, 9, 22, rgba("#211f24"))
    box(img, 22, 16, 3, 2, 3, snow_w, m, front=nose_c, speckle=0.03, seed=643)
    box(img, 22, 22, 2, 2, 1, snow_w, m, front=rgba("#e3c5c8"), seed=644)
    box(img, 34, 0, 4, 4, 9, snow_w, m, top=rgba("#fafdff"), bottom=ice_tint, speckle=0.04, seed=645)
    box(img, 36, 16, 2, 6, 2, snow_w, m, bottom=rgba("#a6b4bf"), speckle=0.04, seed=646)
    skins["arctic_fox"] = img

    # 6. Wolverine (64x32)
    img = m.new_img(64, 32)
    wolv_d, wolv_band, claw_c = rgba("#2b1e16"), rgba("#b58952"), rgba("#d6cdb8")
    box(img, 0, 0, 8, 7, 13, wolv_d, m, top=rgba("#3d2a1e"), bottom=rgba("#1f1510"), seed=651)
    # Iconic golden-tan side flank stripe along both body sides!
    rect(img, 1, 15, 11, 2, wolv_band, m)
    rect(img, 22, 15, 11, 2, wolv_band, m)
    box(img, 0, 20, 6, 5, 5, wolv_d, m, top=rgba("#8c735c"), seed=652)
    m.px(img, 6, 26, rgba("#d99c38")); m.px(img, 9, 26, rgba("#d99c38"))
    box(img, 22, 20, 4, 3, 3, rgba("#211711"), m, front=rgba("#140e0b"), seed=653)
    box(img, 36, 20, 1, 2, 1, wolv_d, m, seed=654)
    box(img, 42, 0, 4, 4, 6, wolv_d, m, top=wolv_band, seed=655)
    box(img, 44, 14, 3, 5, 3, rgba("#1f1510"), m, bottom=claw_c, seed=656)
    skins["wolverine"] = img

    # 7. Roadrunner (64x32)
    img = m.new_img(64, 32)
    rr_tan, rr_d, rr_belly, rr_tail = rgba("#9e8362"), rgba("#4a3b2a"), rgba("#e8dec8"), rgba("#324742")
    box(img, 0, 0, 4, 4, 9, rr_tan, m, top=rr_d, bottom=rr_belly, speckle=0.14, seed=661)
    box(img, 0, 14, 2, 6, 2, rr_belly, m, back=rr_tan, speckle=0.10, seed=662)
    box(img, 12, 14, 3, 3, 4, rr_d, m, bottom=rr_belly, seed=663)
    # Iconic desert roadrunner blue-crimson post-eye patch!
    m.px(img, 14, 19, rgba("#2b71a8")); m.px(img, 15, 19, rgba("#d1382a"))
    m.px(img, 19, 19, rgba("#2b71a8")); m.px(img, 20, 19, rgba("#d1382a"))
    box(img, 28, 14, 1, 1, 4, rgba("#3b3733"), m, seed=664)
    box(img, 28, 20, 1, 2, 3, rgba("#2b231b"), m, seed=665)
    box(img, 28, 0, 3, 1, 10, rr_tail, m, back=rgba("#f0ede6"), seed=666)
    box(img, 42, 14, 1, 4, 6, rr_tan, m, top=rr_d, speckle=0.15, seed=667)
    box(img, 0, 24, 1, 7, 1, rgba("#a69a83"), m, seed=668)
    skins["roadrunner"] = img

    # 8. Desert Coyote (64x32)
    img = m.new_img(64, 32)
    coy_buff, coy_gray, coy_belly = rgba("#a68a63"), rgba("#786d5e"), rgba("#e0d5be")
    box(img, 0, 0, 6, 6, 13, coy_buff, m, top=coy_gray, bottom=coy_belly, speckle=0.10, seed=671)
    box(img, 0, 19, 5, 5, 5, coy_buff, m, top=coy_gray, bottom=coy_belly, seed=672)
    m.px(img, 6, 25, rgba("#d9a234")); m.px(img, 8, 25, rgba("#d9a234"))
    box(img, 22, 19, 3, 3, 4, coy_buff, m, front=rgba("#1c1816"), bottom=coy_belly, seed=673)
    box(img, 36, 19, 2, 3, 1, rgba("#b87c4b"), m, front=coy_belly, seed=674)
    box(img, 40, 0, 3, 3, 8, coy_gray, m, back=rgba("#1f1d1b"), bottom=coy_belly, seed=675)
    box(img, 46, 14, 2, 8, 2, rgba("#b89567"), m, bottom=rgba("#705c43"), seed=676)
    skins["coyote"] = img

    # 9. Jungle Tapir (64x64)
    img = m.new_img(64, 64)
    tapir_dark, tapir_saddle = rgba("#2d2a29"), rgba("#e5e2da")
    box(img, 0, 0, 10, 9, 17, tapir_dark, m, top=rgba("#383433"), bottom=rgba("#211e1d"), seed=681)
    # Bold creamy-white Malayan/mountain saddle band across middle back & flanks!
    rect(img, 22, 5, 10, 8, tapir_saddle, m)   # top saddle
    rect(img, 5, 17, 8, 9, tapir_saddle, m)    # right flank saddle
    rect(img, 32, 17, 8, 9, tapir_saddle, m)   # left flank saddle
    box(img, 0, 26, 7, 7, 7, tapir_dark, m, seed=682)
    m.px(img, 8, 35, rgba("#121010")); m.px(img, 12, 35, rgba("#121010"))
    box(img, 30, 26, 2, 2, 1, tapir_dark, m, top=tapir_saddle, seed=683)
    box(img, 0, 42, 4, 3, 6, rgba("#3b3533"), m, front=rgba("#4f4340"), seed=684)
    box(img, 46, 26, 3, 8, 3, rgba("#262322"), m, bottom=rgba("#6e655e"), seed=685)
    skins["jungle_tapir"] = img

    # 10. Scarlet Toucan (64x32)
    img = m.new_img(64, 32)
    t_black, t_gold, t_orange, t_red = rgba("#191b21"), rgba("#ffd22e"), rgba("#ff7a14"), rgba("#d62b2b")
    box(img, 0, 0, 5, 5, 8, t_black, m, front=t_gold, back=t_red, seed=691)
    box(img, 28, 0, 4, 4, 4, t_black, m, front=t_gold, seed=692)
    m.px(img, 32, 5, rgba("#34a1eb")); m.px(img, 35, 5, rgba("#34a1eb"))
    box(img, 0, 15, 3, 3, 7, t_orange, m, top=t_gold, front=t_black, bottom=t_red, speckle=0.05, seed=693)
    box(img, 24, 15, 7, 1, 5, t_black, m, seed=694)
    box(img, 46, 0, 4, 1, 6, t_black, m, bottom=t_red, seed=695)
    box(img, 48, 12, 1, 4, 1, rgba("#4f6f8a"), m, seed=696)
    skins["toucan"] = img

    # 11. Emperor Penguin (64x32)
    img = m.new_img(64, 32)
    p_black, p_white, p_gold, p_slate = rgba("#1a202b"), rgba("#f0f4f7"), rgba("#f7be38"), rgba("#323d4f")
    box(img, 0, 0, 8, 13, 6, p_slate, m, top=p_black, front=p_white, back=p_black, speckle=0.04, seed=701)
    # Golden emperor chest-collar gradient at top of white belly (front u=6, v=6, w=8, h=13)
    rect(img, 6, 6, 8, 3, p_gold, m)
    box(img, 30, 0, 6, 5, 6, p_black, m, seed=702)
    # Golden cheek ear-crescents on penguin head sides!
    rect(img, 32, 8, 2, 2, p_gold, m)
    rect(img, 44, 8, 2, 2, p_gold, m)
    m.px(img, 37, 8, rgba("#0a0c0f")); m.px(img, 40, 8, rgba("#0a0c0f"))
    box(img, 30, 12, 2, 2, 4, rgba("#262426"), m, bottom=rgba("#e8743c"), seed=703)
    box(img, 0, 20, 1, 9, 4, p_black, m, front=p_white, seed=704)
    box(img, 16, 20, 3, 2, 4, rgba("#292e36"), m, seed=705)
    skins["emperor_penguin"] = img

    # 12. Shore Crab (64x32)
    img = m.new_img(64, 32)
    crab_red, crab_hi, crab_belly = rgba("#c73824"), rgba("#eb6c36"), rgba("#f2d5b1")
    box(img, 0, 0, 9, 3, 7, crab_red, m, top=crab_hi, bottom=crab_belly, speckle=0.10, seed=711)
    box(img, 0, 12, 1, 2, 1, crab_hi, m, top=rgba("#121214"), seed=712)
    box(img, 34, 0, 3, 3, 5, rgba("#d94025"), m, front=crab_belly, bottom=crab_belly, seed=713)
    box(img, 0, 18, 5, 1, 1, crab_hi, m, bottom=crab_belly, seed=714)
    skins["shore_crab"] = img

    return skins


def enforce_binary_alpha(img):
    px = img.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            px[x, y] = (r, g, b, 255) if a >= 128 else (0, 0, 0, 0)
    return img


def sync_pack_zip(entries: dict[str, bytes]):
    if not PACK_ZIP.exists():
        return
    existing = {}
    with zipfile.ZipFile(PACK_ZIP, "r") as zin:
        for info in zin.infolist():
            existing[info.filename] = zin.read(info.filename)
    existing.update(entries)
    with zipfile.ZipFile(PACK_ZIP, "w", compression=zipfile.ZIP_DEFLATED) as zout:
        for name, data in sorted(existing.items()):
            zout.writestr(name, data)


def main():
    mod = load_base()
    skins = generate_skins(mod)
    ENTITY_DIR.mkdir(parents=True, exist_ok=True)
    zip_entries: dict[str, bytes] = {}
    for name, img in skins.items():
        img = enforce_binary_alpha(img)
        out = ENTITY_DIR / f"{name}.png"
        img.save(out)
        zip_entries[f"assets/mcmax2/textures/entity/{name}.png"] = out.read_bytes()
    sync_pack_zip(zip_entries)
    print(f"Generated {len(skins)} Wave-6 exact-UV entity skins and synced McMax-Watershed-32.zip.")


if __name__ == "__main__":
    main()
