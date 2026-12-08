#!/usr/bin/env python3
"""Fast integration checks for ELORA's custom brand resources."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "TMessagesProj/src/main/res"
JAVA = ROOT / "TMessagesProj/src/main/java"
ASSETS = ROOT / "TMessagesProj/src/main/assets"

def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(f"ELORA QA FAILED: {message}")

# Validate every XML resource for well-formedness before Android resource linking.
xml_files = list(RES.rglob("*.xml"))
for path in xml_files:
    try:
        ET.parse(path)
    except ET.ParseError as exc:
        raise SystemExit(f"ELORA QA FAILED: invalid XML in {path.relative_to(ROOT)}: {exc}")
require(bool(xml_files), "no Android XML resources were found")

svg_path = ASSETS / "lion-and-sun.svg"
require(svg_path.is_file(), "the original Lion and Sun SVG is missing")
svg_root = ET.parse(svg_path).getroot()
view_box = svg_root.attrib.get("viewBox", "").replace(",", " ").split()
require(len(view_box) == 4, "the Lion and Sun SVG must declare a four-value viewBox")
svg_width, svg_height = float(view_box[2]), float(view_box[3])
require(svg_width > 0 and svg_height > 0, "the SVG viewBox dimensions must be positive")
require(abs((svg_width / svg_height) - (380 / 540)) < 0.001,
        "the drawable's expected artwork aspect ratio no longer matches the corrected source SVG")
svg_declared_width = float(re.sub(r"[^0-9.]", "", svg_root.attrib.get("width", "0")))
svg_declared_height = float(re.sub(r"[^0-9.]", "", svg_root.attrib.get("height", "0")))
require(svg_declared_width > 0 and svg_declared_height > 0,
        "the SVG must declare positive intrinsic dimensions")
require(abs((svg_declared_width / svg_declared_height) - (svg_width / svg_height)) < 0.001,
        "the SVG intrinsic dimensions and viewBox aspect ratios must match")

# Confirm the exact user-uploaded icon is the source for launcher generation.
uploaded_icon = ROOT / "IMG_20261208_235520_299.jpg"
require(uploaded_icon.is_file(), "the new user-uploaded ELORA app icon is missing")
with Image.open(uploaded_icon) as source_icon:
    require(source_icon.format == "JPEG", "the uploaded launcher source must remain the original JPEG")
    require(source_icon.width >= 256 and source_icon.height >= 256,
            "the uploaded launcher source has unexpectedly small dimensions")

# Check the generated color and monochrome art plus all legacy density outputs.
color_art = RES / "drawable-nodpi/elora_lion_sun_uploaded.png"
mono_art = RES / "drawable-nodpi/elora_lion_sun_monochrome_uploaded.png"
for path in (color_art, mono_art):
    require(path.is_file(), f"generated artwork is missing: {path.relative_to(ROOT)}")
    with Image.open(path) as image:
        require(image.format == "PNG", f"{path.name} is not a PNG")
        require(image.size == (512, 512), f"{path.name} must be 512x512")
        require("A" in image.getbands(), f"{path.name} must retain transparency")
        alpha_bounds = image.getchannel("A").getbbox()
        require(alpha_bounds is not None, f"{path.name} must contain visible artwork")
        left, top, right, bottom = alpha_bounds
        require(left >= 87 and top >= 87 and right <= 425 and bottom <= 425,
                f"{path.name} artwork must stay inside the adaptive icon safe zone")
with Image.open(color_art) as color_image, Image.open(mono_art) as mono_image:
    require(color_image.getchannel("A").tobytes() == mono_image.getchannel("A").tobytes(),
            "monochrome artwork must preserve the original logo alpha mask")
    pixels = mono_image.convert("RGBA").getdata()
    visible = [pixel for pixel in pixels if pixel[3] > 0]
    require(bool(visible), "monochrome artwork is empty")
    require(all(pixel[:3] == (255, 255, 255) for pixel in visible),
            "monochrome artwork must be a single white mask")

for density, size in {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}.items():
    for filename in ("ic_launcher.png", "ic_launcher_round.png"):
        path = RES / density / filename
        require(path.is_file(), f"launcher image is missing: {path.relative_to(ROOT)}")
        with Image.open(path) as image:
            require(image.size == (size, size),
                    f"{path.relative_to(ROOT)} has unexpected dimensions {image.size}")


# The user-provided flag emoji remains a separate image resource from the logo.
flag = RES / "drawable-nodpi/elora_iran_flag_emoji.png"
require(flag.is_file(), "the separate Iran flag emoji PNG is missing")
with Image.open(flag) as image:
    image.verify()

# Confirm Java and XML point to the intended independent assets.
intro = (JAVA / "org/telegram/ui/IntroActivity.java").read_text(encoding="utf-8")
drawable = (JAVA / "org/telegram/ui/ELORALionSunDrawable.java").read_text(encoding="utf-8")
emoji = (JAVA / "org/telegram/messenger/Emoji.java").read_text(encoding="utf-8")
require("new ELORALionSunDrawable(context)" in intro,
        "the welcome screen does not use the ELORA Lion and Sun drawable")
require('open("lion-and-sun.svg")' in drawable,
        "the ELORA drawable no longer loads the supplied SVG")
require("elora_iran_flag_emoji" in emoji and r"\uD83C\uDDEE\uD83C\uDDF7" in emoji,
        "the Iran flag emoji mapping or its image resource is missing")

color_xml = RES / "drawable/elora_lion_sun.xml"
mono_xml = RES / "drawable/elora_lion_sun_monochrome.xml"
require(color_xml.is_file() and mono_xml.is_file(),
        "adaptive icon drawable wrappers are missing")
for icon_name in ("ic_launcher.xml", "ic_launcher_round.xml"):
    adaptive_path = RES / "mipmap-anydpi-v26" / icon_name
    require(adaptive_path.is_file(), f"adaptive launcher resource is missing: {adaptive_path.relative_to(ROOT)}")
    adaptive = ET.parse(adaptive_path).getroot()
    require(adaptive.tag.endswith("adaptive-icon"), f"{icon_name} must be an adaptive icon")
    foreground = adaptive.find("{http://schemas.android.com/apk/res/android}foreground")
    monochrome_node = adaptive.find("{http://schemas.android.com/apk/res/android}monochrome")
    require(foreground is not None and foreground.attrib.get("{http://schemas.android.com/apk/res/android}drawable") == "@drawable/elora_lion_sun",
            f"{icon_name} must use the complete ELORA foreground")
    require(monochrome_node is not None and monochrome_node.attrib.get("{http://schemas.android.com/apk/res/android}drawable") == "@drawable/elora_lion_sun_monochrome",
            f"{icon_name} must use the ELORA monochrome mask")

manifest = (ROOT / "TMessagesProj/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
require('android:icon="@mipmap/ic_launcher"' in manifest and
        'android:roundIcon="@mipmap/ic_launcher_round"' in manifest,
        "the Android application manifest must point to the ELORA launcher icons")
require("@drawable/elora_lion_sun_uploaded" in color_xml.read_text(encoding="utf-8"),
        "the adaptive icon color wrapper points to the wrong artwork")
require("@drawable/elora_lion_sun_monochrome_uploaded" in mono_xml.read_text(encoding="utf-8"),
        "the adaptive icon monochrome wrapper must point to the monochrome artwork")

print(f"ELORA QA passed: {len(xml_files)} XML resources, SVG, logo variants, launcher densities, and flag emoji.")
