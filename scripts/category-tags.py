#!/usr/bin/env python3
"""Tags every uncategorized Foreheadz with a category (actor, musician, athlete, other).

The game picks wrong answers of the same gender and category, so untagged faces got
random decoys. Calls were made from each name plus its existing hints; anyone not
listed below as musician, athlete or other is an actor (film/TV).

Usage:
  python3 scripts/category-tags.py bundled          # writes iOS + Android bundled rosters
  rork env run -- python3 scripts/category-tags.py feed   # patches admin-feed copies (needs ADMIN_PASSWORD)
Safe to rerun: only entries with no category are touched.
"""
import json
import os
import sys
import unicodedata
import urllib.request

MUSICIAN = """Snoop Dogg; Ice Cube; 50 Cent; Jay-Z; Kendrick Lamar; Lil Wayne; Nicki Minaj; Megan Thee Stallion;
Doja Cat; Olivia Rodrigo; Dua Lipa; Harry Styles; Shawn Mendes; Justin Bieber; Bruno Mars; The Weeknd; Sam Smith;
Lewis Capaldi; Charlie Puth; John Legend; Celine Dion; Shania Twain; Carrie Underwood; Luke Combs; Morgan Wallen;
Chris Stapleton; Reba McEntire; Gwen Stefani; Pink; Kesha; Avril Lavigne; Hayley Williams; Lenny Kravitz;
Jon Bon Jovi; Dave Grohl; Sting; Ozzy Osbourne; Mick Jagger; Paul McCartney; Janelle Monáe; Tate McRae;
The Kid LAROI; Benson Boone; Jacob Sartorius"""

ATHLETE = """Stephen Curry; Nikola Jokić; Luka Dončić; Giannis Antetokounmpo; Anthony Edwards; Ja Morant; Joel Embiid;
Kobe Bryant; Michael Jordan; Peyton Manning; Eli Manning; Aaron Rodgers; Josh Allen; Lamar Jackson; Angel Reese;
Breanna Stewart; David Ortiz; Ronald Acuña Jr.; Max Verstappen; Lewis Hamilton; Charles Leclerc; Lando Norris;
Rory McIlroy; Scottie Scheffler; Phil Mickelson; Conor McGregor; Ronda Rousey; Jon Jones; Khabib Nurmagomedov;
Alex Morgan; Megan Rapinoe; David Beckham; Neymar Jr.; Rafael Nadal; Novak Djokovic; Coco Gauff; Lamine Yamal;
Carlos Alcaraz; Jude Bellingham; Victor Wembanyama; Endrick; Bronny James; Cooper Flagg; Cristiano Ronaldo Jr."""

# TV hosts, chefs, business people, creators, famous kids, royals, cartoons.
OTHER = """Gordon Ramsay; Guy Fieri; Martha Stewart; Joanna Gaines; Chip Gaines; Simon Cowell; David Letterman;
Jimmy Fallon; Jimmy Kimmel; Conan O'Brien; Trevor Noah; Stephen Colbert; John Oliver; Anderson Cooper;
Tucker Carlson; Neil deGrasse Tyson; Bill Nye; Mark Cuban; Elon Musk; Jeff Bezos; Warren Buffett; Oprah Winfrey;
Drew Carey; Howie Mandel; Vanna White; Pat Sajak; Bear Grylls; Mike Rowe; David Attenborough; MrBeast; PewDiePie;
Pokimane; Valkyrae; Khaby Lame; Charli D'Amelio; Addison Rae; squidward; North West; JoJo Siwa; A for Adley;
Nidal Wonder; Jules LeBlanc; Mackenzie Ziegler; Blue Ivy Carter; Princess Charlotte"""


def key(name: str) -> str:
    name = name.strip().lstrip("*").strip()
    return unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode().lower()


TAGS: dict[str, str] = {}
for category, block in (("musician", MUSICIAN), ("athlete", ATHLETE), ("other", OTHER)):
    for name in block.replace("\n", " ").split(";"):
        if name.strip():
            TAGS[key(name)] = category


def category_for(name: str) -> str:
    return TAGS.get(key(name), "actor")


ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BUNDLED = [
    os.path.join(ROOT, "ios-foreheadz/Foreheadz/Resources/celebrities.json"),
    os.path.join(ROOT, "android-foreheadz/app/src/main/assets/celebrities.json"),
]


def tag_bundled() -> None:
    for path in BUNDLED:
        with open(path) as f:
            raw = f.read()
        rows = json.loads(raw)
        changed = 0
        for row in rows:
            if not row.get("category"):
                row["category"] = category_for(row["name"])
                changed += 1
        compact = "\n" not in raw.strip()
        with open(path, "w") as f:
            if compact:
                json.dump(rows, f, ensure_ascii=False, separators=(",", ":"))
            else:
                json.dump(rows, f, ensure_ascii=False, indent=2)
        print(f"{os.path.relpath(path, ROOT)}: tagged {changed}")


def tag_feed() -> None:
    backend = os.environ.get("FOREHEADZ_BACKEND", "https://native-expo-pro-backend.rork.app")
    password = os.environ.get("ADMIN_PASSWORD", "")
    if not password:
        sys.exit("ADMIN_PASSWORD is not set")
    headers = {"User-Agent": "Mozilla/5.0 (ForeheadzAdmin tagger)", "X-Admin-Password": password}

    def call(path, method="GET", body=None):
        data = json.dumps(body).encode() if body is not None else None
        h = dict(headers)
        if data is not None:
            h["Content-Type"] = "application/json"
        req = urllib.request.Request(backend + path, data=data, headers=h, method=method)
        with urllib.request.urlopen(req, timeout=60) as r:
            return json.load(r)

    # Category per roster name, after the bundled pass (run `bundled` first).
    with open(BUNDLED[0]) as f:
        roster = {key(r["name"]): r.get("category") or category_for(r["name"]) for r in json.load(f)}
    celebs = []
    for status in ("approved", "pending"):
        offset = 0
        while True:
            page = call(f"/admin/celebs?status={status}&limit=500&offset={offset}").get("celebs", [])
            celebs += page
            if len(page) < 500:
                break
            offset += 500
    updated = skipped = tagged = 0
    for c in celebs:
        if c.get("category"):
            tagged += 1
            continue
        category = roster.get(key(c["name"]))
        if not category:
            skipped += 1
            print(f"skip (not in bundled roster): {c['name']}")
            continue
        call(f"/admin/celebs/{c['id']}", "PATCH", {"patch": {"category": category}})
        updated += 1
    print(f"admin feed: {len(celebs)} rows, updated {updated}, skipped {skipped}, already tagged {tagged}")


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else ""
    if mode == "bundled":
        tag_bundled()
    elif mode == "feed":
        tag_feed()
    else:
        sys.exit("usage: category-tags.py bundled|feed")
