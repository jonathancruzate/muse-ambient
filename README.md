# Muse Ambient

Open-source replacement for Samsung Ambient Mode (Samsung terminated the
Ambient Service after August 1, 2026) for a Samsung QN65Q80R. It does not run
on the Samsung (Tizen) at all: it runs on the Nvidia Shield TV that drives
that TV over HDMI-CEC, as an Android TV system screensaver (DreamService).

Version 0.6.0 (versionCode 21), package `com.jonathancruzate.museambient`,
minSdk 26, target/compile SDK 30 (the Shield's Android 11; raise when a newer
platform jar is installed on the build host). It is installed on the
Shield as the system screensaver (see BUILD-REPORT.md for the installed
version read-back). It has two faces, switchable in
Settings: the **Dashboard** (default, new in v0.3) and the **Art slideshow**
(the v0.2.2 system, unchanged), plus a Rotate mode that alternates them.

## Readability overhaul (v0.4.4)

A layout and legibility pass over the Dashboard face only, under the
owner's KEEP IT LIGHT directive (design: the Gemini overhaul consult,
`~/workspace/shield/gemini-overhaul-consult.md`). The light plaster theme
stays; what changes is hierarchy, size, weight and contrast, verified at
a 25% downscale couch proxy. The face is now a two-band sheet:

