"""Tiny pixel-art toolkit for the built-in Retro icon pack: a 32x32 canvas, a few drawing
primitives, and PNG reading/writing with only the standard library."""
import struct
import zlib

SIZE = 32

# One letter per colour, so small sprites can be written as text.
COLORS = {
    "K": (0, 0, 0), "g": (64, 64, 64), "G": (128, 128, 128), "S": (192, 192, 192),
    "w": (224, 224, 224), "W": (255, 255, 255),
    "r": (128, 0, 0), "m": (192, 0, 0), "R": (255, 0, 0), "p": (255, 128, 128),
    "O": (128, 128, 0), "y": (208, 176, 0), "Y": (255, 255, 0), "C": (255, 244, 190),
    "T": (214, 170, 90), "n": (128, 72, 16), "o": (255, 140, 0), "s": (244, 200, 160),
    "E": (0, 128, 0), "e": (0, 184, 0), "L": (0, 255, 0), "l": (176, 224, 160),
    "N": (0, 0, 128), "B": (0, 0, 255), "b": (72, 136, 255), "i": (176, 220, 255),
    "t": (0, 128, 128), "c": (0, 255, 255), "M": (128, 0, 128), "P": (255, 0, 255),
}


def rgba(color):
    if color is None or isinstance(color, tuple) and len(color) == 4:
        return color
    r, g, b = COLORS[color] if isinstance(color, str) else color
    return (r, g, b, 255)


