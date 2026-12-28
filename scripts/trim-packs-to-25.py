"""One-off (28 Dec 2026): every pack to 25 faces, free set to 250.

Trims the lists in both apps and the admin targets, copies five pack faces that only
existed (switched off) in Base44 into the admin catalog, shelves the 13 dropped faces
and switches 9 shelved faces back on as free.

Run: rork env run -- python3 scripts/trim-packs-to-25.py
"""
import json, os, pathlib, re, urllib.request

DROP = ["Dennis Quaid", "Tim Robbins", "Annette Bening", "Ken Jeong", "Jason Segel", "Tom Selleck",
        "Daniel Kaluuya", "Dakota Johnson", "Shailene Woodley", "Sebastian Stan", "Orlando Bloom",
        "Jean-Claude Van Damme", "Eli Manning"]
IMPORT = ["Al Pacino", "Clint Eastwood", "Harrison Ford", "Matt Damon", "Russell Crowe"]
ENABLE = ["Rachel Zegler", "Lily James", "Felicity Jones", "Alicia Vikander", "Rooney Mara",
          "Kathryn Hahn", "Logan Lerman", "Colman Domingo", "Bill Pullman"]

# Code: remove the dropped names from every list.
def edit(path, fn):
    p = pathlib.Path(path)
    p.write_text(fn(p.read_text()))

def strip_names(s, sep):
    for n in DROP:
        esc = re.escape(n)
        if sep == "|":
            s, count = re.subn(rf'\|{esc}(?=[|"])|(?<="){esc}\|', "", s)
        else:
            s, count = re.subn(rf'"{esc}",[ \t]*|,[ \t]*"{esc}"', "", s)
        assert count == 1 or (n == "Eli Manning" and sep == "|"), (n, count)
    return s

edit("android-foreheadz/app/src/main/java/com/rork/foreheadz/model/PackCatalog.kt", lambda s: strip_names(s, ","))
edit("ios-foreheadz/Foreheadz/Models/PackCatalog.swift", lambda s: strip_names(s, ","))
edit("scripts/add-new-packs.py", lambda s: strip_names(s, "|").replace("28-face", "25-face")
     .replace("== 28 for p", "== 25 for p").replace("== 112", "== 100").replace("a 28 target", "a 25 target")
     .replace("target: 28 }}", "target: 25 }}"))
edit("scripts/assign-new-pack-faces.py", lambda s: s.replace("112", "100"))
edit("web-foreheadz-admin/src/lib/backend.ts", lambda s: s.replace(", target: 28 }", " }"))

# Live catalog.
base = next(l.split("=", 1)[1] for l in open("android-foreheadz/.env")
            if l.startswith("EXPO_PUBLIC_RORK_FUNCTIONS_URL=")).strip("\"' \n").rstrip("/")

def call(path, body=None, method=None, mime="application/json"):
    data = body if isinstance(body, (bytes, type(None))) else json.dumps(body).encode()
    req = urllib.request.Request(base + path, data, {"User-Agent": "Mozilla/5.0", "Content-Type": mime,
                                 "X-Admin-Password": os.environ["ADMIN_PASSWORD"]}, method=method)
    return json.load(urllib.request.urlopen(req, timeout=60))

def records():
    return {c["name"]: c for c in call("/admin/celebs?status=approved&limit=2000")["celebs"]}

base44 = "69a4a6e103289c5333a9aeab"
rows = json.load(urllib.request.urlopen(urllib.request.Request(
    f"https://base44.app/api/apps/{base44}/entities/Celebrity?limit=5000",
    headers={"X-App-Id": base44, "User-Agent": "Mozilla/5.0"}), timeout=60))
current = records()
for name in IMPORT:
    if name in current:
        continue
    row = next(r for r in rows if r["name"] == name)
    image = urllib.request.urlopen(urllib.request.Request(row["image_url"], headers={"User-Agent": "Mozilla/5.0"}), timeout=60)
    mime, new_id = image.headers.get_content_type(), f"fz_{row['id']}"
    call(f"/admin/image/{new_id}", image.read(), "PUT", mime)
    call("/admin/import", {"id": new_id, "name": name, "mime": mime, "hints": row.get("hints") or [],
         "category": row.get("category"), "gender": row.get("gender"), "difficulty": row.get("difficulty"),
         "maskHeight": float(row.get("maskHeight") or 65)})
    if row.get("hint_pool"):
        call(f"/admin/celebs/{new_id}", {"patch": {"hintPool": row["hint_pool"]}}, "PATCH")

current = records()
for name in DROP:
    patch = {"inGame": False, "pack": None}
    call(f"/admin/celebs/{current[name]['id']}", {"patch": patch}, "PATCH")
for name in ENABLE:
    assert not current[name]["inGame"] or name in ENABLE
    call(f"/admin/celebs/{current[name]['id']}", {"patch": {"inGame": True}}, "PATCH")
print("done")
