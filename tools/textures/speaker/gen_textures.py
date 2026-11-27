"""Generate 16x16 vanilla-style pixel textures for a stone speaker model."""
import base64
import json
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw

OUT = os.path.dirname(os.path.abspath(__file__))


def stone(seed, base=150, spread=10):
    rng = random.Random(seed)
    arr = np.full((16, 16, 3), base, dtype=np.int16)
    grain = np.array([[rng.randint(-spread, spread) for _ in range(16)] for _ in range(16)])
    arr += grain[:, :, None]
    for _ in range(2):
        cx, cy = rng.randint(0, 15), rng.randint(0, 15)
        r = rng.randint(2, 3)
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - cx, y - cy)
                if d <= r:
                    arr[y, x] += int(-12 * (1 - d / (r + 0.001)))
    img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    d = ImageDraw.Draw(img)

    # one hairline crack: dark centre, occasional light chisel edge
    x, y = rng.randint(2, 13), rng.randint(0, 2)
    for _ in range(rng.randint(6, 10)):
        d.point((x, y), fill=(96, 96, 98))
        if rng.random() < 0.5:
            d.point((min(15, x + 1), y), fill=(184, 184, 186))
        x = max(0, min(15, x + rng.choice([-1, 0, 0, 0, 1])))
        y = min(15, y + rng.choice([1, 1, 1, 0]))

    # pits / speckles
    for _ in range(rng.randint(4, 6)):
        px, py = rng.randint(0, 15), rng.randint(0, 15)
        d.point((px, py), fill=(108, 108, 110))
        if py < 15 and rng.random() < 0.6:
            d.point((px, py + 1), fill=(190, 190, 192))
    return img


def grille():
    """Rock plate with staggered hex-ish sound holes (chunky, vanilla resolution)."""
    rng = random.Random(101)
    arr = np.full((16, 16, 3), 150, dtype=np.int16)
    arr += np.array([[rng.randint(-8, 8) for _ in range(16)] for _ in range(16)])[:, :, None]
    img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    d = ImageDraw.Draw(img)
    for row, y0 in enumerate(range(1, 16, 3)):
        offset = 1 if row % 2 else 0
        for x0 in range(1 + offset, 16, 4):
            x1, y1 = min(15, x0 + 1), min(15, y0 + 1)
            d.rectangle([x0, y0, x1, y1], fill=(30, 31, 34))
            d.line([x0, y0 - 1, x1, y0 - 1], fill=(172, 172, 175))
            d.line([x0 - 1, y0, x0 - 1, y1], fill=(112, 112, 114))
    d.rectangle([0, 0, 15, 15], outline=(110, 110, 112))
    return img


def save(img, name):
    path = os.path.join(OUT, name)
    img.save(path)
    img.resize((256, 256), Image.NEAREST).save(os.path.join(OUT, "preview-" + name))
    with open(path, "rb") as fh:
        b64 = base64.b64encode(fh.read()).decode()
    print(f"{name}: bytes={os.path.getsize(path)} b64={len(b64)}")
    return b64


if __name__ == "__main__":
    blobs = {
        "stone-light.png": stone(11, base=160),
        "stone-mid.png": stone(29, base=147),
        "stone-dark.png": stone(47, base=135),
        "grille.png": grille(),
    }
    out = {name: save(img, name) for name, img in blobs.items()}
    with open(os.path.join(OUT, "textures.json"), "w", encoding="utf-8") as fh:
        json.dump(out, fh)