- **Upper stage**: identity block at the top (clock Newsreader Regular
  280 px, date 72, weather 68, house mode row with a 16 px dot), a datum
  rule at y740, then the ledger as full-size pinned rows: NEXT as one
  inline sentence ("Next: Jonathan's Injection, 10:00 PM", accent
  SemiBold lead, title and time at 72), HOME and DAISY as label-rail
  status rows (values at 68, Daisy's status and note inline on one row).
  A voice slot at the foot of the left column holds Now Playing (which
  preempts) and the Muse note. The Art face is byte-identical.
- **Wall calendar** (right, x1780 w1820): month title Newsreader Regular
  112, flush-left numerals 76 on a +16 rail, faint week hairlines only.
  Today is a FILLED slate-teal tile with a warm-paper numeral; upcoming
  days with events carry one terse label (the day's first event title)
  plus a +N tally for the rest; past days are numerals only. The faint
  dots and the underline are retired.
- **Muse Dash rail**: the Dash items are promoted out of the footer
  register into a full-width bottom rail under a datum at y1600: a
  MUSE DASH header column, up to three upright Source Sans Medium 68 px
  lines per page, paging every 20 s when there are more than three
  items, accent bar matched to the page. With no items the rail
  dissolves entirely.
- **Ink and night**: ink deepens to `#1C1917`, accent to `#24424D`;
  night parchment lifts to `#B5AA9C`. Night keeps every promoted size:
  HOME and NEXT suppress, DAISY shows only when away, the note
  suppresses, the calendar whispers (gone in house Night mode), and the
  Dash rail stays up in the whispered tier.

## Dash rail page-flip fix (v0.4.5)

v0.4.4's promoted Dash rail never drew its lines after the first page
flip: the crossfade's fade-out flipped the lines block to GONE on
completion, the fade-in only animated alpha, and the page swap never
restored visibility, so the header tally advanced ("2 / 2") over an
empty lines region forever. v0.4.5 tracks the rail fade-out as a
cancelable animator, cancels it in the swap before restoring VISIBLE,
guards stale swaps with a populate generation counter, and gives the
page tally the full header column width. Verified live on the Shield:
a capture burst shows the rail alternating pages with both pages'
lines rendered in every frame, readable at the 25% couch downscale.
Full root-cause write-up in BUILD-REPORT.md (v0.4.5 addendum).

## Dash items on the wall (v0.4.2, promoted in v0.4.4)

The Muse Dash's own items as readable text (the feed's `dash` field,
compiled by the Muse Dash refresh; see MUSE-FEED.md): today's events
first, then the Dash's top open items, up to six lines. In v0.4.2 they
sat in the footer register as Newsreader italic marginalia rotating
with the Muse note; v0.4.4 promotes them to the full-width bottom rail
described above, in upright Source Sans Medium at full readable size.
At night the Dash lines whisper in the parchment tier instead of being
suppressed (Jonathan's decision), so the wall is never item-less.

## Wall calendar (v0.4.0, overhauled in v0.4.4)

The dashboard's right side is a proper month wall calendar (Jonathan's
request; design: the Gemini calendar consult,
`~/workspace/shield/gemini-calendar-consult.md`, geometry revised by the
v0.4.4 overhaul consult). A printed month broadside: Newsreader month
title, tracked Source Sans weekday headers over one hairline, Newsreader
day numerals with no cell gridlines. v0.4.0 marked today in the accent
over a short rule and event days with up to three small accent dots;
v0.4.4 replaces both with the filled today tile and first-event labels
described above (never per-event colours). Adjacent-month padding cells
are bare plaster. The month comes from the device clock; events come
from the feed's `calendar` field, which is compiled by the Muse Dash
refresh pipeline (see MUSE-FEED.md), and a missing or stale field
degrades to a plain grid. At night the calendar whispers in parchment
tiers; in house Night mode it leaves entirely. The night backdrop
deepened in v0.4.0 (#100E0D) so the panel's local dimming pulls down
further.

## Dashboard mode (v0.3.0)

The room already has a real painting, so the TV's default face is not a
second artwork. It is a calm home dashboard printed, editorially, on a
static quiet plaster backdrop (`assets/dashboard-bg.jpg`, a warm greige
wall texture with a measured 216 to 239 luminance range, chosen so the
painting across the room stays the room's one artwork; see
`dashboard-bg/BG-NOTES.md`). The backdrop never moves and never rotates.
The design follows a fresh Gemini consultation (full spec in
`~/workspace/shield/gemini-dashboard-redesign-consult.md`):

- **Typography**: Newsreader (serif) + Source Sans 3, both SIL OFL,
  bundled as static optical-size instances (licenses in
  `assets/fonts/OFL.txt`). No cursive on this face. Nothing is set below
  44 px on the 2160p panel (sp = panel px / 4 at the Shield's density).
- **Layout**: a permanent left column (clock, date, weather, house mode
  with a single dot) over a 2 px hairline datum; below it a household
  ledger in pinned rows (NEXT / HOME / DAISY) that dissolve without
  reflow when empty. Since v0.4.0 the right side carries the wall
  calendar (above); since v0.4.4 the geometry is the two-band sheet
  described in the overhaul section.
- **Conditional zones**: the Muse note as Newsreader italic marginalia
  with a slate-teal rule; Now Playing (text only, no album art). In
  v0.4.0 both lived in a footer register under the calendar; since
  v0.4.4 they share a voice slot at the foot of the left column, and
  the Muse Dash items have their own full-width rail (above). The
  Daily Brief remains a rotation moment (45 s every 5 min, active
  hours only, yields for 60 s when Daisy or Next changes).
- **Notifications**: top-right, one at a time, on a translucent
  warm-paper veil with a slate-teal bar: 500 ms in, 12 s hold (18 s for
  doorbell), 1500 ms out, queued with per-source cooldown.
- **Color**: one ink (`#2B2724` through v0.4.3, `#1C1917` since
  v0.4.4) in opacity tiers, one accent slate-teal (`#2F4F5B`, then
  `#24424D`). No shadows, no scrims, no cards (the filled today tile is
  the one deliberate exception). A warm dusk ramp follows Astoria
  sunset, and at Night mode (or 23:00 to 06:30) the face inverts to a
  nocturnal charcoal plaster with dim parchment ink and most zones
  suppressed.
- Content is the same polled Muse feed as the cards (see
  [MUSE-FEED.md](MUSE-FEED.md)); in sample mode it renders the bundled
  sample payload.

## What it does

- Art slideshow **curated to the panel**: only artworks that fit the TV's
  aspect ratio. The Q80R is 16:9 (1.778); the bundled playlist holds only
  pieces within plus/minus 5 percent of that (ratio 1.69 to 1.87), each
  verified against the Wikimedia Commons API (real pixel dimensions, see
  the table in `BuiltInFeed.java`). The loader enforces the same rule on
  ANY feed at decode time: a mismatched piece is skipped silently, never
  shown. In-tolerance art fills the 16:9 frame exactly (center-crop of at
  most a few percent). A configurable JSON playlist URL (array of
  `{title, artist, year, collection, imageUrl}`) is still supported.
  ~60s per slide (configurable), crossfade only.
- **The art is perfectly still.** There is no Ken Burns / pan / zoom of any
  kind (removed in v0.2.2 at the owner's direction); a painting hangs like a
  painting. The only motion is the crossfade between slides and the fades
  of the overlay elements.
- **High resolution**: images are requested from Wikimedia Commons
  Special:FilePath at width 3840 (stepping down to 2560/1920 per item if a
  fetch fails) and decoded at up to the panel's full 3840 width. The image
  cache is versioned (`images-v2`) so no small v0.1.0-era files are reused.
- **Matte painting finish**, tuned for the bright glossy QLED panel: each
  artwork bitmap gets a ColorMatrix chain (saturation x0.85, contrast
  x0.90, blacks lifted slightly) plus a subtle generated paper grain
  (~6 percent alpha, overlay blend) and a gentle vignette (edges darkened
  ~12 percent) drawn over the art. It reads like a matte print under
  museum glass, not a bright TV picture. The artwork itself is never
  blurred; only the transitional crossfade backdrop is.
- Night dimming 23:00-07:00 (~40% brightness overlay).
- Offline resilience: feed and images are disk-cached; failures are silent
  and the bundled list keeps cycling.
- D-pad left/right skips in the preview; in the dream, any key wakes
  (standard Dream behavior).

## Overlay design, Art mode (v0.2.2, "one hand, one ink")

All overlay text follows one system, designed with a Gemini consultation
(full record in BUILD-REPORT.md):

- **One typeface**: Caveat (bundled, SIL Open Font License 1.1, see
  `app/src/main/assets/fonts/OFL.txt`), an open, low-contrast cursive with
  a high x-height. Stock Android "cursive" is the fallback if the asset
  fails to load. No text is smaller than 32px on the 2160p panel (the
  Shield renders its UI at 1920x1080, density 320, so panel px / 4 = sp;
  the floor is 8sp and the smallest text in the app, the label's
  collection line, sits exactly at it).
- **One ink per slide**: a single tone is sampled from the current
  painting and applied identically to every text element on that slide.
  The painting is downscaled; hue comes from the largest mid-chroma
  cluster of the whole-painting palette (warm gallery hue ~75 degrees as
  the monochrome fallback); polarity and lightness are scored against the
  occupied corners' luminance tails with a worst-corner rule and a
  light-ink tie-break. Light ink is clamped to a warm off-white range
  (never pure white), dark ink to a deep range (never pure black);
  effective contrast targets 4.5:1 to 7.5:1. A polarity-aware soft shadow
  (the painting's deepest tone under light ink, a soft highlight cushion
  under dark ink) is the only outline treatment.
- **Conditional scrim**: a radial vignette tinted from the painting may
  fade in at a corner only when that corner's local contrast falls below
  4.5:1, capped at 0.26 (dark) / 0.22 (pale). Default off; never a bar or
  a box.
- **Fixed zones**: clock + date + weather top-left; wall label
  bottom-right (right-aligned); the Muse signed note bottom-left; the
  top-right corner is reserved for live feed alerts and otherwise empty.
  Overlay blocks micro-shift a few pixels per slide against burn-in.

## Muse integration

- **Muse Home card** every Nth slide (default 4th): house mode, who is home,
  Daisy line, next calendar event, now playing, and active alerts, laid out
  as a single ledger (label + value rows) over a blurred wash of the
  preceding painting. No boxes, panels, or borders. A small "Muse"
  wordmark appears on this card only, never on art.
- **Daily Brief card**: a second Muse card variant rendering the brief
  title plus up to 4 brief lines as a centered broadside; Muse slots
  alternate Home / Brief when brief data exists.
- **Muse message as a signed note**: a feed message shows on the Muse card
  and once on the next art slide, as a short line signed "— Muse" in the
  bottom-left corner, in the slide's cursive ink. Silence rule: no message
  in the feed means the corner stays empty. The bundled sample message is
  a clean 9-word line with no metadata parentheticals.
- **Feed alerts, top-right**: when the Muse feed carries alerts, they
  render one at a time in the reserved top-right corner (same cursive,
  same ink, max 2 lines): fade in ~1400 ms, hold ~14 s, fade out
  ~2200 ms, with a 5-minute per-alert re-show cooldown. This is the
  rendering half of live notifications; the feed producer is a separate,
  later job.
- The same feed drives the **Dashboard face** (v0.3): house mode, who is
  home, Daisy, and next event become the pinned ledger; the message
  becomes the italic Muse note; `nowPlaying` shares the left column's
  voice slot with the note; the brief becomes the rotation moment;
  alerts use the dashboard's own notification treatment (veil + slate
  bar, described above). The cursive alert corner described in the
  previous bullet is the Art face's treatment and is unchanged there.
- Data is **polled**, not served by the app: a configurable Muse feed URL,
  polled every 5 minutes, cached, fail-silent. Schema and producer notes:
  [MUSE-FEED.md](MUSE-FEED.md). Default is empty = sample/demo mode using
  the bundled `assets/home.json`, so the cards render with no live feed.
- Settings toggles for Muse cards and the Muse message overlay (default ON).

## Why hand-built, not AI Studio

AI Studio's Android lane is single-activity Jetpack Compose with no Android
TV / DreamService target. A screensaver needs a manifest-registered
DreamService, Leanback launcher and dream meta-data, so this is a plain
framework Java app (Views, HttpURLConnection, org.json, zero dependencies),
which also builds with no network access.

## Build

```bash
./build.sh   # framework-only, uses ~/workspace/shield-wifi-sense/.toolchain
# output: Muse-Ambient-0.6.0.apk (debug-signed)
```

A standard Gradle project (`settings.gradle`, `app/build.gradle`) is also
included for Android Studio.

## Install on the Shield (do not do this unattended; it changes the TV)

```bash
adb connect <shield-ip>:5555
adb install -r Muse-Ambient-0.6.0.apk
```

Set as screensaver: **Settings > Device Preferences > Screen saver >
Screen saver > Muse Ambient**, or:

```bash
adb shell settings put secure screensaver_components com.jonathancruzate.museambient/.AmbientDreamService
adb shell settings put secure screensaver_activate_on_sleep 1
```

## Shizuku boost (optional, v0.6.0)

Shizuku is an optional boost tier, never a dependency: everything
works without it, and absent Shizuku shows one quiet "Boost: off"
line in settings with no prompt or nag. When Shizuku is installed,
running, and granted to this app, settings gains a one-tap "Set as
system screensaver (Boost)" button that writes the secure
screensaver keys (which the app itself cannot write) through a
narrow two-verb UserService and reads them back. The grant is
always Jonathan's tap inside Shizuku; the app only requests. Full
record: `docs/v0.6.0-shizuku-boost-2026-12-22.md`.

## Updates with Obtainium

Or add this repo in [Obtainium](https://github.com/ImranR98/Obtainium): it tracks the GitHub releases and keeps the app updated automatically. It works really well.

## License

MIT, see LICENSE. The bundled typefaces (Caveat for Art mode; Newsreader
and Source Sans 3 for the Dashboard) are under the SIL Open Font License
1.1 (license texts ship inside the APK at `assets/fonts/OFL.txt`).
Artworks are public domain; see each item's collection credit in the wall
label.
