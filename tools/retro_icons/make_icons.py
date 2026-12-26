#!/usr/bin/env python3
"""Draws the built-in Retro icon pack (32x32, 90s desktop style) into the app's resources.

Run:  python3 tools/retro_icons/make_icons.py [contact-sheet.png]

Every icon here is original artwork for this project, except the three copied from SerenityOS
(see third_party/ and THIRD_PARTY_NOTICES.md).
"""
import os
import sys

from pixels import Canvas, read_png, save, sheet

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "..", "app", "src", "main", "iconpacks", "retro", "res", "drawable-nodpi")
THIRD_PARTY = {"browser": "serenity/app-browser.png", "settings": "serenity/app-settings.png", "maps": "serenity/app-maps.png"}


def folder(c):
    def back(l):
        l.poly([(3, 6), (11, 6), (13, 8), (26, 8), (26, 24), (3, 24)], "y")
        l.hl(4, 10, 7, "Y")
    c.part(back)
    c.part(lambda l: l.rect(6, 10, 24, 20, "W"), "G")

    def front(l):
        l.poly([(2, 13), (29, 13), (26, 27), (5, 27)], "Y")
        l.hl(3, 28, 14, "C")
        l.dither(6, 22, 25, 25, "y"), l.line(28, 15, 26, 26, "y"), l.hl(6, 25, 26, "y")
    c.part(front)


def document(c):
    def page(l, d):
        l.poly([(7 + d, 3 + d), (19 + d, 3 + d), (24 + d, 8 + d), (24 + d, 27 + d), (7 + d, 27 + d)], "W")
    c.part(lambda l: page(l, 2))

    def front(l):
        page(l, 0)
        l.poly([(20, 4), (23, 7), (20, 7)], "S")
        l.hl(10, 16, 8, "N")
        for y in (12, 15, 18, 21, 24):
            l.hl(10, 21, y, "b")
        l.hl(10, 17, 24, "b"), l.hl(18, 21, 24, "W")
    c.part(front)
    c.vl(19, 3, 8, "K"), c.hl(19, 24, 8, "K")


def notepad(c):
    def pad(l):
        l.rect(5, 5, 24, 28, "C")
        l.rect(5, 5, 24, 8, "n"), l.hl(5, 24, 5, "T")
        for y in range(12, 27, 3):
            l.hl(7, 22, y, "b")
        l.vl(9, 9, 28, "p")
    c.part(pad)
    for x in range(7, 24, 3):
        c.vl(x, 3, 6, "S"), c.px(x, 2, "K"), c.px(x, 7, "K")

    def pencil(l):
        for i in range(10):
            l.px(27 - i, 13 + i, "Y"), l.px(28 - i, 14 + i, "y"), l.px(28 - i, 13 + i, "Y")
        l.px(17, 23, "s"), l.px(18, 24, "s"), l.px(17, 24, "s"), l.px(16, 25, "K")
        l.px(28, 12, "p"), l.px(29, 13, "p"), l.px(29, 12, "p")
    c.part(pencil)


