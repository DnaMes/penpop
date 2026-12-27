# Privacy Policy — PenPop

Last updated: 2026-12-14

## Summary

PenPop collects nothing, transmits nothing, and contains no advertising,
analytics, or tracking of any kind.

This matters more than usual here: the app is made for a child, and children's
drawings are personal.

## Data collection

PenPop does not collect, store, or transmit personal data.

There is no account, no registration, and no identifier tied to you or your
device. No usage statistics, crash reports, or diagnostic data leave the tablet.

**Verified, not merely asserted.** The app declares no `INTERNET` permission, so
it is incapable of network access — the operating system would refuse. Its
dependency list contains no HTTP client, no analytics library and no advertising
library; a search of the whole source for network code found nothing. The
dependency list and the source were checked again on 2026-11-16.

## Data storage

Everything PenPop creates is stored in the app's own private storage on the
device. It is never uploaded anywhere. Uninstalling the app removes it.

- **Your drawings** — each one as its layers (colour, lines and, in pro mode,
  extra layers), a record of the strokes used for vector export, a small
  preview image, and a short description of the picture's size and layers
- **Which drawing was open last**

The one exception is a picture you save yourself with **In Galerie speichern**:
that copy goes to the tablet's shared picture gallery (*Pictures/PenPop*), where
other apps can see it, and uninstalling PenPop does not remove it.

Drawings are identified by the moment they were created and a counter. They
carry no name, no location, no camera information, and nothing about who made
them.

The app saves your work about a second after you stop drawing, and again when it
goes into the background, so nothing is lost.

## Sharing a picture

When you press **Teilen**, PenPop flattens the current drawing into a single PNG
or SVG file and hands it to Android's own share sheet, so **you** choose where it goes.

The app itself uploads nothing. It only writes the file and asks the system to
offer it. The file is written to one fixed name (`PenPop_export.png` or
`PenPop_export.svg`), replacing any previous share export in that folder, and
using **Reset everything** removes it too. The permission granted to the
receiving app covers the export folder only — sharing one picture cannot expose
the others.

## Backup

Android's backup is **switched off** for PenPop (`allowBackup="false"`, and on
Android 12 and later `dataExtractionRules` exclude everything from cloud backup
and from device-to-device transfer). The drawings are not copied to a Google
account backup or to a new phone. To keep a picture, export it or save it to the
gallery; uninstalling the app removes the rest.

## Third parties

PenPop contains no third-party SDKs, advertising networks, or analytics
services. Nothing in the app contacts a server operated by erdlabs or anyone
else.

## Permissions

**PenPop requests no permissions.** The manifest contains no `uses-permission`
element at all — no internet, no camera, no microphone, no storage. (Until
2026-11-03 it declared `WRITE_EXTERNAL_STORAGE` capped at `maxSdkVersion="28"`;
with a minimum of Android 10 that could never apply, so it was removed.)

Verified against the built **release** APK of 0.9.1 with `aapt2 dump permissions`,
which lists only the entry described below:

```sh
aapt2 dump permissions app/build/outputs/apk/release/app-release.apk
```

The only entry is `com.erdlabs.penpop.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`,
which the Android build tooling generates automatically for the app's own
internal broadcast receivers. It grants access to nothing outside the app and is
not a permission you are ever asked to approve.

## Children

PenPop is made for a child, and it collects nothing from anyone — including
children under 13. There is no account, no messaging, no other person to reach,
no content downloaded from anywhere, and no way for the app to send a drawing
anywhere on its own.

## Source code

PenPop is free software, licensed under the GNU General Public License version 3
or later. The complete source is at <https://github.com/DnaMes/penpop>. You can
verify every claim on this page by reading it.

## Changes

If this policy changes, the updated version appears at this address with a new
date. Since the app collects nothing, no change can retroactively affect data
already gathered — there is none.

## Contact

Questions about this policy: open an issue at
<https://github.com/DnaMes/penpop/issues>. For a security problem, use the private
reporting described in `SECURITY.md`.

PenPop is a non-commercial project of the erdlabs label: <https://erdlabs.com>.
