#!/usr/bin/env python3
"""Write white-background green 3D notebook launcher PNGs."""
import os
import struct
import zlib

ROOT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
DENSITIES = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}

WHITE = (255, 255, 255)
GREEN = (11, 110, 79)
LIP = (8, 63, 46)
PAGE = (232, 246, 238)
LINE = (212, 240, 228)
GOLD = (232, 197, 71)
SHADOW = (220, 220, 220)


def write_png(path, w, h, rgb):
    raw = b"".join(b"\x00" + rgb[y * w * 3 : (y + 1) * w * 3] for y in range(h))
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)

    def chunk(tag, data):
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n")
        f.write(chunk(b"IHDR", ihdr))
        f.write(chunk(b"IDAT", zlib.compress(raw, 9)))
        f.write(chunk(b"IEND", b""))


def fill_rect(buf, size, x0, y0, x1, y1, color):
    x0, y0 = max(0, int(x0)), max(0, int(y0))
    x1, y1 = min(size, int(x1)), min(size, int(y1))
    r, g, b = color
    for y in range(y0, y1):
        row = y * size * 3
        for x in range(x0, x1):
            i = row + x * 3
            buf[i] = r
            buf[i + 1] = g
            buf[i + 2] = b


def fill_poly(buf, size, pts, color):
    if len(pts) < 3:
        return
    miny = max(0, int(min(p[1] for p in pts)))
    maxy = min(size - 1, int(max(p[1] for p in pts)))
    r, g, b = color
    for y in range(miny, maxy + 1):
        xs = []
        for i, (x1, y1) in enumerate(pts):
            x2, y2 = pts[(i + 1) % len(pts)]
            if (y1 <= y < y2) or (y2 <= y < y1):
                t = (y - y1) / (y2 - y1) if y2 != y1 else 0
                xs.append(x1 + t * (x2 - x1))
        xs.sort()
        for a, c in zip(xs[0::2], xs[1::2]):
            xa, xb = max(0, int(a)), min(size, int(c) + 1)
            row = y * size * 3
            for x in range(xa, xb):
                i = row + x * 3
                buf[i] = r
                buf[i + 1] = g
                buf[i + 2] = b


def in_circle(x, y, size):
    cx = cy = (size - 1) / 2.0
    rad = size / 2.0 - 0.5
    return (x - cx) ** 2 + (y - cy) ** 2 <= rad * rad


def draw_notebook(size, round_mask):
    buf = bytearray(size * size * 3)
    for i in range(0, len(buf), 3):
        buf[i] = buf[i + 1] = buf[i + 2] = 255
    left = size * 0.22
    top = size * 0.20
    w = size * 0.48
    h = size * 0.56
    spine = size * 0.08
    edge = size * 0.08
    fill_rect(buf, size, left + size * 0.04, top + size * 0.05, left + w + edge, top + h + size * 0.05, SHADOW)
    fill_poly(
        buf,
        size,
        [
            (left + w, top),
            (left + w + edge, top + size * 0.06),
            (left + w + edge, top + h + size * 0.04),
            (left + w, top + h),
        ],
        PAGE,
    )
    fill_rect(buf, size, left, top, left + w, top + h, GREEN)
    fill_rect(buf, size, left, top + h - size * 0.05, left + w, top + h, LIP)
    fill_rect(buf, size, left, top, left + spine, top + h, LIP)
    fill_rect(buf, size, left, top + h * 0.28, left + spine, top + h * 0.28 + size * 0.05, GOLD)
    line_x = left + spine + size * 0.06
    line_w = w * 0.62
    line_h = max(2, size * 0.035)
    for i in range(4):
        ly = top + h * 0.22 + i * h * 0.16
        lw = line_w - i * size * 0.03
        fill_rect(buf, size, line_x, ly, line_x + lw, ly + line_h, LINE)
    bm_x = left + w * 0.62
    bm_w = size * 0.08
    fill_poly(
        buf,
        size,
        [
            (bm_x, top),
            (bm_x + bm_w, top),
            (bm_x + bm_w, top + h * 0.32),
            (bm_x + bm_w / 2, top + h * 0.24),
            (bm_x, top + h * 0.32),
        ],
        GOLD,
    )
    if round_mask:
        for y in range(size):
            for x in range(size):
                if not in_circle(x, y, size):
                    i = (y * size + x) * 3
                    buf[i] = buf[i + 1] = buf[i + 2] = 255
    return bytes(buf)


def main():
    root = os.path.abspath(ROOT)
    for folder, size in DENSITIES.items():
        directory = os.path.join(root, folder)
        square = draw_notebook(size, False)
        round_icon = draw_notebook(size, True)
        write_png(os.path.join(directory, "ic_launcher.png"), size, size, square)
        write_png(os.path.join(directory, "ic_launcher_round.png"), size, size, round_icon)
        print(folder, size)
    print("ok")


if __name__ == "__main__":
    main()
