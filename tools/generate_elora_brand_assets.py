#!/usr/bin/env python3
"""Generate ELORA launcher artwork from the original Lion and Sun SVG."""
from io import BytesIO
from pathlib import Path

import cairosvg
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
SVG = ROOT / "TMessagesProj/src/main/assets/lion-and-sun.svg"
RES = ROOT / "TMessagesProj/src/main/res"
if not SVG.is_file():
    raise SystemExit(f"Missing source artwork: {SVG}")

# Render the complete original paths in the corrected 380:540 source bounds.
art_bytes = cairosvg.svg2png(url=str(SVG), output_width=280, output_height=400)
art = Image.open(BytesIO(art_bytes)).convert("RGBA")
art_bounds = art.getchannel("A").getbbox()
if art_bounds is None:
    raise SystemExit("ELORA logo SVG rendered no visible artwork")
left, top, right, bottom = art_bounds
if left < 3 or top < 3 or right > art.width - 3 or bottom > art.height - 3:
    raise SystemExit(
        f"ELORA SVG still clips artwork at its viewBox edge: {art_bounds} in {art.size}"
    )
# Adaptive icon masks can crop artwork outside the centered 66% safe zone.
# Keep the complete emblem inside that zone on Android launchers (including HyperOS).
foreground = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
adaptive_art = art.resize((218, 312), Image.Resampling.LANCZOS)
foreground.alpha_composite(
    adaptive_art,
    ((512 - adaptive_art.width) // 2, (512 - adaptive_art.height) // 2),
)

foreground_path = RES / "drawable-nodpi/elora_lion_sun_uploaded.png"
foreground_path.parent.mkdir(parents=True, exist_ok=True)
foreground.save(foreground_path, optimize=True)

# Android themed icons need a single-color alpha mask, not the full-color logo.
monochrome = Image.new("RGBA", foreground.size, (255, 255, 255, 0))
monochrome.putalpha(foreground.getchannel("A"))
monochrome_path = RES / "drawable-nodpi/elora_lion_sun_monochrome_uploaded.png"
monochrome.save(monochrome_path, optimize=True)

# Legacy launcher icons get a restrained emerald rounded-square background.
for density, size in {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}.items():
    icon = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(icon)
    inset = max(1, round(size * 0.035))
    radius = round(size * 0.23)
    draw.rounded_rectangle(
        (inset, inset, size - inset - 1, size - inset - 1),
        radius=radius,
        fill="#081A14",
    )
    # Legacy launcher icons use a slightly larger mark, still inset from round masks.
    legacy_art = art.resize((round(size * 263 / 512), round(size * 375 / 512)),
                            Image.Resampling.LANCZOS)
    mark = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    mark.alpha_composite(
        legacy_art,
        ((size - legacy_art.width) // 2, (size - legacy_art.height) // 2),
    )
    icon.alpha_composite(mark)
    folder = RES / density
    folder.mkdir(parents=True, exist_ok=True)
    icon.save(folder / "ic_launcher.png", optimize=True)
    icon.save(folder / "ic_launcher_round.png", optimize=True)

print("Generated safe-zone adaptive artwork, monochrome mask, and inset legacy launcher icons.")
