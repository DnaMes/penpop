#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 André Semek (erdlabs)
"""Regenerates every logo and launcher-icon PNG from the two masters.

    python3 scripts/build-logo.py            # write the files
    python3 scripts/build-logo.py --check    # exit 1 if a file is out of date

Masters:
  art-source/brand/penpop_logo.svg              the PenPop mark, hand-drawn vector
  brand/logo/mark_master.png                    erdlabs mark on real transparency, found under
                                                 $PENPOP_LABEL_BRAND (the label's brand repository)

Needs rsvg-convert and Pillow. The erdlabs mark is scaled to fit; it is not recoloured.
"""
from __future__ import annotations

import os
import subprocess
import sys
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
PENPOP_SVG = ROOT / "art-source/brand/penpop_logo.svg"
STORE_ICON = ROOT / "art-source/store/store_icon_512.png"


def label_brand(path: str) -> Path:
    """Resolve a file under the erdlabs brand repository, given by PENPOP_LABEL_BRAND."""
    roots = []
    if os.environ.get("PENPOP_LABEL_BRAND"):
        roots.append(Path(os.environ["PENPOP_LABEL_BRAND"]))
    roots.append(ROOT)
    here = ROOT
    for _ in range(12):
        roots.append(here)
        if here.parent == here:
            break
        here = here.parent
    for base in roots:
        candidate = base / path
        if candidate.is_file():
            return candidate
    raise SystemExit(f"could not find label asset: {path} (from {ROOT})")

# The splash and the launcher's own background share this near-white.
BACKDROP = (251, 250, 250)
SPLASH_PX = 1024
# (density, legacy icon px, adaptive layer px = 108 dp)
DENSITIES = [("mdpi", 48, 108), ("hdpi", 72, 162), ("xhdpi", 96, 216), ("xxhdpi", 144, 324), ("xxxhdpi", 192, 432)]


def render_svg(size: int) -> Image.Image:
    with tempfile.NamedTemporaryFile(suffix=".png") as tmp:
        subprocess.run(["rsvg-convert", "-w", str(size), "-h", str(size), str(PENPOP_SVG), "-o", tmp.name], check=True)
        return Image.open(tmp.name).convert("RGBA")


def content_box(img: Image.Image) -> Image.Image:
    box = img.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox()
    return img.crop(box)


def fit_centred(mark: Image.Image, canvas: int, fraction: float) -> Image.Image:
    scale = canvas * fraction / max(mark.size)
    m = mark.resize((max(1, round(mark.width * scale)), max(1, round(mark.height * scale))), Image.LANCZOS)
    out = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    out.alpha_composite(m, ((canvas - m.width) // 2, (canvas - m.height) // 2))
    return out


def silhouette(img: Image.Image) -> Image.Image:
    """The mark as a single-colour shape for themed icons: only its alpha is used.

    The soft ground shadow is faint, so a ramp that starts above its alpha drops it
    and keeps the antialiased edges of everything else.
    """
    solid = Image.new("RGBA", img.size, (0, 0, 0, 255))
    solid.putalpha(img.getchannel("A").point(lambda a: max(0, min(255, (a - 70) * 255 // 110))))
    return solid


def erdlabs_mark() -> Image.Image:
    """The label mark from mark_master.png — transparency preserved."""
    src = Image.open(label_brand("brand/logo/mark_master.png")).convert("RGBA")
    return fit_centred(content_box(src), SPLASH_PX, 0.72)


def store_icon(mark: Image.Image) -> Image.Image:
    """Play Store listing icon: PenPop mark on the shared backdrop, 512×512, no alpha."""
    plate = Image.new("RGBA", (512, 512), BACKDROP + (255,))
    plate.alpha_composite(fit_centred(mark, 512, 0.78))
    return plate.convert("RGB")


def outputs() -> dict[Path, Image.Image]:
    out: dict[Path, Image.Image] = {}
    master = render_svg(2048)
    mark = content_box(master)

    out[RES / "drawable-nodpi/penpop_logo.png"] = fit_centred(mark, SPLASH_PX, 0.94)
    try:
        out[RES / "drawable-nodpi/erdlabs_mark.png"] = erdlabs_mark()
    except SystemExit as exc:
        # Explicitly pointed at the brand repository, a missing master is an error.
        if os.environ.get("PENPOP_LABEL_BRAND"):
            raise
        # The label's master is not in this repository; the committed PNG stays as it is.
        print(f"note: {exc}; erdlabs_mark.png is not regenerated", file=sys.stderr)
    out[STORE_ICON] = store_icon(mark)

    for density, legacy, layer in DENSITIES:
        d = RES / f"mipmap-{density}"
        # Adaptive: the mark inside the 66 dp safe zone of the 108 dp layer.
        fg = fit_centred(mark, layer, 0.60)
        out[d / "ic_launcher_foreground.png"] = fg
        out[d / "ic_launcher_monochrome.png"] = silhouette(fg)
        # Legacy launchers: a plate plus the mark.
        for name, round_ in (("ic_launcher.png", False), ("ic_launcher_round.png", True)):
            plate = Image.new("RGBA", (legacy * 4, legacy * 4), (0, 0, 0, 0))
            draw = ImageDraw.Draw(plate)
            box = (0, 0, legacy * 4 - 1, legacy * 4 - 1)
            if round_:
                draw.ellipse(box, fill=BACKDROP + (255,))
            else:
                draw.rounded_rectangle(box, radius=legacy * 4 * 0.22, fill=BACKDROP + (255,))
            plate.alpha_composite(fit_centred(mark, legacy * 4, 0.78))
            out[d / name] = plate.resize((legacy, legacy), Image.LANCZOS)
    return out


def shadowing_files() -> list[Path]:
    """Density-specific copies of the two logos.

    Android prefers `drawable-xxhdpi/` over `drawable-nodpi/`, so one forgotten
    old file hides the new master on every device of that density: the splash
    kept showing the previous PenPop mark after the redraw.
    """
    return sorted(
        p
        for name in ("penpop_logo.png", "erdlabs_mark.png", "erdlabs_logo.png")
        for p in RES.glob(f"drawable-*dpi/{name}")
        if p.parent.name != "drawable-nodpi"  # the master itself ("nodpi" also ends in "dpi")
    )


def main() -> int:
    check = "--check" in sys.argv
    stale = 0
    for path in shadowing_files():
        if check:
            print(f"shadows the nodpi master: {path.relative_to(ROOT)}")
            stale += 1
        else:
            path.unlink()
            print(f"removed {path.relative_to(ROOT)} (it would hide the nodpi master)")
    for path, img in outputs().items():
        if check:
            if not path.is_file() or Image.open(path).convert("RGBA").tobytes() != img.tobytes():
                print(f"out of date: {path.relative_to(ROOT)}")
                stale += 1
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            img.save(path, optimize=True)
            print(f"wrote {path.relative_to(ROOT)} {img.size}")
    return 1 if stale else 0


if __name__ == "__main__":
    raise SystemExit(main())
