"""Turns the logo source into every icon resource the app ships.

Run it after changing the artwork (needs `rsvg-convert` and Pillow):

    python3 tools/icon.py

Source: app/icon-src/icona.svg — the cat with headphones on a teal gradient.

What comes out:
  * adaptive launcher: the gradient alone as the background layer, the cat alone
    as the foreground, sized to the 66dp safe zone so no launcher mask touches it;
  * legacy launcher (pre-26): the full rounded-square logo, and a circle crop for
    ic_launcher_round;
  * the in-app logo (drawable-nodpi/jemci_logo.png) and docs/jemci.png.

The sound waves and music notes only live in the full logo: they sit at the
edges, where an adaptive mask would cut them.
"""

import os
import re
import subprocess
import tempfile

from PIL import Image, ImageDraw

SOURCE = "app/icon-src/icona.svg"
RES = "app/src/main/res"

DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}

FOREGROUND_DP = 108
SAFE_DP = 66
LEGACY_DP = 48

# Midpoint of the logo's gradient; the adaptive background colour fallback.
PLATE = "#1B4F5A"


def render(svg_text, px):
    """SVG text -> RGBA image of px x px."""
    with tempfile.TemporaryDirectory() as tmp:
        svg, png = os.path.join(tmp, "a.svg"), os.path.join(tmp, "a.png")
        open(svg, "w").write(svg_text)
        subprocess.run(["rsvg-convert", "-w", str(px), "-h", str(px), svg, "-o", png], check=True)
        return Image.open(png).convert("RGBA")


def parts():
    svg = open(SOURCE).read()
    defs = svg[: svg.index("<rect")]
    cat = svg[svg.index('<g stroke="#2e2b2f"'):]
    background = defs + '<rect width="1024" height="1024" fill="url(#bg)"/></svg>'
    foreground = defs + cat
    square = re.sub(r' rx="\d+"', "", svg, count=1)
    return svg, square, background, foreground


def build():
    full, square, background, foreground = parts()

    # The cat's own bounds, found once at high resolution.
    big = render(foreground, 2048)
    left, top, right, bottom = big.getchannel("A").getbbox()
    mark = max(right - left, bottom - top)
    centre = ((left + right) / 2 / 2048, (top + bottom) / 2 / 2048)  # fractions

    for density, k in DENSITIES.items():
        canvas_px = round(FOREGROUND_DP * k)
        safe_px = round(SAFE_DP * k)
        out = f"{RES}/mipmap-{density}"
        os.makedirs(out, exist_ok=True)

        render(background, canvas_px).save(f"{out}/ic_launcher_background.png")

        side = round(safe_px * 2048 / mark)  # whole-art size that puts the cat at safe_px
        art = big.resize((side, side), Image.LANCZOS)
        canvas = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
        canvas.paste(
            art,
            (round(canvas_px / 2 - centre[0] * side), round(canvas_px / 2 - centre[1] * side)),
            art,
        )
        canvas.save(f"{out}/ic_launcher_foreground.png")

        legacy_px = round(LEGACY_DP * k)
        render(full, legacy_px).save(f"{out}/ic_launcher.png")

        # Round: circle crop of the full-bleed art (supersampled for a clean edge).
        sq = render(square, legacy_px * 4)
        mask = Image.new("L", sq.size, 0)
        ImageDraw.Draw(mask).ellipse((0, 0, sq.width - 1, sq.height - 1), fill=255)
        sq.putalpha(mask)
        sq.resize((legacy_px, legacy_px), Image.LANCZOS).save(f"{out}/ic_launcher_round.png")

    logo = render(full, 512)
    logo.save(f"{RES}/drawable-nodpi/jemci_logo.png")
    render(full, 1024).save("docs/jemci.png")
    render(full, 1024).save("docs/screenshots/jemci.png")


def write_colours():
    open(f"{RES}/values/colors.xml", "w").write(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<resources>\n"
        "    <!-- Midpoint of the logo gradient (tools/icon.py). -->\n"
        f'    <color name="ic_launcher_background">{PLATE}</color>\n'
        "</resources>\n"
    )


build()
write_colours()
print("ok")
