# Changelog

All notable changes to this project.

Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).
Versioning: [Semantic Versioning](https://semver.org/), as the label's versioning policy describes it.

The app's interface is in German; this changelog, like every other persisted
file in this label, is in English.

## [Unreleased]

## [0.10.0] — 2026-12-30

### Added

- **Full screen with a pen palette.** Only the paper is on the screen. Hold the pen still and colours, brushes, tools, size, back and forward open right there. Full screen pins the app, and only a held button leaves it. It replaces "Lock paper". (#13)

### Changed

- **Thinner bars.** The top bar is 40 dp instead of 52 dp and the tool rail 48 dp instead of 72 dp. Android's status and navigation bars stay hidden until you swipe them in. (#13)

### Fixed

- **PenPop no longer starts over when you come back to it.** Opening it from its icon could put a second start sequence and a second drawing screen over the open picture. A narrow split-screen window or a new font size no longer rebuilds the screen, and if Android ended the app in the background, tool, colour, size and full screen come back. Undo steps are lost in that last case. (#12)
- **The paper lock could not be left on some tablets**, because Android's own window handle covered the only way out. (#13)

## [0.9.2] — 2026-12-28

### Fixed

- **"Reset everything" cannot bring back the open picture on pause.** The paired drawing ID is now cleared before deleting files, so pausing the app during a reset cannot write the old drawing back.
- **Shared export files no longer pile up or survive a reset.** Sharing now replaces a single fixed export file (`PenPop_export.png` or `PenPop_export.svg`) instead of creating a new temp file each time, and "Reset everything" clears the export folder as well.

## [0.9.1] — 2026-12-14

### Fixed

- The smoothing label in the brush menu read "Off (0%%)" and "Maximum (100%%)"; it now shows a single percent sign. (#3)
- The brush menu no longer cuts off the smoothing slider on a wide, short screen; the menu scrolls when it does not fit. (#4)
- A picture you saved and reopened no longer gets a blank strip along its right edge where the colour stopped short. Reopened pictures keep the paper size they were made with. (#5)
- The floating "Back" button after a very large fill now disappears when you start a new picture, open another one, redo or clear. (#6)
- The start question no longer promises that Pro unlocks reference images and detailed controls; both are in Kids too. Pro adds layers. The mirror-drawing tip now says it copies brush strokes.

### Documented

- Mirror drawing copies brush strokes only; the bucket is not mirrored. This is on purpose and is now in the manual. (#7)

## [0.9.0] — 2026-12-14

### Changed

- License policy: apps are GPL-3.0-or-later; the copyright holder is unified to "André Semek (erdlabs)" in the LICENSE notice, README and file headers. The license is unchanged; the LICENSE file is the official GPL-3.0 text. Released versions keep the license they shipped under.
- **The app fits the window instead of pinning itself to landscape.** The manifest no
  longer opts out of Android 16's restricted-resizability rule, so a tablet can show
  PenPop in portrait and in split screen. The tool rail picks its layout from the
  window: a portrait tablet keeps the roomy one-column rail with all twelve quick
  colours, a narrow split-screen window keeps the rail one column wide so the paper
  keeps its room, and the top bar's controls scroll only when they do not fit. The
  paper is sized for the window rather than for the display, so a split-screen window
  has no dead bands. On an Android 16 tablet, where the platform ignores an
  orientation request, the "rotate" setting is hidden rather than left as a control
  that does nothing. The brush-size slider no longer reaches over the rail in a narrow
  window, and the "Wer malt heute?" dialog keeps its cancel button whole. (#67)

### Fixed

- **An existing install no longer replays the erdlabs intro after updating.** Version 0.8.1
  kept the "intro seen" flag in its own preferences file; it is now read once and moved to
  the current one.
- **The "rotate" setting is judged by the display, not the window.** In split screen the
  window is narrower than the tablet, so on Android 16 the setting could stay visible
  although the platform ignores the request. The check now uses the display's size. (#91)
- **A picture survives the tablet running out of battery while it is saved.** Each file
  of a saved picture is now forced onto the storage before it replaces the old one, so a
  power loss right after a save can no longer leave an empty file in place of the picture.
  A save that is cut off half-way is finished the next time the picture opens, so it loads
  as the newer version in one piece instead of a mix of old and new layers. (#83)
- **"Reset everything" really deletes everything.** A save that was running or waiting at
  that moment could write the old pictures back after they were deleted. It no longer can.
  (#83)
- **The layer buttons are read out by screen readers.** Move up, move down and delete
  in the layers panel were only the symbols ▲ ▼ ✕; they now say what they do and for
  which layer, in German and English. (#85)
- **A picture too big to export shows a message instead of closing the app.** Running out
  of memory while saving to the gallery or sharing is now reported like any other failed
  export. (#83)

## [0.8.1] — 2026-11-17

### Fixed

- **The last strokes are saved when you leave the app.** Pressing back or switching
  away saves twice in quick succession, and the second save could be cut off while the
  first was still writing. Both now finish. (#83)
- **Night mode and a connected keyboard no longer restart the drawing screen.** Switching
  the system's dark mode or attaching a keyboard recreated the screen and could race a
  save against a load. (#83)
- **Failure notices are plain sentences.** When saving to the gallery or sharing failed,
  the notice showed the system's English error text, even on a German screen. It now says
  "Das Bild konnte nicht gespeichert werden." or "…nicht geteilt werden." (#83)

### Changed

- **Smaller app.** An unused graphics library (`androidx.graphics:graphics-core`) is no longer
  bundled. (#85)

## [0.8.0] — 2026-11-16

### Fixed

- **A picture is never replaced by a blank page while it opens.** Leaving the app or
  locking the screen at the moment a saved picture was still loading could save the
  empty stand-in over it. (#79)
- **A picture that cannot be read is left as it is.** It used to be opened as a blank
  page under the same name and then overwritten by the next save. Now PenPop keeps
  the files, starts a new page and says so. (#79)
- **Sharing says when it fails.** A share that could not produce its file used to
  close the dialog and do nothing; it now shows a notice. (#79)
- **Landscape stays landscape on Android 16 tablets.** Android 16 ignores the
  fixed landscape orientation on tablets for apps targeting API 36; the app now
  opts out with `PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY`. This lasts only
  until the app targets API 37 (required from August 2027), so an adaptive
  layout is tracked separately.

### Changed

- **Release builds need the upload key.** `assembleRelease` and `bundleRelease` read
  it from Gradle properties or environment variables and fail with a clear
  message when it is missing, instead of silently signing with the debug key.
  `-Ppenpop.debugSignedRelease=true` keeps the debug-signed APK for latency
  measurement. See `RELEASE.md`.
- **A shorter start.** The erdlabs mark plays only the first time the app starts
  after installing (3 s, from `mark_master.png`), then the PenPop logo (1.4 s) on
  every start; a tap skips the whole sequence, and with the system's animations
  turned off nothing plays. The version number appears only in Settings > About
  PenPop, which also shows the erdlabs mark (test builds add the build id after
  it). Play Store 512×512 icon generated under `art-source/store/`.
- **Drawings stay on the tablet.** Android backup is switched off, so pictures are
  no longer copied into a Google account backup or onto a new device. Export or
  save to the gallery to keep one. (#60)
- **About no longer carries a "no tracking" line.** The facts stay in the privacy
  policy.
- **No permissions at all.** The storage permission for Android 9 and older is
  gone; PenPop needs Android 10 or later, where saving to the gallery needs none. (#61)

## [0.7.0] — 2026-10-22

### Added

- **Interactive shape repositioning:** When drawing geometric shapes (circle,
  rectangle, triangle, line), releasing the touch leaves the shape in an
  interactive placement mode. Children can drag inside the shape to move it into
  the exact position (e.g. placing a tree crown onto a tree trunk template)
  before confirming with a green checkmark button, discarding with a cross, or
  automatically committing upon starting the next stroke or switching tools.
- **Paper/canvas lock ("Blatt fixieren"):** Distraction-free drawing mode for
  children. Hides the top bar, tool rail, and size picker to prevent accidental
  taps or menu triggers while drawing. Menus can be temporarily revealed without
  shifting the canvas via a downward swipe from the top edge or tapping a discreet
  pull tab, and automatically dismiss after 6 seconds of idle inactivity.
- **Paintbrush tool ("Malpinsel"):** Adds a soft, expressive wet brush with
  feathered bristle edges and responsive pressure dynamics (30% fine tip to 170%
  broad sweep). Children can paint smooth washes and large areas naturally,
  selectable directly from the brush menu on the rail or the brush settings
  dialog.
- **Startup workspace selection ("Kind oder Profi?"):** Interactive mode
  selector on launch allowing children and parents to choose their workspace.
  "Kind" provides an uncluttered, child-friendly workspace with large controls
  and pure drawing fun; "Profi" unlocks all advanced tools (multiple layers,
  reference images, detailed settings). Includes an option to remember the
  choice or always prompt on cold start, and mode switching anytime via settings.
- **Six new child-friendly colouring templates:** Fire engine, excavator,
  stegosaurus, pirate ship, unicorn, and dolphin added to the preset colouring
  templates (`ReferenceTemplates` / `ScenePages`), all code-drawn with closed
  underlays for clean bucket filling and full English and German descriptions.
- **Deflated history compression for flood fills:** Replaces raw 32 MB
  uncompressed before/after dirty region buffers for large fills with fast Deflate
  compression (`CompressedHistoryEntry`), cutting heap usage by up to 1000x and
  preventing catastrophic eviction of earlier drawing strokes from history.
- **Template lineart fencing in bucket fill:** Flood fill now fences against
  dark ink lines on background colouring templates, preventing fills from
  escaping across colouring template outlines.
- **Undoable canvas clear & template retention:** Clearing the canvas now
  preserves any active background colouring template and records an undoable
  compound edit in history, allowing accidental clears to be reversed with Undo.
- **Quick-recovery floating Undo pill:** Automatically reveals the top bar and
  displays a prominent floating "Rückgängig" pill whenever a large fill is
  applied, ensuring immediate one-tap recovery even when the canvas is locked.


## [0.6.0] — 2026-10-06

### Added

- **Ten more colouring pages:** train, hot-air balloon, rainbow, ladybird,
  mushroom house, bear, rabbit, aeroplane, tractor and pizza (24 in all).
- **Pick a colour and swap a colour on one button.** The pipette and "swap colour"
  are now one button, "Colour tools"; tap it and choose which. The button shows
  the one you used last.
- **Twelve quick colours.** Where the rail has room (a tablet), it shows twelve
  colours instead of six — orange, pink, purple, brown, light blue and a skin
  tone join the first six. Small screens keep six.

### Fixed

- **Gallery previews show the drawing's own paper**: cream or blue paper, with its
  lines, squares or dots, instead of always plain white.
- The paper-pattern choices in settings wrap into rows, so they fit a narrow phone,
  and the rings that show where a shape can snap are the same size on every screen.

- **Saving a picture as PNG works again.** It stopped with "failed to open output
  stream" and left nothing in the gallery; vector (SVG) files were not affected.

## [0.5.0] — 2026-10-05

### Added

- **Paper patterns.** In settings, under "Paper pattern", choose plain paper,
  lines, squares, big squares, dots or a triangle grid. It applies to the open
  drawing at once, is remembered with the drawing, and is what new drawings
  start with. It is printed on the paper, not drawn: the bucket fill ignores it,
  the rubber leaves it in place, and it is part of PNG and SVG exports (but not
  of a transparent one).
- **Shapes catch on points.** When you draw a line, rectangle, triangle or circle,
  its start and its end jump onto the ends and corners of what you already drew
  if you come close, shown by a green ring, so you can join lines exactly. It is
  a switch in the shapes menu ("Snap to points"), on by default, and the
  angle magnet next to it now remembers whether you switched it off.
- **A triangle among the shapes.** Open the shapes menu and choose "Triangle".
  Drag down for one that points up, drag up for one that points down. With the
  magnet on, a triangle that is nearly even-sided snaps to exactly even-sided.

## [0.4.0] — 2026-10-05

### Added

- **Pro mode with layers.** A switch in settings ("Pro mode: layers") adds a
  Layers button to the top bar. Up to four extra layers can be added, hidden,
  faded, stacked and deleted, and the brush and shapes draw on the one you tick.
  Colour fills still go to the colour layer, and a layer you add never changes an
  outline. A drawing made in pro mode opens in easy mode with every layer still in
  place; the switch only shows or hides the controls. Off by default.

- **Mirror drawing.** Open the brush menu and switch "Mirror drawing" on: whatever
  you draw with a brush appears on the other side of the page too, across a
  dashed line down the middle. Good for butterflies and faces. One Back takes
  away both halves. It starts switched off each time, and shapes and the rubber
  are not mirrored.

- **Lock mode for grown-ups.** One switch in settings pins the app to the screen,
  so a child cannot swipe out of it. Android asks you to confirm once; the way out
  is Android's own unpin gesture. Nothing inside the app lets go of the pin, not
  even turning the switch off, so the child cannot undo it; the app follows the
  switch the next time it starts fresh.

- **Eight more colouring pages:** a house with a garden, a fish, a car, an owl, a
  sailboat, a robot, an ice cream and a snail. They have lots of small shapes, so
  there is more to fill than on the first six.

### Changed

- **A new start, and a new PenPop logo.** The start now shows the erdlabs logo and
  then the PenPop logo, each fading in and out, and the drawing screen fades in
  after them. Before, on newer tablets the PenPop icon flashed first, then
  erdlabs, then PenPop again. The PenPop logo is redrawn as a clean picture that
  stays sharp on any screen, with a round, glossy colour splat that smiles at
  you; the app icon uses it too, including the one-colour icon some phones
  tint to the wallpaper.

- **Pencil and charcoal look like pencil and charcoal.** They used to be blurred
  lines. Now they have the grain of paper: the pencil is a fine grey speckle, the
  charcoal is dusty and blotchy, and going over the same spot twice makes it
  darker. The pencil is crisper than before and draws as smoothly as the pen. The grain stays with the paper, so it does not move when you zoom or
  when the stroke dries. Saved as a picture it is the same; saved as an SVG the
  line is flat, but at the same overall tone.

- **Lines stay sharp when you zoom in.** Zoomed in, the outline of a drawing used
  to show soft little steps. Now, a moment after you stop moving the picture, the
  lines are redrawn at the screen's own resolution. Drawings made with an older
  version keep the old look when zoomed, because they have no record of how their
  lines were made.

- **A written word stays on top.** Words used to sit under the pen, so a line
  drawn over a name covered it. They now sit above the drawing, and colour still
  runs underneath the letters when you fill. Tap a word with the colour swap to
  recolour it. Older drawings open as before.

- **There is room around the paper now.** The page used to touch the edge of the
  screen, so colouring right up to the edge meant hitting the very last pixel.
  The page sits a little inside the screen, and a line can start next to it and
  run over its edge.

### Fixed

- **Photos load, and a photo that cannot be opened now says so.** Phone photos
  in HEIC format and photos taken sideways could fail or arrive rotated, and a
  failure showed nothing at all. They now open upright, and a picture that still
  cannot be read shows a message instead of silence.

- **Colouring pages no longer get cut off.** The castle's flag and the dino's
  tail touched the edge of their page, and every page filled the whole height
  of the paper. Pages now sit inside a margin, and are never cropped.

## [0.3.0] — 2026-09-25

### Changed

- **Every drawing now keeps a record of how its lines were made.** Nothing looks
  different yet. It is what will let you change the colour of one line, and later
  make a drawing sharp at any size. Drawings you made before are untouched and
  simply have no record.

- **The magnet moved to where it does something.** It only ever straightened
  the shapes — lines, rectangles, circles — but it sat in the tool column all
  the time, lit up, doing nothing while you drew freehand. It now lives in the
  shapes menu, next to the shapes it affects, and remembers whether it is on.

- **All the brushes are behind the brush button now.** Tap the brush to draw;
  tap it again to choose pencil, charcoal, fountain pen or pen, with size,
  opacity and smoothing at the bottom of the same list. The separate slider
  button is gone — it was where the brushes lived, and nothing about it said so.

### Added

- **SVG export keeps your lines as real lines.** In a drawing made with this
  version, saving as SVG now writes the pen lines as shapes you can enlarge
  without limit in a graphics program, and the lines, rectangles and circles as
  proper shapes. Erasing is kept too. Fills and text stay pictures, and pencil
  and charcoal come out as clean flat strokes without their soft grain. Older
  drawings, and drawings where a colour was changed by tapping an area, still
  save their lines as a picture — and the message after saving tells you which
  it was.

- **A written word can have more than one line.** Press Enter and keep writing;
  the next line sits under the first, starting in the same place. The tick
  finishes the word, as before. "Für Mama" no longer means placing two words by
  hand and hoping they line up.
- **Swap a colour after drawing it.** Only what you tapped changes: a black
  flower turns red while the black house beside it stays black. On drawings made
  from now on it goes further: tap one line where two cross and only that line
  changes, not the one it touches. Pick the colour you want, tap the new
  "Swap colour" tool, then tap something in the picture: that thing takes the new
  colour, soft edges and all. Tap an outline and the outline changes; tap a
  coloured area and that area changes. One tap is one step of Back.

### Fixed

- **Two internal test screens can no longer be opened by other apps.** They were
  meant for development only and are now part of test builds alone.

- **Typing a word is no longer blind on older tablets.** On Android 14 and
  older, a word typed low in the picture sat behind the keyboard while it was
  being written. The picture now moves up out of the way, as it already did on
  Android 15. Where the word lands is unchanged.
- **Every tool is on screen on smaller tablets.** The tool column used to run
  off the bottom of the screen, so the last few tools were only reachable by
  dragging the column — which a child has no reason to try. It now arranges
  itself to fit whatever screen it is on. Nothing moved on large tablets.
- **The SVG export no longer calls itself a vector file.** It never was one: the
  file keeps each layer, but the picture inside it is still made of pixels, so
  enlarging it does not stay sharp and a graphics program cannot edit the lines.
  The wording in the save dialog now says what the file really is. A real vector
  export is still to come.
- **Filling in now colours the whole shape.** Narrow spots — a thin petal, the
  gap between two lines drawn close together, the inside of a tight corner —
  stayed white before, so a fill covered almost but not quite everything and
  needed extra taps. Tapping right next to a line works now too, where it used
  to do nothing at all.

## [0.2.0] — 2026-09-24

### Added

- **Text.** A new "Aa" button writes a word onto the picture: tap where it should
  start, type, pick one of four sizes, and press the tick. The word takes the
  colour you are drawing with and is one step of Back. It is never lost: changing
  tool, undo, saving or leaving the app all put a word you are still typing into
  the picture first.
- **Help on every button.** Press and hold any button in the top bar or the tool
  rail and a bubble tells you its name and what it does, in one plain sentence.
  It stays until you tap away, so there is time to read it.
- **A setting for the menus while drawing** ("Hide the menus while drawing", under
  "For grown-ups"). Off by default: the tools stay where they are.

- **A pipette** to pick up a colour that is already in the picture. Tap it,
  tap the picture, and that colour is what you draw or fill with next; the
  tool you were using comes back by itself.
- **English as well as German.** The app follows the tablet's language: every
  screen, button and spoken label now exists in both. Nothing in the interface
  is fixed to one language any more.
- Brush types — pencil, charcoal and fountain pen alongside the pen, each with
  its own feel.
- Pressure-sensitive strokes: a stylus that reports pressure now varies the
  width and opacity of the line as you press harder or lighter.
- Stroke smoothing, adjustable, for a steadier line than an unsteady hand
  draws.
- Straight lines, rectangles and circles, with optional angle snapping.
- Reference images: bring in a picture or a built-in template to draw over,
  with adjustable visibility.
- Export a drawing to the device gallery or share it, as PNG or JPEG, with or
  without a white paper background.
- A dark theme, remembered between launches.
- A button to turn the drawing between landscape and portrait.
- Settings, reachable from the button at the right-hand end of the top row.
  Among them: the smoothing level, and which tools appear at all — switch
  Formen, Vorlage or Bild sichern off and they are gone until you bring them
  back.
  Two groups: how the app looks, and how it behaves. Everything is reachable
  without a password.
- **Two-finger zoom can be switched off**, in settings. A pinch by accident
  used to strand the picture at up to eight times its size with the buttons
  off screen.
- Hold any button in the top row for a moment to see what it does.
- The paper colour setting — white, cream or blue — now actually changes the
  paper. It was offered and remembered but painted nothing; the page, the
  eraser and the exported picture all stayed white regardless.
- **Each drawing keeps the paper it was made on.** The setting chooses what the
  next drawing starts on; pictures already finished are left alone, so changing
  it never repaints something a child drew earlier. Drawings from before the
  app remembered this are on white, which is what they were drawn on.
- A large fill now shows that it is working. Filling a whole page takes about a
  second on the tablet, and until now the app simply ignored every tap during
  it, which looks like a broken app rather than a busy one. Short fills show
  nothing, so ordinary colouring is unchanged.
- Brush size, opacity, smoothing and snapping are remembered between sessions,
  as the light/dark choice already was.

### Changed

- **The pen size slider moved into the top bar** on wide screens. It used to
  float over the bottom-left corner of the paper, so nothing could be drawn there.
  On a narrow screen it still floats.
- **The snapping magnet is its own button again**, and the Shapes menu separates
  line, rectangle and circle with a line and more room.
- **The line keeps up with the pen.** While drawing, the app redrew the whole
  stroke every frame, so the longer or faster you drew the later the tip
  appeared; a six-second stroke needed 14 ms per frame on a display that allows
  11 ms. It now redraws only what changed (8 ms whatever the length), and draws
  the tip where the pen is about to be instead of where it was one sample ago.
- **Smoothing is off by default**, so the line is exactly where the pen is. It
  is still in the brush settings for anyone who wants a steadier line.
- **The picture no longer jumps when the pen touches down or lifts.** The tool
  rail used to slide away during every stroke, which made the paper wider and
  refitted the picture each time — it zoomed in and out under the pen. The tools
  now stay put, so nothing moves while you draw.
- **The tool rail fits on the screen without scrolling.** The tools sit in two
  columns and the colours in three, so all of them are visible at once.
- **A slimmer top bar.** Same buttons, less height, more room for the paper.

- The app opens in landscape and follows the tablet from there, rather than
  starting in whichever orientation it was held.
- Autosave also writes every fifteen seconds while there is unsaved work, so an
  unbroken drawing session no longer keeps everything in memory until the first
  pause.
- Saving, exporting and sharing were three buttons doing one job; they are now
  one, marked green — **Bild sichern**. Your drawing saves itself, so nothing
  behind a separate save button was actually needed.
- The buttons along the top are larger — 56 dp, up from 44 dp — and
  colour-coded: amber steps back, red removes, green sends the picture
  somewhere.
- Light and dark is a switch you slide rather than a symbol that swaps.
- Turning the picture and the about box moved into settings.

### Fixed

- Long strokes no longer slow the drawing down as they grow: the live stroke is
  built as it is drawn instead of being rebuilt from scratch on every frame.
- A save triggered by the timer can no longer overlap one triggered by drawing,
  which could leave a drawing on disk assembled from two different moments.
- **The row of buttons along the top is back.** Undo, redo, new, clear, save,
  export, template, gallery, share, rotate, light/dark and about had become
  invisible — the drawing canvas was being painted over them. They were still
  there and still worked, which is why nothing looked broken from the outside.
- In landscape, the light/dark switch and the about button no longer fall off
  the end of the top row — the switch could not be tapped at all. The app's name
  now gives up its place to the buttons when the screen is too narrow for both.

### Removed

## [0.1.0] — unreleased

First version. Reconstructed from `git log` across 82 commits; never tagged,
never released, so the date is deliberately absent.

Verified on two physical tablets.

### Added

- Drawing with a stylus on raster layers, with brush, eraser and bucket.
- **A bucket fill that works on hand-drawn shapes** — the reason the app exists.
  Colour goes on a layer underneath the outline, so a fill can never damage what
  was drawn.
- Undo and redo, autosave, and a gallery holding many drawings.
- Twelve colours always on screen, a full colour mixer behind *Mehr*, and a
  brush-size slider with a live preview.
- Straight lines.
- Drawing across the whole screen, and pinch to zoom.
- Export and share a drawing as a flat PNG through the Android share sheet.
- An About dialogue.
- 189 unit tests and 13 instrumented tests.

### Changed

- **Renamed** from erdlabs_paint to PenPop.
- The interface was rebuilt: non-drawing controls moved to a top bar, and the
  tool rail narrowed to a single column that slides away while you draw.
- Source material was separated from the assets the app actually ships.

### Fixed

- The picture jumped when the pen went down while zoomed.
- The paper was cut off at the left and right edges.
- The eraser drew a black stroke instead of erasing, and did not erase the soft
  edges of a line.
- Strokes trailed behind the pen — motion prediction was not wired up.
- Erasing and finishing a stroke now happen off the interface thread, so the pen
  does not stutter.

### Removed

- `androidx.ink` entirely. Live strokes are drawn as a path instead; the
  library's pause per stroke was costing more than it gave.
