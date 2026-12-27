#!/usr/bin/env python3
"""R14.31: deterministic generator of 40 unique custom building icons (ids 10..49).

Writes b_new_<id>.png to every UI resolution icon folder:
  UI/interface/H/icons, XH/icons (32x24) and XXH/icons, XXXH/icons (51x38 upscale).
Zero external deps (stdlib zlib/struct). Each building gets its own motif/colour.
"""
import hashlib
import os
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
W, H = 32, 24
W2, H2 = 51, 38

# id -> (name, category, primary colour, secondary colour)
BUILDINGS = {
    10: ("Granary", 0, (214, 168, 86), (128, 84, 40)),
    11: ("Bank", 0, (232, 200, 88), (92, 64, 28)),
    12: ("Plantation", 0, (92, 168, 72), (44, 92, 40)),
    13: ("Mine", 0, (156, 148, 136), (84, 78, 72)),
    14: ("Factory", 0, (176, 112, 64), (92, 56, 36)),
    15: ("Stock Exchange", 0, (96, 196, 126), (36, 92, 60)),
    16: ("Barracks", 1, (168, 96, 76), (84, 48, 40)),
    17: ("Castle", 1, (176, 176, 188), (84, 84, 104)),
    18: ("Bastion", 1, (150, 150, 172), (68, 68, 88)),
    19: ("Tank Factory", 1, (104, 124, 84), (52, 64, 44)),
    20: ("Air Base", 1, (104, 156, 204), (48, 76, 116)),
    21: ("Academy", 2, (128, 148, 220), (60, 72, 120)),
    22: ("University", 2, (116, 160, 216), (52, 76, 116)),
    23: ("Observatory", 2, (124, 108, 196), (56, 48, 100)),
    24: ("Laboratory", 2, (108, 196, 196), (48, 92, 96)),
    25: ("Research Institute", 2, (140, 128, 224), (64, 56, 120)),
    26: ("Archive", 2, (188, 168, 136), (96, 84, 64)),
    27: ("Think Tank", 2, (216, 188, 104), (108, 88, 44)),
    28: ("Cyber Lab", 2, (88, 212, 180), (36, 100, 92)),
    29: ("Space Center", 2, (208, 128, 168), (92, 52, 84)),
    30: ("Road", 3, (150, 142, 132), (76, 72, 68)),
    31: ("Bridge", 3, (168, 136, 104), (84, 64, 44)),
    32: ("Railway", 3, (128, 128, 148), (60, 60, 76)),
    33: ("Aqueduct", 3, (96, 172, 208), (44, 84, 112)),
    34: ("Dam", 3, (116, 148, 164), (52, 72, 84)),
    35: ("Power Plant", 3, (228, 180, 72), (112, 84, 28)),
    36: ("Telegraph", 3, (176, 152, 108), (88, 72, 44)),
    37: ("Airport", 3, (116, 164, 212), (52, 80, 116)),
    38: ("Highway", 3, (160, 152, 120), (80, 74, 56)),
    39: ("Maglev", 3, (156, 196, 224), (72, 96, 120)),
    40: ("Town Hall", 4, (216, 168, 128), (108, 80, 56)),
    41: ("Hospital", 4, (224, 116, 116), (108, 48, 48)),
    42: ("School", 4, (196, 176, 116), (96, 84, 48)),
    43: ("Temple", 4, (224, 212, 176), (112, 104, 84)),
    44: ("Monument", 4, (188, 188, 196), (88, 88, 96)),
    45: ("Court", 4, (176, 156, 204), (84, 72, 104)),
    46: ("Press", 4, (188, 180, 168), (88, 84, 76)),
    47: ("Theatre", 4, (216, 136, 104), (104, 60, 44)),
    48: ("Stadium", 4, (132, 196, 116), (60, 96, 52)),
    49: ("World Congress", 4, (120, 176, 220), (52, 80, 108)),
}


def new_img():
    return [[(0, 0, 0, 0) for _ in range(W)] for _ in range(H)]


def px(img, x, y, c):
    if 0 <= x < W and 0 <= y < H:
        img[y][x] = (c[0], c[1], c[2], 255 if len(c) < 4 else c[3])


def rect(img, x, y, w, h, c):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            px(img, xx, yy, c)


