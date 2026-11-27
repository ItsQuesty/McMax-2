"""
Generates custom high-resolution McMax 2 emblem icons:
- src/main/resources/assets/mcmax2/icon.png (256x256 Fabric / ModMenu icon)
- launcher/mcmax2.ico (multi-size Windows icon: 16, 32, 48, 64, 128, 256)
Aesthetic: Midnight-teal twilight sky, twin alpine snowpeaks with warm golden alpenglow,
winding turquoise watershed river, and a cream-white tall-ship sail silhouette framed in sea-teal & brass gold.
"""
from pathlib import Path
from PIL import Image, ImageDraw

SIZE = 256


def lerp_rgb(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * t)) for i in range(3))


def generate_emblem():
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))

    # Rounded badge mask
    mask = Image.new("L", (SIZE, SIZE), 0)
    mdraw = ImageDraw.Draw(mask)
    mdraw.rounded_rectangle((6, 6, SIZE - 7, SIZE - 7), radius=46, fill=255)

    # Sky background gradient (deep midnight navy -> emerald aurora teal -> warm twilight peach horizon)
    sky = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 255))
    spx = sky.load()
    for y in range(SIZE):
        frac = y / float(SIZE - 1)
        if frac < 0.45:
            col = lerp_rgb((10, 22, 34), (22, 68, 86), frac / 0.45)
        elif frac < 0.68:
            col = lerp_rgb((22, 68, 86), (178, 126, 84), (frac - 0.45) / 0.23)
        else:
            col = lerp_rgb((20, 62, 76), (11, 28, 40), (frac - 0.68) / 0.32)
        for x in range(SIZE):
            # Subtle diagonal aurora sheen in upper sky
            au = max(0.0, 1.0 - abs((y / 255.0) - (0.20 + 0.08 * ((x - 128) / 128.0))) * 7.0)
            r = min(255, int(col[0] + au * 20))
            g = min(255, int(col[1] + au * 85))
            b = min(255, int(col[2] + au * 52))
            spx[x, y] = (r, g, b, 255)

    draw = ImageDraw.Draw(sky)

    # Glowing twilight sun disc behind alpine saddle
    draw.ellipse((146, 98, 198, 150), fill=(252, 206, 126, 255))

    # Far alpine mountain range (cool twilight slate + rose-gold sunlit facet + snowcaps)
    draw.polygon([(6, 174), (66, 92), (124, 148), (176, 82), (249, 168), (249, 249), (6, 249)],
                 fill=(36, 56, 72, 255))
    # Sunlit right ridges (alpenglow)
    draw.polygon([(66, 92), (96, 121), (78, 150)], fill=(122, 108, 114, 255))
    draw.polygon([(176, 82), (218, 131), (184, 152)], fill=(154, 126, 112, 255))
    # Crisp snowcaps
    draw.polygon([(66, 92), (50, 114), (64, 112), (71, 119), (84, 111)], fill=(238, 244, 250, 255))
    draw.polygon([(176, 82), (156, 108), (172, 106), (182, 115), (196, 104)], fill=(248, 238, 224, 255))

    # Foreground forested foothills
    draw.polygon([(6, 184), (56, 148), (112, 174), (188, 144), (249, 178), (249, 249), (6, 249)],
                 fill=(22, 48, 46, 255))

    # Deep ocean / turquoise watershed bay foreground
    draw.rectangle((6, 172, 249, 249), fill=(16, 58, 74, 255))
    draw.rectangle((6, 172, 249, 176), fill=(96, 206, 210, 255))
    # Winding shimmering turquoise river flowing from valley into bay
    draw.polygon([(118, 154), (132, 154), (154, 174), (96, 174)], fill=(58, 188, 194, 255))
    # Subtle silver wave highlights
    draw.line([(26, 202), (74, 202)], fill=(76, 190, 200, 200), width=3)
    draw.line([(178, 216), (228, 216)], fill=(76, 190, 200, 200), width=3)
    draw.line([(42, 230), (114, 230)], fill=(56, 162, 176, 180), width=3)

    # Custom Player-Built Sailing Ship (bold silhouette + billowed cream square sails)
    # Dark oak hull + bowsprit + golden stripe
    draw.polygon([(74, 196), (184, 196), (170, 215), (88, 215)], fill=(78, 46, 26, 255))
    draw.polygon([(178, 197), (206, 186), (180, 204)], fill=(98, 60, 34, 255))
    draw.line([(82, 204), (176, 204)], fill=(224, 178, 86, 255), width=3)
    # Mainmast & foremast
    draw.line([(122, 196), (122, 92)], fill=(96, 62, 36, 255), width=5)
    draw.line([(156, 196), (156, 118)], fill=(96, 62, 36, 255), width=4)
    # Pennant flag catching wind
    draw.polygon([(122, 92), (146, 98), (122, 105)], fill=(75, 212, 200, 255))
    # Billowing cream-white main sail + foresail
    draw.polygon([(92, 118), (146, 118), (152, 168), (88, 168)], fill=(246, 238, 214, 255))
    draw.polygon([(94, 146), (149, 146), (152, 168), (88, 168)], fill=(224, 214, 188, 255))
    draw.polygon([(142, 134), (178, 134), (182, 174), (138, 174)], fill=(238, 228, 202, 255))
    # Yards
    draw.line([(88, 118), (148, 118)], fill=(120, 78, 44, 255), width=4)
    draw.line([(139, 134), (180, 134)], fill=(120, 78, 44, 255), width=3)

    img.paste(sky, (0, 0), mask)

    # Crisp double outer frame: outer brushed sea-teal bezel + inner antique brass rim
    bdraw = ImageDraw.Draw(img)
    bdraw.rounded_rectangle((6, 6, SIZE - 7, SIZE - 7), radius=46, outline=(75, 196, 204, 255), width=7)
    bdraw.rounded_rectangle((12, 12, SIZE - 13, SIZE - 13), radius=41, outline=(220, 182, 96, 220), width=3)
    return img


def main():
    img = generate_emblem()

    mod_icon = Path("src/main/resources/assets/mcmax2/icon.png")
    mod_icon.parent.mkdir(parents=True, exist_ok=True)
    img.save(mod_icon, format="PNG")
    print(f"Wrote {mod_icon} ({img.size})")

    ico_path = Path("launcher/mcmax2.ico")
    ico_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(ico_path, format="ICO", sizes=[(256, 256), (128, 128), (64, 64), (48, 48), (32, 32), (16, 16)])
    print(f"Wrote {ico_path}")


if __name__ == "__main__":
    main()
