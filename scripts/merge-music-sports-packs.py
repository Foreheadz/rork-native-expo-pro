#!/usr/bin/env python3
"""Merge Music 1+2 and Sports 1+2 into one pack each (approved 2026-12-09).

The 25 best-known musicians go to pack_music_1 ("Music Icons"), the 25 best-known athletes
to pack_sports_1 ("Sports Legends"); the other 50 move to free play (pack = null).
pack_music_2 and pack_sports_2 are retired. Pending rows (Shohei Ohtani) are updated too.

Run: rork env run -- python3 scripts/merge-music-sports-packs.py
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

MUSIC_PACK = """Taylor Swift; Beyoncé; Rihanna; Adele; Billie Eilish; Ariana Grande; Drake; Ed Sheeran;
Justin Bieber; Bruno Mars; Harry Styles; The Weeknd; Sabrina Carpenter; Olivia Rodrigo; Dua Lipa;
Miley Cyrus; Post Malone; Kendrick Lamar; Jay-Z; Snoop Dogg; Nicki Minaj; Jennifer Lopez;
Paul McCartney; Celine Dion; Cardi B"""
SPORTS_PACK = """Michael Jordan; LeBron James; Kobe Bryant; Tiger Woods; Stephen Curry; Simone Biles;
Usain Bolt; Mike Tyson; David Beckham; Shohei Ohtani; Peyton Manning; Conor McGregor; Rafael Nadal;
Novak Djokovic; Neymar Jr.; Lewis Hamilton; Aaron Rodgers; Josh Allen; Lamar Jackson;
Giannis Antetokounmpo; Angel Reese; Coco Gauff; Eli Manning; Ronda Rousey; Luka Dončić"""
FREE = """Avril Lavigne; Benson Boone; Carrie Underwood; Ice Cube; Morgan Wallen; Ozzy Osbourne; Pink;
50 Cent; Blue Ivy Carter; Charlie Puth; Doja Cat; Gwen Stefani; Hayley Williams; John Legend;
Jon Bon Jovi; Kesha; Lenny Kravitz; Lil Wayne; Luke Combs; Megan Thee Stallion; Mick Jagger;
Reba McEntire; Sam Smith; Sting; The Kid LAROI;
Alex Morgan; Bronny James; Charles Leclerc; Endrick; Jude Bellingham; Khabib Nurmagomedov;
Max Verstappen; Nikola Jokić; Phil Mickelson; Victor Wembanyama; A'ja Wilson; Breanna Stewart;
Carlos Alcaraz; Cooper Flagg; Cristiano Ronaldo Jr.; David Ortiz; Ja Morant; Joel Embiid; Jon Jones;
Lamine Yamal; Lando Norris; Megan Rapinoe; Ronald Acuña Jr.; Rory McIlroy; Scottie Scheffler"""


def key(name: str) -> str:
    name = name.strip().lstrip("*").strip()
    return unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode().lower()


def names(block: str):
    return [n.strip() for n in block.replace("\n", " ").split(";") if n.strip()]


def call(path, method="GET", body=None):
    headers = {"User-Agent": "Mozilla/5.0 (ForeheadzAdmin merge)", "X-Admin-Password": PASSWORD}
    data = json.dumps(body).encode() if body is not None else None
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(BACKEND + path, data=data, headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.load(r)


target = {}
for n in names(MUSIC_PACK):
    target[key(n)] = "pack_music_1"
for n in names(SPORTS_PACK):
    target[key(n)] = "pack_sports_1"
for n in names(FREE):
    target[key(n)] = None
assert len(target) == 100, len(target)

rows = []
for status in ("approved", "pending"):
    rows += call(f"/admin/celebs?status={status}&limit=2000")["celebs"]

found, changed = set(), 0
for r in rows:
    k = key(r["name"])
    if k not in target:
        if r.get("pack") in ("pack_music_2", "pack_sports_2"):
            print(f"WARNING unlisted face still in a retired pack: {r['name']}")
        continue
    found.add(k)
    want = target[k]
    if (r.get("pack") or None) != want:
        call(f"/admin/celebs/{r['id']}", "PATCH", {"patch": {"pack": want}})
        changed += 1
print(f"updated {changed}, not in admin DB: {sorted(set(target) - found)}")
