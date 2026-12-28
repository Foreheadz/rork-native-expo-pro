"""Creates and activates the Google Play products for the four newer packs ($0.99 each),
copying regional prices from pack_movies.

Run: python3 scripts/create-new-pack-products.py
"""
import json, subprocess, tempfile

PACKS = [
    ("pack_screen_legends", "Screen Legends", "Hollywood royalty"),
    ("pack_tv_favorites", "TV Favorites", "Binge-watch regulars"),
    ("pack_rising_stars", "Rising Stars", "The new A-list"),
    ("pack_action_heroes", "Action Heroes", "Stunts, capes & car chases"),
]
APP = ["--app", "android-foreheadz"]


def rork(*args: str) -> str:
    r = subprocess.run(["rork", "play", "products", *args, *APP, "--json"], capture_output=True, text=True)
    if r.returncode != 0:
        raise SystemExit(r.stdout + r.stderr)
    return r.stdout


template = json.loads(rork("get", "pack_movies"))["product"]
for pid, title, description in PACKS:
    product = json.loads(json.dumps(template))
    product["productId"] = pid
    product["listings"] = [{"languageCode": "en-US", "title": title, "description": description}]
    option = product["purchaseOptions"][0]
    option["purchaseOptionId"] = pid.replace("_", "-")
    option.pop("state", None)
    with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as f:
        json.dump(product, f)
    rork("set", pid, "--file", f.name)
    done = json.loads(rork("options", "activate", pid, option["purchaseOptionId"]))
    print(pid, done["status"], done["product"]["purchaseOptions"][0]["state"])
