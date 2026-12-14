# Icon set prompt — PenPop toolbar

Two prompts below. **Prompt A** is the full 10-icon sheet. **Prompt B** re-does
only the paint bucket, which the first round got wrong in a specific,
diagnosable way.

Context both prompts encode, so it does not have to be re-explained: the user is
a **6-year-old who cannot reliably read**, the device is a **tablet in
landscape**, and the icons sit on a **light toolbar** and must stay legible at
**48 dp** (~96 px at 320 dpi).

---

## What round 1 actually got wrong

Not opinion — checked by cropping each icon out of the sheet and downscaling it
to the real toolbar size.

| Problem | Where | Why it matters |
|---|---|---|
| **The bucket does not read as "fill"** | all four sheets | It stands upright with a drop floating *beside* it. Nothing depicts pouring. At 96 px the handle collapses into a blob. This is the single most important symbol in the app and the one a child cannot guess. |
| **Duplicate icons** | both Gemini sheets | Bucket, gallery, plus, palette and download each appear twice in different styles. A set has to be picked and recoloured by hand. |
| **Inconsistent accent colours** | both Gemini sheets | The plus is yellow in one tile and green in another; the undo arrow is half blue. |
| **Opaque white background** | ChatGPT sheet 1, both Gemini | Only one output had real alpha. Keying white out leaves fringes on the soft edges. |
| **Compression halos** | Gemini sheet 2 | Visible ringing around edges, which traces badly to SVG. |

**Best of round 1: the second ChatGPT sheet** — exactly 10 icons, no
duplicates, consistent stroke weight, and genuine transparency. Prompt A below
is that prompt with the failures above turned into explicit constraints.

---

## Prompt A — the full sheet

```
A single sheet of exactly 10 flat vector app icons for a children's drawing
app, arranged in a strict 5x2 grid on a fully TRANSPARENT background, even
spacing, each icon centred in its own invisible square cell.

Exactly these 10 icons, in this exact order, each appearing EXACTLY ONCE:
1. Undo — a thick arrow curving to the left over a short horizontal tail
2. Redo — the same arrow mirrored, curving to the right
3. Paintbrush — a chunky round-tipped brush at a slight diagonal, a small
   coloured blob of paint at the tip, the blob TOUCHING the bristles
4. Eraser — a fat rounded rubber block at a slight diagonal, one corner
   lighter as if worn
5. Paint bucket — a bucket TIPPED far over to the right, roughly 45 degrees,
   with a thick continuous stream of paint pouring out of its rim down into a
   small puddle below. The stream must physically CONNECT the bucket's rim to
   the puddle as one unbroken shape. No gap, no separate floating droplet.
6. Gallery — three overlapping rounded rectangles like stacked pictures, the
   front one showing a tiny simple landscape
7. New picture — a bold plus sign inside a rounded square outline
8. Colour palette — an artist's palette with four round colour wells and a
   thumb hole
9. Save — a downward arrow landing on a short horizontal line
10. Share — three dots forming a triangle, joined by two lines

Style: bold flat vector, thick uniform strokes about 8 percent of the icon
width, fully rounded stroke caps and corners, no thin details, no gradients,
no drop shadows, no textures, no 3D, no skeuomorphism, no text or letters.

Colour: each icon in a single solid dark charcoal (#2B2B2B) EXCEPT one small
accent element per icon, which is one saturated colour. The accents are: the
brush's paint blob, the bucket's pouring stream and puddle, the palette's
wells, and the plus sign. Accent colours ONLY from: red #E53935, blue #1E88E5,
green #43A047, yellow #FDD835. Use the SAME colour for the same element across
the sheet — the plus is one single colour, not different colours in different
tiles.

Every icon must read instantly at 48x48 pixels: chunky silhouettes, large
negative space, nothing thinner than the main stroke weight. Friendly and
toy-like but not babyish — confident geometric shapes, no cartoon faces, no
outlined doodles.

Identical optical weight and size across all 10 icons, as if drawn by one
designer in one sitting on a shared grid.

TRANSPARENT background — alpha channel, not white. Output PNG with
transparency. No frames, no labels, no captions, no numbers, no shadows, no
mockup, no device, no hands, no duplicate icons, no alternative versions of
the same icon.
```

