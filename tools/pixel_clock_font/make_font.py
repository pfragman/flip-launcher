#!/usr/bin/env python3
"""Draws the clock's Pixel font (digits, letters and date punctuation) and writes it as a TrueType file.

The glyphs are our own, on a grid 5 wide and 7 tall, with rows 8 and 9 for tails. Run it from anywhere; no packages needed.
"""
import struct
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app/src/main/res/font/pixel_clock.ttf"
PIXEL, UNITS, ASCENT, DESCENT = 100, 1000, 900, 200

GLYPHS = {
    "0": ".###. #...# #...# #...# #...# #...# .###.", "1": "..#.. .##.. ..#.. ..#.. ..#.. ..#.. .###.",
    "2": ".###. #...# ....# ..##. .#... #.... #####", "3": ".###. #...# ....# ..##. ....# #...# .###.",
    "4": "...#. ..##. .#.#. #..#. ##### ...#. ...#.", "5": "##### #.... ####. ....# ....# #...# .###.",
    "6": ".###. #.... #.... ####. #...# #...# .###.", "7": "##### ....# ...#. ..#.. ..#.. ..#.. ..#..",
    "8": ".###. #...# #...# .###. #...# #...# .###.", "9": ".###. #...# #...# .#### ....# ....# .###.",
    ":": ". # . . . # .", ".": ". . . . . . #", ",": ".. .. .. .. .. .# .# #.", "/": "....# ....# ...#. ..#.. .#... #.... #....",
    "-": "... ... ... ### ... ... ...", " ": "... ... ... ... ... ... ...",
    "A": ".###. #...# #...# ##### #...# #...# #...#", "B": "####. #...# #...# ####. #...# #...# ####.",
    "C": ".###. #...# #.... #.... #.... #...# .###.", "D": "####. #...# #...# #...# #...# #...# ####.",
    "E": "##### #.... #.... ####. #.... #.... #####", "F": "##### #.... #.... ####. #.... #.... #....",
    "G": ".###. #...# #.... #.### #...# #...# .###.", "H": "#...# #...# #...# ##### #...# #...# #...#",
    "I": "### .#. .#. .#. .#. .#. ###", "J": "....# ....# ....# ....# ....# #...# .###.",
    "K": "#...# #..#. #.#.. ##... #.#.. #..#. #...#", "L": "#.... #.... #.... #.... #.... #.... #####",
    "M": "#...# ##.## #.#.# #.#.# #...# #...# #...#", "N": "#...# ##..# #.#.# #.#.# #..## #...# #...#",
    "O": ".###. #...# #...# #...# #...# #...# .###.", "P": "####. #...# #...# ####. #.... #.... #....",
    "Q": ".###. #...# #...# #...# #.#.# #..#. .##.#", "R": "####. #...# #...# ####. #.#.. #..#. #...#",
    "S": ".#### #.... #.... .###. ....# ....# ####.", "T": "##### ..#.. ..#.. ..#.. ..#.. ..#.. ..#..",
    "U": "#...# #...# #...# #...# #...# #...# .###.", "V": "#...# #...# #...# #...# #...# .#.#. ..#..",
    "W": "#...# #...# #...# #.#.# #.#.# #.#.# .#.#.", "X": "#...# #...# .#.#. ..#.. .#.#. #...# #...#",
    "Y": "#...# #...# .#.#. ..#.. ..#.. ..#.. ..#..", "Z": "##### ....# ...#. ..#.. .#... #.... #####",
    "a": "..... ..... .###. ....# .#### #...# .####", "b": "#.... #.... ####. #...# #...# #...# ####.",
    "c": ".... .... .### #... #... #... .###", "d": "....# ....# .#### #...# #...# #...# .####",
    "e": "..... ..... .###. #...# ##### #.... .###.", "f": "..## .#.. #### .#.. .#.. .#.. .#..",
    "g": "..... ..... .#### #...# #...# #...# .#### ....# .###.", "h": "#.... #.... ####. #...# #...# #...# #...#",
    "i": "# . # # # # #", "j": "..# ... ..# ..# ..# ..# ..# ..# ##.", "k": "#... #... #..# #.#. ##.. #.#. #..#",
    "l": "#. #. #. #. #. #. .#", "m": "..... ..... ##.#. #.#.# #.#.# #.#.# #.#.#", "n": "..... ..... ####. #...# #...# #...# #...#",
    "o": "..... ..... .###. #...# #...# #...# .###.", "p": "..... ..... ####. #...# #...# #...# ####. #.... #....",
    "q": "..... ..... .#### #...# #...# #...# .#### ....# ....#", "r": ".... .... #.## ##.. #... #... #...",
    "s": ".... .... .### #... .##. ...# ###.", "t": ".#.. .#.. #### .#.. .#.. .#.. ..##",
    "u": "..... ..... #...# #...# #...# #...# .####", "v": "..... ..... #...# #...# #...# .#.#. ..#..",
    "w": "..... ..... #.#.# #.#.# #.#.# #.#.# .#.#.", "x": "..... ..... #...# .#.#. ..#.. .#.#. #...#",
    "y": "..... ..... #...# #...# #...# #...# .#### ....# .###.", "z": "..... ..... ##### ...#. ..#.. .#... #####",
}


def boxes(rows):
    """One rectangle for each unbroken run of pixels in a row, in font units."""
    for y, row in enumerate(rows):
        x = 0
        while x < len(row):
            end = x
            while end < len(row) and row[end] == "#":
                end += 1
            if end > x:
                yield x * PIXEL, (6 - y) * PIXEL, end * PIXEL, (7 - y) * PIXEL
            x = end + 1


