"""Rebuild the Wisc UI texture with Pillow.

Run from the client root. All labels are drawn with the bundled fonts at runtime.
Coordinates here and in GlassCanvas are logical units at 4 texels per unit.
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

S = 12
mask = Image.new("L", (224 * S, 420 * S))
draw = ImageDraw.Draw(mask)


def box(x, y, w, h):
    return (x*S, y*S, (x+w)*S-1, (y+h)*S-1)


# Panel, hairline, circular thumb, and switch track.
draw.rounded_rectangle(box(2, 2, 36, 36), 16*S, fill=255)
for index in range(17):
    radius = index + 1
    side = 2 * radius + 2
    draw.rounded_rectangle(box(index % 5 * 42 + 2, 226 + index // 5 * 42, side, side),
                           radius*S, outline=255, width=S)
draw.ellipse(box(82, 2, 32, 32), fill=255)
draw.rounded_rectangle(box(118, 2, 28, 16), 8*S, fill=255)
# Display, pulse, crosshair, zoom, sun and close.
def line(points, weight=1.65):
    path = [((ox+x)*S, (42+y)*S) for x, y in points]
    draw.line(path, fill=255, width=round(weight*S), joint="curve")
    r = weight*S/2
    for x, y in (path[0], path[-1]):
        draw.ellipse((x-r, y-r, x+r, y+r), fill=255)


def circle(x, y, r):
    draw.ellipse(box(ox+x-r, 42+y-r, 2*r, 2*r), outline=255, width=round(1.7*S))


ox = 2
draw.rounded_rectangle(box(ox+2, 46, 20, 14), 3*S, outline=255, width=round(1.7*S))
line([(9, 21), (15, 21)])
line([(12, 18), (12, 21)])
ox += 28
line([(2, 12), (6, 12), (9, 4), (14, 20), (17, 12), (22, 12)], 2)
ox += 28
circle(12, 12, 9)
circle(12, 12, 2.6)
for i in range(4):
    angle = math.pi*i/2
    line([(12+d*math.cos(angle), 12+d*math.sin(angle)) for d in (7, 11)])
ox += 28
circle(10, 10, 8)
line([(16, 16), (21, 21)], 2)
line([(7, 10), (13, 10)])
line([(10, 7), (10, 13)])
ox += 28
circle(12, 12, 5.5)
for i in range(8):
    angle = math.pi*i/4
    line([(12+d*math.cos(angle), 12+d*math.sin(angle)) for d in (8.3, 10.7)])
ox += 28
line([(6, 6), (18, 18)], 2)
line([(6, 18), (18, 6)], 2)

# Row 1 extra icons (6, 7) at y=42, and row 2 (8..12) at y=70
def line_at(oy, points, weight=1.65):
    path = [((ox+x)*S, (oy+y)*S) for x, y in points]
    draw.line(path, fill=255, width=round(weight*S), joint="curve")
    r = weight*S/2
    for x, y in (path[0], path[-1]):
        draw.ellipse((x-r, y-r, x+r, y+r), fill=255)

def circle_at(oy, x, y, r):
    draw.ellipse((round((ox+x-r)*S), round((oy+y-r)*S), round((ox+x+r)*S)-1, round((oy+y+r)*S)-1),
                 outline=255, width=round(1.7*S))

# 6: Compass (direction)
ox += 28
circle_at(42, 12, 12, 9)
line_at(42, [(12, 6), (15, 12), (12, 18), (9, 12), (12, 6)], 1.5)

# 7: Leaf / Sprout (biome)
ox += 28
line_at(42, [(6, 18), (18, 6)], 1.6)
line_at(42, [(8, 16), (8, 9), (15, 6), (18, 6), (15, 13), (8, 16)], 1.55)

# 8: Clock (clock)
ox = 2
circle_at(70, 12, 12, 9)
line_at(70, [(12, 7), (12, 12), (16, 14)], 1.7)

# 9: Speedometer (speed)
ox += 28
draw.arc((round((ox+3)*S), round((70+4)*S), round((ox+21)*S)-1, round((70+22)*S)-1),
         start=150, end=30, fill=255, width=round(1.7*S))
line_at(70, [(12, 15), (17, 9)], 1.8)
circle_at(70, 12, 15, 1.5)

# 10: Signal bars (ping)
ox += 28
line_at(70, [(6, 18), (6, 14)], 2.1)
line_at(70, [(12, 18), (12, 10)], 2.1)
line_at(70, [(18, 18), (18, 6)], 2.1)

# 11: Lightning bolt (toggle_sprint)
ox += 28
line_at(70, [(13, 4), (7, 13), (12, 13), (11, 20), (17, 11), (12, 11), (13, 4)], 1.6)

# 12: Clean search magnifying glass
ox += 28
circle_at(70, 10.5, 10.5, 6.5)
line_at(70, [(15.5, 15.5), (20, 20)], 1.9)

# Health, armor and food.
ox += 28
line_at(70, [(12, 20), (3, 11), (3, 7), (6, 4), (9, 4), (12, 7),
             (15, 4), (18, 4), (21, 7), (21, 11), (12, 20)], 1.9)
ox += 28
line_at(70, [(12, 3), (20, 6), (19, 15), (12, 21), (5, 15), (4, 6), (12, 3)], 1.9)
line_at(70, [(12, 7), (12, 16)])
ox += 28
circle_at(70, 15, 9, 6.5)
line_at(70, [(10, 14), (4, 20), (3, 17)])
line_at(70, [(4, 20), (7, 21)])

# Calendar, keyboard, sprint and tool.
ox = 2
draw.rounded_rectangle(box(ox+3, 103, 18, 15), 3*S, outline=255, width=2*S)
line_at(98, [(4, 10), (20, 10)])
for x in (8, 16):
    line_at(98, [(x, 3), (x, 7)])
ox += 28
draw.rounded_rectangle(box(ox+2, 103, 20, 14), 2*S, outline=255, width=2*S)
for x in (6, 10, 14, 18):
    line_at(98, [(x, 10), (x, 10.5)], 2)
line_at(98, [(8, 14), (16, 14)])
ox += 28
for x in (4, 12):
    line_at(98, [(x, 5), (x+7, 12), (x, 19)], 2.2)
ox += 28
line_at(98, [(4, 20), (17, 7)], 2.3)
line_at(98, [(7, 4), (13, 4), (20, 11), (20, 17)], 2)

# Settings sliders, back arrow and launcher mark.
ox += 28
for y, x in [(7, 8), (16, 16)]:
    line_at(98, [(2, y), (x-3, y)], 2)
    line_at(98, [(x+3, y), (22, y)], 2)
    circle_at(98, x, y, 3)
ox += 28
line_at(98, [(15, 5), (8, 12), (15, 19)], 2)
ox += 28
mark = Image.open("src/main/resources/assets/wisc-client/icon.png").getchannel("A")
mask.paste(mark.resize((24*S, 24*S), Image.Resampling.LANCZOS), (ox*S, 98*S))
ox += 28
line_at(98, [(9, 5), (16, 12), (9, 19)], 2)

# HUD additions: held item, armor wear and memory use.
ox = 2
draw.rounded_rectangle(box(ox+5, 131, 14, 13), 2*S, outline=255, width=round(1.7*S))
line_at(126, [(5, 8), (12, 4), (19, 8), (12, 12), (5, 8)], 1.6)
line_at(126, [(12, 12), (12, 20)], 1.5)
ox += 28
line_at(126, [(12, 3), (20, 7), (19, 15), (12, 21), (5, 15), (4, 7), (12, 3)], 1.8)
line_at(126, [(8, 12), (11, 15), (16, 9)], 1.8)
ox += 28
draw.rounded_rectangle(box(ox+4, 130, 16, 13), 2*S, outline=255, width=round(1.7*S))
for x in (8, 12, 16):
    line_at(126, [(x, 4), (x, 8)], 1.3)
    line_at(126, [(x, 17), (x, 21)], 1.3)
line_at(126, [(8, 13), (11, 10), (14, 14), (17, 11)], 1.5)

# Grid and sort controls.
ox += 28
for x in (3, 13):
    for y in (3, 13):
        draw.rounded_rectangle(box(ox+x, 126+y, 7, 7), 2*S, outline=255, width=round(1.7*S))
ox += 28
line_at(126, [(3, 6), (21, 6)], 2)
line_at(126, [(3, 12), (16, 12)], 2)
line_at(126, [(3, 18), (11, 18)], 2)

# Broad cool highlights and fine, fixed grain on top of Minecraft's background blur.
rng = random.Random(42)
reflection = Image.new("L", (216*4, 60*4))
pixels = reflection.load()
for y in range(reflection.height):
    for x in range(reflection.width):
        u, v = x / reflection.width, y / reflection.height
        edge = min(1, u*16, (1-u)*16, v*14, (1-v)*14)
        light = 0.5 * math.exp(-3*u - 4*v) + 0.23 * math.exp(-5*(1-u) - 4*(1-v))
        pixels[x, y] = round(255 * edge * (light + rng.random()*0.12))

texture = Image.new("RGBA", (896, 1680), "white")
alpha = mask.resize(texture.size, Image.Resampling.LANCZOS)
alpha.paste(reflection, (2*4, 160*4))
texture.putalpha(alpha)
target = Path("src/main/resources/assets/wisc-client/textures/ui/glass.png")
target.parent.mkdir(parents=True, exist_ok=True)
texture.save(target, optimize=True)
