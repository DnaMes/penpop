# Recolouring one stroke: what it costs on the tablet

**Date:** 2026-09-25
**Device:** Lenovo TB336FU, API 36, document 2560 x 1600 (15 MB per layer), the
test tablet, in the launcher and not being drawn on
**Probe:** `RecolourTimingProbeActivity` (deleted after this measurement)
**Method:** an in-memory drawing built by the same calls `DrawingView` makes, with
N strokes of twelve points each; `StrokeRecolour.apply` on the stroke in the
middle of the log, four times in a row. Nothing was read from or written to the
saved drawings — the probe never touches `DrawingStore`.

One run per size, one device. Small sample.

## Results

| Strokes | Drawing them | One replay | Recolour, first | Recolour, then |
|---:|---:|---:|---:|---|
| 10 | 111 ms | 134 ms | **1262 ms** | 119, 125, 116 ms |
| 30 | 39 ms | 52 ms | 169 ms | 154, 155, 159 ms |
| 60 | 60 ms | 73 ms | 222 ms | 200, 197, 199 ms |
| 120 | 120 ms | 127 ms | 284 ms | 275, 275, 290 ms |

## Findings

**Warm, a recolour costs about 0.2 s for a page of sixty strokes and 0.3 s for a
hundred and twenty.** The estimate from the JVM (180 ms for 60 strokes at
1353 x 880) was close, and the tablet was not the several-times-slower device
that had been feared: it has 3.5x the pixels and took about the same time.

**The first recolour after the app starts costs 1.3 s.** That is cold start —
classes loaded, code not yet compiled — and it is paid once. It sits behind the
existing progress overlay, so it reads as a slow first tap, not a freeze. Not
worth fixing; worth knowing if someone reports "the first one is slow".

**The cost is mostly a floor, not a function of the stroke count.** Ten strokes
already cost ~120 ms and a hundred and twenty cost ~280 ms, so about 100 ms of it
is the fixed per-pixel work — reading the layer, comparing it with the replay,
the diff — over four million pixels. Doubling the number of strokes adds roughly
a tenth. If this ever needs to be faster, that floor is where to look, not the
replay.

## The cost that is not in milliseconds

One recolour holds, at once, four full-layer `IntArray`s (the layer, the replay
as it is, the replay recoloured, and the result) and two replay bitmaps: about
**64 MB of Java heap and 30 MB of native memory at this document size**, freed
when it finishes. Fine on this tablet. On a device with a small heap limit it is
the thing that would fail first, before the time does. The obvious saving is to
stop copying `current` into `next` — the dirty rectangle can be found while
writing — which is worth doing the day a smaller device is a target and not
before.