def calendar(c, day="31"):
    c.part(lambda l: l.rect(6, 8, 28, 29, "S"))

    def page(l):
        l.rect(4, 6, 26, 27, "W")
        l.rect(4, 6, 26, 11, "m"), l.hl(4, 26, 6, "R"), l.dither(4, 10, 26, 11, "r")
        width = 13 if len(day) == 2 else 6
        l.text(15 - width // 2, 15, day, "K", bold=True)
        l.poly([(23, 27), (26, 24), (26, 27)], "S")
    c.part(page)
    for x in (8, 14, 20):
        c.part(lambda l, x=x: l.rect(x, 4, x + 1, 7, "S"))


def mail(c):
    def envelope(l):
        l.rect(2, 8, 29, 24, "W")
        for i in range(2, 30):
            l.px(i, 8, "R" if (i // 2) % 2 == 0 else "B"), l.px(i, 24, "B" if (i // 2) % 2 == 0 else "R")
        for j in range(8, 25):
            l.px(2, j, "R" if (j // 2) % 2 == 0 else "B"), l.px(29, j, "B" if (j // 2) % 2 == 0 else "R")
        l.rect(22, 10, 27, 15, "b"), l.rect(23, 11, 26, 14, "i"), l.px(24, 12, "N"), l.px(25, 13, "N"), l.px(24, 13, "N")
        l.hl(7, 17, 16, "K"), l.hl(7, 19, 18, "K"), l.hl(7, 14, 20, "K")
        l.hl(3, 28, 23, "w"), l.vl(28, 9, 23, "w")
    c.part(envelope)


def chat(c, main, light, dark):
    def bubble(l):
        l.rect(4, 5, 27, 20, main), l.rect(3, 6, 28, 19, main)
        l.poly([(8, 20), (8, 26), (14, 20)], main)
        l.hl(5, 26, 6, light), l.vl(4, 7, 18, light)
        l.hl(15, 26, 19, dark), l.vl(27, 8, 19, dark)
        for x in (9, 14, 19):
            l.rect(x, 11, x + 2, 13, "W"), l.hl(x, x + 2, 14, dark)
    c.part(bubble)


def phone(c):
    """A candy-bar mobile from around 2000 with a game of Snake on: widest in the middle, narrower at both ends."""
    blue, shade, light = (40, 62, 120), (22, 34, 78), (92, 120, 184)
    # Half the width of each row, from the top; both halves mirror each other.
    body_rows = [4, 6, 7, 7, 7, 8, 8, 8, 8] + [9] * 10 + [8, 8, 8, 8, 7, 7, 7, 6, 6, 5, 4]
    frame_rows = [5, 6, 7, 7, 8, 8, 8, 8, 8, 7, 6, 5]

    def body(l):
        last = len(body_rows) - 1
        for i, half in enumerate(body_rows):
            y, x0, x1 = i + 1, 16 - half, 15 + half
            l.hl(x0, x1, y, blue), l.px(x0, y, light), l.px(x1, y, shade)
            if i > 0 and body_rows[i - 1] < half:
                l.hl(x0, 15 - body_rows[i - 1], y, light)
            if i < last and body_rows[i + 1] < half:
                l.hl(16 + body_rows[i + 1], x1, y, shade)
        l.hl(12, 19, 1, light), l.hl(12, 19, 30, shade), l.hl(14, 17, 2, "K")

        for i, half in enumerate(frame_rows):
            l.hl(16 - half, 15 + half, 4 + i, "S"), l.px(16 - half, 4 + i, "W"), l.px(15 + half, 4 + i, "G")
        l.hl(11, 20, 4, "W"), l.hl(11, 20, 15, "G")
        l.rect(10, 6, 21, 12, "g"), l.rect(11, 7, 20, 11, "l")
        l.hl(12, 15, 10, "E"), l.vl(15, 8, 10, "E"), l.hl(15, 17, 8, "E"), l.px(19, 8, "E")

        l.hl(13, 18, 16, "W"), l.hl(13, 18, 17, "S"), l.hl(14, 17, 17, "b")
        l.hl(10, 11, 17, "S"), l.hl(20, 21, 17, "S"), l.hl(9, 10, 18, "S"), l.hl(21, 22, 18, "S")
        for y, half in ((20, 7), (22, 7), (24, 6), (26, 5)):
            l.hl(16 - half, 12, y, "w"), l.hl(14, 17, y, "w"), l.hl(19, 15 + half, y, "w")
    c.part(body)


def contacts(c):
    for y, color in ((5, "R"), (11, "Y"), (17, "L"), (23, "c")):
        c.part(lambda l, y=y, color=color: l.rect(24, y, 27, y + 3, color))

    def book(l):
        l.rect(5, 3, 24, 28, "N"), l.rect(5, 3, 7, 28, (0, 0, 72)), l.vl(8, 3, 28, "b")
        l.rect(11, 8, 21, 21, "W")
        l.ellipse(16, 12, 2.3, 2.3, "s")
        l.rect(13, 17, 19, 20, "b"), l.hl(14, 18, 16, "b")
        l.hl(11, 21, 22, (0, 0, 72))
    c.part(book)


def clock_face(l, cx, cy, r, hour=(0, -5), minute=(5, 0)):
    l.ellipse(cx, cy, r, r, "S"), l.ellipse(cx, cy, r - 2, r - 2, "W")
    for dx, dy in ((0, -1), (1, 0), (0, 1), (-1, 0)):
        l.px(cx + dx * int(r - 3), cy + dy * int(r - 3), "K")
    l.line(cx, cy, cx + minute[0], cy + minute[1], "K"), l.line(cx, cy, cx + hour[0], cy + hour[1], "K")


def alarm_clock(c):
    c.part(lambda l: (l.line(9, 26, 6, 29, "G"), l.line(23, 26, 26, 29, "G")))
    for x in (8, 24):
        c.part(lambda l, x=x: (l.ellipse(x, 6, 3.6, 3.6, "y"), l.px(x - 1, 4, "W"), l.px(x - 2, 5, "Y")))
    c.part(lambda l: l.rect(15, 3, 17, 6, "G"))

    def face(l):
        clock_face(l, 16, 17, 10.5, hour=(-3, -4), minute=(4, 0))
        l.px(16, 17, "R")
    c.part(face)


def stopwatch(c):
    c.part(lambda l: (l.rect(14, 2, 18, 4, "S"), l.rect(15, 5, 17, 6, "G"), l.hl(14, 18, 2, "W")))
    c.part(lambda l: l.poly([(23, 7), (25, 5), (27, 7), (25, 9)], "S"))

    def face(l):
        l.ellipse(16, 18, 10.5, 10.5, "S"), l.ellipse(16, 18, 8.5, 8.5, "W")
        for dx, dy in ((0, -7), (7, 0), (0, 7), (-7, 0), (5, -5), (5, 5), (-5, 5), (-5, -5)):
            l.px(16 + dx, 18 + dy, "K")
        l.line(16, 18, 20, 13, "R"), l.px(16, 18, "K")
    c.part(face)


def hourglass(c):
    def glass(l):
        l.poly([(8, 5), (23, 5), (17, 15), (17, 16), (23, 26), (8, 26), (14, 16), (14, 15)], "i")
        l.poly([(11, 9), (20, 9), (16, 14), (15, 14)], "Y"), l.hl(11, 20, 9, "y")
        l.poly([(10, 25), (21, 25), (16, 21), (15, 21)], "Y"), l.vl(15, 15, 20, "y")
        l.line(9, 6, 13, 13, "W")
    c.part(glass)
    for y in (2, 27):
        c.part(lambda l, y=y: (l.rect(6, y, 25, y + 2, "n"), l.hl(6, 25, y, "T")))


def calculator(c):
    def body(l):
        l.rect(6, 2, 25, 29, "S"), l.bevel(6, 2, 25, 29)
        l.rect(8, 4, 23, 9, "l"), l.frame(8, 4, 23, 9, "G")
        l.rect(18, 5, 20, 8, "K"), l.rect(19, 6, 19, 7, "l"), l.vl(22, 5, 8, "K"), l.vl(16, 5, 8, "K")
        for row in range(4):
            for key in range(4):
                x, y = 8 + key * 4, 12 + row * 4
                top, low = ("o", "n") if key == 3 else ("p", "m") if row == 0 else ("W", "G")
                l.rect(x, y, x + 2, y + 1, top), l.hl(x, x + 2, y + 2, low)
    c.part(body)


def camera(c):
    def body(l):
        l.rect(3, 10, 28, 25, "g"), l.rect(3, 10, 28, 12, "S"), l.hl(3, 28, 10, "W")
        l.rect(11, 6, 20, 9, "S"), l.hl(11, 20, 6, "W")
        l.rect(5, 8, 8, 9, "m"), l.hl(5, 8, 8, "R")
        l.rect(23, 14, 27, 16, "W"), l.px(27, 16, "S")
        l.hl(4, 27, 24, "K"), l.rect(4, 14, 6, 22, "G"), l.dither(4, 14, 6, 22, "g")
    c.part(body)

    def lens(l):
        l.ellipse(16, 19, 6.6, 6.6, "S"), l.ellipse(16, 19, 5, 5, "K")
        l.ellipse(16, 19, 3.6, 3.6, "N"), l.ellipse(16, 19, 2, 2, "B")
        l.px(14, 17, "W"), l.px(15, 16, "i"), l.px(13, 18, "i")
    c.part(lens)


def music(c):
    def disc(l):
        l.ellipse(14, 14, 11.6, 11.6, "S")
        l.poly([(14, 14), (25, 9), (23, 5)], "c"), l.poly([(14, 14), (23, 5), (19, 3)], "P")
        l.poly([(14, 14), (3, 19), (5, 23)], "Y"), l.poly([(14, 14), (5, 23), (9, 25)], "L")
        l.dither(2, 2, 26, 26, "W")
        l.ellipse(14, 14, 3.6, 3.6, "w"), l.ellipse(14, 14, 1.5, 1.5, None)
    c.part(disc)

    def notes(l):
        l.rect(21, 14, 22, 26, "N"), l.rect(28, 12, 29, 24, "N")
        l.poly([(21, 14), (29, 12), (29, 15), (21, 17)], "N")
        l.ellipse(19.5, 26.5, 2.6, 2.1, "N"), l.ellipse(26.5, 24.5, 2.6, 2.1, "N")
    c.part(notes, "W")


def radio(c):
    c.part(lambda l: (l.line(21, 10, 28, 3, "S"), l.px(28, 2, "R")))
    c.part(lambda l: (l.hl(9, 20, 7, "G"), l.vl(8, 8, 10, "G"), l.vl(21, 8, 10, "G")))

    def body(l):
        l.rect(2, 11, 29, 27, "n"), l.hl(2, 29, 11, "T"), l.vl(2, 11, 27, "T")
        l.rect(4, 13, 15, 25, "g"), l.dither(4, 13, 15, 25, "S")
        l.rect(18, 13, 27, 17, "C"), l.vl(23, 13, 17, "R")
        for x in (19, 21, 25):
            l.px(x, 16, "K")
        for x in (20, 26):
            l.ellipse(x - 0.5, 22.5, 2.3, 2.3, "S"), l.px(x - 1, 21, "W"), l.px(x, 24, "G")
    c.part(body)


def microphone(c):
    def stand(l):
        l.vl(7, 11, 16, "G"), l.vl(24, 11, 16, "G")
        l.line(7, 17, 11, 21, "G"), l.line(24, 17, 20, 21, "G"), l.hl(11, 20, 21, "G")
        l.rect(15, 22, 16, 26, "G"), l.rect(10, 27, 21, 28, "S"), l.hl(10, 21, 27, "W")
    c.part(stand)

    def head(l):
        l.rect(12, 3, 19, 17, "S"), l.rect(13, 2, 18, 18, "S")
        l.dither(12, 2, 19, 12, "g"), l.rect(12, 14, 19, 17, "g"), l.hl(12, 19, 13, "K")
        l.vl(13, 4, 11, "W"), l.vl(13, 14, 17, "G")
    c.part(head)
    c.part(lambda l: (l.ellipse(26.5, 5.5, 2.6, 2.6, "R"), l.px(26, 5, "p")))


def weather(c):
    def sun(l):
        l.ellipse(11, 11, 6.6, 6.6, "Y")
        for x0, y0, x1, y1 in ((11, 1, 11, 2), (1, 11, 2, 11), (4, 4, 5, 5), (18, 4, 17, 5), (4, 18, 5, 17), (20, 11, 21, 11)):
            l.line(x0, y0, x1, y1, "Y")
        l.px(8, 8, "W"), l.px(9, 7, "W"), l.px(7, 9, "W")
    c.part(sun, "o")

    def cloud(l):
        l.ellipse(13, 22, 5, 4, "W"), l.ellipse(19, 19, 6, 5.6, "W"), l.ellipse(25, 23, 4, 3.6, "W")
        l.rect(11, 22, 26, 26, "W"), l.hl(10, 27, 26, "S"), l.dither(11, 24, 28, 25, "S")
    c.part(cloud)


def package(c):
    side = (176, 128, 56)

    def box(l):
        l.poly([(4, 13), (16, 17), (16, 29), (4, 25)], "T")
        l.poly([(16, 17), (28, 13), (28, 25), (16, 29)], side)
        l.poly([(4, 13), (16, 9), (28, 13), (16, 17)], "C")
        l.line(10, 11, 22, 15, "S"), l.line(10, 12, 22, 16, "S"), l.vl(22, 16, 20, "S"), l.vl(21, 16, 20, "S")
    c.part(box)
    c.line(4, 13, 16, 17, "K"), c.line(16, 17, 28, 13, "K"), c.vl(16, 17, 29, "K")

    def arrow(l):
        l.rect(14, 1, 17, 5, "e"), l.poly([(11, 5), (20, 5), (16, 9), (15, 9)], "e")
        l.vl(14, 1, 5, "L")
    c.part(arrow)


def key(c):
    def shape(l):
        l.ring(9.5, 9.5, 6.6, 2.6, "Y")
        for i in range(15):
            l.px(13 + i, 12 + i, "Y"), l.px(14 + i, 12 + i, "Y"), l.px(13 + i, 13 + i, "y")
        l.line(22, 23, 20, 25, "Y"), l.line(25, 26, 23, 28, "Y"), l.line(23, 24, 21, 26, "y")
        l.px(6, 5, "W"), l.px(5, 6, "W"), l.px(7, 4, "W"), l.px(13, 14, "y"), l.px(14, 13, "y"), l.px(12, 15, "y")
    c.part(shape)


def lock(c):
    def shackle(l):
        l.ring(15.5, 11, 7.6, 4.4, "S"), l.rect(0, 12, 31, 31, None)
        l.rect(8, 11, 10, 16, "S"), l.rect(21, 11, 23, 16, "S"), l.vl(8, 9, 16, "W"), l.px(9, 6, "W"), l.px(10, 5, "W")
    c.part(shackle)

    def body(l):
        l.rect(6, 15, 25, 28, "Y"), l.bevel(6, 15, 25, 28, "C", "y"), l.dither(7, 23, 24, 27, "y")
        l.ellipse(15.5, 19.5, 2.2, 2.2, "K"), l.poly([(15, 21), (16, 21), (17, 25), (14, 25)], "K")
    c.part(body)


def keyboard(c):
    c.part(lambda l: (l.vl(16, 4, 9, "G"), l.hl(16, 23, 4, "G"), l.vl(23, 2, 4, "G")))

    def body(l):
        l.rect(1, 10, 30, 25, "w"), l.bevel(1, 10, 30, 25, "W", "G")
        for row in range(4):
            y = 12 + row * 3
            for x in range(3 + row % 2, 28, 3):
                if row == 3 and 9 <= x <= 20:
                    continue
                l.rect(x, y, x + 1, y + 1, "W"), l.hl(x, x + 1, y + 2, "G")
        l.rect(10, 21, 21, 22, "W"), l.hl(10, 21, 23, "G")
    c.part(body)


def picture(c):
    def frame(l):
        l.rect(2, 5, 29, 26, "n"), l.bevel(2, 5, 29, 26, "T", (80, 40, 8))
        l.rect(5, 8, 26, 23, "i")
        l.ellipse(21, 12, 2.6, 2.6, "Y")
        l.poly([(5, 23), (12, 13), (19, 23)], "G"), l.poly([(10, 16), (12, 13), (14, 16)], "W")
        l.poly([(14, 23), (21, 17), (26, 21), (26, 23)], "E"), l.rect(5, 22, 26, 23, "e")
        l.frame(4, 7, 27, 24, "K")
    c.part(frame)


def alert(c):
    def triangle(l):
        l.poly([(15, 3), (16, 3), (29, 27), (2, 27)], "Y")
        l.line(17, 6, 27, 26, "y"), l.hl(4, 27, 26, "y")
        l.rect(14, 10, 17, 13, "K"), l.rect(15, 14, 16, 19, "K"), l.rect(15, 22, 16, 24, "K")
    c.part(triangle)


def small_monitor(l, x, y):
    l.rect(x, y, x + 12, y + 8, "S"), l.bevel(x, y, x + 12, y + 8)
    l.rect(x + 2, y + 2, x + 10, y + 6, "N"), l.px(x + 3, y + 3, "c"), l.px(x + 4, y + 3, "c")
    l.hl(x + 4, x + 8, y + 9, "G"), l.rect(x + 2, y + 10, x + 10, y + 11, "S"), l.hl(x + 2, x + 10, y + 10, "W")


def network(c):
    c.part(lambda l: (l.vl(8, 15, 24, "Y"), l.hl(8, 17, 24, "Y")))
    c.part(lambda l: small_monitor(l, 2, 3))
    c.part(lambda l: small_monitor(l, 17, 17))


def bus(c):
    def body(l):
        l.rect(2, 6, 29, 24, "o"), l.hl(3, 28, 5, "o"), l.hl(3, 28, 6, "Y")
        for x in (4, 10, 16):
            l.rect(x, 9, x + 4, 14, "i"), l.px(x, 9, "W"), l.px(x + 1, 9, "W")
        l.rect(23, 9, 27, 22, "i"), l.vl(25, 9, 22, "K")
        l.hl(2, 21, 17, "W"), l.rect(2, 22, 29, 24, "G"), l.px(29, 19, "Y"), l.px(29, 20, "Y")
    c.part(body)
    for x in (8, 20):
        c.part(lambda l, x=x: (l.ellipse(x, 25, 3.2, 3.2, "g"), l.ellipse(x, 25, 1.2, 1.2, "S")))


def computer(c):
    def monitor(l):
        l.rect(4, 2, 27, 19, "w"), l.bevel(4, 2, 27, 19, "W", "G")
        l.rect(7, 5, 24, 15, "t"), l.frame(6, 4, 25, 16, "g")
        l.rect(10, 7, 19, 13, "W"), l.rect(10, 7, 19, 8, "N"), l.px(18, 7, "S")
        l.px(24, 18, "L")
    c.part(monitor)

    def base(l):
        l.rect(12, 20, 19, 21, "G")
        l.rect(3, 22, 28, 28, "w"), l.bevel(3, 22, 28, 28, "W", "G")
        l.hl(17, 25, 25, "g"), l.px(6, 25, "L"), l.hl(17, 25, 26, "W")
    c.part(base)


def trash(c):
    def can(l):
        l.poly([(7, 9), (24, 9), (22, 29), (9, 29)], "S")
        l.line(11, 11, 12, 27, "G"), l.vl(15, 11, 27, "G"), l.vl(16, 11, 27, "W"), l.line(20, 11, 19, 27, "G")
        l.line(8, 10, 10, 28, "W"), l.line(23, 10, 21, 28, "G")
    c.part(can)
    c.part(lambda l: l.rect(13, 3, 18, 5, "G"))
    c.part(lambda l: (l.rect(5, 6, 26, 8, "S"), l.hl(5, 26, 6, "W"), l.hl(5, 26, 8, "G")))


def icons(c):
    """Four tiny icons in a square: what the Icons settings are about."""
    def mini_folder(l):
        l.rect(3, 4, 7, 5, "y"), l.rect(3, 6, 14, 13, "Y"), l.hl(3, 14, 6, "C"), l.hl(3, 14, 13, "y")

    def mini_page(l):
        l.rect(18, 3, 27, 14, "W"), l.rect(25, 3, 27, 5, "S")
        l.hl(20, 23, 6, "b"), l.hl(20, 25, 8, "G"), l.hl(20, 25, 10, "G"), l.hl(20, 25, 12, "G")

    def mini_globe(l):
        l.ellipse(8.5, 23, 5.5, 5.5, "b")
        l.rect(6, 19, 8, 22, "e"), l.rect(10, 23, 12, 26, "e"), l.px(5, 21, "i"), l.px(6, 25, "N")

    def mini_heart(l):
        l.art(17, 18, [
            "..RR...RR..",
            ".RRRR.RRRR.",
            "RRpRRRRRRRR",
            "RRpRRRRRRRR",
            "RRRRRRRRRRm",
            ".RRRRRRRRm.",
            "..RRRRRRm..",
            "...RRRRm...",
            "....RRm....",
            ".....m.....",
        ])
    c.part(mini_folder), c.part(mini_page), c.part(mini_globe), c.part(mini_heart)


def heart(c):
    def body(l):
        l.ellipse(10, 11, 6, 6, "R"), l.ellipse(21, 11, 6, 6, "R")
        l.poly([(5, 14), (26, 14), (16, 26), (15, 26)], "R")
        l.line(27, 12, 26, 15, "m"), l.line(26, 15, 16, 26, "m"), l.line(25, 15, 16, 25, "m")
        l.rect(7, 8, 9, 10, "p"), l.px(7, 8, "W"), l.px(8, 8, "W"), l.px(7, 9, "W")
    c.part(body)
    # The beat of a heart monitor.
    for x0, y0, x1, y1 in ((4, 15, 11, 15), (11, 15, 13, 11), (13, 11, 16, 20), (16, 20, 18, 15), (18, 15, 27, 15)):
        c.line(x0, y0, x1, y1, "W")


def tile(c):
    """The raised grey button the "Retro buttons" pack puts behind every icon."""
    c.rect(0, 0, 31, 31, "K"), c.rect(0, 0, 30, 30, "W"), c.rect(1, 1, 30, 30, "G")
    c.rect(1, 1, 29, 29, "w"), c.rect(2, 2, 29, 29, "S")


ICONS = {
    "phone": phone, "contacts": contacts, "mail": mail,
    "chat_green": lambda c: chat(c, "e", "L", "E"), "chat_blue": lambda c: chat(c, "b", "i", "B"),
    "calendar": calendar, "alarm": alarm_clock, "stopwatch": stopwatch, "timer": hourglass,
    "calculator": calculator, "camera": camera, "folder": folder, "document": document,
    "notepad": notepad, "music": music, "radio": radio, "microphone": microphone,
    "weather": weather, "package": package, "key": key, "lock": lock, "keyboard": keyboard,
    "picture": picture, "alert": alert, "network": network, "bus": bus, "computer": computer,
    "trash": trash, "icons": icons, "heart": heart,
}


def draw(function):
    canvas = Canvas()
    function(canvas)
    return canvas


def main():
    os.makedirs(OUT, exist_ok=True)
    icons = {name: draw(function) for name, function in ICONS.items()}
    for name, path in THIRD_PARTY.items():
        icons[name] = read_png(os.path.join(HERE, "third_party", path))
    for name, canvas in icons.items():
        save(canvas, os.path.join(OUT, f"retro_{name}.png"))
    for day in range(1, 32):
        save(draw(lambda c: calendar(c, str(day))), os.path.join(OUT, f"retro_calendar_{day}.png"))
    button = draw(tile)
    save(button, os.path.join(OUT, "retro_tile.png"))
    if len(sys.argv) > 1:
        ordered = [icons[name] for name in sorted(icons)]
        framed = []
        for canvas in ordered[:12]:
            small = Canvas()
            for y in range(32):
                for x in range(32):
                    if canvas.p[y][x] is not None and x % 4 != 3 and y % 4 != 3:
                        small.px(4 + x - x // 4, 4 + y - y // 4, canvas.p[y][x])
            framed.append(draw(tile).over(small))
        sheet(ordered + framed, sys.argv[1])
    print(len(icons), "icons")


if __name__ == "__main__":
    main()
