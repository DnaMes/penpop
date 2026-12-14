#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 André Semek (erdlabs)
"""Count consecutive frames in which a drawn stroke did not advance (issue #3).

The method is the one recorded in docs/measurements/2026-08-21-stroke-stall.md:
for every pair of consecutive video frames, count the pixels inside the canvas
that went from light to dark. That is newly drawn ink. A frame with none, in
the middle of a stroke, means the stroke did not advance on screen.

Record with a real stylus, by hand, because a synthetic swipe does not
reproduce the reported symptom:

    adb -s <serial> shell screenrecord --time-limit 20 /sdcard/stroke.mp4
    # ... draw one fast, long stroke while it records ...
    adb -s <serial> pull /sdcard/stroke.mp4
    scripts/measure-stroke-stall.py stroke.mp4 --crop 2400x1400+80+100

Keep the pen moving for the whole stroke. A hand that pauses mid-stroke also
produces frames without new ink, and that is not a stall.

Zero consecutive frames without new ink closes #3. Any other number reopens it
as a different bug.
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

import numpy as np

CROP_PATTERN = re.compile(r"^(\d+)x(\d+)\+(\d+)\+(\d+)$")


@dataclass(frozen=True)
class Report:
    frames: int
    ink_frames: int
    first_ink: int
    last_ink: int
    longest_stall: int
    stall_runs: list[int]
    ink_per_frame: list[int]


def read_frames(video: Path, crop: str | None) -> np.ndarray:
    """Decode every frame, passthrough timing, as an (n, h, w) grey array."""
    probe = subprocess.run(
        [
            "ffprobe",
            "-v",
            "error",
            "-select_streams",
            "v:0",
            "-show_entries",
            "stream=width,height",
            "-of",
            "csv=p=0:s=x",
            str(video),
        ],
        capture_output=True,
        text=True,
        check=True,
    )
    width, height = (int(v) for v in probe.stdout.strip().split("x"))
    vf = "format=gray"
    if crop is not None:
        match = CROP_PATTERN.match(crop)
        if match is None:
            raise SystemExit(f"--crop must look like WxH+X+Y, got {crop!r}")
        width, height, x, y = (int(v) for v in match.groups())
        vf = f"crop={width}:{height}:{x}:{y},format=gray"
    raw = subprocess.run(
        [
            "ffmpeg",
            "-v",
            "error",
            "-i",
            str(video),
            "-fps_mode",
            "passthrough",
            "-vf",
            vf,
            "-f",
            "rawvideo",
            "-pix_fmt",
            "gray",
            "-",
        ],
        capture_output=True,
        check=True,
    ).stdout
    frame_size = width * height
    count = len(raw) // frame_size
    if count < 2:
        raise SystemExit("fewer than two frames decoded; is the video empty?")
    return np.frombuffer(raw[: count * frame_size], dtype=np.uint8).reshape(
        count, height, width
    )


def new_ink_per_frame(frames: np.ndarray, light: int, dark: int) -> list[int]:
    """Pixels that went from light to dark between each frame and the one before."""
    counts = [0]
    for previous, current in zip(frames[:-1], frames[1:]):
        counts.append(int(np.count_nonzero((previous >= light) & (current <= dark))))
    return counts


def analyse(ink: list[int], min_ink: int) -> Report:
    """Find runs of no-new-ink frames strictly between the first and last ink frame."""
    active = [i for i, n in enumerate(ink) if n >= min_ink]
    if not active:
        return Report(len(ink), 0, -1, -1, 0, [], ink)
    first, last = active[0], active[-1]
    runs: list[int] = []
    run = 0
    for n in ink[first : last + 1]:
        if n < min_ink:
            run += 1
        elif run:
            runs.append(run)
            run = 0
    return Report(len(ink), len(active), first, last, max(runs, default=0), runs, ink)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("video", type=Path)
    parser.add_argument("--crop", help="canvas region as WxH+X+Y, to exclude toolbars")
    parser.add_argument(
        "--light", type=int, default=200, help="grey level counted as paper"
    )
    parser.add_argument(
        "--dark", type=int, default=100, help="grey level counted as ink"
    )
    parser.add_argument(
        "--min-ink",
        type=int,
        default=1,
        help="new-ink pixels below which a frame counts as not advancing",
    )
    args = parser.parse_args()

    frames = read_frames(args.video, args.crop)
    report = analyse(new_ink_per_frame(frames, args.light, args.dark), args.min_ink)

    if report.ink_frames == 0:
        print(
            "no ink found: wrong --crop, thresholds, or nothing was drawn",
            file=sys.stderr,
        )
        return 2

    print(f"frames decoded              : {report.frames}")
    print(f"frames with new ink         : {report.ink_frames}")
    print(f"stroke spans frames         : {report.first_ink}..{report.last_ink}")
    print(f"longest run without new ink : {report.longest_stall}")
    print(f"runs without new ink        : {len(report.stall_runs)} {report.stall_runs}")
    pattern = report.ink_per_frame[report.first_ink : report.last_ink + 1]
    shown = " ".join(str(n) for n in pattern[:60])
    print(f"new ink per frame           : {shown}{' …' if len(pattern) > 60 else ''}")
    return 0 if report.longest_stall == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
