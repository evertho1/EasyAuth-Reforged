"""Draws the EasyAuth Reforged icon (flat padlock in the style of the original EasyAuth icon, plus an anvil badge).

Run: uv run --with pillow python branding/make_icon.py
Writes branding/icon.png (512x512) and src/main/resources/easyauth_reforged.png (128x128).
"""
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw

S = 4            # supersampling
N = 512 * S
BLUE = (128, 178, 245, 255)
SHADOW = (104, 152, 222, 255)
KEYHOLE = (110, 160, 232, 255)
WHITE = (255, 255, 255, 255)
ORANGE = (242, 140, 40, 255)
ORANGE_DARK = (214, 112, 22, 255)


def p(v):
    return int(v * S)


# lock bounding box is x 128-344, y 154-410: shift it so its centre is the icon centre (256, 256)
OX, OY = 20, -26


def lock_mask(dx=0, dy=0):
    dx, dy = dx + OX, dy + OY
    m = Image.new("L", (N, N), 0)
    d = ImageDraw.Draw(m)
    # shackle: thick top half ring
    cx, cy, r, t = 236 + dx, 232 + dy, 78, 32
    d.ellipse([p(cx - r), p(cy - r), p(cx + r), p(cy + r)], fill=255)
    d.ellipse([p(cx - r + t), p(cy - r + t), p(cx + r - t), p(cy + r - t)], fill=0)
    d.rectangle([p(cx - r), p(cy), p(cx + r), p(cy + 60)], fill=0)
    d.rectangle([p(cx - r), p(cy), p(cx - r + t), p(cy + 40)], fill=255)
    d.rectangle([p(cx + r - t), p(cy), p(cx + r), p(cy + 40)], fill=255)
    # body
    d.rounded_rectangle([p(128 + dx), p(250 + dy), p(344 + dx), p(410 + dy)], radius=p(18), fill=255)
    return m


def main():
    root = Path(__file__).resolve().parent.parent
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    circle = Image.new("L", (N, N), 0)
    ImageDraw.Draw(circle).ellipse([p(16), p(16), p(496), p(496)], fill=255)
    img.paste(BLUE, (0, 0), circle)

    # long diagonal shadow, clipped to the circle
    shadow = Image.new("L", (N, N), 0)
    for i in range(0, 360, 2):
        shadow = ImageChops.lighter(shadow, lock_mask(i, i))
    shadow = ImageChops.multiply(shadow, circle)
    img.paste(SHADOW, (0, 0), shadow)

    img.paste(WHITE, (0, 0), lock_mask())
    d = ImageDraw.Draw(img)
    # keyhole
    kx, ky = 236 + OX, 300 + OY
    d.ellipse([p(kx - 22), p(ky - 22), p(kx + 22), p(ky + 22)], fill=KEYHOLE)
    d.rounded_rectangle([p(kx - 9), p(ky), p(kx + 9), p(ky + 64)], radius=p(6), fill=KEYHOLE)

    # anvil badge (the "Reforged" mark)
    bx, by, br = 396, 396, 96
    d.ellipse([p(bx - br - 12), p(by - br - 12), p(bx + br + 12), p(by + br + 12)], fill=WHITE)
    d.ellipse([p(bx - br), p(by - br), p(bx + br), p(by + br)], fill=ORANGE)
    d.pieslice([p(bx - br), p(by - br), p(bx + br), p(by + br)], start=-45, end=135, fill=ORANGE_DARK)
    anvil = [(-84, -32), (-42, -40), (62, -40), (62, -14), (30, -14), (18, 10), (36, 10), (36, 34),
             (-40, 34), (-40, 10), (-22, 10), (-34, -14), (-46, -14), (-62, -22)]
    k = br / 100
    d.polygon([(p(bx + x * k), p(by + y * k)) for x, y in anvil], fill=WHITE)

    out = img.resize((512, 512), Image.LANCZOS)
    (root / "branding").mkdir(exist_ok=True)
    out.save(root / "branding" / "icon.png")
    out.resize((128, 128), Image.LANCZOS).save(root / "src" / "main" / "resources" / "easyauth_reforged.png")


if __name__ == "__main__":
    main()
