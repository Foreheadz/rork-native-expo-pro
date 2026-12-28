"""Renders App Store review screenshots (1242x2688) for the pack IAPs.

Run: python3 scripts/render-iap-review-cards.py
Output: ios-foreheadz/metadata/iap-review/<product_id>.png
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
LOGO = ROOT / "ios-foreheadz/Foreheadz/Assets.xcassets/Logo.imageset/logo.png"
OUT = ROOT / "ios-foreheadz/metadata/iap-review"
BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
W, H = 1242, 2688

PACKS = [
    ("pack_music_1", "Music Icons Pack", "Chart-toppers & legends"),
    ("pack_sports_1", "Sports Legends Pack", "GOATs of every game"),
    ("pack_movies", "Movie Icons Pack", "Blockbuster legends"),
    ("pack_screen_legends", "Screen Legends Pack", "Hollywood royalty"),
    ("pack_tv_favorites", "TV Favorites Pack", "Binge-watch regulars"),
    ("pack_rising_stars", "Rising Stars Pack", "The new A-list"),
    ("pack_action_heroes", "Action Heroes Pack", "Stunts, capes & car chases"),
]


def background() -> Image.Image:
    img = Image.new("RGB", (W, H))
    top, bottom = (27, 14, 58), (6, 3, 16)
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / (H - 1)
        d.line([(0, y), (W, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(top, bottom)))
    return img


def centered(d: ImageDraw.ImageDraw, y: int, text: str, size: int, fill) -> None:
    font = ImageFont.truetype(BOLD, size)
    while d.textlength(text, font=font) > W - 100:
        size -= 4
        font = ImageFont.truetype(BOLD, size)
    d.text(((W - d.textlength(text, font=font)) / 2, y), text, font=font, fill=fill)


def render(pid: str, title: str, tagline: str) -> Path:
    img = background()
    logo = Image.open(LOGO).convert("RGB").resize((700, 700), Image.LANCZOS)
    img.paste(logo, ((W - 700) // 2, 300))
    d = ImageDraw.Draw(img)
    centered(d, 1530, title, 96, (255, 255, 255))
    centered(d, 1690, tagline, 56, (255, 0, 110))
    centered(d, 1830, "$0.99", 150, (255, 201, 51))
    centered(d, 2040, "One-time purchase in the Foreheadz Store", 48, (190, 190, 200))
    path = OUT / f"{pid}.png"
    img.save(path)
    return path


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for p in PACKS:
        print(render(*p))
