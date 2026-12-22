# Muse Feed Schema

Muse Ambient polls a single JSON URL (set in MainActivity > Muse feed JSON URL;
empty = bundled sample/demo mode using `app/src/main/assets/home.json`).
Poll interval: every 5 minutes. Last good payload is cached to disk; any
failure is silent and the app keeps cycling art + the last good / sample data.

All fields are optional. The app renders gracefully with any subset.

```json
{
  "houseMode": "Home",
  "whoHome": ["Jonathan", "Stephany"],
  "daisy": { "status": "home", "note": "Walk at 12:30 PM with Mika" },
  "nextEvent": { "title": "Dinner", "time": "7:00 PM" },
  "nowPlaying": "Shield TV: ...",
  "alerts": ["Laundry done", "Bedroom purifier filter due", "Braava finished"],
  "message": { "text": "Daisy walker is here", "expiresAt": "2026-11-21T19:30:00Z" },
  "brief": { "title": "Daily Brief", "lines": ["line 1", "line 2", "line 3", "line 4"] },
  "updatedAt": "2026-11-21T18:00:00Z"
}
```

| Field | Type | Rendering |
|---|---|---|
| `houseMode` | string | Muse Home card: "House: ..." |
| `whoHome` | string[] | Muse Home card: "Home: a, b" |
| `daisy.status` / `daisy.note` | string | Muse Home card Daisy line |
| `nextEvent.title` / `nextEvent.time` | string | Muse Home card "Next:" line |
| `nowPlaying` | string | Muse Home card "Now playing:" line |
| `alerts` | string[] | Muse Home card, one warning line each |
| `message.text` | string | Muse card, plus once as a bottom overlay on the next art slide. No sound, no popup. |
| `message.expiresAt` | ISO-8601 string | Message hidden after this time; omit for no expiry |
| `brief.title` | string | Daily Brief card title (with the Muse wordmark) |
| `brief.lines` | string[] (max 4 used) | Daily Brief card bullets |
| `calendar` | object | Dashboard wall calendar (v0.4.0; see the Dashboard rendering table). `{month: "YYYY-MM", compiledAt: ISO-8601, days: {"YYYY-MM-DD": {total: int, events: [{title, time, allDay}]}}}`. Events per day capped at 4 in `events`; `total` carries the day's true count. Sourced from the Muse Dash compilation (see Producer). Absent field = plain month grid, never an error. |
| `dash` | object | Muse Dash items as readable text lines (v0.4.2; see the Dashboard rendering table). `{compiledAt: ISO-8601, date: "YYYY-MM-DD", lines: [...]}` where each line is an event `{time: "11:30 AM"|null, title}` or an open item `{text}`. Max 6 lines: today's events first, then the Dash's top open items (needs-you first). Sourced from the Muse Dash compilation (see Producer). Absent field = no Dash voice in the footer register, never an error. |
| `updatedAt` | ISO-8601 string | Informational; not rendered in v1 |

Rotation: a Muse card replaces an art slide every N slides (default 4,
configurable). When `brief` data is present, Muse slots alternate between
the Home card and the Daily Brief card. The "Muse" wordmark appears only on
Muse cards, never watermarked on art.

## Dashboard rendering (v0.3.0)

The Dashboard face renders the same payload differently (editorial design;
see README):