def line(img, x0, y0, x1, y1, c, t=1):
    dx = abs(x1 - x0)
    dy = abs(y1 - y0)
    sx = 1 if x0 < x1 else -1
    sy = 1 if y0 < y1 else -1
    err = dx - dy
    while True:
        for ox in range(t):
            for oy in range(t):
                px(img, x0 + ox, y0 + oy, c)
        if x0 == x1 and y0 == y1:
            break
        e2 = 2 * err
        if e2 > -dy:
            err -= dy
            x0 += sx
        if e2 < dx:
            err += dx
            y0 += sy


def circle(img, cx, cy, r, c):
    for y in range(H):
        for x in range(W):
            if (x - cx) ** 2 + (y - cy) ** 2 <= r * r:
                px(img, x, y, c)


def ring(img, cx, cy, r, c, t=1):
    for y in range(H):
        for x in range(W):
            d = (x - cx) ** 2 + (y - cy) ** 2
            if (r - t) ** 2 < d <= r * r:
                px(img, x, y, c)


def tri(img, x0, y0, x1, y1, x2, y2, c):
    # scanline fill via barycentric
    minx, maxx = min(x0, x1, x2), max(x0, x1, x2)
    miny, maxy = min(y0, y1, y2), max(y0, y1, y2)
    def sign(ax, ay, bx, by, cx2, cy2):
        return (ax - cx2) * (by - cy2) - (bx - cx2) * (ay - cy2)
    for y in range(max(0, miny), min(H, maxy + 1)):
        for x in range(max(0, minx), min(W, maxx + 1)):
            d1 = sign(x, y, x0, y0, x1, y1)
            d2 = sign(x, y, x1, y1, x2, y2)
            d3 = sign(x, y, x2, y2, x0, y0)
            neg = (d1 < 0) or (d2 < 0) or (d3 < 0)
            pos = (d1 > 0) or (d2 > 0) or (d3 > 0)
            if not (neg and pos):
                px(img, x, y, c)


