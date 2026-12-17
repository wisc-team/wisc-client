"""Rebuild the Wisc UI texture with Pillow and Outfit[wght].ttf (SIL OFL 1.1).

Run from the client root with the path to the variable font as the argument.
Coordinates here and in GlassCanvas are logical units at 4 texels per unit.
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

S = 12
mask = Image.new("L", (224 * S, 224 * S))
draw = ImageDraw.Draw(mask)


def box(x, y, w, h):
    return (x*S, y*S, (x+w)*S-1, (y+h)*S-1)


def label(x, y, w, h, value, size, weight, centered=False):
    font = ImageFont.truetype(sys.argv[1], int(size*S))
    font.set_variation_by_axes([weight])
    assert font.getlength(value) <= w*S, value
    # Align capitals to the same optical center, including labels with descenders.
    middle = sum(font.getbbox("H", anchor="ls")[1::2]) / 2
    draw.text(((x + (w/2 if centered else 0))*S, (y+h/2)*S-middle),
              value, font=font, fill=255, anchor="ms" if centered else "ls")


# Panel, hairline, circular thumb, and switch track.
draw.rounded_rectangle(box(2, 2, 36, 36), 16*S, fill=255)
draw.rounded_rectangle(box(42, 2, 36, 36), 16*S, outline=255, width=S)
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

label(2, 70, 94, 24, "Wisc Client", 16, 620)
label(99, 70, 120, 24, "Could not save", 10, 520)
for i, name in enumerate(["Wisc HUD", "FPS counter", "Coordinates", "Zoom", "Fullbright"]):
    label(2, 96+i*20, 96, 18, name, 12, 480)
label(102, 96, 110, 18, "HUD off", 9, 480)
label(102, 116, 110, 18, "Right Shift", 9, 480)
label(102, 136, 110, 18, "Hold", 9, 480)
for i in range(95):
    label(102+i%12*10, 154+i//12*8, 10, 8, chr(i+32), 7, 540, True)

texture = Image.new("RGBA", (896, 896), "white")
texture.putalpha(mask.resize(texture.size, Image.Resampling.LANCZOS))
target = Path("src/main/resources/assets/wisc-client/textures/ui/glass.png")
target.parent.mkdir(parents=True, exist_ok=True)
texture.save(target, optimize=True)
