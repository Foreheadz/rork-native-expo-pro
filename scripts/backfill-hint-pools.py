#!/usr/bin/env python3
"""Writes the 20-hint pool for every in-game celebrity on the live feed that lacks one.

Run: rork env run -- python3 scripts/backfill-hint-pools.py
Needs ADMIN_PASSWORD in the environment. Safe to rerun: full pools are skipped.
"""
import json
import os
import sys
import time
import urllib.request

BACKEND = os.environ.get("FOREHEADZ_BACKEND", "https://native-expo-pro-backend.rork.app")
PASSWORD = os.environ.get("ADMIN_PASSWORD", "")
if not PASSWORD:
    sys.exit("ADMIN_PASSWORD is not set")


UA = {"User-Agent": "Mozilla/5.0 (ForeheadzAdmin backfill)"}


def get(path):
    with urllib.request.urlopen(urllib.request.Request(BACKEND + path, headers=UA), timeout=60) as r:
        return json.load(r)


def write_pool(cid):
    req = urllib.request.Request(
        BACKEND + "/admin/hints/pool",
        data=json.dumps({"id": cid}).encode(),
        headers={**UA, "Content-Type": "application/json", "X-Admin-Password": PASSWORD},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=180) as r:
        return json.load(r)


feed = get("/feed")["celebrities"]
todo = [c for c in feed if len(c.get("hint_pool") or []) < 20]
print(f"{len(feed)} in-game faces, {len(todo)} need a pool")
failed = []
for c in todo:
    for attempt in range(2):
        try:
            got = write_pool(c["id"]).get("celeb") or {}
            n = len(got.get("hintPool") or [])
            print(f"ok   {c['name']}: {n} hints")
            break
        except Exception as e:  # noqa: BLE001
            if attempt == 1:
                print(f"FAIL {c['name']}: {e}")
                failed.append(c["name"])
            else:
                time.sleep(3)
print(f"done, {len(failed)} failed: {failed}")
