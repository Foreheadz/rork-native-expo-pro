"""Sets the admin `pack` field on the 100 faces of the four newer packs.

Run ONLY after builds containing those packs are on testers' phones: older builds
would lock these faces with no way to buy them.

Run: rork env run -- python3 scripts/assign-new-pack-faces.py
"""
import ast, json, os, pathlib, urllib.request, urllib.error

ROOT = pathlib.Path(__file__).resolve().parent.parent
tree = ast.parse((ROOT / "scripts/add-new-packs.py").read_text())
PACKS = next(ast.literal_eval(n.value) for n in tree.body
             if isinstance(n, ast.Assign) and getattr(n.targets[0], "id", "") == "PACKS")

env_file = (ROOT / "android-foreheadz/.env").read_text().splitlines()
base = next(line.split("=", 1)[1] for line in env_file
            if line.startswith("EXPO_PUBLIC_RORK_FUNCTIONS_URL=")).strip("\"' ").rstrip("/")
headers = {
    "Content-Type": "application/json",
    "X-Admin-Password": os.environ["ADMIN_PASSWORD"],
    "User-Agent": "Mozilla/5.0",
}
failed = []
for pack_id, *_, names in PACKS:
    for name in names.split("|"):
        body = json.dumps({"name": name, "pack": pack_id}).encode()
        request = urllib.request.Request(f"{base}/admin/packs/assign", body, headers)
        try:
            urllib.request.urlopen(request, timeout=30).read()
        except urllib.error.HTTPError as error:
            failed.append(f"{pack_id} {name}: {error.code} {error.read()[:200]!r}")
print(f"assigned {100 - len(failed)}/100")
print("\n".join(failed))
