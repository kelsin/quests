"""Render App/Quests/quests.png: a half-unrolled scroll with a check mark."""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

GOLD = (0xd7, 0xb4, 0x5f)
S = 8  # supersample factor
STROKE = 4 * S  # 4 px at final size


def line(d, pts):
    d.line(pts, fill=GOLD + (255,), width=STROKE, joint="curve")
    for x, y in (pts[0], pts[-1]):
        r = STROKE / 2
        d.ellipse((x - r, y - r, x + r, y + r), fill=GOLD + (255,))


def render(out):
    big = Image.new("RGBA", (70 * S, 70 * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)

    def box(x0, y0, x1, y1, r):
        d.rounded_rectangle((x0 * S, y0 * S, x1 * S, y1 * S), radius=r * S,
                            outline=GOLD + (255,), width=STROKE)

    # sheet between the rolls
    d.rectangle((18 * S, 14 * S, 22 * S, 56 * S), fill=GOLD + (255,))
    d.rectangle((48 * S, 14 * S, 52 * S, 56 * S), fill=GOLD + (255,))
    # top and bottom rolls (curled ends)
    box(11, 10, 59, 20, 5)
    box(11, 50, 59, 60, 5)
    # check mark
    pts = [(26 * S, 35 * S), (33 * S, 42 * S), (45 * S, 28 * S)]
    line(d, pts)

    small = big.resize((70, 70), Image.LANCZOS)
    r, g, b, a = small.split()
    flat = Image.new("RGB", small.size, GOLD)
    final = Image.merge("RGBA", (*flat.split(), a))
    Path(out).parent.mkdir(parents=True, exist_ok=True)
    final.save(out, format="PNG", optimize=False, compress_level=9)


if __name__ == "__main__":
    render(sys.argv[1] if len(sys.argv) > 1 else "App/Quests/quests.png")
