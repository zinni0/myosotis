#!/usr/bin/env python3
"""Erzeugt den Zweig als Vektorgrafik: oben in der App und als App-Icon.

Aufruf: make icon. Die Blüten und Blätter sind aus kleinen Zeichen aufgebaut,
jedes 5 x 7 Punkte groß in einer Zelle von 6 x 8.
"""

import math
from pathlib import Path

RES = "app/src/main/res"
BACKGROUND = "#0E100C"
# Android begrenzt Zeichenketten, Lint warnt ab dieser Länge je Pfad.
PATH_LIMIT = 800
# Die sichere Zone eines adaptiven Icons ist ein Kreis mit 66 dp in 108 dp.
ICON_SIZE = 108
ICON_RADIUS = 32
COLUMNS = 33
HEADER_WIDTH = 76
# Der helle Ring um die Mitte braucht auf hellem Grund Kontrast, dort ist er blau wie der Akzent.
RING = (244, 240, 222)
HEADER_RING = (50, 89, 184)

GLYPHS = {
    ".": ["     "] * 5 + ["  #  ", "     "],
    ":": ["     ", "     ", "  #  ", "     ", "     ", "  #  ", "     "],
    "-": ["     "] * 3 + ["#####"] + ["     "] * 3,
    "=": ["     ", "     ", "#####", "     ", "#####", "     ", "     "],
    "+": ["     ", "  #  ", "  #  ", "#####", "  #  ", "  #  ", "     "],
    "*": ["     ", "# # #", " ### ", "#####", " ### ", "# # #", "     "],
    "#": [" # # ", " # # ", "#####", " # # ", "#####", " # # ", " # # "],
    "%": ["##   ", "##  #", "   # ", "  #  ", " #   ", "#  ##", "   ##"],
    "@": [" ### ", "#   #", "# ###", "# # #", "# ###", "#    ", " ####"],
}


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def blossom(x, y, cx, cy, radius, rot=0):
    """Zeichen und Farbe der Blüte an diesem Punkt oder None."""
    dx, dy = x - cx, y - cy
    r = math.hypot(dx, dy)
    if r < radius * 0.17:
        return "@", (246, 201, 69)
    if r < radius * 0.31:
        return "*", RING
    theta = (math.degrees(math.atan2(dy, dx)) - rot + 90) % 72
    # 0 ist die Achse eines Blütenblatts, 36 die Lücke.
    off = min(theta, 72 - theta)
    edge = radius * (1.0 - 0.36 * (off / 36) ** 2.4)
    if r > edge or (r * math.sin(math.radians(36 - off)) < radius * 0.075 and r > radius * 0.34):
        return None
    t = (r - radius * 0.31) / (radius * 0.69)
    if off < 4 and t < 0.55:
        return ":", (190, 214, 255)
    char = "-=+*#%"[min(5, int(t * 6.4))]
    if t > 0.7:
        char = "#" if off < 24 else "%"
    return char, mix((170, 200, 255), (62, 108, 214), min(1, t))


