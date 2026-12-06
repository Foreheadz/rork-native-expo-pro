#!/usr/bin/env python3
"""Copies each face's hint pool from the live feed into the catalogs bundled in the iOS and Android apps.

Run: python3 scripts/bundle-hint-pools.py
Faces are matched by name; the shown 4 hints are left as they are. Rerun after writing new pools.
"""
import json
import urllib.request

BACKEND = "https://native-expo-pro-backend.rork.app"
CATALOGS = [
    "ios-foreheadz/Foreheadz/Resources/celebrities.json",
    "android-foreheadz/app/src/main/assets/celebrities.json",
]

req = urllib.request.Request(BACKEND + "/feed", headers={"User-Agent": "Mozilla/5.0 (Foreheadz bundler)"})
with urllib.request.urlopen(req, timeout=60) as r:
    feed = json.load(r)["celebrities"]
pools = {c["name"].lower(): c["hint_pool"] for c in feed if len(c.get("hint_pool") or []) >= 4}

for path in CATALOGS:
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    items = data if isinstance(data, list) else data["celebrities"]
    matched = 0
    for item in items:
        pool = pools.get(item["name"].lower())
        if pool:
            item["hint_pool"] = pool
            matched += 1
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
    print(f"{path}: {matched}/{len(items)} faces now carry a pool")
