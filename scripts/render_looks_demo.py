"""Renders the four ForeheadLook variants the game applies per round.

Original, mirrored, closeUp (1.35x zoom anchored to the top) and blurred, on top of
the same top-aligned square framing the game uses for bundled faces, with the fade.
Look math mirrors ForeheadCard.lookEffect in the iOS app.
"""
from PIL import Image, ImageDraw, ImageFilter, ImageFont

SIDE = 720
PANEL = 560
NIGHT = (15, 10, 31)
VISIBLE = 0.36  # ForeheadCard's fallback when no portrait is loaded yet


def clamp(v, lo, hi):
    return max(lo, min(hi, v))


def square_top(src):
    """PortraitService.squareTop: photo scaled to cover a square, top-aligned."""
    w, h = src.size
    scale = SIDE / min(w, h)
    dw, dh = round(w * scale), round(h * scale)
    card = Image.new("RGB", (SIDE, SIDE), NIGHT)
    card.paste(src.resize((dw, dh), Image.LANCZOS), (round((SIDE - dw) / 2), 0))
    return card


def fade(card):
    mask = Image.new("L", (SIDE, SIDE), 255)
    px = mask.load()
    start, bottom = round((VISIBLE - 0.08) * SIDE), round(VISIBLE * SIDE)
    for row in range(0, start):
        for col in range(SIDE):
            px[col, row] = 0
    for row in range(start, bottom):
        alpha = round(255 * (1 - (row - start) / max(1, bottom - start)))
        for col in range(SIDE):
            px[col, row] = alpha
    out = Image.new("RGBA", (SIDE, SIDE), NIGHT + (255,))
    out.paste(card, (0, 0), mask)
    return out


def apply_look(base, look):
    if look == "original":
        return base
    if look == "mirrored":
        return base.transpose(Image.FLIP_LEFT_RIGHT)
    if look == "closeUp":
        # scaleEffect(1.35, anchor: .top): drawn size x1.35, top edge and center kept.
        dw, dh = round(SIDE * 1.35), round(SIDE * 1.35)
        zoomed = base.resize((dw, dh), Image.LANCZOS)
        card = Image.new("RGB", (SIDE, SIDE), NIGHT)
        card.paste(zoomed, (round((SIDE - dw) / 2), 0))
        return card
    if look == "blurred":
        # blur(radius: 9pt) on a ~350pt-wide card ≈ 18px at this 720px render.
        return base.filter(ImageFilter.GaussianBlur(18))
    raise ValueError(look)


LOOKS = [
    ("Original", "original"),
    ("Mirrored", "mirrored"),
    ("Close-up — 1.35x, anchored top", "closeUp"),
    ("Blurred", "blurred"),
]


def main():
    src = Image.open("assets/generated/sample-face.png").convert("RGB")
    target = (820, 1024)
    left = (src.width - target[0]) // 2
    src = src.crop((left, 0, left + target[0], target[1]))
    base = square_top(src)
    grid = Image.new("RGB", (PANEL * 2 + 60, (PANEL + 96) * 2 + 60), NIGHT)
    font = ImageFont.load_default(size=22)
    for i, (label, look) in enumerate(LOOKS):
        card = fade(apply_look(base, look)).resize((PANEL, PANEL), Image.LANCZOS)
        tile = Image.new("RGB", (PANEL, PANEL + 96), NIGHT)
        tile.paste(card, (0, 0))
        d = ImageDraw.Draw(tile)
        tw = d.textlength(label, font=font)
        d.text(((PANEL - tw) / 2, PANEL + 34), label, fill=(235, 230, 245), font=font)
        grid.paste(tile, (20 + (i % 2) * (PANEL + 20), 20 + (i // 2) * (PANEL + 96 + 20)))
    grid.save("assets/generated/forehead-looks.png")
    print("saved assets/generated/forehead-looks.png", grid.size)


if __name__ == "__main__":
    main()