def near_line(x, y, start, end, width):
    ax, ay = start
    bx, by = end
    t = max(0, min(1, ((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / ((bx - ax) ** 2 + (by - ay) ** 2)))
    return math.hypot(x - ax - t * (bx - ax), y - ay - t * (by - ay)) < width


def leaf(x, y, cx, cy, a, b, angle):
    c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
    u = (x - cx) * c + (y - cy) * s
    v = -(x - cx) * s + (y - cy) * c
    if (u / a) ** 2 + (v / b) ** 2 > 1:
        return None
    char = "=" if abs(v) < b * 0.22 else "*" if u > 0 else "+"
    return char, mix((46, 104, 50), (96, 170, 84), (u / a + 1) / 2)


def sprig(x, y):
    """Der Zweig in einem Feld von 72 x 72."""
    for flower in [(29, 25, 18, 0), (52, 36, 12, 25), (23, 47, 8.5, -20)]:
        hit = blossom(x, y, *flower)
        if hit:
            return hit
    for start, end in [((30, 40), (38, 60)), ((51, 46), (40, 58)), ((25, 53), (36, 60)), ((38, 60), (38, 70))]:
        if near_line(x, y, start, end, 1.25):
            return "#", (72, 140, 66)
    return leaf(x, y, 50, 60, 12, 5, -28) or leaf(x, y, 27, 64, 10, 4, 25)


def render():
    """Die Punkte als {(x, y): Farbe} samt Breite und Höhe."""
    cell_width = 72 / COLUMNS
    cell_height = cell_width * 8 / 6
    rows = int(72 / cell_height)
    top = (72 - rows * cell_height) / 2
    pixels = {}
    for row in range(rows):
        for column in range(COLUMNS):
            hit = sprig((column + 0.5) * cell_width, top + (row + 0.5) * cell_height)
            if not hit:
                continue
            for y, line in enumerate(GLYPHS[hit[0]]):
                for x, char in enumerate(line):
                    if char == "#":
                        pixels[column * 6 + x, row * 8 + y] = hit[1]
    return pixels, COLUMNS * 6, rows * 8


def runs(pixels):
    """Fasst nebeneinanderliegende Punkte gleicher Farbe zusammen."""
    result = {}
    for x, y in sorted(pixels, key=lambda p: (p[1], p[0])):
        color = pixels[x, y]
        if pixels.get((x - 1, y)) == color:
            continue
        length = 1
        while pixels.get((x + length, y)) == color:
            length += 1
        result.setdefault(color, []).append(f"M{x},{y}h{length}v1h-{length}z")
    return result


def chunks(parts):
    chunk = ""
    for part in parts:
        if chunk and len(chunk) + len(part) > PATH_LIMIT:
            yield chunk
            chunk = ""
        chunk += part
    yield chunk


def paths(pixels, indent, single_color=None):
    if single_color:
        pixels = dict.fromkeys(pixels, single_color)
    lines = []
    for color, parts in sorted(runs(pixels).items()):
        fill = "#FF%02X%02X%02X" % color
        for data in chunks(parts):
            lines.append(f'{indent}<path\n{indent}    android:fillColor="{fill}"\n{indent}    android:pathData="{data}" />')
    return "\n".join(lines)


def header_colors(pixels):
    return {point: HEADER_RING if color == RING else color for point, color in pixels.items()}


def vector(width, height, view_width, view_height, body):
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Erzeugt von scripts/icon.py, nicht von Hand ändern. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{width}dp"
    android:height="{height}dp"
    android:viewportWidth="{view_width}"
    android:viewportHeight="{view_height}">
{body}
</vector>
"""


def placement(pixels):
    """Maßstab und Verschiebung, mit denen alle Punkte in der sicheren Zone liegen."""
    xs = [x for x, _ in pixels]
    ys = [y for _, y in pixels]
    cx = (min(xs) + max(xs) + 1) / 2
    cy = (min(ys) + max(ys) + 1) / 2
    farthest = max(math.hypot(x + dx - cx, y + dy - cy) for x, y in pixels for dx in (0, 1) for dy in (0, 1))
    scale = ICON_RADIUS / farthest
    return scale, ICON_SIZE / 2 - cx * scale, ICON_SIZE / 2 - cy * scale


def icon_layer(pixels, single_color=None):
    scale, x, y = placement(pixels)
    body = f"""    <group
        android:scaleX="{scale:.5f}"
        android:scaleY="{scale:.5f}"
        android:translateX="{x:.3f}"
        android:translateY="{y:.3f}">
{paths(pixels, "        ", single_color)}
    </group>"""
    return vector(ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE, body)


def files():
    """Alle erzeugten Dateien als {Pfad: Inhalt}."""
    pixels, width, height = render()
    header_height = round(HEADER_WIDTH * height / width)
    return {
        f"{RES}/drawable/sprig.xml": vector(HEADER_WIDTH, header_height, width, height, paths(header_colors(pixels), "    ")),
        f"{RES}/drawable/ic_launcher_foreground.xml": icon_layer(pixels),
        f"{RES}/drawable/ic_launcher_monochrome.xml": icon_layer(pixels, (255, 255, 255)),
        f"{RES}/values/launcher.xml": f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Erzeugt von scripts/icon.py, nicht von Hand ändern. -->
<resources>
    <color name="launcher_background">{BACKGROUND}</color>
</resources>
""",
        f"{RES}/mipmap-anydpi/ic_launcher.xml": """<?xml version="1.0" encoding="utf-8"?>
<!-- Erzeugt von scripts/icon.py, nicht von Hand ändern. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
""",
    }


def main():
    root = Path(__file__).resolve().parent.parent
    for name, content in files().items():
        path = root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")


if __name__ == "__main__":
    main()
