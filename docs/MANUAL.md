# PenPop — Manual

A drawing app for a tablet and a stylus, made for a child.

This manual was written by reading the source. Where the code does not settle a
question, it says so rather than guessing.

The app's interface is in German; this manual is in English, like every other
persisted file in this label.

---

## What it is for

Drawing, and colouring in what you have drawn.

The app exists because bucket fill in comparable open-source apps does not work
reliably on hand-drawn shapes — the colour either leaks across the whole picture
through a one-pixel gap in the outline, or stops at the soft edge of a line and
leaves a white halo. A child cannot colour a picture that way. Here, filling
reliably is the point of the app rather than a feature on the list.

---

## Drawing

| Gesture | Effect |
|---|---|
| **Draw with one finger or the pen** | Draws with whatever tool is chosen |
| **Two fingers** | Zoom and move the picture, up to eight times magnification |
| **Tap with the bucket** | Fills the area you tapped |
| **Tap with the pipette** | Picks up the colour you tapped, then hands back the tool you were using |

Resting your hand on the screen is handled: when the system cancels a touch as a
palm, the stroke it started is taken back rather than left on the picture.

**Putting two fingers down cancels the stroke you were drawing** rather than
finishing it, so starting a zoom never leaves a stray mark.

If a fill would cover most of the picture, the app asks first — *"Fast alles
wurde gefüllt"* — so a mis-tap does not wipe out the drawing.

A fill over a large area takes a moment — about a second for a whole page on
the tablet — and the picture dims with a turning circle while it works. The
app ignores taps until it finishes, which is why it says so rather than simply
going quiet. Small fills complete too quickly to show anything.

While you are drawing, the tool rail slides out of the way to give the picture
the full width of the screen.

---

## The tools

Down the right-hand side:

- **Pinsel** — the brush
- **Radierer** — the eraser, which erases to transparent rather than painting
  white over the top
- **Eimer** — the bucket
- **Farbe aufnehmen** — the pipette: tap anywhere on the picture and that colour
  becomes the current one. It picks what you can see, so a tap on an outline
  picks the outline's colour, and a tap on bare paper picks the paper. The
  picture itself is not changed.
- **Text** (the "Aa" button) — write a word onto the picture. Tap where it should
  start, type, choose one of four sizes at the top, and press the tick. The
  word has the colour you are drawing with. Until the tick, the word is still
  editable; a tap outside it puts it down and starts a new one there, and the
  cross throws it away. Changing tool, undo, saving or leaving the app also put
  it down, so a typed word is never lost. A word is one step of **Zurück**. The
  picture lifts above the keyboard when it would otherwise be covered.
- **Strichstärke** — a slider for line thickness, from very fine to very thick
- **Twelve colours**, always visible
- **Mehr Farben** — a colour mixer, if none of the twelve will do
- **Gerade Linie** — makes the next stroke a straight line
- **Formen** — a rectangle, a circle or a triangle instead of a freehand stroke, with
  snapping so a line can be held straight, a rectangle kept square or a triangle made even-sided
- **Pinsel & Werkzeuge** — the brush settings, described below
- **Referenzbild & Vorlage** — draw over a picture or a template

The palette has 24 named colours in total, including **three skin tones** so
that people can be drawn.

Along the top: **Zurück** and **Vor** (undo and redo), **Neu** (a new
picture), **Alles löschen** (clear this one), **Bild sichern** (save, export
and share, all in one place — see below), **Vorlage** (draw over a picture or
template), **Bilder** (the gallery), a light/dark switch, and
**Einstellungen** (settings), set apart at the right-hand end of the row.
Holding any of these down for a moment shows what it does. While zoomed, a
chip shows the current magnification and offers **Ganzes Bild zeigen** to fit
the picture back on the screen.

Turning the picture between landscape and portrait, and the about box, both
moved into **Einstellungen** — they no longer have their own buttons here.

---

## Settings

**Einstellungen**, at the far right of the top row, is split into two parts.

**Für dich** is light or dark, and a paper colour — white, cream or blue. The
colour applies to the **next** drawing you start. Pictures already made keep
the paper they were drawn on, so changing this never alters a finished drawing;
each one remembers its own.

Drawings made before the app could remember this are on white paper, which is
what they were actually drawn on.

The colour is the paper everywhere it matters: the page you draw on, the
eraser (which rubs out by painting paper colour rather than by making holes),
and the exported picture — an export matches the drawing on screen, not
whatever the setting happens to say now.

**Für Erwachsene** is open too — it is a grouping, not a lock. It holds the
settings that change how the app behaves rather than how it looks:

- **Zoomen mit zwei Fingern** — turn two-finger pinch-zoom off entirely. A
  pinch by accident used to strand the picture at up to eight times its size
  with the buttons off screen; switching this off removes the gesture, not
  just the accident.
- **Stift-Druck auswerten** — whether a pressure-sensing stylus is allowed to
  vary the line's width and opacity. Off draws an even line regardless of how
  hard the pen presses.
