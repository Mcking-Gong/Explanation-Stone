"""Round speaker grille: stone plate with a circular perforated mesh inset."""
import base64
import math
import os
import random

from PIL import Image, ImageDraw

OUT = r"C:\Users\Mcking\Documents\deepseek-harness\default-workspace\speaker-tex"

SIZE = 16
CENTER = (7.5, 7.5)
R_MESH = 6.6          # radius of the perforated mesh
RING = 1.0            # dark bezel thickness
PLATE = (150, 150, 151)
HOLE = (24, 25, 28)
METAL = (118, 120, 124)
DARK_RING = (66, 67, 70)


def build():
    rng = random.Random(7)
    img = Image.new("RGB", (SIZE, SIZE), PLATE)
    px = img.load()
    for y in range(SIZE):
        for x in range(SIZE):
            n = rng.randint(-7, 7)
            px[x, y] = tuple(max(0, min(255, c + n)) for c in PLATE)

    for y in range(SIZE):
        for x in range(SIZE):
            dx, dy = x - CENTER[0], y - CENTER[1]
            r = math.hypot(dx, dy)
            if r > R_MESH + RING:
                continue
            if r > R_MESH:
                px[x, y] = DARK_RING
                continue
            # staggered hex-ish perforation
            row = int((y - 1) // 3)
            offset = 1 if row % 2 else 0
            in_hole = (y % 3 == 1 or y % 3 == 2) and ((x - 1 - offset) % 4 in (0, 1))
            px[x, y] = HOLE if in_hole else METAL

    # lit lip on the top-left of the bezel
    d = ImageDraw.Draw(img)
    for a in range(-180, 181, 6):
        rad = math.radians(a)
        x = CENTER[0] + (R_MESH + RING - 0.4) * math.cos(rad)
        y = CENTER[1] + (R_MESH + RING - 0.4) * math.sin(rad)
        if y < CENTER[1] and x < CENTER[0] + 2:
            d.point((round(x), round(y)), fill=(190, 190, 192))
    return img


if __name__ == "__main__":
    img = build()
    path = os.path.join(OUT, "grille-round.png")
    img.save(path)
    img.resize((256, 256), Image.NEAREST).save(os.path.join(OUT, "preview-grille-round.png"))
    print(base64.b64encode(open(path, "rb").read()).decode())
