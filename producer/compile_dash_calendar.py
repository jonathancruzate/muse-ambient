#!/usr/bin/env python3
"""compile_dash_calendar.py - the Muse Dash compilation's calendar step.

Muse Dash (space muse-dash) compiles from Google Calendar via
Jonathan's custom Google Calendar Personal connector
(custom.google-calendar-personal, calendar_personal.py agenda); its
data block carries today's agenda and curated
upcoming highlights. Since 2026-11-21 the same compilation also emits
this month file so the Muse Ambient TV feed's wall calendar draws
from the Dash compilation instead of a parallel calendar pipeline in
the feed producer (Jonathan's direction). The producer only reads
this file; it never compiles calendar data itself.

Run by: the muse-dash-morning-refresh cron (daily 06:00 ET) as part of
the Dash rebuild, from an agent shell. The calendar read is the custom
connector only (Jonathan's order 2026-12-16: Muse Ambient sync uses
the custom calendar connector, never the official hatch_gws_cli lane).

Output: dash-calendar.json next to this script:
  { "compiledAt": "<UTC ISO>", "source": "...", "month": "YYYY-MM",
    "days": { "YYYY-MM-DD": { "total": n,
              "events": [ {"title": ..., "time": "3:00 PM"|null,
                           "allDay": bool}, ... up to 4 ] } } }

Curation (mirrors the Dash agenda's own editorial rules):
  - Stephany Garces's calendar (stephanygarces96@gmail.com) excluded
    entirely: her events are hers, never a Dash or Ambient source
    (Jonathan's standing order, restated 2026-11-25)
  - untitled events skipped
  - the nightly "Sleep" block skipped (it spans every night; the
    Dash's own agenda omits it, and it would dot every day)
  - cross-calendar duplicates collapsed (same start + location, one
    title containing the other -> the cleaner title wins)
  - only days inside the current America/New_York month are emitted;
    the +agenda pull is forward-looking, so days earlier in the month
    than the compile date carry no events (the Dash compilation is a
    forward agenda, same as the Dash itself)
"""
import json
import os
import subprocess
import sys
from datetime import datetime, timezone
from zoneinfo import ZoneInfo

HERE = os.path.dirname(os.path.abspath(__file__))
OUT_FILE = os.path.join(HERE, "dash-calendar.json")
CALENDAR_PERSONAL = os.path.join(
    os.path.expanduser("~"), "workspace/custom-connectors/"
    "custom.google-calendar-personal/bin/calendar_personal.py")
ET = ZoneInfo("America/New_York")
MAX_EVENTS_PER_DAY = 4
# Standing exclusion (Jonathan's order, restated 2026-11-25): this
# calendar is never a source for the Dash or the Ambient feed.
EXCLUDED_CALENDARS = {"stephanygarces96@gmail.com"}


def fmt_time(dt):
    return dt.strftime("%-I:%M %p")


def main():
    p = subprocess.run([CALENDAR_PERSONAL, "agenda", "--account",
                        "primary", "--days", "45", "--timezone",
                        "America/New_York"],
                       capture_output=True, text=True, timeout=120)
    if p.returncode != 0:
        print(f"calendar_personal failed rc={p.returncode}: "
              f"{(p.stderr or '')[:200]}")
        return 1
    events = [e for e in json.loads(p.stdout).get("events", [])
              if (e.get("calendar_id") or "") not in EXCLUDED_CALENDARS
              and (e.get("calendar_name") or "") not in EXCLUDED_CALENDARS
              and (e.get("calendar") or "") not in EXCLUDED_CALENDARS]

    now_et = datetime.now(ET)
    month_key = now_et.strftime("%Y-%m")

    # Normalize to (day, start_dt_or_None, title, location, allDay).
    norm = []
    for ev in events:
        title = (ev.get("summary") or "").strip()
        if not title or title == "(No title)" or title == "Sleep":
            continue
        start_raw = ev.get("start") or ""
        location = (ev.get("location") or "").strip()
        if len(start_raw) == 10:  # bare date -> all-day
            day = start_raw
            if not day.startswith(month_key):
                continue
            norm.append({"day": day, "start": None, "title": title,
                         "location": location, "allDay": True})
            continue
        try:
            start = datetime.fromisoformat(start_raw.replace("Z", "+00:00"))
        except ValueError:
            continue
        if start.tzinfo is None:
            continue
        start_et = start.astimezone(ET)
        day = start_et.strftime("%Y-%m-%d")
        if not day.startswith(month_key):
            continue
        norm.append({"day": day, "start": start_et, "title": title,
                     "location": location, "allDay": False})

    # Collapse cross-calendar duplicates: same day + start + location,
    # one title containing the other -> keep the cleaner (shorter,
    # non-suffixed) title.
    norm.sort(key=lambda e: (e["day"], e["start"] is not None,
                             e["start"] or datetime.min.replace(tzinfo=ET),
                             len(e["title"])))
    deduped = []
    for e in norm:
        dup = None
        for kept in deduped:
            if (kept["day"] == e["day"] and kept["start"] == e["start"]
                    and kept["location"] == e["location"]
                    and (kept["title"] in e["title"]
                         or e["title"] in kept["title"])):
                dup = kept
                break
        if dup is None:
            deduped.append(e)

    days = {}
    for e in deduped:
        bucket = days.setdefault(e["day"], [])
        bucket.append({
            "title": e["title"],
            "time": None if e["allDay"] else fmt_time(e["start"]),
            "allDay": e["allDay"],
            "_sort": (0 if e["allDay"] else 1,
                      e["start"] or datetime.min.replace(tzinfo=ET)),
        })
    out_days = {}
    for day, items in sorted(days.items()):
        items.sort(key=lambda x: x["_sort"])
        total = len(items)
        trimmed = [{"title": i["title"], "time": i["time"],
                    "allDay": i["allDay"]}
                   for i in items[:MAX_EVENTS_PER_DAY]]
        out_days[day] = {"total": total, "events": trimmed}

    payload = {
        "compiledAt": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "source": "Muse Dash compilation (calendar_personal.py agenda "
                  "--days 45, via compile_dash_calendar.py)",
        "month": month_key,
        "days": out_days,
    }
    tmp = OUT_FILE + ".tmp"
    with open(tmp, "w") as f:
        json.dump(payload, f, indent=1, sort_keys=True)
    os.replace(tmp, OUT_FILE)
    print(f"wrote {OUT_FILE}: month={month_key} "
          f"days_with_events={len(out_days)} "
          f"events={sum(d['total'] for d in out_days.values())}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
