#!/usr/bin/env python3
"""Free roster to 350 (approved 2026-12-09): switches 11 actors from the launch trim
back on (In Game on). They were switched off, never deleted; deleted names are skipped
and backups fill in.

Run: rork env run -- python3 scripts/roster-to-350.py
Needs ADMIN_PASSWORD. Safe to rerun.
"""
import json
import os
import sys
import unicodedata
import urllib.request

BACKEND = os.environ.get("FOREHEADZ_BACKEND", "https://native-expo-pro-backend.rork.app")
PASSWORD = os.environ.get("ADMIN_PASSWORD", "")
if not PASSWORD:
    sys.exit("ADMIN_PASSWORD is not set")

PRIORITY = """Carey Mulligan; Eva Green; Tim Robbins; Lily Collins; Freddie Highmore; Michael Sheen;
Timothy Olyphant; Riz Ahmed; Paul Dano; Jeffrey Wright; Gong Yoo"""
BACKUPS = "Kathryn Hahn; Lily James; Rooney Mara; Bill Pullman"

TARGET = 11


def key(name: str) -> str:
    name = name.strip().lstrip("*").strip()
    return unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode().lower()


def call(path, method="GET", body=None):
    headers = {"User-Agent": "Mozilla/5.0 (ForeheadzAdmin roster)", "X-Admin-Password": PASSWORD}
    data = json.dumps(body).encode() if body is not None else None
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(BACKEND + path, data=data, headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.load(r)


rows = call("/admin/celebs?status=approved&limit=2000")["celebs"]
by_key = {key(r["name"]): r for r in rows}

order = [n.strip() for n in (PRIORITY + ";" + BACKUPS).replace("\n", " ").split(";") if n.strip()]
switched, already_on, missing = [], [], []
for name in order:
    if len(switched) >= TARGET:
        break
    r = by_key.get(key(name))
    if r is None:
        missing.append(name)
        continue
    if r.get("inGame"):
        already_on.append(r["name"])
        continue
    call(f"/admin/celebs/{r['id']}", "PATCH", {"patch": {"inGame": True}})
    switched.append(r["name"])

free = sum(1 for r in rows if not r.get("pack"))
print(f"switched on {len(switched)}: {'; '.join(switched)}")
print(f"already on: {'; '.join(already_on) or 'none'}")
print(f"not found (deleted): {'; '.join(missing) or 'none'}")
print(f"free foreheads in feed now: {free + len(switched)} (pack members unchanged)")
