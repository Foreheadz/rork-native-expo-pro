"""Renders the four framing positions a player can see on a forehead card.

Uses the same math as CustomForehead.renderSquare and ForeheadCard's fade on iOS:
photo scaled to cover a square times zoom, crop window placed by (x, y) across the
overflow, night background, and the top part of the card fading out over 8% of
its height starting at the hide line.
"""
from PIL import Image, ImageDraw, ImageFont

SIDE = 720
PANEL = 560  # panel size inside the grid
NIGHT = (15, 10, 31)
DEFAULT = dict(visible=0.42, y=0.1, x=0.5, zoom=1.0)

PANELS = [
    ("Hide line at 20% — only hair shows (hard)", dict(visible=0.20)),
    ("Hide line at 75% — most of the face (easy)", dict(visible=0.75)),
    ("Vertical pan — window at the bottom of the photo", dict(y=1.0)),
    ("Zoom 2x + sideways pan — window on the left", dict(zoom=2.0, x=0.0, y=0.25)),
]


def clamp(v, lo, hi):
    return max(lo, min(hi, v))


def render_square(src, *, visible, y, x, zoom):
    """CustomForehead.renderSquare + ForeheadCard fade."""
    w, h = src.size
    scale = SIDE / min(w, h) * clamp(zoom, 1, 3)
    dw, dh = round(w * scale), round(h * scale)
    ox, oy = (SIDE - dw) * clamp(x, 0, 1), (SIDE - dh) * clamp(y, 0, 1)
    card = Image.new("RGB", (SIDE, SIDE), NIGHT)
    card.paste(src.resize((dw, dh), Image.LANCZOS), (round(ox), round(oy)))
    vis = clamp(visible, 0.2, 0.75)
    start = max(0.0, vis - 0.08)
    mask = Image.new("L", (SIDE, SIDE), 255)
    px = mask.load()
    fade_top, fade_bottom = round(start * SIDE), round(vis * SIDE)
    for row in range(fade_top, fade_bottom):
        alpha = round(255 * (1 - (row - fade_top) / max(1, fade_bottom - fade_top)))
        for col in range(SIDE):
            px[col, row] = alpha
    for row in range(0, fade_top):
        for col in range(SIDE):
            px[col, row] = 0
    result = Image.new("RGBA", (SIDE, SIDE), NIGHT + (255,))
    result.paste(card, (0, 0), mask)
    return result


def panel(src, label, overrides):
    opts = {**DEFAULT, **overrides}
    card = render_square(src, **opts).resize((PANEL, PANEL), Image.LANCZOS)
    tile = Image.new("RGB", (PANEL, PANEL + 96), NIGHT)
    tile.paste(card, (0, 0))
    d = ImageDraw.Draw(tile)
    font = ImageFont.load_default(size=22)
    tw = d.textlength(label, font=font)
    d.text(((PANEL - tw) / 2, PANEL + 34), label, fill=(235, 230, 245), font=font)
    return tile


def main():
    src = Image.open("assets/generated/sample-face.png").convert("RGB")
    # A real phone photo is taller than wide; crop to 4:5 so panning has room.
    target = (820, 1024)
    left = (src.width - target[0]) // 2
    src = src.crop((left, 0, left + target[0], target[1]))
    grid = Image.new("RGB", (PANEL * 2 + 60, (PANEL + 96) * 2 + 60), NIGHT)
    for i, (label, overrides) in enumerate(PANELS):
        tile = panel(src, label, overrides)
        gx = 20 + (i % 2) * (PANEL + 20)
        gy = 20 + (i // 2) * (PANEL + 96 + 20)
        grid.paste(tile, (gx, gy))
    grid.save("assets/generated/forehead-positions.png")
    print("saved assets/generated/forehead-positions.png", grid.size)


if __name__ == "__main__":
    main()