def outline(rows):
    rects = list(boxes(rows))
    if not rects:
        return b"", None
    points = [p for l, b, r, t in rects for p in ((l, b), (l, t), (r, t), (r, b))]
    xs, ys = [p[0] for p in points], [p[1] for p in points]
    bounds = min(xs), min(ys), max(xs), max(ys)
    data = struct.pack(">h4h", len(rects), *bounds) + b"".join(struct.pack(">H", i * 4 + 3) for i in range(len(rects)))
    data += struct.pack(">H", 0) + b"\x01" * len(points)
    for values in (xs, ys):
        data += b"".join(struct.pack(">h", v - p) for v, p in zip(values, [0] + values[:-1]))
    return data + b"\0" * (-len(data) % 4), (bounds, len(points), len(rects))


def cmap(chars):
    segments = []
    for index, char in enumerate(chars, 1):
        code = ord(char)
        if segments and segments[-1][1] == code - 1:
            segments[-1][1] = code
        else:
            segments.append([code, code, index])
    segments.append([0xFFFF, 0xFFFF, 0])
    n = len(segments)
    power = 1 << (n.bit_length() - 1)
    deltas = [(first - start) & 0xFFFF if start != 0xFFFF else 1 for start, _, first in segments]
    body = struct.pack(">4H", n * 2, power * 2, power.bit_length() - 1, (n - power) * 2)
    body += b"".join(struct.pack(">H", s[1]) for s in segments) + b"\0\0"
    body += b"".join(struct.pack(">H", s[0]) for s in segments)
    body += b"".join(struct.pack(">H", d) for d in deltas) + b"\0\0" * n
    table = struct.pack(">3H", 4, len(body) + 6, 0) + body
    return struct.pack(">2H", 0, 1) + struct.pack(">2HI", 3, 1, 12) + table


def checksum(data):
    data += b"\0" * (-len(data) % 4)
    return sum(struct.unpack(f">{len(data) // 4}I", data)) & 0xFFFFFFFF


def build():
    chars = sorted(GLYPHS)
    glyphs = [["#####"] + ["#...#"] * 5 + ["#####"]] + [GLYPHS[c].split() for c in chars]
    outlines = [outline(rows) for rows in glyphs]
    advances = [(max(map(len, rows)) + 1) * PIXEL for rows in glyphs]
    glyf, offsets = b"", [0]
    for data, _ in outlines:
        glyf += data
        offsets.append(len(glyf))
    drawn = [info for _, info in outlines if info]
    left, bottom = (min(d[0][i] for d in drawn) for i in (0, 1))
    right, top = (max(d[0][i] for d in drawn) for i in (2, 3))
    n = len(glyphs)
    names = b""
    records = b""
    for name_id, text in ((1, "Pixel Clock"), (2, "Regular"), (4, "Pixel Clock"), (6, "PixelClock")):
        raw = text.encode("utf-16-be")
        records += struct.pack(">6H", 3, 1, 0x409, name_id, len(raw), len(names))
        names += raw
    tables = {
        b"OS/2": struct.pack(">HhHHH10hh10s4I4sHHHhhhHH2IhhHHH", 4, sum(advances) // n, 400, 5, 0, *([0] * 10), 0, b"\0" * 10,
                             1, 0, 0, 0, b"NONE", 0x40, 0x20, 0x7A, ASCENT, -DESCENT, 0, ASCENT, DESCENT, 1, 0, 500, 700, 0, 32, 0),
        b"cmap": cmap(chars),
        b"glyf": glyf,
        b"head": struct.pack(">4I2H2Q4h2H3h", 0x10000, 0x10000, 0, 0x5F0F3CF5, 0, UNITS, 0, 0, left, bottom, right, top, 0, 8, 2, 1, 0),
        b"hhea": struct.pack(">I3hH3h3h4hhH", 0x10000, ASCENT, -DESCENT, 0, max(advances), 0, 0, right, 1, 0, 0, 0, 0, 0, 0, 0, n),
        b"hmtx": b"".join(struct.pack(">Hh", a, info[0][0] if info else 0) for a, (_, info) in zip(advances, outlines)),
        b"loca": b"".join(struct.pack(">I", o) for o in offsets),
        b"maxp": struct.pack(">I14H", 0x10000, n, max(d[1] for d in drawn), max(d[2] for d in drawn), 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0),
        b"name": struct.pack(">3H", 0, 4, 6 + len(records)) + records + names,
        b"post": struct.pack(">IIhhI4I", 0x30000, 0, 0, 0, 0, 0, 0, 0, 0),
    }
    count = len(tables)
    power = 1 << (count.bit_length() - 1)
    header = struct.pack(">I4H", 0x10000, count, power * 16, power.bit_length() - 1, (count - power) * 16)
    offset, directory, body, head_at = 12 + 16 * count, b"", b"", 0
    for tag, data in sorted(tables.items()):
        if tag == b"head":
            head_at = offset + len(body)
        directory += tag + struct.pack(">3I", checksum(data), offset + len(body), len(data))
        body += data + b"\0" * (-len(data) % 4)
    font = header + directory + body
    adjust = (0xB1B0AFBA - checksum(font)) & 0xFFFFFFFF
    return font[:head_at + 8] + struct.pack(">I", adjust) + font[head_at + 12:]


if __name__ == "__main__":
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_bytes(build())
    print(OUT, OUT.stat().st_size, "bytes")
