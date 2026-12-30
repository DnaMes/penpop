# PenPop user manual

PenPop is a drawing app for an Android tablet and a stylus, made for children and
for the adults who sit next to them. This manual is for both.

- Deutsche Fassung: [MANUAL.de.md](MANUAL.de.md)
- Back to the project page: [README](../README.md)

The button names in this manual are the ones the **English** interface shows. The
app follows the tablet's language, so a German tablet shows German names; the
German manual lists those.

## Contents

1. [Before you start](#before-you-start)
2. [Getting started](#getting-started)
3. [The screen](#the-screen)
4. [Drawing](#drawing)
5. [Colouring in: the bucket fill](#colouring-in-the-bucket-fill)
6. [Shapes, text and mirror drawing](#shapes-text-and-mirror-drawing)
7. [Layers (Pro)](#layers-pro)
8. [Templates and reference pictures](#templates-and-reference-pictures)
9. [Pictures, saving and the gallery](#pictures-saving-and-the-gallery)
10. [Saving and sharing a picture](#saving-and-sharing-a-picture)
11. [Settings](#settings)
12. [Troubleshooting and questions](#troubleshooting-and-questions)
13. [Privacy and permissions](#privacy-and-permissions)

---

## Before you start

PenPop works fully offline. It asks for **no permissions** and has no network
access (see [Privacy and permissions](#privacy-and-permissions)). Your drawings
stay on the tablet, in the app's own storage.

Three things a grown-up should know before the first drawing:

- **Android backup is off.** A drawing is not copied to a cloud account and does
  not move to a new tablet. Uninstalling PenPop deletes every drawing. To keep a
  picture, save it to the gallery or share it (see [Saving and sharing](#saving-and-sharing-a-picture)).
- **Updates keep the drawings**, as long as the new version is signed with the same
  key as the one installed. A reinstall with a different key removes them.
- **Reset everything** (in the grown-up settings) deletes every picture. It asks
  first, and it cannot be undone.

---

## Getting started

### Install

Download `penpop-<version>.apk` from the
[Releases page](https://github.com/DnaMes/penpop/releases). Before you install it,
check the file against `SHA256SUMS` from the same release:

```sh
sha256sum -c SHA256SUMS --ignore-missing
```

Open the APK on the tablet. Android asks once for permission to install from this
source. PenPop needs no permissions after that.

### First start

PenPop first plays the erdlabs mark (once per installation), then the PenPop logo
on each start. A tap skips it.

Then the app asks **"Who is drawing today?"**

![The start dialog: Kids or Pro](manual/01-workspace.png)

- **Kids** — the simple workspace: the drawing tools, colours, templates and saving.
- **Pro** — everything in Kids, and in addition the **Layers** button.

Tick or untick **"Always ask when starting PenPop"**. When it is ticked, the
question comes up on every start. When it is not, PenPop starts in the mode you
chose last.

You can change the mode later: **Settings > For grown-ups > Pro mode: layers**, or
**Switch mode (Kids / Pro)**.

| | Kids | Pro |
|---|---|---|
| Brushes, eraser, fill, colours, text, shapes | yes | yes |
| Templates and reference pictures | yes | yes |
| Layers button | no | yes |

---

## The screen

![The drawing screen with a finished house](manual/02-overview.png)

**Top bar**, from left to right:

- **Back** and **Forward** — undo and redo. A tap takes back the last step; tap
  again to go further back.
- **New** — starts a new empty picture. The one you were drawing stays in
  **Pictures**.
- **Clear everything** — empties the picture you have open. You are asked first,
  and Back takes it back.
- **Save picture** — saves or shares the picture ([see below](#saving-and-sharing-a-picture)).
- **Template** — puts a picture behind your drawing to trace.
- **Pictures** — the gallery of every picture you have made.
- **Layers** — only in Pro mode.
- The **light / dark** switch.
- The **size slider** with the current size in dp.
- **Full screen** — only the paper; colours and tools come to the pen ([see below](#full-screen)).
- **…** at the far right — **Settings**.

**Tool rail**, down the right-hand side: the brush, the eraser, the bucket fill,
the colour tools, the text tool and the shapes. Below them are the quick colours
and the **More colours** button.

While you are drawing, the tool rail slides away to give the picture the full
width of the screen. **Hide the menus while drawing** (grown-up settings) also
hides the bars while a stroke is in progress.

---

## Drawing

Draw with a finger or a stylus. Two fingers zoom and move the picture (up to
eight times magnification) unless **Zoom with two fingers** is switched off in
the grown-up settings. While the picture is zoomed, a chip shows the magnification
and **Show the whole picture** brings it back to the full page.

A resting hand is ignored by default (see [Settings](#settings)).

### Brushes

Tap the **brush** on the rail to draw with it. Tap it again while it is selected to
open the brush menu, which lists the five brushes:

![The brush menu, with the mirror switch and size settings](manual/05-brush-menu.png)

| Brush | What it draws |
|---|---|
| **Pen** | A solid marker with an even width |
| **Paintbrush** | A soft brush with gentle, wet edges |
| **Pencil** | A fine pencil with a light texture |
| **Charcoal** | Soft and grainy |
| **Fountain pen** | Calligraphic ink with an angled nib, so the width changes with the direction of the stroke |

Below the brushes are **Mirror drawing** (see [Shapes, text and mirror drawing](#shapes-text-and-mirror-drawing))
and **Size, opacity, smoothing**, which opens the brush dialog:

- **Size** — how thick the line is, in dp.
- **Opacity** — how solid the colour is, from faint to fully opaque (100%).
- **Smoothing (tremor reduction)** — steadies a shaky hand. It is **off** by
  default, so the line is exactly where the pen is. Turn it up if a hand shakes
  and the line should not. Higher smoothing can lag behind a fast stroke.

A stylus that reports pressure varies the line by itself: press harder for a
thicker, more solid stroke. **Use pen pressure** in the grown-up settings turns
this off, for an even line whatever the pen does. A finger, or a stylus without
pressure, always draws an even line.

### Colours

The rail shows quick colours, always visible. **More colours** opens the colour
picker, with three tabs:

![The colour picker: palettes](manual/06-colour-wheel.png)

- **Colour wheel** — drag around the wheel, and set the brightness.
- **Colour area** — a square of colours to pick from.
- **Palettes** — standard colours, pastel and natural colours, and shades and skin
  tones. The hex code can also be typed in.

Tap **Apply** to use the colour.

### Eraser

The eraser rubs out whatever is under it, on every layer: the outline and the
colour. Removed areas become transparent, so the paper shows through. Draw over
what should go.

### Colour tools

The **colour tools** button groups two tools that work on colours already on the page:

- **Pick colour** (the pipette) — tap a spot in the picture, and its colour becomes
  the current one. The picture is not changed, and your last tool comes back by itself.
- **Swap colour** — tap a colour in the picture, and everything painted in that
  colour changes to the colour you chose, at once.

### Undo and redo

**Back** and **Forward** step through your strokes, fills, shapes and text. Tap
**Back** again to go further. **Clear everything** can be taken back as well.

---

## Colouring in: the bucket fill

Choose the **bucket** (Fill) and tap an enclosed area. It fills with the current
colour.

![Before the fill: an outline](manual/03-outline.png)

![After the fill: every closed area coloured in](manual/04-filled.png)

The fill is built for hand-drawn outlines, which are rarely perfect:

- **Small gaps are closed.** A fill reaches through a small opening in the line,
  so a pencil line that does not quite meet still keeps the colour inside. The gap
  it can close is only a few pixels wide, so an opening that is clearly visible is
  not closed.
- **The edges are filled too.** The colour runs under the soft edge of a line, so
  no white ring is left between the colour and the outline.
- **The colour goes under the lines.** The outline is kept on its own layer, so a
  fill cannot damage what was drawn.
- **A fill that would cover most of the picture asks first.** When a colour would
  cover more than half the page, PenPop asks *"Almost everything got filled"* and
  gives the percentage: *"… % of the area would be filled. Really?"* Tap **No** if it
  is a mistake. A fill over a large area can take a moment.

If the colour escapes through a gap, tap **Back**, draw a short line across the
opening with the pen, and fill again.

After a very large fill a **Back** button floats over the picture for one-tap
recovery. It goes away when you draw, undo, redo, clear everything, or start or open
another picture.

---

## Shapes, text and mirror drawing

### Shapes

The **shapes** button on the rail opens a small menu: **Line**, **Rectangle**,
**Circle** and **Triangle**. Drag on the picture to draw one.

- **Snapping** (on by default) straightens lines and evens out rectangles and
  circles.
- **Snap to points** (on by default) makes a new line or shape catch on the ends
  and corners of what is already drawn, so the pieces join.

Both can be switched off from the shapes menu.

### Text

![Text on the picture: four sizes and the tick to place it](manual/08-text.png)

Choose the **text** tool, tap where the text should start and type. Choose one of
four sizes at the top: small, medium, large or huge. The word takes the colour you
are drawing with. Press the **tick** (Place the text) to put it on the picture, or
the **cross** (Throw the text away) to remove it.

### Mirror drawing

Mirror drawing copies every brush stroke to the other side of the page, like the
wings of a butterfly. Switch it on in the brush menu. It is off by default.

![A butterfly made with mirror drawing](manual/17-mirror.png)

Mirror drawing covers **brush strokes**. The bucket, shapes, text and the eraser are
not mirrored. A fill goes where you tap, and the other half has its own outline to
colour in.

---

## Layers (Pro)

Layers are available in **Pro** mode. The **Layers** button opens the list.

![The Layers dialog: Words, Lines and Colour, with room for four more](manual/10-layers.png)

- **Words** holds text. **Lines** holds the outline. **Colour** holds the fills.
  The Colour layer always lies under the lines, and fills always go to it.
- **Add a layer** adds up to four layers of your own, so the total is at most seven.
- Each layer can be **shown or hidden**, its **opacity** can be turned down, and
  the layers you added can be **moved up or down** or **deleted**.
- The layer marked **Draw on** is the one your strokes go to. Strokes always go to
  that layer.

PNG export flattens the layers into one picture. SVG export keeps them.

---

## Templates and reference pictures

The **Template** button puts a picture behind your drawing, to trace or copy.

![The template dialog: load a photo, or choose one of the 30 templates](manual/11-template.png)

- **Load your own photo / picture** — choose a picture from the tablet.
- **Choose a tracing template** — there are 30 built-in line drawings, from a kitten
  and a space rocket to a hot-air balloon and a dolphin.
- **Placement mode** decides how the picture is fitted:
  - **Fit** — the whole picture, centred.
  - **Fill** — the screen, centred; parts at the edges are cropped.
  - **Side by side** — placed at the left or top, so you can draw beside it.
- **Opacity** — 10% (faint), 50% (ideal for tracing) or 100% (strong).
- **Show template** turns it on and off. **Remove** takes it away.

The template is on a protected background layer. You cannot paint over it or delete
it by accident. It is never part of the drawing, unless you choose **Include
template in export** when saving.

---

## Pictures, saving and the gallery

**Your work saves itself.** About a second after you stop drawing, again every
fifteen seconds while something is unsaved, and whenever the app goes into the
background. A drawing that cannot be saved shows a message, and PenPop tries again
while you keep drawing.

**Pictures** opens a grid of everything you have made, with a **+** tile to start a
new one. Tap a picture to carry on with it.

![The gallery: a new-picture tile and the pictures you have made](manual/12-gallery.png)

- **New** starts a new picture and keeps the old one in Pictures.
- **Pictures cannot be deleted one by one** in the app. To remove every picture,
  use **Reset everything** in the grown-up settings.

If a picture cannot be opened, PenPop leaves its file untouched and starts a new
page, with a message that says so. A damaged picture is never overwritten.

---

## Saving and sharing a picture

Tap **Save picture**. The dialog offers two file formats and a few options:

![The save dialog: PNG or SVG, paper background, save to gallery or share](manual/13-save.png)

- **PNG (high picture quality)** — a lossless picture for printing, the web or
  photos.
- **SVG (layers kept)** — lines are kept as sharp vector paths where the drawing
  allows it. Fills, text and templates stay pictures.
- **Paper background** — on: the paper colour from the settings is saved behind the
  drawing. Off: the background is transparent.
- **Include template in export** — only shown when a template is in use. Off by
  default, so a traced template is not saved by accident.
- **Save to gallery** — puts the picture in the tablet's gallery, in
  *Pictures/PenPop*, where other apps can find it. No permission is needed for this.
- **Share** — hands the picture to the share sheet.

After an SVG export, PenPop says whether the lines were saved as vector paths. If
they were saved as a picture, it says why: the drawing is older than the vector
format, a colour was changed by area, or the drawing could not be checked.

---

## Settings

Tap **…** at the far right of the top bar. The settings have two parts.

### For you

- **Light or dark** — the colours of the app around the picture.
- **Paper colour** — White, Cream or Blue. The colour applies to the next picture
  you start. Pictures already made keep the paper they were drawn on.
- **Paper pattern** — Plain, Lines, Squares, Big squares, Dots or Triangles. It is
  printed on the paper, so the fill ignores it and the eraser leaves it in place.

![The settings: light or dark, paper colour and pattern](manual/14-settings.png)

### For grown-ups

![The grown-up settings: zoom, pro mode, startup question, pinning and more](manual/15-settings-grownups.png)

- **Zoom with two fingers** — on by default. Turn it off to remove the pinch gesture
  entirely.
- **Pro mode: layers** — shows or hides the Layers button.
- **Ask for mode at startup** — whether the Kids / Pro question comes up on start.
- **Switch mode (Kids / Pro)** — opens the mode question again.
- **Pin the app on screen** — uses Android's screen pinning, so the child cannot leave
  PenPop by accident. Leave the pinned app with the system's unpin gesture; the
  gesture depends on the Android version.
- **Hide the menus while drawing** — off by default. When on, the bars disappear
  while a stroke is in progress.
- **Use pen pressure** — on by default; see [Brushes](#brushes).
- **Ignore a hand resting on the screen** — palm rejection, on by default. A touch
  too large for a fingertip, and a finger that lands just after the stylus was near
  the screen, are ignored. A fingertip still draws. The passive two-ended pen is
  indistinguishable from a palm, so if a finger that should draw is ignored, switch
  this off.
- **Smoothing** — the same setting as in the brush dialog.
- **Show tools** — switch off **Shapes**, **Template** or **Save picture** to hide
  them. This simplifies the screen for a younger child, and nothing is lost: each
  can be switched back on.
- **Turn the picture** — switches between landscape and portrait. It is not shown on
  Android 16 and later, where the system turns the picture with the tablet.
- **About PenPop** — the version and the licence.
- **Reset everything** — deletes every picture and resets every setting, including
  the light or dark mode, which is stored with them. It asks first. There is no
  undo.

### Full screen

The four corners at the right of the top bar leave only the paper on the screen. **Hold
the pen still** for a moment and a palette opens right there: back and forward, size,
brushes, eraser, fill, text, shapes and colours. Pick something, or tap beside the
palette, and it closes. The small tab at the right edge and the Back gesture open it too.
A finger can call the palette as long as no pen is in use.

Full screen also pins PenPop with Android's screen pinning, so a child does not end up in
another app. Android asks you to confirm this. To leave, open the palette and **hold**
the button **Hold to leave full screen** until it has filled up.

![Full screen: only the paper, with the palette open at the pen](manual/18-full-screen.png)

---

## Dark mode

The light / dark switch in the top bar changes the look of the app. It does not
change the paper colour, and it does not change your drawings. The same choice is
under **Settings > For you**.

![Dark mode: the app is dark, the paper stays white](manual/16-dark-mode.png)

---

## Languages

PenPop has a German and an English interface. It follows the language of the tablet.
On any other language, it shows English.

---

## Troubleshooting and questions

**The colour leaked out of a shape.** Tap **Back**. Draw a short line across the
opening with the pen, then fill again. Only small openings are closed.

**A fill covered almost the whole page.** Answer **No** in the question PenPop asks,
or tap **Back**.

**A finger does not draw.** Under **Settings > For grown-ups**, switch off **Ignore
a hand resting on the screen**. A finger can then draw, but a resting palm may too.

**The picture is zoomed and the buttons are gone.** Tap **Show the whole picture**
on the chip at the top. To stop the pinch zoom completely, switch off **Zoom with two
fingers** in the grown-up settings.

**The bars are hidden.** You are in full screen. Tap the small tab at the right edge and
hold **Hold to leave full screen**.

**A tool is missing.** Under **Settings > For grown-ups > Show tools**, switch it on.

**The Layers button is missing.** Layers appear in Pro mode only. Turn on **Pro mode:
layers** in the grown-up settings.

**The app shows a line as a picture in the SVG.** That is intended. The notice after
saving says why: the drawing is older than the vector format, a colour was changed by
area, or the drawing could not be checked.

**The pen does not erase.** The passive two-ended pen reports the same signal from both
ends, so the flip to erase does not work. Use the **eraser** button.

**The bars disappear while I draw.** That is **Hide the menus while drawing**, which is
on in the grown-up settings. The bars come back when the stroke ends.

**I reinstalled and the drawings are gone.** A reinstall with a different signing key, or
an uninstall, removes the drawings: Android backup is off. Save important pictures to
the gallery before you reinstall.

**I want to remove one picture.** The app cannot delete a single picture from the
gallery. Save a copy first if it matters. **Reset everything** deletes every picture.

**The rotation button is missing.** On Android 16 and later the system turns the picture
with the tablet, so the app does not show the button.

---

## Privacy and permissions

PenPop asks for no permissions and has no network access. Its privacy statement is in
[PRIVACY.md](../PRIVACY.md).
