# PenPop Anleitung

PenPop ist eine Mal-App für ein Android-Tablet und einen Stift, gemacht für Kinder
und für die Erwachsenen, die daneben sitzen. Diese Anleitung ist für beide.

- English version: [MANUAL.md](MANUAL.md)
- Zurück zur Projektseite: [README](../README.md)

Die Namen der Schaltflächen in dieser Anleitung sind die der **deutschen**
Oberfläche. Die App folgt der Sprache des Tablets. Ein englisch eingestelltes
Tablet zeigt die englischen Namen aus [MANUAL.md](MANUAL.md). Die Bildschirmfotos
zeigen überwiegend die englische Oberfläche; nur das Startfenster ist auf Deutsch
abgebildet.

## Inhalt

1. [Vorher wissen](#vorher-wissen)
2. [Los geht's](#los-gehts)
3. [Der Bildschirm](#der-bildschirm)
4. [Malen](#malen)
5. [Ausmalen: der Farbeimer](#ausmalen-der-farbeimer)
6. [Formen, Text und Spiegeln](#formen-text-und-spiegeln)
7. [Ebenen (Profi)](#ebenen-profi)
8. [Vorlagen und Referenzbilder](#vorlagen-und-referenzbilder)
9. [Bilder, Speichern und Galerie](#bilder-speichern-und-galerie)
10. [Ein Bild sichern und teilen](#ein-bild-sichern-und-teilen)
11. [Einstellungen](#einstellungen)
12. [Hilfe und Fragen](#hilfe-und-fragen)
13. [Datenschutz und Berechtigungen](#datenschutz-und-berechtigungen)

---

## Vorher wissen

PenPop funktioniert ganz ohne Netz. Die App braucht **keine Berechtigungen** und
hat keinen Netzzugriff (siehe [Datenschutz und Berechtigungen](#datenschutz-und-berechtigungen)).
Deine Bilder bleiben auf dem Tablet, im eigenen Speicher der App.

Drei Dinge, die Erwachsene vor dem ersten Bild wissen sollten:

- **Die Android-Sicherung ist aus.** Ein Bild wird nicht in ein Cloud-Konto kopiert
  und zieht nicht auf ein neues Tablet um. Wer PenPop deinstalliert, löscht alle Bilder.
  Um ein Bild zu behalten, speichere es in der Galerie oder teile es (siehe
  [Ein Bild sichern und teilen](#ein-bild-sichern-und-teilen)).
- **Updates behalten die Bilder**, solange die neue Version mit demselben Schlüssel
  signiert ist wie die installierte. Eine Neuinstallation mit einem anderen Schlüssel
  entfernt sie.
- **Alles zurücksetzen** (in den Einstellungen für Erwachsene) löscht alle Bilder.
  Die App fragt vorher nach, und es lässt sich nicht rückgängig machen.

---

## Los geht's

### Installieren

Lade `penpop-<Version>.apk` von der
[Releases-Seite](https://github.com/DnaMes/penpop/releases) herunter. Prüfe die Datei
vorher mit `SHA256SUMS` aus derselben Veröffentlichung:

```sh
sha256sum -c SHA256SUMS --ignore-missing
```

Öffne die APK auf dem Tablet. Android fragt einmal, ob Installationen aus dieser
Quelle erlaubt sind. PenPop braucht danach keine Berechtigungen.

### Erster Start

PenPop zeigt zuerst das erdlabs-Zeichen (einmal pro Installation), danach bei jedem
Start das PenPop-Logo. Ein Tippen überspringt es.

Dann fragt die App **„Wer malt heute?“**

![Das Startfenster: Kind oder Profi](manual/20-workspace-de.png)

- **Kind** — der einfache Arbeitsbereich: Malwerkzeuge, Farben, Vorlagen und Speichern.
- **Profi** — alles aus „Kind“, dazu der Knopf **Ebenen**.

Der Haken bei **„Beim Start von PenPop immer fragen“** entscheidet, ob die Frage bei
jedem Start kommt. Ohne Haken startet PenPop mit dem Modus, den du zuletzt gewählt hast.

Du kannst den Modus später ändern: **Einstellungen > Für Erwachsene > Profi-Modus:
Ebenen**, oder **Modus wechseln (Kind / Profi)**.

| | Kind | Profi |
|---|---|---|
| Pinsel, Radierer, Füllen, Farben, Text, Formen | ja | ja |
| Vorlagen und Referenzbilder | ja | ja |
| Knopf Ebenen | nein | ja |

---

## Der Bildschirm

![Der Malbildschirm mit einem fertigen Haus](manual/02-overview.png)

*Bildschirmfoto mit englischer Oberfläche.*

**Obere Leiste**, von links nach rechts:

- **Zurück** und **Vor** — rückgängig und wiederherstellen. Ein Tippen nimmt den letzten
  Schritt zurück; noch einmal tippen geht weiter zurück.
- **Neu** — beginnt ein neues, leeres Bild. Das bisherige bleibt unter **Bilder**.
- **Alles löschen** — leert das offene Bild. Die App fragt vorher, und **Zurück**
  nimmt es wieder zurück.
- **Bild sichern** — speichern oder teilen ([siehe unten](#ein-bild-sichern-und-teilen)).
- **Vorlage** — legt ein Bild hinter die Zeichnung zum Abpausen.
- **Bilder** — die Galerie aller Bilder, die du gemalt hast.
- **Ebenen** — nur im Profi-Modus.
- Der Schalter **hell / dunkel**.
- Der **Größenschieber** mit der aktuellen Größe in dp.
- **Vollbild** — nur das Blatt; Farben und Werkzeuge kommen zum Stift ([siehe unten](#vollbild)).
- **…** ganz rechts — **Einstellungen**.

**Werkzeugleiste** rechts: Pinsel, Radierer, Farbeimer, Farbwerkzeuge, Text und Formen.
Darunter die Schnellfarben und die Schaltfläche **Mehr Farben**.

Beim Malen fährt die Werkzeugleiste zur Seite, damit das Bild die ganze Breite hat.
Mit **Menüs beim Zeichnen ausblenden** (Einstellungen für Erwachsene) verschwinden die
Leisten außerdem, solange ein Strich läuft.

---

## Malen

Male mit dem Finger oder dem Stift. Mit zwei Fingern zoomst und verschiebst du das Bild
(bis zu achtfache Vergrößerung), es sei denn, **Zoomen mit zwei Fingern** ist in den
Einstellungen für Erwachsene aus. Solange das Bild vergrößert ist, zeigt ein Chip die
Vergrößerung, und **Ganzes Bild zeigen** holt die ganze Seite zurück.

Eine aufliegende Hand wird standardmäßig ignoriert (siehe [Einstellungen](#einstellungen)).

### Pinsel

Tippe auf den **Pinsel** in der Werkzeugleiste, um damit zu malen. Ein zweites Tippen,
während er gewählt ist, öffnet das Pinselmenü mit den fünf Pinseln:

![Das Pinselmenü, mit Spiegel-Schalter und Größen](manual/05-brush-menu.png)

*Bildschirmfoto mit englischer Oberfläche.*

| Pinsel | Was er malt |
|---|---|
| **Filzstift** | Ein deckender Stift mit gleichmäßiger Breite |
| **Malpinsel** | Ein weicher Pinsel mit sanften, feuchten Kanten |
| **Bleistift** | Ein feiner Stift mit leichter Textur |
| **Kohle** | Weich und körnig |
| **Füllfederhalter** | Kalligrafische Tinte mit schräger Feder, die Strichbreite ändert sich mit der Richtung |

Darunter stehen **Spiegeln** (siehe [Formen, Text und Spiegeln](#formen-text-und-spiegeln))
und **Größe, Deckkraft, Glättung**, das den Pinseldialog öffnet:

- **Größe** — wie dick der Strich ist, in dp.
- **Deckkraft** — wie kräftig die Farbe ist, von blass bis voll deckend (100 %).
- **Glättung (Zitterschutz)** — beruhigt eine zitternde Hand. Sie ist standardmäßig
  **aus**, damit der Strich genau dort ist, wo der Stift ist. Stell sie höher, wenn eine
  Hand zittert und der Strich das nicht sollte. Eine hohe Glättung kann bei schnellen
  Strichen nachlaufen.

Ein Stift, der den Druck misst, verändert die Linie von selbst: Fester drücken ergibt
einen dickeren, kräftigeren Strich. **Stift-Druck auswerten** in den Einstellungen für
Erwachsene schaltet das ab, dann ist die Linie immer gleich breit. Ein Finger oder ein
Stift ohne Druckmessung zeichnet immer eine gleichmäßige Linie.

### Farben

Die Werkzeugleiste zeigt Schnellfarben, sie sind immer sichtbar. **Mehr Farben** öffnet
die Farbauswahl mit drei Reitern:

![Die Farbauswahl mit Paletten](manual/06-colour-wheel.png)

*Bildschirmfoto mit englischer Oberfläche.*

- **Farbrad** — auf dem Rad ziehen und die Helligkeit einstellen.
- **Farbfläche** — ein Quadrat mit Farben zum Auswählen.
- **Paletten** — Standardfarben, Pastell- und Naturfarben sowie Schatten und Hauttöne.
  Der Hex-Code lässt sich auch eintippen.

Tippe auf **Übernehmen**, um die Farbe zu verwenden.

### Radierer

Der Radierer löscht, was unter ihm liegt, auf allen Ebenen: Umrisse und Farbe. Die
gelöschten Stellen werden durchsichtig, sodass das Papier durchscheint. Male über das,
was weg soll.

### Farbwerkzeuge

Der Knopf **Farbwerkzeuge** fasst zwei Werkzeuge zusammen, die mit Farben arbeiten, die
schon auf dem Blatt sind:

- **Farbe aufnehmen** (die Pipette) — tippe auf eine Stelle im Bild, und ihre Farbe wird
  die aktuelle. Das Bild bleibt unverändert, und dein letztes Werkzeug kommt von selbst
  zurück.
- **Farbe tauschen** — tippe auf eine Farbe im Bild, und alles, was in dieser Farbe ist,
  wird auf einmal zu der Farbe, die du gewählt hast.

### Rückgängig und wiederherstellen

**Zurück** und **Vor** gehen durch deine Striche, Füllungen, Formen und Texte. Tippe
mehrmals auf **Zurück**, um weiter zurückzugehen. **Alles löschen** lässt sich
ebenfalls zurücknehmen.

---

## Ausmalen: der Farbeimer

Wähle den **Farbeimer** (Füllen) und tippe auf eine geschlossene Fläche. Sie füllt sich
mit der aktuellen Farbe.

![Vor dem Füllen: eine Umrisszeichnung](manual/03-outline.png)

![Nach dem Füllen: jede geschlossene Fläche ist ausgemalt](manual/04-filled.png)

*Bildschirmfotos mit englischer Oberfläche.*

Der Farbeimer ist für Umrisse aus der Hand gebaut, die selten perfekt sind:

- **Kleine Lücken werden geschlossen.** Die Füllung geht durch eine kleine Öffnung in der
  Linie, sodass eine Bleistiftlinie, die nicht ganz zusammentrifft, die Farbe drinnen
  hält. Die Lücke, die sich schließen lässt, ist nur wenige Pixel breit. Eine deutlich
  sichtbare Öffnung schließt sich nicht.
- **Auch die Ränder werden gefüllt.** Die Farbe läuft unter den weichen Rand einer Linie,
  sodass kein weißer Ring zwischen Farbe und Umriss bleibt.
- **Die Farbe liegt unter den Linien.** Der Umriss liegt auf einer eigenen Ebene, sodass
  eine Füllung nichts von dem beschädigen kann, was gezeichnet wurde.
- **Eine Füllung, die fast das ganze Blatt bedeckt, fragt vorher.** Würde eine Farbe mehr
  als die Hälfte der Seite bedecken, fragt PenPop: *„Fast alles wurde gefüllt“* und nennt
  den Anteil: *„… % der Fläche würden gefüllt. Wirklich?“* Tippe auf **Nein**, wenn es ein
  Versehen war. Eine große Fläche braucht manchmal einen Moment.

Wenn die Farbe durch eine Lücke läuft, tippe auf **Zurück**, ziehe mit dem Stift einen
kurzen Strich über die Öffnung und fülle noch einmal.

Nach einer sehr großen Füllung schwebt ein **Zurück**-Knopf über dem Bild, damit du sie mit
einem Tippen rückgängig machen kannst. Er verschwindet, sobald du malst, rückgängig machst,
wiederherstellst, alles löschst oder ein neues oder anderes Bild öffnest.

---

## Formen, Text und Spiegeln

### Formen

Die Schaltfläche **Formen** in der Werkzeugleiste öffnet ein kleines Menü: **Linie**,
**Rechteck**, **Kreis** und **Dreieck**. Ziehe auf dem Bild, um eine zu zeichnen.

- **Einrasten** (standardmäßig an) macht Linien gerade und Rechtecke und Kreise
  gleichmäßig.
- **Einrasten an Punkten** (standardmäßig an) lässt eine neue Linie oder Form an den Enden
  und Ecken des schon Gemalten einrasten, sodass die Teile sich verbinden.

Beides lässt sich im Formenmenü ausschalten.

### Text

![Text auf dem Bild: vier Größen und der Haken zum Setzen](manual/08-text.png)

*Bildschirmfoto mit englischer Oberfläche.*

Wähle das Werkzeug **Text**, tippe, wo der Text beginnen soll, und schreibe. Oben wählst du
eine von vier Größen: klein, mittel, groß oder riesig. Das Wort hat die Farbe, mit der du
gerade malst. Der **Haken** (Text setzen) bringt den Text auf das Bild, das **Kreuz** (Text
verwerfen) entfernt ihn.

### Spiegeln

Spiegeln kopiert jeden Pinselstrich auf die andere Seite der Seite, wie die Flügel eines
Schmetterlings. Schalte es im Pinselmenü ein. Standardmäßig ist es aus.

![Ein Schmetterling, mit Spiegeln gemalt](manual/17-mirror.png)

*Bildschirmfoto mit englischer Oberfläche.*

Das Spiegeln betrifft **Pinselstriche**. Der Farbeimer, Formen, Text und der Radierer
werden nicht gespiegelt. Eine Füllung geht dorthin, wo du tippst, und die andere Hälfte
hat ihre eigene Umrandung zum Ausmalen.

---

## Ebenen (Profi)

Ebenen gibt es im **Profi**-Modus. Der Knopf **Ebenen** öffnet die Liste.

![Der Ebenen-Dialog: Wörter, Linien und Farbe, Platz für vier weitere](manual/10-layers.png)

*Bildschirmfoto mit englischer Oberfläche.*

- **Wörter** enthält Text. **Linien** enthält den Umriss. **Farbe** enthält die Füllungen.
  Die Farbebene liegt immer unter den Linien, und Füllungen gehen immer auf sie.
- **Ebene hinzufügen** fügt bis zu vier eigene Ebenen hinzu, insgesamt also höchstens sieben.
- Jede Ebene lässt sich **ein- und ausblenden**, ihre **Deckkraft** kann man verringern, und
  die Ebenen, die du hinzugefügt hast, lassen sich **nach oben oder unten schieben** oder
  **löschen**.
- Die Ebene mit **Auf … malen** ist die, auf die deine Striche gehen.

Der PNG-Export macht aus den Ebenen ein einziges Bild. Der SVG-Export behält sie.

---

## Vorlagen und Referenzbilder

Der Knopf **Vorlage** legt ein Bild hinter deine Zeichnung, zum Abpausen oder Abmalen.

![Der Vorlagen-Dialog: eigenes Foto laden oder eine von 30 Vorlagen wählen](manual/11-template.png)

*Bildschirmfoto mit englischer Oberfläche.*

- **Eigenes Foto / Bild laden** — wähle ein Bild vom Tablet.
- **Malvorlage zum Nachzeichnen** — es gibt 30 eingebaute Strichzeichnungen, vom Kätzchen
  und der Weltraumrakete bis zum Heißluftballon und dem Delphin.
- **Platzierungsmodus** legt fest, wie das Bild eingepasst wird:
  - **Einpassen** — das ganze Bild, mittig.
  - **Ausfüllen** — den Bildschirm, mittig; die Ränder werden abgeschnitten.
  - **Nebeneinander** — links oder oben platziert, damit du daneben malen kannst.
- **Deckkraft** — 10 % (zart), 50 % (ideal zum Durchpausen) oder 100 % (kräftig).
- **Vorlage anzeigen** schaltet sie ein und aus. **Entfernen** nimmt sie weg.

Die Vorlage liegt auf einer geschützten Hintergrundebene. Du kannst sie nicht aus
Versehen übermalen oder löschen. Sie ist nie Teil der Zeichnung, außer du wählst beim
Speichern **Vorlage im Export einbinden**.

---

## Bilder, Speichern und Galerie

**Deine Arbeit speichert sich selbst.** Etwa eine Sekunde nachdem du aufgehört hast zu
malen, dann alle fünfzehn Sekunden, solange etwas ungespeichert ist, und immer, wenn die
App in den Hintergrund geht. Kann ein Bild nicht gespeichert werden, zeigt die App eine
Meldung, und PenPop versucht es weiter, während du malst.

**Bilder** öffnet ein Raster mit allem, was du gemalt hast, und einer **+**-Kachel für ein
neues. Tippe auf ein Bild, um weiterzumachen.

![Die Galerie: eine Kachel für ein neues Bild und die Bilder, die du gemalt hast](manual/12-gallery.png)

*Bildschirmfoto mit englischer Oberfläche.*

- **Neu** beginnt ein neues Bild und behält das alte unter Bilder.
- **Bilder lassen sich in der App nicht einzeln löschen.** Um alle Bilder zu entfernen,
  nutze **Alles zurücksetzen** in den Einstellungen für Erwachsene.

Lässt sich ein Bild nicht öffnen, bleibt seine Datei unverändert, und PenPop beginnt ein
neues Blatt, mit einer Meldung dazu. Ein beschädigtes Bild wird nie überschrieben.

---

## Ein Bild sichern und teilen

Tippe auf **Bild sichern**. Der Dialog bietet zwei Dateiformate und ein paar Optionen:

![Der Speicher-Dialog: PNG oder SVG, Papierhintergrund, in Galerie speichern oder teilen](manual/13-save.png)

*Bildschirmfoto mit englischer Oberfläche.*

- **PNG (Hohe Bildqualität)** — ein verlustfreies Bild, für Druck, Web oder Fotos.
- **SVG (mit Ebenen)** — Linien bleiben als scharfe Vektorpfade erhalten, wo die Zeichnung
  es zulässt. Füllungen, Text und Vorlagen bleiben Bilder.
- **Papierhintergrund** — an: die Papierfarbe aus den Einstellungen wird hinter das Bild
  gespeichert. Aus: der Hintergrund ist durchsichtig.
- **Vorlage im Export einbinden** — erscheint nur, wenn gerade eine Vorlage benutzt wird.
  Standardmäßig aus, damit eine abgepauste Vorlage nicht aus Versehen gespeichert wird.
- **In Galerie speichern** — legt das Bild in die Galerie des Tablets, im Ordner
  *Pictures/PenPop*, wo andere Apps es finden. Dafür braucht es keine Berechtigung.
- **Teilen** — gibt das Bild an das Teilen-Menü weiter.

Nach einem SVG-Export sagt PenPop, ob die Linien als Vektorpfade gespeichert wurden. Wurden
sie als Bild gespeichert, nennt die Meldung den Grund: Das Bild ist älter als das
Vektorformat, eine Farbe wurde flächig geändert, oder das Bild konnte nicht geprüft werden.

---

## Einstellungen

Tippe auf **…** ganz rechts in der oberen Leiste. Die Einstellungen haben zwei Teile.

### Für dich

- **Hell oder dunkel** — die Farben der App um das Bild herum.
- **Papierfarbe** — Weiß, Creme oder Blau. Die Farbe gilt für das nächste Bild, das du
  beginnst. Schon gemalte Bilder behalten das Papier, auf dem sie entstanden sind.
- **Papiermuster** — Leer, Linien, Kästchen, Große Kästchen, Punkte oder Dreiecke. Es ist auf
  das Papier gedruckt: Der Farbeimer ignoriert es, der Radierer lässt es stehen.

![Die Einstellungen: hell oder dunkel, Papierfarbe und Muster](manual/14-settings.png)

*Bildschirmfoto mit englischer Oberfläche.*

### Für Erwachsene

![Die Einstellungen für Erwachsene: Zoom, Profi-Modus, Startfrage, Fixieren und mehr](manual/15-settings-grownups.png)

*Bildschirmfoto mit englischer Oberfläche.*

- **Zoomen mit zwei Fingern** — standardmäßig an. Aus entfernt die Zoom-Geste ganz.
- **Profi-Modus: Ebenen** — zeigt oder verbirgt den Knopf Ebenen.
- **Beim Start nach Modus fragen** — ob die Frage Kind/Profi beim Start kommt.
- **Modus wechseln (Kind / Profi)** — öffnet die Modusfrage erneut.
- **App am Bildschirm fixieren** — nutzt die Bildschirmfixierung von Android, damit das Kind
  PenPop nicht aus Versehen verlässt. Die fixierte App verlässt man mit der System-Geste zum
  Lösen; die Geste hängt von der Android-Version ab.
- **Menüs beim Zeichnen ausblenden** — standardmäßig aus. Ist es an, verschwinden die Leisten,
  solange ein Strich läuft.
- **Stift-Druck auswerten** — standardmäßig an; siehe [Pinsel](#pinsel).
- **Aufliegende Hand ignorieren** — Handflächenerkennung, standardmäßig an. Eine Berührung, die
  zu groß für eine Fingerkuppe ist, und ein Finger, der kurz nach dem Stift aufsetzt, werden
  ignoriert. Eine Fingerkuppe malt weiter. Der passive Stift mit zwei Enden lässt sich nicht
  von einer Handfläche unterscheiden. Wird ein Finger ignoriert, der malen sollte, schalte
  diese Option aus.
- **Glättung** — dieselbe Einstellung wie im Pinseldialog.
- **Werkzeuge zeigen** — schalte **Formen**, **Vorlage** oder **Bild sichern** aus, um sie
  zu verbergen. Das macht den Bildschirm für ein jüngeres Kind einfacher, und nichts geht
  verloren: Alles lässt sich wieder einschalten.
- **Bild drehen** — wechselt zwischen Quer- und Hochformat. Auf Android 16 und neuer wird der
  Knopf nicht gezeigt, weil das System das Bild mit dem Tablet dreht.
- **Über PenPop** — Version und Lizenz.
- **Alles zurücksetzen** — löscht alle Bilder und setzt alle Einstellungen zurück, auch den
  hellen oder dunklen Modus, der dort mitgespeichert ist. Die App fragt vorher. Es gibt kein
  Rückgängig.

### Vollbild

Die vier Ecken rechts in der oberen Leiste lassen nur das Blatt auf dem Bildschirm. **Halte
den Stift** einen Moment **still**, dann öffnet sich genau dort eine Palette: Zurück und Vor,
Größe, Pinsel, Radierer, Farbeimer, Text, Formen und Farben. Wähle etwas aus oder tippe neben
die Palette, dann schließt sie sich. Die kleine Lasche am rechten Rand und die Zurück-Geste
öffnen sie ebenfalls. Mit dem Finger geht es auch, solange kein Stift benutzt wird.

Im Vollbild wird PenPop außerdem mit der Bildschirmfixierung von Android festgehalten, damit
das Kind nicht in einer anderen App landet. Android fragt dafür nach. Zum Verlassen öffnest du
die Palette und **hältst** den Knopf **Halten, um das Vollbild zu verlassen**, bis er voll ist.

![Vollbild: nur das Blatt, die Palette ist am Stift geöffnet](manual/18-full-screen.png)

*Bildschirmfoto mit englischer Oberfläche.*

---

## Dunkler Modus

Der Schalter hell / dunkel in der oberen Leiste ändert das Aussehen der App. Er ändert
nicht die Papierfarbe und nicht deine Bilder. Dieselbe Wahl steht unter **Einstellungen >
Für dich**.

![Dunkler Modus: die App ist dunkel, das Papier bleibt weiß](manual/16-dark-mode.png)

*Bildschirmfoto mit englischer Oberfläche.*

---

## Sprachen

PenPop hat eine deutsche und eine englische Oberfläche. Sie folgt der Sprache des Tablets.
Bei jeder anderen Sprache zeigt die App Englisch.

---

## Hilfe und Fragen

**Die Farbe ist durch eine Form gelaufen.** Tippe auf **Zurück**. Ziehe mit dem Stift einen
kurzen Strich über die Öffnung und fülle noch einmal. Nur kleine Öffnungen werden geschlossen.

**Eine Füllung hat fast das ganze Blatt bedeckt.** Antworte mit **Nein** auf die Frage von
PenPop, oder tippe auf **Zurück**.

**Ein Finger malt nicht.** Schalte in den Einstellungen für Erwachsene **Aufliegende Hand
ignorieren** aus. Dann malt ein Finger, eine aufliegende Handfläche aber vielleicht auch.

**Das Bild ist vergrößert, und die Knöpfe sind weg.** Tippe auf den Chip oben auf **Ganzes Bild
zeigen**. Um das Zoomen mit zwei Fingern ganz abzuschalten, nimm **Zoomen mit zwei Fingern** in
den Einstellungen für Erwachsene heraus.

**Die Leisten sind verborgen.** Du bist im Vollbild. Tippe auf die kleine Lasche am rechten
Rand und halte **Halten, um das Vollbild zu verlassen**.

**Ein Werkzeug fehlt.** Schalte es unter **Einstellungen > Für Erwachsene > Werkzeuge zeigen**
wieder ein.

**Der Knopf Ebenen fehlt.** Ebenen gibt es nur im Profi-Modus. Schalte **Profi-Modus: Ebenen**
in den Einstellungen für Erwachsene ein.

**Eine Linie erscheint im SVG als Bild.** Das ist so vorgesehen. Die Meldung nach dem Speichern
nennt den Grund: Das Bild ist älter als das Vektorformat, eine Farbe wurde flächig geändert,
oder das Bild konnte nicht geprüft werden.

**Der Stift radiert nicht.** Der passive Stift mit zwei Enden meldet von beiden Enden dasselbe
Signal, deshalb funktioniert das Umdrehen zum Radieren nicht. Nutze den Knopf **Radierer**.

**Die Leisten verschwinden beim Malen.** Das ist **Menüs beim Zeichnen ausblenden**, das in den
Einstellungen für Erwachsene an ist. Die Leisten kommen zurück, wenn der Strich endet.

**Ich habe neu installiert, und die Bilder sind weg.** Eine Neuinstallation mit einem anderen
Signierschlüssel oder eine Deinstallation entfernt die Bilder, denn die Android-Sicherung ist aus.
Speichere wichtige Bilder vor einer Neuinstallation in der Galerie.

**Ich möchte ein einzelnes Bild entfernen.** Die App kann ein einzelnes Bild nicht aus der Galerie
löschen. Speichere vorher eine Kopie, wenn es wichtig ist. **Alles zurücksetzen** löscht alle Bilder.

**Der Drehen-Knopf fehlt.** Auf Android 16 und neuer dreht das System das Bild mit dem Tablet,
deshalb zeigt die App den Knopf nicht.

---

## Datenschutz und Berechtigungen

PenPop fordert keine Berechtigungen an und hat keinen Netzzugriff. Die Datenschutzerklärung steht
in [PRIVACY.md](../PRIVACY.md) (auf Englisch).