class Canvas:
    def __init__(self, size=SIZE):
        self.size = size
        self.p = [[None] * size for _ in range(size)]

    def px(self, x, y, c):
        if 0 <= x < self.size and 0 <= y < self.size:
            self.p[y][x] = rgba(c)

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, c)

    def hl(self, x0, x1, y, c):
        self.rect(x0, y, x1, y, c)

    def vl(self, x, y0, y1, c):
        self.rect(x, y0, x, y1, c)

    def frame(self, x0, y0, x1, y1, c):
        self.hl(x0, x1, y0, c), self.hl(x0, x1, y1, c), self.vl(x0, y0, y1, c), self.vl(x1, y0, y1, c)

    def bevel(self, x0, y0, x1, y1, light="W", dark="G"):
        """Raised edge: light on the top and left, dark on the bottom and right."""
        self.hl(x0, x1, y0, light), self.vl(x0, y0, y1, light)
        self.hl(x0, x1, y1, dark), self.vl(x1, y0, y1, dark)

    def line(self, x0, y0, x1, y1, c):
        dx, dy = abs(x1 - x0), -abs(y1 - y0)
        sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
        err = dx + dy
        while True:
            self.px(x0, y0, c)
            if x0 == x1 and y0 == y1:
                return
            e2 = 2 * err
            if e2 >= dy:
                err += dy
                x0 += sx
            if e2 <= dx:
                err += dx
                y0 += sy

    def ellipse(self, cx, cy, rx, ry, c):
        for y in range(self.size):
            for x in range(self.size):
                if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1.0:
                    self.px(x, y, c)

    def ring(self, cx, cy, r_out, r_in, c):
        for y in range(self.size):
            for x in range(self.size):
                d = (x - cx) ** 2 + (y - cy) ** 2
                if r_in ** 2 < d <= r_out ** 2:
                    self.px(x, y, c)

    def poly(self, points, c):
        n = len(points)
        for y in range(self.size):
            for x in range(self.size):
                inside = False
                for i in range(n):
                    (xa, ya), (xb, yb) = points[i], points[(i + 1) % n]
                    if (ya > y) != (yb > y) and x < (xb - xa) * (y - ya) / (yb - ya) + xa:
                        inside = not inside
                if inside:
                    self.px(x, y, c)
        for i in range(n):
            self.line(*points[i], *points[(i + 1) % n], c)

    def dither(self, x0, y0, x1, y1, c, phase=0):
        """Checkerboard of [c] over what is already drawn; untouched where nothing is drawn."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if (x + y + phase) % 2 == 0 and self.get(x, y) is not None:
                    self.px(x, y, c)

    def art(self, x, y, rows, legend=None):
        """Stamps a text sprite; '.' and ' ' leave the pixel alone."""
        for dy, row in enumerate(rows):
            for dx, ch in enumerate(row):
                if ch not in ". ":
                    self.px(x + dx, y + dy, (legend or {}).get(ch, ch))

    def get(self, x, y):
        if 0 <= x < self.size and 0 <= y < self.size:
            return self.p[y][x]
        return None

    def stroke(self, c="K"):
        """A one-pixel outline around everything drawn so far."""
        edge = [(x, y) for y in range(self.size) for x in range(self.size)
                if self.p[y][x] is None and any(self.get(x + dx, y + dy) is not None
                                                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
        for x, y in edge:
            self.px(x, y, c)
        return self

    def over(self, other, dx=0, dy=0):
        """Draws another canvas on top of this one."""
        for y in range(other.size):
            for x in range(other.size):
                if other.p[y][x] is not None:
                    self.px(x + dx, y + dy, other.p[y][x])
        return self

    def part(self, draw, outline="K"):
        """Draws one part on its own layer, outlines it, and puts it on top."""
        layer = Canvas(self.size)
        draw(layer)
        if outline:
            layer.stroke(outline)
        return self.over(layer)

    def text(self, x, y, string, c, bold=False):
        for ch in string:
            for dy, row in enumerate(FONT[ch]):
                for dx, bit in enumerate(row):
                    if bit == "1":
                        self.px(x + dx, y + dy, c)
                        if bold:
                            self.px(x + dx + 1, y + dy, c)
            x += 6 + (1 if bold else 0)

    def bytes(self):
        return b"".join(b"\x00" + b"".join(bytes(px or (0, 0, 0, 0)) for px in row) for row in self.p)


FONT = {
    "0": ["01110", "10001", "10011", "10101", "11001", "10001", "01110"],
    "1": ["00100", "01100", "00100", "00100", "00100", "00100", "01110"],
    "2": ["01110", "10001", "00001", "00010", "00100", "01000", "11111"],
    "3": ["01110", "10001", "00001", "00110", "00001", "10001", "01110"],
    "4": ["00010", "00110", "01010", "10010", "11111", "00010", "00010"],
    "5": ["11111", "10000", "11110", "00001", "00001", "10001", "01110"],
    "6": ["00110", "01000", "10000", "11110", "10001", "10001", "01110"],
    "7": ["11111", "00001", "00010", "00100", "01000", "01000", "01000"],
    "8": ["01110", "10001", "10001", "01110", "10001", "10001", "01110"],
    "9": ["01110", "10001", "10001", "01111", "00001", "00010", "01100"],
}


def write_png(path, width, height, raw):
    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body))

    with open(path, "wb") as out:
        out.write(b"\x89PNG\r\n\x1a\n")
        out.write(chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)))
        out.write(chunk(b"IDAT", zlib.compress(raw, 9)))
        out.write(chunk(b"IEND", b""))


def save(canvas, path):
    write_png(path, canvas.size, canvas.size, canvas.bytes())


def read_png(path):
    """A 32x32 canvas from an 8-bit RGBA, RGB or palette PNG (not interlaced)."""
    data = open(path, "rb").read()
    pos, chunks, idat = 8, {}, b""
    while pos < len(data):
        length, kind = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + length]
        if kind == b"IDAT":
            idat += body
        else:
            chunks[kind] = body
        pos += 12 + length
    width, height, depth, color_type, _, _, interlace = struct.unpack(">IIBBBBB", chunks[b"IHDR"])
    assert depth == 8 and interlace == 0 and width == height, path
    channels = {6: 4, 2: 3, 3: 1}[color_type]
    raw, stride = zlib.decompress(idat), width * channels
    rows, previous = [], bytearray(stride)
    for y in range(height):
        kind, line = raw[y * (stride + 1)], bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            a = line[i - channels] if i >= channels else 0
            b, c = previous[i], (previous[i - channels] if i >= channels else 0)
            if kind == 1:
                line[i] = (line[i] + a) & 255
            elif kind == 2:
                line[i] = (line[i] + b) & 255
            elif kind == 3:
                line[i] = (line[i] + (a + b) // 2) & 255
            elif kind == 4:
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                line[i] = (line[i] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append(line)
        previous = line
    palette, alpha = chunks.get(b"PLTE", b""), chunks.get(b"tRNS", b"")
    canvas = Canvas(width)
    for y, line in enumerate(rows):
        for x in range(width):
            px = line[x * channels:(x + 1) * channels]
            if color_type == 3:
                i = px[0]
                px = tuple(palette[i * 3:i * 3 + 3]) + ((alpha[i] if i < len(alpha) else 255),)
            elif color_type == 2:
                px = tuple(px) + (255,)
            canvas.p[y][x] = tuple(px) if px[3] else None
    return canvas


def sheet(canvases, path, scale=5, columns=6, background=(18, 32, 43, 255)):
    """An enlarged contact sheet of icons, for looking at them."""
    cell = SIZE * scale + scale * 2
    rows = (len(canvases) + columns - 1) // columns
    width, height = cell * columns, cell * rows
    pixels = [[background] * width for _ in range(height)]
    for index, canvas in enumerate(canvases):
        ox, oy = (index % columns) * cell + scale, (index // columns) * cell + scale
        for y in range(canvas.size):
            for x in range(canvas.size):
                if canvas.p[y][x] is not None:
                    for sy in range(scale):
                        for sx in range(scale):
                            pixels[oy + y * scale + sy][ox + x * scale + sx] = canvas.p[y][x]
    write_png(path, width, height, b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in pixels))
