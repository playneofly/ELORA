#!/usr/bin/env python3
"""Generate ELORA launcher assets from the user's uploaded app icon."""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "IMG_20261208_235520_299.jpg"
RES = ROOT / "TMessagesProj/src/main/res"
if not SOURCE.is_file():
    raise SystemExit(f"Missing uploaded ELORA icon: {SOURCE}")

# The uploaded JPEG has a white canvas around the actual rounded-square artwork.
# Turn only the near-white canvas into transparency, then crop to the icon itself.
with Image.open(SOURCE) as original:
    rgb = original.convert("RGB")
    rgba = rgb.convert("RGBA")
    pixels = rgba.load()
    for y in range(rgba.height):
        for x in range(rgba.width):
            red, green, blue = pixels[x, y][:3]
            if min(red, green, blue) >= 243 and max(red, green, blue) - min(red, green, blue) <= 18:
                pixels[x, y] = (red, green, blue, 0)

    alpha_bounds = rgba.getchannel("A").getbbox()
    if alpha_bounds is None:
        raise SystemExit("Uploaded ELORA icon contains no detectable artwork")

    left, top, right, bottom = alpha_bounds
    # Tight crop with a tiny safety margin to retain the outer gold edge.
    pad = 3
    left = max(0, left - pad)
    top = max(0, top - pad)
    right = min(rgba.width, right + pad)
    bottom = min(rgba.height, bottom + pad)
    icon_art = rgba.crop((left, top, right, bottom))

    # Reject a crop that still contains most of the original white canvas.
    if icon_art.width > rgba.width * 0.8 or icon_art.height > rgba.height * 0.9:
        raise SystemExit(
            f"Could not isolate the uploaded icon from its margins: "
            f"crop={icon_art.size}, source={rgba.size}"
        )

def contain(image: Image.Image, max_width: int, max_height: int) -> Image.Image:
    scale = min(max_width / image.width, max_height / image.height)
    size = (max(1, round(image.width * scale)), max(1, round(image.height * scale)))
    return image.resize(size, Image.Resampling.LANCZOS)

# Adaptive launcher foreground: keep the complete emblem inside Android's safe zone.
foreground = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
adaptive_art = contain(icon_art, 312, 312)
foreground.alpha_composite(
    adaptive_art,
    ((512 - adaptive_art.width) // 2, (512 - adaptive_art.height) // 2),
)

foreground_path = RES / "drawable-nodpi/elora_lion_sun_uploaded.png"
foreground_path.parent.mkdir(parents=True, exist_ok=True)
foreground.save(foreground_path, optimize=True)

# The themed icon is a clean white silhouette using the exact same cropped outline.
monochrome = Image.new("RGBA", foreground.size, (255, 255, 255, 0))
monochrome.putalpha(foreground.getchannel("A"))
monochrome_path = RES / "drawable-nodpi/elora_lion_sun_monochrome_uploaded.png"
monochrome.save(monochrome_path, optimize=True)

# Legacy launcher images use the same uncropped artwork, centered on a dark navy tile.
for density, size in {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}.items():
    icon = Image.new("RGBA", (size, size), "#071629")
    legacy_art = contain(icon_art, round(size * 0.94), round(size * 0.94))
    icon.alpha_composite(
        legacy_art,
        ((size - legacy_art.width) // 2, (size - legacy_art.height) // 2),
    )
    folder = RES / density
    folder.mkdir(parents=True, exist_ok=True)
    icon.save(folder / "ic_launcher.png", optimize=True)
    icon.save(folder / "ic_launcher_round.png", optimize=True)

print(
    "Generated ELORA launcher assets from IMG_20261208_235520_299.jpg "
    f"using cropped artwork bounds {(left, top, right, bottom)}."
)
