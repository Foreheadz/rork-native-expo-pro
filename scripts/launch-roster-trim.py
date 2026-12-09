#!/usr/bin/env python3
"""Launch roster trim (approved 2026-12-09): switches 50 lesser-known free actors out of the
game (In Game off, not deleted; turn back on in the admin dashboard) and fixes two tags.

Run: rork env run -- python3 scripts/launch-roster-trim.py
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

SWITCH_OFF = """Ava Mendez; C. Thomas Howell; Rupert Friend; Emily Mortimer; Taissa Farmiga; Mia Wasikowska;
Ethan Suplee; Jennifer Jason Leigh; Colman Domingo; Phoebe Dynevor; Nicola Coughlan; Madelyn Cline;
Leah Sava Jeffries; Walker Scobell; Gordon Cormier; Iain Armitage; Kylie Cantrall; Peyton Elizabeth Lee;
Sofia Wylie; Milo Manheim; Marsai Martin; Joshua Bassett; Ariana Greenblatt; Joseph Quinn; Lakeith Stanfield;
Jeffrey Wright; Paul Dano; Riz Ahmed; Michael Sheen; Freddie Highmore; Asa Butterfield; Logan Lerman;
Felicity Jones; Gemma Chan; Mary Elizabeth Winstead; Rooney Mara; Alicia Vikander; Carey Mulligan; Eva Green;
Tim Robbins; Bill Pullman; Timothy Olyphant; Kathryn Hahn; Lily James; Lily Collins; Rachel Zegler;
Pedro Alonso; Álvaro Morte; Park Seo-joon; Gong Yoo"""

RETAG = {"Sailor Moon": "other", "Pat McAfee": "other"}


def key(name: str) -> str:
    name = name.strip().lstrip("*").strip()
    return unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode().lower()


def call(path, method="GET", body=None):
    headers = {"User-Agent": "Mozilla/5.0 (ForeheadzAdmin trim)", "X-Admin-Password": PASSWORD}
    data = json.dumps(body).encode() if body is not None else None
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(BACKEND + path, data=data, headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.load(r)


off = {key(n) for n in SWITCH_OFF.replace("\n", " ").split(";") if n.strip()}
retag = {key(n): c for n, c in RETAG.items()}
rows = call("/admin/celebs?status=approved&limit=2000")["celebs"]
by_key = {key(r["name"]): r for r in rows}

missing = sorted(off - by_key.keys()) + sorted(retag.keys() - by_key.keys())
switched = 0
for k in sorted(off & by_key.keys()):
    r = by_key[k]
    if r.get("inGame"):
        call(f"/admin/celebs/{r['id']}", "PATCH", {"patch": {"inGame": False}})
        switched += 1
retagged = 0
for k, cat in retag.items():
    r = by_key.get(k)
    if r and r.get("category") != cat:
        call(f"/admin/celebs/{r['id']}", "PATCH", {"patch": {"category": cat}})
        retagged += 1
print(f"switched off {switched}, retagged {retagged}, not found: {missing}")