def draw_motif(img, bid, col, col2):
    c = col
    d = col2
    dark = (28, 28, 34)
    light = (244, 244, 236)
    if bid == 10:      # Granary: silo + grain
        rect(img, 9, 8, 14, 13, c); rect(img, 9, 8, 14, 2, d); rect(img, 8, 6, 16, 2, dark)
        for y in (11, 15): line(img, 9, y, 22, y, d)
        line(img, 15, 6, 15, 3, (232, 208, 92)); px(img, 14, 3, light)
    elif bid == 11:    # Bank: columns + coin
        rect(img, 6, 5, 20, 3, d); rect(img, 5, 19, 22, 3, d)
        for x in (8, 12, 19, 23): rect(img, x, 9, 2, 9, c)
        circle(img, 16, 13, 5, c); rect(img, 15, 10, 2, 6, d); rect(img, 13, 12, 6, 2, d)
    elif bid == 12:    # Plantation: tree/leaves
        rect(img, 15, 12, 2, 9, d)
        circle(img, 16, 9, 6, c); circle(img, 11, 12, 4, c); circle(img, 21, 12, 4, c)
        line(img, 16, 6, 16, 19, d); px(img, 13, 8, light); px(img, 19, 10, light)
    elif bid == 13:    # Mine: pickaxe + cart
        rect(img, 5, 15, 14, 6, d); rect(img, 7, 13, 10, 2, c)
        circle(img, 9, 19, 2, dark); circle(img, 16, 19, 2, dark)
        line(img, 18, 6, 27, 15, light, 2); line(img, 14, 10, 22, 4, c, 2)
    elif bid == 14:    # Factory: chimneys + gears
        rect(img, 5, 11, 21, 10, c); rect(img, 8, 4, 4, 8, d); rect(img, 19, 2, 4, 10, d)
        rect(img, 13, 13, 4, 4, light); rect(img, 20, 14, 3, 3, dark); px(img, 9, 2, (188, 188, 200))
    elif bid == 15:    # Stock Exchange: rising chart
        rect(img, 4, 4, 24, 17, d); line(img, 7, 18, 12, 12, c, 2); line(img, 12, 12, 17, 15, c, 2)
        line(img, 17, 15, 25, 7, light, 2); tri(img, 23, 7, 27, 6, 26, 10, light)
    elif bid == 16:    # Barracks: tent + flag
        tri(img, 16, 5, 5, 20, 27, 20, c); tri(img, 16, 10, 11, 20, 21, 20, d)
        line(img, 16, 5, 16, 2, dark); rect(img, 16, 2, 5, 3, light)
    elif bid == 17:    # Castle: three towers
        rect(img, 4, 9, 6, 12, c); rect(img, 13, 5, 7, 16, c); rect(img, 23, 9, 6, 12, c)
        for x in (4, 6, 8, 13, 16, 19, 23, 25, 27): rect(img, x, 7 if 12 < x < 20 else 8, 2, 2, d)
        rect(img, 15, 14, 3, 7, dark); rect(img, 6, 13, 2, 3, dark); rect(img, 25, 13, 2, 3, dark)
    elif bid == 18:    # Bastion: shield
        rect(img, 8, 4, 16, 10, c); tri(img, 8, 14, 24, 14, 16, 22, c)
        rect(img, 10, 6, 12, 7, d); tri(img, 10, 13, 22, 13, 16, 19, d)
        line(img, 16, 6, 16, 20, light, 2)
    elif bid == 19:    # Tank Factory: tank
        rect(img, 5, 15, 22, 5, d); rect(img, 9, 11, 12, 5, c); rect(img, 15, 8, 8, 3, c)
        line(img, 17, 8, 26, 8, light, 2); circle(img, 8, 19, 2, dark); circle(img, 16, 19, 2, dark); circle(img, 24, 19, 2, dark)
    elif bid == 20:    # Air Base: plane + runway
        rect(img, 3, 19, 26, 2, d); line(img, 4, 15, 28, 8, c, 2); line(img, 16, 11, 13, 17, c, 2); line(img, 17, 10, 23, 15, c, 2)
    elif bid == 21:    # Academy: book + star
        rect(img, 6, 7, 20, 13, c); rect(img, 8, 9, 16, 9, light); line(img, 16, 7, 16, 20, d)
        line(img, 10, 12, 14, 12, d); line(img, 18, 12, 22, 12, d)
    elif bid == 22:    # University: columns + roof
        tri(img, 16, 4, 5, 10, 27, 10, c); rect(img, 6, 10, 20, 3, d)
        for x in (8, 12, 19, 23): rect(img, x, 13, 2, 7, c)
        rect(img, 5, 20, 22, 2, d)
    elif bid == 23:    # Observatory: dome + telescope
        circle(img, 16, 15, 8, c); rect(img, 6, 15, 20, 6, d); rect(img, 4, 20, 24, 2, dark)
        line(img, 16, 13, 26, 5, light, 2); circle(img, 26, 4, 2, light)
    elif bid == 24:    # Laboratory: flask + bubbles
        rect(img, 14, 4, 4, 6, c); rect(img, 11, 5, 10, 2, d)
        tri(img, 11, 10, 21, 10, 16, 21, c); rect(img, 12, 15, 8, 4, light)
        circle(img, 25, 8, 2, c); circle(img, 6, 7, 1, c)
    elif bid == 25:    # Research Institute: atom
        ring(img, 16, 12, 8, c, 1); ring(img, 16, 12, 5, d, 1); circle(img, 16, 12, 2, light)
        line(img, 4, 12, 28, 12, c); line(img, 16, 2, 16, 22, d)
    elif bid == 26:    # Archive: file drawers
        rect(img, 6, 4, 20, 17, c); rect(img, 8, 6, 16, 4, light); rect(img, 8, 12, 16, 3, d); rect(img, 8, 16, 16, 3, d)
        rect(img, 14, 13, 4, 1, light); rect(img, 14, 7, 4, 1, dark)
    elif bid == 27:    # Think Tank: lightbulb
        circle(img, 16, 10, 6, c); rect(img, 13, 15, 6, 4, d); rect(img, 12, 19, 8, 2, dark)
        line(img, 16, 3, 16, 0, light); line(img, 6, 6, 4, 4, light); line(img, 26, 6, 28, 4, light)
    elif bid == 28:    # Cyber Lab: chip + circuit
        rect(img, 9, 6, 14, 14, c); rect(img, 12, 9, 8, 8, d)
        for k in (11, 16, 21):
            line(img, k, 2, k, 6, light); line(img, k, 20, k, 23, light)
            line(img, 5, k, 9, k, light); line(img, 23, k, 27, k, light)
    elif bid == 29:    # Space Center: rocket
        rect(img, 13, 6, 6, 11, c); tri(img, 13, 6, 19, 6, 16, 2, d)
        tri(img, 13, 14, 10, 19, 13, 17, d); tri(img, 19, 14, 22, 19, 19, 17, d)
        line(img, 16, 18, 16, 22, light, 2); circle(img, 16, 10, 2, dark)
    elif bid == 30:    # Road: perspective strip
        tri(img, 13, 3, 19, 3, 26, 22, c); tri(img, 13, 3, 19, 3, 21, 22, light)
        for y in (8, 13, 18): rect(img, 15 if y < 10 else 16, y, 2, 2, d)
    elif bid == 31:    # Bridge: arc + cables
        rect(img, 3, 14, 26, 2, c); line(img, 5, 14, 16, 7, d, 1); line(img, 16, 7, 27, 14, d, 1)
        rect(img, 7, 16, 2, 6, d); rect(img, 23, 16, 2, 6, d); rect(img, 14, 16, 2, 6, d)
        for y in (19, 21): line(img, 3, y, 29, y, (96, 172, 208))
    elif bid == 32:    # Railway: rails + sleepers
        line(img, 9, 4, 4, 22, c, 1); line(img, 22, 4, 27, 22, c, 1)
        for y in (7, 11, 15, 19): line(img, 7, y, 25, y, d)
    elif bid == 33:    # Aqueduct: arches + water
        rect(img, 3, 8, 26, 3, c)
        for x in (4, 12, 20): rect(img, x, 11, 3, 8, c); rect(img, x + 6, 13, 3, 6, c)
        line(img, 3, 6, 29, 6, (140, 208, 236), 2)
    elif bid == 34:    # Dam: wall + water
        rect(img, 6, 8, 20, 13, c); rect(img, 8, 10, 16, 3, d); rect(img, 8, 15, 16, 3, d)
        for y in (6, 21): line(img, 2, y, 30, y, (120, 196, 228), 1)
    elif bid == 35:    # Power Plant: lightning bolt
        rect(img, 7, 15, 18, 6, d); rect(img, 10, 9, 5, 7, c); rect(img, 18, 11, 4, 5, c)
        line(img, 17, 3, 13, 11, (252, 228, 96), 2); line(img, 13, 11, 18, 12, (252, 228, 96), 2); line(img, 18, 12, 14, 20, (252, 228, 96), 2)
    elif bid == 36:    # Telegraph: pole + waves
        rect(img, 15, 5, 2, 17, d); rect(img, 9, 8, 14, 2, c); rect(img, 11, 11, 10, 1, c)
        ring(img, 16, 4, 4, light, 1); ring(img, 16, 4, 7, c, 1)
    elif bid == 37:    # Airport: control tower + plane
        rect(img, 5, 8, 5, 12, c); rect(img, 4, 6, 7, 3, d); rect(img, 6, 20, 18, 2, d)
        line(img, 13, 15, 27, 9, light, 2); line(img, 20, 11, 24, 15, light, 1); line(img, 20, 11, 18, 8, light, 1)
    elif bid == 38:    # Highway: two lanes + sign
        tri(img, 11, 4, 21, 4, 27, 22, c); line(img, 16, 5, 16, 21, light, 1)
        for y in (7, 12, 17): rect(img, 15, y, 2, 2, d)
        rect(img, 22, 4, 6, 4, d)
    elif bid == 39:    # Maglev: fast train
        tri(img, 6, 13, 26, 13, 22, 18, c); rect(img, 10, 9, 14, 4, c); rect(img, 8, 18, 18, 2, d)
        line(img, 2, 10, 8, 10, light); line(img, 1, 14, 6, 14, light); line(img, 3, 18, 7, 18, light)
        rect(img, 12, 10, 3, 2, dark); rect(img, 18, 10, 3, 2, dark)
    elif bid == 40:    # Town Hall: clock tower
        rect(img, 9, 8, 14, 12, c); tri(img, 9, 8, 23, 8, 16, 3, d); rect(img, 6, 20, 20, 2, d)
        circle(img, 16, 12, 3, light); line(img, 16, 12, 16, 10, dark); line(img, 16, 12, 18, 12, dark)
    elif bid == 41:    # Hospital: cross
        rect(img, 7, 7, 18, 14, light); rect(img, 13, 8, 6, 12, c); rect(img, 10, 11, 12, 6, c)
        rect(img, 7, 7, 18, 1, d); rect(img, 7, 20, 18, 1, d)
    elif bid == 42:    # School: book + pencil
        rect(img, 5, 7, 16, 13, c); rect(img, 7, 9, 12, 3, light); rect(img, 7, 14, 12, 3, light)
        line(img, 22, 8, 28, 19, d, 2); tri(img, 27, 18, 29, 21, 25, 21, dark)
    elif bid == 43:    # Temple: columns + pediment
        tri(img, 16, 4, 5, 10, 27, 10, c); rect(img, 5, 10, 22, 2, d)
        for x in (7, 11, 15, 19, 23): rect(img, x, 12, 2, 8, c)
        rect(img, 5, 20, 22, 2, d)
    elif bid == 44:    # Monument: obelisk
        tri(img, 16, 3, 12, 9, 20, 9, c); rect(img, 13, 9, 6, 11, c); rect(img, 9, 20, 14, 2, d)
        line(img, 16, 10, 16, 19, d)
    elif bid == 45:    # Court: scales
        rect(img, 15, 4, 2, 17, d); rect(img, 9, 20, 14, 2, d); rect(img, 7, 7, 18, 2, c)
        line(img, 9, 9, 5, 15, light); line(img, 9, 9, 13, 15, light); line(img, 5, 15, 13, 15, light)
        line(img, 23, 9, 19, 15, light); line(img, 23, 9, 27, 15, light); line(img, 19, 15, 27, 15, light)
    elif bid == 46:    # Press: newspaper
        rect(img, 5, 5, 20, 16, light); rect(img, 5, 5, 20, 3, c); rect(img, 8, 10, 6, 6, d)
        for y in (10, 12, 14, 16): line(img, 16, y, 23, y, d)
    elif bid == 47:    # Theatre: masks
        circle(img, 11, 12, 6, c); circle(img, 22, 12, 6, d); circle(img, 11, 11, 2, dark); circle(img, 22, 11, 2, dark)
        line(img, 8, 15, 14, 15, light); line(img, 19, 15, 25, 15, light)
    elif bid == 48:    # Stadium: oval arena
        ring(img, 16, 12, 10, c, 2); ring(img, 16, 12, 6, d, 1); rect(img, 8, 11, 16, 3, (120, 196, 104))
        for x in (7, 13, 19, 25): px(img, x, 5, light)
    elif bid == 49:    # World Congress: globe + ring
        circle(img, 16, 12, 8, c); line(img, 16, 4, 16, 20, d); line(img, 8, 12, 24, 12, d)
        ring(img, 16, 12, 8, d, 1); rect(img, 13, 21, 6, 2, light)
    else:
        rect(img, 8, 8, 16, 10, c)