---

## Prompt B — bucket only, if A's bucket still fails

Generate this alone, large, and judge it **after** shrinking it to 96 px.

```
One single flat vector icon on a fully transparent background: a paint bucket
pouring.

The bucket is tipped far over to the right, about 45 degrees, mouth facing
down-right. A thick unbroken stream of blue paint flows from the lower rim and
widens into a rounded puddle beneath. The stream is one continuous shape that
touches the rim at the top and the puddle at the bottom — bucket, stream and
puddle read as a single connected silhouette.

The bucket body is solid dark charcoal #2B2B2B with a simple trapezoid shape,
wider at the mouth. A thin charcoal handle arcs over the top, drawn thick
enough not to disappear when the icon is small.

The paint — stream and puddle together — is solid blue #1E88E5 and is the only
coloured element.

Bold flat vector, thick rounded shapes, no gradients, no shadows, no outline
around the whole icon, no texture, no 3D, no text.

It must be unmistakably "pouring paint" when shrunk to 48x48 pixels: the
stream must be at least as thick as the bucket's wall, and the puddle wide
enough to survive downscaling. Nothing thin, nothing detached, no small
droplets floating in space.

Transparent background, PNG with alpha, single icon centred, nothing else in
frame.
```

---

## How to judge the result — do this before accepting it

The failure in round 1 was only visible after downscaling. So:

```bash
# crop one icon out of the sheet and look at it at real toolbar size
python3 - <<'PY'
from PIL import Image
im = Image.open("sheet.png").convert("RGBA")
W, H = im.size
cw, ch = W // 5, H // 2
col, row = 4, 0          # 0-indexed; bucket is column 5, row 1
tile = im.crop((col*cw, row*ch, (col+1)*cw, (row+1)*ch))
flat = Image.alpha_composite(Image.new("RGBA", tile.size, (255,255,255,255)), tile)
flat.convert("RGB").resize((96, 96), Image.LANCZOS).save("check-96.png")
PY
```

Then ask, at 96 px and without knowing the answer:

- **Is it pouring?** If the drop is separate from the bucket, it reads as a
  bucket next to a dot. Reject.
- **Does the handle survive?** If it turns into a blob, the bucket looks like a
  pot. Reject.
- **Can you tell brush from eraser** by silhouette alone? They are the two most
  similar shapes in the set.

## Notes for whoever runs it

- **Ask for the sheet, not ten separate images.** A per-icon run drifts in
  stroke weight and the toolbar ends up looking assembled from parts.
- Square aspect ratio (`--ar 1:1` in Midjourney), highest quality setting.
- **Insist on real transparency.** Only one of the four round-1 outputs had an
  alpha channel; the rest need white keyed out, which leaves fringes.
- Regenerate the whole sheet rather than patching one icon — consistency across
  the set matters more than any single icon being perfect. The exception is the
  bucket, which is worth a dedicated run (Prompt B) because it carries the most
  meaning.

## Turning the sheet into assets

1. Cut the grid into 10 squares.
2. Trace to SVG (Inkscape: Path → Trace Bitmap, or `vtracer`). Flat single
   colour traces cleanly; that is why the prompt forbids gradients.
3. Import each SVG via Android Studio **File → New → Vector Asset**, which
   writes `res/drawable/ic_*.xml`.
4. Vector drawables scale across densities on their own — the same problem
   issue #2 was about, avoided rather than solved per-dpi.

Names, matching the order above:

```
ic_undo   ic_redo   ic_brush   ic_eraser   ic_bucket
ic_gallery   ic_new   ic_palette   ic_save   ic_share
```

## Do not drop the labels from the UI

Replacing the text buttons with icons alone would be a regression twice over:

- **Accessibility.** Every control currently carries a `contentDescription`,
  which is what TalkBack reads *and* what makes the device tests able to find
  the buttons at all. Keep it on the icon buttons.
- **Learnability.** A 6-year-old does not know that a tipped bucket means
  "fill" — that is exactly why round 1's bucket failed. Icon **above** a small
  label is the safer layout. The label can be dropped later once the icons are
  learned, if ever.

Save and Share are in the sheet because export is coming (issue #3), not
because the toolbar needs them today.