- **Aufliegende Hand ignorieren** — palm rejection, on by default. A touch too
  large for a fingertip, and a finger that lands just after the stylus was in
  range, are ignored; a fingertip still draws. The passive pen cannot be told
  from a palm. Switch it off if a finger that should draw is being ignored.
- **Glättung** — how much the app steadies a shaky line, remembered between
  sessions.
- **Papiermuster** — choose plain paper, lines, squares, big squares, dots or a triangle grid.
  It applies to the open drawing immediately, is remembered with each drawing, and is
  printed on the paper rather than drawn: the bucket fill ignores it, the eraser leaves
  it in place, and it exports with PNG and SVG.
- **Werkzeuge zeigen** — which of Formen, Vorlage and Bild sichern appear at
  all. Switching one off removes it immediately, which is a way to simplify the
  app for a younger child without taking anything away permanently. Undo, redo,
  clear and the gallery cannot be hidden: a child needs a way back from a
  mistake, and the settings are reached through that bar.
- **Bild drehen** — turn the picture between landscape and portrait. Not shown on a tablet
  with Android 16 or newer, where the system turns the picture with the tablet and ignores
  the request.
- **Über PenPop** — the about box.
- **Alles zurücksetzen** — deletes every picture and resets every setting, the
  app colour included. **This also puts the app back in light mode**, because
  the theme and the rest of the settings share one preferences file; there is
  no way to reset one without the other. It asks before doing it, and there is
  no undo afterwards.

There used to be a 4-digit PIN in front of this section. It came out because it
hid the settings from the adult more reliably than from the child: the zoom
switch went unfound behind it.

Most of what is here is a setting you can simply put back. **Alles
zurücksetzen** is the exception: it deletes every drawing, and the confirmation
is the only thing standing between a curious child and an empty gallery.

---

## Brushes and pressure

**Pinsel & Werkzeuge** opens the brush settings:

- **Pinselart** — five brushes: **Filzstift** (the pen), **Malpinsel** (a soft
  wet brush for washes and large areas), **Bleistift** (pencil), **Kohle** (soft,
  grainy charcoal) and **Füllfederhalter** (calligraphic ink with an angled nib,
  so the line thickens and thins with direction)
- **Größe** — how thick the line is
- **Deckkraft** — how solid the colour is, from faint to fully opaque
- **Glättung (Zitterschutz)** — smoothing, from **Aus (0%)** to **Maximal
  (100%)**, off by default so the line is exactly where the pen is. Turn it
  up if a hand shakes and the line should not

**A stylus that senses pressure will vary the line by itself** — press harder
for a thicker, more solid stroke, lighter for a thinner, fainter one. A finger
or a stylus with no pressure sensing simply draws an even line.

---

## Drawing over a picture

**Referenzbild & Vorlage** puts a picture behind the drawing to trace or copy:

- **Eigenes Foto / Bild laden** — choose a photo or picture from the tablet
- Or pick one of the built-in templates
- **Vorlage anzeigen** turns it on and off, and its visibility can be turned
  down so it sits faintly behind the drawing
- **Platzierungsmodus** decides how it is fitted to the page
- **Entfernen** takes it away again

The reference is only something to look at. It is never drawn into the picture
and never becomes part of it, unless you ask for it when exporting.

---

## How a picture is built

Two layers, one above the other: the outline on top, the colour underneath.

This is why filling can never damage a drawing — the colour goes *under* the
lines, so no fill can ever eat the picture you drew. A test in the project
checks that the outline layer is byte-for-byte unchanged after every fill.

---

## Saving and sharing

**Your work saves itself.** About a second after you stop drawing, every fifteen
seconds while there is still something unsaved, and again whenever the app goes
into the background.

**Bilder** opens a grid of everything you have made, plus a tile for starting a
new one. Tap a picture to carry on with it.

**Bild sichern**, at the top, is where saving, exporting and sharing all live
now — they used to be three separate buttons, one of which (a plain "save")
had nothing behind it once autosave existed. It opens the same export choices:

- As **PNG** (full picture quality, keeps transparency) or **SVG** (lines as sharp
  vector paths where the drawing allows it; fills and text stay pictures)
- **Papierhintergrund** puts paper behind it — in whichever colour the settings
  are set to — instead of leaving it see-through
- **Vorlage/Referenzbild einbetten** includes the reference picture, if one is
  being used — off by default, so a traced template is not saved by accident
- **In Galerie speichern** puts it in the tablet's own picture gallery, under
  *Pictures/PenPop*, where any other app can find it; or **Teilen** hands it
  straight to the share sheet

Saving to the gallery needs no permission; PenPop asks for none at all.

---

## What is saved, and where

All of it in the app's own private storage on the tablet:

- Each drawing as its two layers plus a small preview image, and a short
  description of the picture's size and layers
- Which drawing you had open last

The shared PNG is written to a single file that is overwritten each time you
share. There is no name, no date, no location and no camera information attached
to anything.

---

## Not built yet

Pictures **cannot be deleted from the gallery**. **Alles löschen** clears only the
picture you have open (and **Zurück** takes that back); the others stay.