| Field | Dashboard rendering |
|---|---|
| `houseMode` | Spine line with a 10 px mode dot (accent fill for Home, umber for Night, hollow ring for Away). The exact value `Night` also triggers the nocturnal inversion. |
| `whoHome` | Ledger HOME slot, one line, comma-joined |
| `daisy.status` / `daisy.note` | Ledger DAISY slot: status line plus note (max 2 lines) |
| `nextEvent.title` / `nextEvent.time` | Ledger NEXT slot: title (max 2 lines) with the time flowing under it |
| `nowPlaying` | Bottom-right zone. Split into track / artist on the first ` - ` if present; a leading `Source: ` prefix is dropped. Idle values (`Nothing playing`, empty) hide the zone; a 15 s debounce prevents flicker between tracks. |
| `message.text` | Muse note: Newsreader italic marginalia with a `MUSE` attribution. Expiry rules unchanged. |
| `brief.title` / `brief.lines` | Daily Brief rotation moment below the datum: 45 s every 5 min between 07:00 and 21:00, only when `brief.lines` is non-empty; yields back to the ledger for 60 s when `daisy` or `nextEvent` changes. |
| `alerts` | Dashboard notification queue (top-right veil). Each string is one notification. A short `Category: headline` prefix (20 chars or fewer before the colon) is split into the eyebrow + headline; otherwise the whole string is the headline and no category is invented. Strings containing `doorbell` or `front door` get the 18 s hold and high priority; others hold 12 s. Only newly appearing strings are offered, so a persistent alert does not re-fire on every 5-minute poll. |
| `updatedAt` | For a live (non-sample) feed, a payload older than 45 minutes marks the feed stale: `nextEvent` and `nowPlaying` are silently suppressed until a fresh payload lands. The bundled sample is exempt so demo mode stays legible. |
| `calendar` | Wall calendar on the right side (v0.4.0; design: the Gemini calendar consult, `~/workspace/shield/gemini-calendar-consult.md`). The month always comes from the device clock; feed events overlay as dots only (max 3 shown, from the day's `total`) when `calendar.month` equals the device's current month. Today: accent numeral (weight stepped) over a 64x4 accent rule. Past days at ink 0.48 with dots at 0.32; future event days at 0.92 with accent dots. Adjacent-month padding cells are bare plaster. At night the grid whispers in parchment tiers (past dots hidden); in house Night mode the calendar is hidden entirely. The Muse note and Now Playing moved to a single-voice footer register under the calendar (panel y1600): they never show simultaneously; Now Playing preempts and yields back after a 20 s idle grace. |
| `dash` | Third voice in the footer register (v0.4.2): the Dash lines render as Newsreader italic marginalia (56 panel, up to 6 single lines, event lines as `time   title`, all-day events and open items as bare text) under a 3 px accent rule with a `MUSE DASH` attribution. The register stays single-voice: Now Playing preempts with the same 20 s grace; when media is idle, the Muse note and the Dash lines rotate every 45 s if both are present (evaluated on the 20 s dashboard tick, so a voice holds 45-60 s), and a lone voice holds the register. Unlike the note, the Dash lines are NOT suppressed at night: they render in the whispered parchment tier (lines at parchment 0.65, attribution and rule at 0.48/0.30), per Jonathan's decision 2026-11-22, so the wall is never item-less. The field is not subject to the 45-minute `updatedAt` staleness suppression; its own `compiledAt` is gated producer-side (date must be today, age at most 36 h). |

## Producer (live since 2026-11-21)

The feed is produced by `producer/muse_feed_producer.py` in this project,
running on the Muse VM under the `muse-ambient-feed.timer` systemd timer
(every 5 minutes). A field is published only when its source verified
during that run; nothing is carried over from a previous payload except
the two agent-side caches below, which are date/age gated.

| Field | Source (verified per run) |
|---|---|
| `houseMode` | SmartThings location mode, live REST via the `st` wrapper (`mode-current`); fallback: HA loopback `sensor.house_mode` |
| `whoHome` | Google Location Sharing (`gls people`): Jonathan / Stephany count as home with a fix < 30 min old within 250 m of the home anchor |
| `daisy` | `bin/daisy_home.py` (SmartThings Find collar verdict). Fresh fix: note "Collar fix at home, N min ago"; stale collar: "Collar quiet; assumed home" (the assumed branch is always labeled) |
| `nextEvent` | Google Calendar agenda via the custom Google Calendar Personal connector (`calendar_personal.py agenda --days 3`, Jonathan's order 2026-12-16: Ambient sync uses the custom calendar connector, never the official lane), cache-only via `producer/calendar-cache.json` (see below); earliest timed future event, untitled skipped, cross-calendar duplicates collapsed |
| `brief` | `producer/brief-lines.json`, written by the `muse-ambient-brief-sync` runtime cron (every 15 min, goal `muse-ambient-app-for-shield-tv`) from the Daily Brief artifact's `getbrief` action (topOfMind + lookingAhead, max 4 lines). Used only when `briefDate` is today (America/New_York) and the cache is < 6 h old |
| `nowPlaying` | HA loopback `media_player.shield`, only when playing/paused with a media title and the entity changed within 20 min; otherwise omitted |
| `alerts` | HA HomeWhiz warning sensors that are on (dryer tank full, dryer check filter, washer no water); otherwise `[]` |
| `message` | Intentionally unset: no real Muse note pipeline exists yet, and a stale or invented note is worse than none |
| `calendar` | **Muse Dash compilation** (Jonathan's direction, 2026-11-21): `producer/compile_dash_calendar.py` runs as part of every Muse Dash refresh (the `muse-dash-morning-refresh` runtime cron now runs it alongside the Dash rebuild, from the same Google Calendar pull) and writes `producer/dash-calendar.json`: the full current month from `calendar_personal.py agenda --days 45` (custom connector), curated (nightly Sleep block skipped, cross-calendar duplicates collapsed, max 4 events/day listed with the true `total` kept, all-day flagged). The producer reads that file, requires its month to be the current month and its `compiledAt` at most 36 h old, and emits the field with `compiledAt` carried through for freshness. Because the Dash agenda pull is forward-looking, days earlier in the month than the compile date carry no events (the Dash has the same property). `nextEvent` deliberately stays on the 15-minute calendar cache: the Dash's upcoming list is curated highlights, not the complete agenda, so Dash-sourcing NEXT would make the TV wrong; both lanes compile from the same Google Calendar. |
| `dash` | **Muse Dash compilation** (v0.4.2): `producer/compile_dash_items.py` runs in the same Dash refresh, immediately after the calendar step, and writes `producer/dash-items.json`. Today's events come from the compilation's own `dash-calendar.json` (the day bucket for today); the top open items come from the Dash's compiled data block (the `dash-data` JSON in the muse-dash space source, which the refresh rebuilds from the tracked items and goals), needs-you items first, headlines capped at 90 chars. Lines are capped at 6 total, events first. The producer requires the file's `date` to be today (America/New_York) and its `compiledAt` at most 36 h old, carries `compiledAt` through, and drops the field otherwise. If the Dash data block cannot be parsed, the compilation still writes the events with no items rather than blanking the wall. |

Why the caches: the calendar read belongs to the agent-side
`muse-ambient-brief-sync` cron, which mirrors the agenda through the
custom Google Calendar Personal connector every 15 minutes; the
producer is cache-only (35-minute freshness gate, no direct calendar
call and no official-connector fallback), so a stale cache drops
`nextEvent` instead of polling. `getbrief` is an artifact action only
an agent can call.

Hosting: the producer ships the JSON over the existing SSH lane to the
Hetzner VPS (`/home/muse/muse-feed/home.json`, atomic rename, so a
failed run leaves the last good file in place). Tailscale Serve exposes
it on the VPS's **tailnet-only** :8443 service at
`https://vps.taila56db5.ts.net:8443/mf-<token>/home.json` (file target,
no directory listing; wrong paths get 403). The Shield is a tailnet
node, so the feed never leaves the tailnet; the 48-hex-char token in
the path is defense in depth and lives only in
`producer/.feed-token` (mode 600, gitignored, never printed). That URL
is set in the app's Settings (persisted `muse_feed_url` pref, verified
by read-back and by live dream captures on 2026-11-21).

Failure behavior: fail-silent end to end. A source that fails drops its
field for that run; if no source verifies, nothing is published; the
app keeps its last-good cached payload, and its 45-minute staleness
rule suppresses `nextEvent` / `nowPlaying` if publishing ever stalls.
Producer run state lands in `producer/producer-state.json` (gitignored).
