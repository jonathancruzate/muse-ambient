#!/usr/bin/env python3
"""compile_dash_items.py - the Muse Dash compilation's wall-items step.

Sibling of compile_dash_calendar.py. Since 2026-11-22 the Muse
Ambient TV feed also carries the Dash's actual items as readable text
lines (Jonathan's direction: Muse Dash is the screensaver feed
source; the v0.4.0 calendar alone only ever showed dots, and at night
the wall read as empty). This step runs inside every Muse Dash
refresh (the muse-dash-morning-refresh cron), right after
compile_dash_calendar.py, and writes dash-items.json next to this
script. The feed producer only reads that file; it never compiles
Dash data itself.

Contents (capped at MAX_LINES total):
  - today's events, from the Dash compilation's own calendar output
    (dash-calendar.json, written minutes earlier in the same refresh):
    {"time": "11:30 AM"|null, "title": ...} lines, events first.
  - the Dash's top open items as {"text": headline} lines, filling
    the remaining slots: items whose status is "needs_you" first
    (stable order), then the rest in the Dash's own group order.

Open-item source: the Muse Dash's compiled data block, the
`dash-data` JSON embedded in ~/workspace/ts-spaces/muse-dash/
index.html. That block IS the Dash compilation's output: the refresh
rebuilds it from the tracked items and goals (the compilation inputs,
which only an agent can read) and the Dash renders from it. Reading
the block reads the compilation's data, not its rendered HTML; the
TV mirroring it shows exactly what the Dash itself currently shows.

Failure behavior: if dash-calendar.json is missing, for another
month, or older than 36 h, this step fails (exit 1) and leaves any
previous dash-items.json untouched, so the producer's own age gate
retires it. If the Dash data block cannot be parsed, the step still
writes the events with an empty items list and says so: the wall
keeps today's agenda rather than going blank over an items hiccup.
"""
import json
import os
import re
import sys
from datetime import datetime, timezone
from zoneinfo import ZoneInfo

HERE = os.path.dirname(os.path.abspath(__file__))
OUT_FILE = os.path.join(HERE, "dash-items.json")
CAL_FILE = os.path.join(HERE, "dash-calendar.json")
DASH_HTML = os.path.expanduser("~/workspace/ts-spaces/muse-dash/index.html")
ET = ZoneInfo("America/New_York")
MAX_LINES = 6
MAX_ITEM_CHARS = 90
CAL_MAX_AGE_S = 36 * 3600


def load_today_events(now_et):
    with open(CAL_FILE) as f:
        cal = json.load(f)
    if cal.get("month") != now_et.strftime("%Y-%m"):
        raise RuntimeError("dash-calendar.json is for another month")
    gen = datetime.fromisoformat(cal["compiledAt"].replace("Z", "+00:00"))
    age = (datetime.now(timezone.utc) - gen).total_seconds()
    if age > CAL_MAX_AGE_S:
        raise RuntimeError(f"dash-calendar.json is {int(age / 3600)}h old")
    day = (cal.get("days") or {}).get(now_et.strftime("%Y-%m-%d")) or {}
    lines = []
    for ev in day.get("events") or []:
        title = (ev.get("title") or "").strip()
        if not title:
            continue
        lines.append({"time": None if ev.get("allDay") else ev.get("time"),
                      "title": title})
    return lines


def load_open_items():
    """(headlines, dash_updated_at) from the Dash's compiled data block."""
    with open(DASH_HTML) as f:
        html = f.read()
    m = re.search(r'id="dash-data"[^>]*>(.*?)</script>', html, re.S)
    if not m:
        raise RuntimeError("dash-data block not found in the Dash space")
    data = json.loads(m.group(1))
    items = []
    for group in data.get("groups") or []:
        for it in group.get("items") or []:
            headline = (it.get("headline") or "").strip()
            if headline:
                items.append({"text": headline[:MAX_ITEM_CHARS],
                              "needs_you": it.get("status") == "needs_you"})
    items.sort(key=lambda i: 0 if i["needs_you"] else 1)  # stable
    updated = (data.get("profile") or {}).get("updatedAt")
    return [{"text": i["text"]} for i in items], updated


def main():
    now_et = datetime.now(ET)
    try:
        lines = load_today_events(now_et)
    except Exception as e:
        print(f"calendar source unusable, leaving previous file: {e}")
        return 1
    items, dash_updated = [], None
    try:
        items, dash_updated = load_open_items()
    except Exception as e:
        print(f"warning: open items unavailable ({e}); events only")
    lines = (lines + items)[:MAX_LINES]
    if not lines:
        print("nothing to publish; leaving previous file untouched")
        return 1
    payload = {
        "compiledAt": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "date": now_et.strftime("%Y-%m-%d"),
        "source": "Muse Dash compilation (dash-calendar.json for today's "
                  "events; the Dash data block for open items), via "
                  "compile_dash_items.py",
        "dashUpdatedAt": dash_updated,
        "lines": lines,
    }
    tmp = OUT_FILE + ".tmp"
    with open(tmp, "w") as f:
        json.dump(payload, f, indent=1, sort_keys=True)
    os.replace(tmp, OUT_FILE)
    print(f"wrote {OUT_FILE}: date={payload['date']} lines={len(lines)} "
          f"dashUpdatedAt={dash_updated}")
    for ln in lines:
        print("  ", ln)
    return 0


if __name__ == "__main__":
    sys.exit(main())