def upscale(img, w2, h2):
    out = [[(0, 0, 0, 0) for _ in range(w2)] for _ in range(h2)]
    for y in range(h2):
        sy = min(H - 1, int(y * H / h2))
        for x in range(w2):
            sx = min(W - 1, int(x * W / w2))
            out[y][x] = img[sy][sx]
    return out


def png_bytes(img):
    h = len(img)
    w = len(img[0])
    raw = b"".join(b"\x00" + b"".join(bytes(px_) for px_ in row) for row in img)
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    return (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b""))


def main():
    folders = {
        "H": (W, H), "XH": (W, H), "XXH": (W2, H2), "XXXH": (W2, H2),
    }
    hashes = {}
    for bid in sorted(BUILDINGS):
        _, _, col, col2 = BUILDINGS[bid]
        img = new_img()
        draw_motif(img, bid, col, col2)
        big = upscale(img, W2, H2)
        for res, (w, h) in folders.items():
            outdir = ROOT / "UI" / "interface" / res / "icons"
            outdir.mkdir(parents=True, exist_ok=True)
            data = png_bytes(img if (w, h) == (W, H) else big)
            (outdir / ("b_new_%d.png" % bid)).write_bytes(data)
        hsh = hashlib.sha256(png_bytes(img)).hexdigest()
        hashes.setdefault(hsh, []).append(bid)
    dups = {k: v for k, v in hashes.items() if len(v) > 1}
    if dups:
        print("ERR_DUPLICATE_ICONS", dups)
        return 1
    print("ICONS_WRITTEN=%d unique=%d files=%d" % (len(BUILDINGS), len(hashes), len(BUILDINGS) * len(folders)))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
