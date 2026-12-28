"""Draw Wisc Client's native 32x32 module icons (320x288 RGBA, 10x9 grid).

Every sprite is rendered at full native 32x32 resolution (no downsampling/pixel-doubling)
with a unified top-left light source, 4-stop material ramps, crisp bevel depth, and a
cohesive 1px dark outer stroke.

Run from the wisc-client root:
    python tools/draw_mods.py
"""
from pathlib import Path
from math import cos, sin, pi
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path('src/main/resources/assets/wisc-client')
ids = Path('src/main/java/com/wisc/client/ui/ModArt.java').read_text(encoding='utf-8').split('"""')[1].split()

# --- Unified Wisc material ramps (hi, base, shade, deep) ---
INK = '#14182b'
DARK = '#252a45'
DARKER = '#1a1e33'
SLATE = '#3d456b'
WHITE = '#fffbe8'
PURE_WHITE = '#ffffff'
ICE = '#cbfaff'

RED = '#ff5269'
GOLD = '#ffbe3d'
SKY = '#45b8ff'
MINT = '#4ce8b0'
LIME = '#7de64c'
PURPLE = '#a67dff'
PINK = '#ff8cc9'
ORANGE = '#ff8c38'
WOOD = '#9c6239'

RAMPS = {
    RED:    ('#ff99a8', RED,    '#c92a4c', '#7a1731'),
    GOLD:   ('#fff09e', GOLD,   '#d97b1e', '#8c3f14'),
    SKY:    ('#b3ecff', SKY,    '#2668cc', '#193b80'),
    MINT:   ('#b5ffe2', MINT,   '#169c84', '#0f5e59'),
    LIME:   ('#d2ff99', LIME,   '#3ea336', '#215e24'),
    PURPLE: ('#e0ccff', PURPLE, '#6d41c9', '#3f227d'),
    PINK:   ('#ffd1eb', PINK,   '#cf4893', '#7d2459'),
    ORANGE: ('#ffd08f', ORANGE, '#cc521b', '#7d2b12'),
    ICE:    ('#ffffff', ICE,    '#789bc9', '#46618c'),
    WHITE:  ('#ffffff', WHITE,  '#c7d0e6', '#7b89ad'),
    SLATE:  ('#6773a3', SLATE,  '#282f4f', '#191d33'),
    DARK:   ('#3c436b', DARK,   '#1c2036', '#121526'),
    WOOD:   ('#d19660', WOOD,   '#6e4021', '#422411'),
}


def rgb(h):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


def lerp(c1, c2, t):
    r1, g1, b1 = rgb(c1)
    r2, g2, b2 = rgb(c2)
    t = max(0.0, min(1.0, t))
    return (int(r1 + (r2 - r1) * t), int(g1 + (g2 - g1) * t), int(b1 + (b2 - b1) * t), 255)


def mask_from(draw_fn, size=(32, 32)):
    m = Image.new('L', size, 0)
    md = ImageDraw.Draw(m)
    draw_fn(md)
    return m


def fill_grad(canvas, mask, c_top, c_bot, offset=(0, 0)):
    """Fill a masked shape with a smooth vertical gradient at native 32x32 resolution."""
    bbox = mask.getbbox()
    if not bbox:
        return
    x0, y0, x1, y1 = bbox
    h = max(1, y1 - y0 - 1)
    grad = Image.new('RGBA', canvas.size, (0, 0, 0, 0))
    gp = grad.load()
    for y in range(y0, y1):
        col = lerp(c_top, c_bot, (y - y0) / h)
        for x in range(x0, x1):
            gp[x, y] = col
    if offset != (0, 0):
        shifted = Image.new('L', canvas.size, 0)
        shifted.paste(mask, offset)
        mask = shifted
    canvas.paste(grad, (0, 0), mask)


def fill_diag(canvas, mask, c_tl, c_br):
    """Fill a masked shape with a top-left -> bottom-right directional gradient."""
    bbox = mask.getbbox()
    if not bbox:
        return
    x0, y0, x1, y1 = bbox
    span = max(1, (x1 - x0) + (y1 - y0) - 2)
    grad = Image.new('RGBA', canvas.size, (0, 0, 0, 0))
    gp = grad.load()
    for y in range(y0, y1):
        for x in range(x0, x1):
            t = ((x - x0) + (y - y0)) / span
            gp[x, y] = lerp(c_tl, c_br, t)
    canvas.paste(grad, (0, 0), mask)


def inner_bevel(canvas, mask, c_hi, c_lo=None):
    """Add crisp 1px top-left specular rim (and optional bottom-right shade) inside a shape."""
    src = mask.load()
    dst = canvas.load()
    w, h = canvas.size
    hi_rgba = (*rgb(c_hi), 255)
    lo_rgba = (*rgb(c_lo), 255) if c_lo else None
    for y in range(h):
        for x in range(w):
            if src[x, y] == 0:
                continue
            top_empty = (y == 0 or src[x, y - 1] == 0)
            left_empty = (x == 0 or src[x - 1, y] == 0)
            bot_empty = (y == h - 1 or src[x, y + 1] == 0)
            right_empty = (x == w - 1 or src[x + 1, y] == 0)
            if top_empty or (left_empty and not bot_empty):
                dst[x, y] = hi_rgba
            elif lo_rgba and (bot_empty or right_empty):
                dst[x, y] = lo_rgba


def box(x, y, r, b, c):
    d.rectangle((x, y, r, b), c)


def line(c, *pts, w=2):
    d.line(pts, c, w, joint='curve')


def disc(x, y, r, c):
    d.ellipse((x - r, y - r, x + r, y + r), c)


def spark(x, y, c=WHITE, s=2):
    box(x - s, y, x + s, y, c)
    box(x, y - s, x, y + s, c)
    if s >= 2:
        d.point((x, y), PURE_WHITE)


def star4(x, y, r, c):
    hi, mid, sh, _ = RAMPS[c]
    w = max(2, r // 3)
    d.polygon([
        (x, y - r), (x + w, y - w), (x + r, y), (x + w, y + w),
        (x, y + r), (x - w, y + w), (x - r, y), (x - w, y - w),
    ], mid)
    d.polygon([(x, y - r), (x + w, y - w), (x, y), (x - w, y - w)], hi)
    d.polygon([(x, y), (x + w, y + w), (x, y + r), (x - w, y + w)], sh)
    spark(x, y, PURE_WHITE, max(1, r // 3))


def plate(img, x, y, r, b, c, radius=3, depth=3):
    hi, mid, sh, dp = RAMPS[c]
    m_all = mask_from(lambda md: md.rounded_rectangle((x, y, r, b), radius, 255))
    m_top = mask_from(lambda md: md.rounded_rectangle((x, y, r, b - depth), radius, 255))
    fill_grad(img, m_all, sh, dp)
    fill_grad(img, m_top, hi, mid)
    inner_bevel(img, m_top, PURE_WHITE if c in (ICE, WHITE) else hi)
    d.line([(x + radius, y + 1), (r - radius, y + 1)], hi, 1)


def monitor(img, c):
    """Consistent sleek monitor chassis for FPS/FPS Limit/Dynamic FPS/TPS."""
    plate(img, 2, 4, 29, 23, c, radius=3, depth=3)
    # Recessed dark bezel & screen glass
    box(5, 7, 26, 18, INK)
    box(6, 8, 25, 17, DARKER)
    # Subtle diagonal glass reflection
    d.polygon([(6, 8), (15, 8), (8, 15), (6, 15)], '#242a48')
    # Stand neck & wide base
    box(13, 23, 18, 25, RAMPS[ICE][2])
    box(13, 23, 16, 25, ICE)
    plate(img, 8, 25, 23, 28, ICE, radius=1, depth=1)
    # Tiny status LED
    d.point((24, 20), RAMPS[c][0])


def dial(img, c, face=DARK):
    """Consistent crisp analog dial/clock/compass bezel."""
    hi, mid, sh, dp = RAMPS[c]
    m_sh = mask_from(lambda md: md.ellipse((3, 5, 28, 29), fill=255))
    m_rim = mask_from(lambda md: md.ellipse((3, 3, 28, 27), fill=255))
    fill_grad(img, m_sh, sh, dp)
    fill_diag(img, m_rim, hi, sh)
    # Crisp dark recess & slightly domed face
    disc(15, 15, 9, INK)
    m_face = mask_from(lambda md: md.ellipse((7, 7, 24, 24), fill=255))
    fill_grad(img, m_face, RAMPS[face][1], RAMPS[face][3])
    # Top glass arc sheen
    d.arc((8, 8, 23, 23), 205, 315, fill='#3b436e', width=1)
    # 4 cardinal tick dots
    for tx, ty in [(15, 8), (15, 22), (8, 15), (22, 15)]:
        d.point((tx, ty), hi)
    # Rim specular crescent
    d.arc((4, 4, 27, 26), 205, 275, fill=PURE_WHITE if c == ICE else hi, width=1)


def cube(img, c, top_override=None, dirt_mode=False):
    """Consistent isometric Minecraft block with smooth directional lighting & ridge depth."""
    hi, mid, sh, dp = RAMPS[c]
    top_pts = [(4, 9), (16, 3), (28, 9), (16, 15)]
    left_pts = [(4, 9), (16, 15), (16, 28), (4, 22)]
    right_pts = [(16, 15), (28, 9), (28, 22), (16, 28)]

    m_top = mask_from(lambda md: md.polygon(top_pts, fill=255))
    m_left = mask_from(lambda md: md.polygon(left_pts, fill=255))
    m_right = mask_from(lambda md: md.polygon(right_pts, fill=255))

    if dirt_mode:
        # Authentic Minecraft grass-over-dirt block!
        fill_grad(img, m_left, '#b87645', '#7a4a28')
        fill_grad(img, m_right, '#87512e', '#522f18')
        fill_diag(img, m_top, RAMPS[LIME][0], RAMPS[LIME][2])
        # Subtle dirt pebble texture dots
        for px_, py_, col in [(7, 19, '#754524'), (11, 22, '#663a1d'), (9, 24, '#8f5932'),
                              (19, 21, '#472814'), (23, 18, '#6e4022'), (21, 24, '#3d2211')]:
            box(px_, py_, px_ + 1, py_ + 1, col)
        # Irregular hanging grass edge on left & right faces
        l_grass = [(4, 9), (16, 15), (16, 18), (14, 17), (12, 19), (10, 16), (8, 17), (6, 14), (4, 13)]
        r_grass = [(16, 15), (28, 9), (28, 13), (25, 14), (23, 17), (20, 16), (18, 18), (16, 18)]
        d.polygon(l_grass, LIME)
        d.polygon(r_grass, RAMPS[LIME][2])
        line(RAMPS[LIME][0], (5, 9), (16, 14), (27, 9), w=1)
        line('#265e23', (4, 13), (6, 14), (8, 17), (10, 16), (12, 19), (14, 17), (16, 18), w=1)
    else:
        fill_diag(img, m_top, top_override[0] if top_override else PURE_WHITE,
                  top_override[1] if top_override else hi)
        fill_grad(img, m_left, mid, sh)
        fill_grad(img, m_right, sh, dp)
        line(PURE_WHITE if c == ICE else hi, (5, 9), (16, 14), (27, 9), w=1)
    # Center vertical crease depth
    line(INK, (16, 15), (16, 28), w=1)
    line(hi if not dirt_mode else '#d2ff99', (15, 16), (15, 26), w=1)
    line(INK, (4, 9), (16, 15), (28, 9), w=1)


def heart(img, c):
    hi, mid, sh, dp = RAMPS[c]
    pts = [(4, 9), (8, 5), (12, 5), (16, 9), (20, 5), (24, 5), (28, 9), (28, 15), (16, 27), (4, 15)]
    m_all = mask_from(lambda md: md.polygon([(x, y + 1) for x, y in pts], fill=255))
    m_top = mask_from(lambda md: md.polygon(pts, fill=255))
    fill_grad(img, m_all, sh, dp)
    fill_diag(img, m_top, mid, sh)
    # Soft lobe highlight left & right
    disc(10, 9, 4, hi)
    disc(9, 9, 2, PURE_WHITE)
    disc(21, 9, 3, mid)
    d.point((22, 8), hi)
    # Crisp bottom-right inner bevel
    line(dp, (27, 14), (16, 25), w=1)
    line(hi, (7, 12), (6, 9), (9, 6), (12, 6), w=1)


def shield(img, c, rim=ICE):
    hi, mid, sh, dp = RAMPS[c]
    rhi, rmid, rsh, rdp = RAMPS[rim]
    outer = [(4, 6), (16, 2), (27, 6), (26, 18), (16, 28), (5, 18)]
    inner = [(7, 8), (16, 5), (24, 8), (23, 17), (16, 24), (8, 17)]
    m_out = mask_from(lambda md: md.polygon(outer, fill=255))
    m_in = mask_from(lambda md: md.polygon(inner, fill=255))
    m_left = mask_from(lambda md: md.polygon([(7, 8), (16, 5), (16, 24), (8, 17)], fill=255))
    fill_diag(img, m_out, rhi, rsh)
    fill_grad(img, m_in, sh, dp)
    fill_grad(img, m_left, hi, mid)
    # Crisp metallic center ridge highlight
    line(PURE_WHITE if rim == ICE else rhi, (15, 6), (15, 22), w=1)
    line(hi, (8, 9), (15, 6), w=1)


def blade(img, c, flip=False):
    hi, mid, sh, dp = RAMPS[c]
    ghi, gmid, gsh, gdp = RAMPS[GOLD]

    def tx(x, y):
        return (31 - x, y) if flip else (x, y)

    # Pommel & grip
    line(gdp, tx(5, 26), tx(12, 19), w=5)
    line(WOOD, tx(5, 25), tx(11, 19), w=3)
    disc(*tx(5, 25), 2, gmid)
    d.point(tx(4, 24), ghi)
    # Crossguard
    line(gsh, tx(7, 14), tx(17, 24), w=5)
    line(gmid, tx(7, 13), tx(17, 23), w=3)
    line(ghi, tx(8, 12), tx(12, 16), w=1)
    disc(*tx(12, 18), 2, ICE)
    # Sculpted double-bevel blade
    pts_all = [tx(12, 16), tx(22, 5), tx(27, 4), tx(26, 9), tx(16, 20)]
    pts_lit = [tx(12, 16), tx(22, 5), tx(27, 4), tx(14, 18)]
    d.polygon(pts_all, sh)
    d.polygon(pts_lit, mid)
    line(hi, tx(13, 15), tx(23, 5), tx(26, 4), w=1)
    line(PURE_WHITE, tx(22, 5), tx(27, 4), w=1)


def lens(img, c):
    hi, mid, sh, dp = RAMPS[c]
    ghi, gmid, gsh, gdp = RAMPS[GOLD]
    # Handle with gold bevel & silver ferrule
    line(INK, (18, 18), (27, 27), w=7)
    line(gsh, (19, 20), (27, 28), w=4)
    line(gmid, (18, 18), (26, 26), w=3)
    line(ghi, (19, 18), (25, 24), w=1)
    box(17, 17, 20, 20, ICE)
    # Outer metallic ring
    m_sh = mask_from(lambda md: md.ellipse((2, 3, 22, 23), fill=255))
    m_rim = mask_from(lambda md: md.ellipse((2, 2, 22, 21), fill=255))
    fill_grad(img, m_sh, sh, dp)
    fill_diag(img, m_rim, hi, sh)
    disc(12, 12, 7, INK)
    m_glass = mask_from(lambda md: md.ellipse((6, 6, 18, 18), fill=255))
    fill_diag(img, m_glass, RAMPS[SKY][0], RAMPS[SKY][2])
    # Glossy crescent highlight
    d.arc((7, 7, 17, 17), 195, 265, fill=PURE_WHITE, width=2)
    d.point((15, 14), ICE)


def drumstick(img, c, glazed=False):
    hi, mid, sh, dp = RAMPS[c]
    # Clean curved ivory bone
    line(RAMPS[WHITE][3], (5, 26), (15, 16), w=5)
    line(WHITE, (5, 25), (14, 16), w=3)
    disc(5, 24, 3, WHITE)
    disc(7, 27, 2, WHITE)
    d.point((3, 23), PURE_WHITE)
    # Plump drumstick meat body
    m_meat = mask_from(lambda md: (md.ellipse((9, 6, 26, 23), fill=255), md.ellipse((13, 2, 28, 18), fill=255)))
    fill_diag(img, m_meat, hi, sh)
    # Crisp bottom shade lip
    d.arc((10, 8, 25, 22), 15, 125, fill=dp, width=2)
    # Savoury glaze shine & sear speckles
    d.arc((11, 5, 25, 18), 190, 275, fill=PURE_WHITE if glazed else hi, width=2)
    box(17, 14, 18, 15, sh)
    box(21, 10, 22, 11, sh)
    if glazed:
        star4(25, 21, 4, GOLD)
        spark(7, 7, WHITE, 2)


def bubble(img, c):
    hi, mid, sh, dp = RAMPS[c]
    plate(img, 3, 4, 28, 22, c, radius=4, depth=3)
    d.polygon([(8, 20), (8, 28), (16, 20)], sh)
    d.polygon([(8, 18), (8, 26), (16, 18)], mid)
    line(hi, (7, 5), (24, 5), w=1)
    for x in (8, 14, 20):
        box(x, 11, x + 2, 13, INK)
        d.point((x, 11), SLATE)


def inv_grid(img, active_color, alert=False):
    """Recessed 3x3 Minecraft-style inventory grid (distinct from calendars!)."""
    plate(img, 2, 4, 29, 27, SLATE, radius=3, depth=2)
    box(4, 6, 27, 23, INK)
    for r in range(3):
        for col in range(3):
            # Even pitch keeps all nine slots separated at half resolution.
            sx, sy = 5 + col * 8, 7 + r * 6
            c = active_color if r == col == 1 else SLATE
            box(sx, sy, sx + 5, sy + 3, c)
            box(sx, sy, sx + 5, sy + 1, RAMPS[c][0])
    if alert:
        alert_badge()


def alert_badge():
    disc(23, 8, 6, INK)
    disc(23, 8, 5, RED)
    box(22, 4, 24, 8, PURE_WHITE)
    box(22, 10, 24, 11, PURE_WHITE)


def paint(k, img):
    # --- Brand / HUD logo ---
    if k == 'hud':
        alpha = Image.open(ROOT / 'icon.png').getchannel('A').resize((28, 28))
        mask = alpha.point(lambda p: 255 if p > 120 else 0)
        shifted = Image.new('L', (32, 32), 0)
        shifted.paste(mask, (2, 2))
        fill_grad(img, shifted, PURE_WHITE, '#d9e3f5')
        return img

    # --- Monitors & FPS ---
    if k == 'fps_display':
        monitor(img, MINT)
        for i, (h, c) in enumerate([(4, RAMPS[MINT][2]), (6, MINT), (9, LIME), (7, MINT)]):
            box(7 + 5 * i, 17 - h, 10 + 5 * i, 17, c)
            line(PURE_WHITE, (7 + 5 * i, 17 - h), (10 + 5 * i, 17 - h), w=1)
        return img

    if k == 'fps_limit':
        monitor(img, RED)
        for i, h in enumerate([3, 6, 7, 5]):
            box(7 + 5 * i, 17 - h, 10 + 5 * i, 17, SLATE)
        # Bold cap ceiling line
        line(RED, (6, 10), (25, 10), w=2)
        line(RAMPS[RED][0], (6, 9), (25, 9), w=1)
        # Tiny lock pip
        box(22, 12, 24, 14, GOLD)
        return img

    if k == 'dynamic_fps':
        monitor(img, PURPLE)
        for i, h in enumerate([3, 5, 7, 5]):
            box(7 + 5 * i, 17 - h, 10 + 5 * i, 17, PURPLE)
            d.point((7 + 5 * i, 17 - h), RAMPS[PURPLE][0])
        # Crisp golden sleep moon badge
        disc(23, 8, 6, INK)
        disc(23, 8, 5, GOLD)
        disc(25, 6, 4, INK)
        d.point((19, 6), RAMPS[GOLD][0])
        spark(18, 4, WHITE, 1)
        return img

    if k == 'tps':
        monitor(img, SKY)
        line(RAMPS[SKY][2], (6, 14), (10, 14), (13, 9), (16, 17), (19, 11), (22, 14), (25, 14), w=2)
        line(MINT, (6, 13), (10, 13), (13, 8), (16, 16), (19, 10), (22, 13), (25, 13), w=2)
        disc(13, 8, 1, PURE_WHITE)
        return img

    # --- Cubes & world ---
    if k == 'world':
        cube(img, WOOD, dirt_mode=True)
        return img

    if k == 'coordinates':
        cube(img, MINT)
        # Crisp 3D red location pin casting subtle shadow
        d.ellipse((12, 15, 20, 18), RAMPS[MINT][3])
        d.polygon([(11, 9), (16, 17), (21, 9)], RAMPS[RED][2])
        disc(16, 7, 5, RED)
        disc(16, 7, 2, PURE_WHITE)
        d.point((13, 4), RAMPS[RED][0])
        return img

    if k == 'target_block':
        cube(img, RED)
        # Crisp centered targeting reticle
        disc(16, 16, 5, INK)
        disc(16, 16, 4, PURE_WHITE)
        disc(16, 16, 2, RED)
        box(15, 8, 16, 12, PURE_WHITE)
        box(15, 20, 16, 24, PURE_WHITE)
        box(8, 15, 12, 16, PURE_WHITE)
        box(20, 15, 24, 16, PURE_WHITE)
        return img

    if k == 'waila':
        cube(img, PURPLE)
        disc(22, 21, 7, INK)
        disc(22, 21, 6, RAMPS[SKY][2])
        box(21, 16, 23, 18, PURE_WHITE)
        box(21, 20, 23, 25, PURE_WHITE)
        return img

    if k == 'block_break':
        cube(img, ICE)
        # Crisp Minecraft-style fracture cracks
        line(INK, (10, 6), (15, 10), (11, 14), (16, 18), (10, 24), w=2)
        line(INK, (16, 18), (21, 19), (25, 22), w=2)
        line(INK, (11, 14), (6, 17), w=1)
        line(PURE_WHITE, (17, 17), (22, 18), w=1)
        # Tiny flying stone chips
        box(25, 4, 26, 5, ICE)
        box(28, 7, 29, 8, SLATE)
        return img

    if k == 'held_item':
        # Glowing isometric golden block cradled above a sculpted open hand
        mini_top = [(8, 8), (16, 4), (24, 8), (16, 12)]
        mini_left = [(8, 8), (16, 12), (16, 20), (8, 16)]
        mini_right = [(16, 12), (24, 8), (24, 16), (16, 20)]
        fill_diag(img, mask_from(lambda md: md.polygon(mini_top, fill=255)), PURE_WHITE, RAMPS[GOLD][0])
        fill_grad(img, mask_from(lambda md: md.polygon(mini_left, fill=255)), GOLD, RAMPS[GOLD][2])
        fill_grad(img, mask_from(lambda md: md.polygon(mini_right, fill=255)), RAMPS[GOLD][2], RAMPS[GOLD][3])
        line(INK, (16, 12), (16, 20), w=1)
        line(PURE_WHITE, (9, 8), (16, 11), (23, 8), w=1)
        spark(25, 5, GOLD, 2)
        # Sculpted palm & cupped fingers below
        plate(img, 5, 22, 26, 28, ICE, radius=3, depth=2)
        box(5, 19, 10, 24, ICE)
        box(21, 19, 26, 24, RAMPS[ICE][2])
        line(PURE_WHITE, (6, 19), (9, 19), w=1)
        box(10, 22, 21, 24, RAMPS[ICE][2])
        return img

    if k == 'item_counter':
        cube(img, PINK)
        disc(22, 21, 7, INK)
        fill_grad(img, mask_from(lambda md: md.ellipse((16, 15, 28, 27), fill=255)), RAMPS[GOLD][0], GOLD)
        box(21, 17, 23, 25, INK)
        box(18, 20, 26, 22, INK)
        return img

    # --- Clocks, dials, compasses ---
    if k == 'clock':
        # World time: a sky dial, with the sun above the horizon and moon below.
        dial(img, GOLD)
        d.pieslice((6, 6, 25, 25), 180, 360, SKY)
        disc(15, 12, 4, GOLD)
        disc(15, 12, 2, RAMPS[GOLD][0])
        box(6, 15, 25, 16, ICE)
        disc(15, 20, 3, ICE)
        disc(17, 19, 2, DARKER)
        return img

    if k == 'local_clock':
        dial(img, ICE)
        box(14, 8, 16, 16, PURE_WHITE)
        line(PURE_WHITE, (15, 15), (21, 19), w=3)
        disc(15, 15, 2, GOLD)
        d.point((14, 14), PURE_WHITE)
        return img

    if k == 'speed':
        # True speedometer gauge arc with green -> gold -> red zones
        dial(img, MINT)
        d.arc((7, 7, 23, 23), 140, 245, fill=MINT, width=2)
        d.arc((7, 7, 23, 23), 245, 320, fill=GOLD, width=2)
        d.arc((7, 7, 23, 23), 320, 40, fill=RED, width=2)
        # Fast red needle pointing right/up
        line(RED, (15, 16), (22, 9), w=2)
        disc(15, 16, 2, PURE_WHITE)
        d.point((15, 16), RED)
        return img

    if k == 'direction':
        dial(img, ICE)
        d.polygon([(8, 23), (12, 12), (19, 19)], ICE)
        d.polygon([(23, 8), (12, 12), (19, 19)], RED)
        line(RAMPS[RED][0], (12, 12), (22, 8), w=1)
        disc(15, 15, 2, INK)
        box(15, 15, 16, 16, GOLD)
        return img

    if k == 'rotation':
        dial(img, SKY)
        # Curved yaw/rotation arc + mint arrow head (distinct from compass direction!)
        d.arc((8, 8, 22, 22), 200, 70, fill=MINT, width=2)
        d.polygon([(19, 19), (24, 17), (22, 23)], MINT)
        disc(15, 15, 2, PURE_WHITE)
        return img

    if k == 'playtime':
        dial(img, PURPLE)
        d.polygon([(12, 9), (12, 21), (22, 15)], RAMPS[MINT][2])
        d.polygon([(12, 8), (12, 20), (22, 14)], PURE_WHITE)
        return img

    if k == 'afk_timer':
        dial(img, PINK)
        box(11, 10, 13, 20, PURE_WHITE)
        box(17, 10, 19, 20, PURE_WHITE)
        box(11, 19, 13, 20, RAMPS[PINK][0])
        box(17, 19, 19, 20, RAMPS[PINK][0])
        return img

    if k == 'stopwatch':
        box(12, 2, 18, 4, ICE)
        box(13, 4, 17, 6, RAMPS[ICE][2])
        d.polygon([(22, 5), (26, 2), (28, 4), (24, 7)], GOLD)
        dial(img, RED)
        line(PURE_WHITE, (15, 9), (15, 15), w=2)
        line(GOLD, (15, 15), (21, 11), w=2)
        disc(15, 15, 2, PURE_WHITE)
        return img

    # --- Health, hunger, shields ---
    if k == 'health':
        heart(img, RED)
        return img

    if k == 'low_health':
        heart(img, RED)
        box(14, 8, 17, 16, INK)
        box(14, 18, 17, 21, INK)
        box(15, 9, 16, 15, PURE_WHITE)
        box(15, 19, 16, 20, PURE_WHITE)
        return img

    if k == 'boss_bar':
        heart(img, PURPLE)
        crown = [(8, 10), (7, 3), (12, 6), (16, 2), (20, 6), (25, 3), (24, 10)]
        fill_grad(img, mask_from(lambda md: md.polygon(crown, fill=255)), RAMPS[GOLD][0], RAMPS[GOLD][2])
        d.point((16, 5), RED)
        d.point((11, 7), SKY)
        d.point((21, 7), SKY)
        return img

    if k == 'food':
        drumstick(img, GOLD, glazed=False)
        return img

    if k == 'saturation':
        drumstick(img, ORANGE, glazed=True)
        return img

    if k == 'armor':
        shield(img, SKY)
        return img

    if k == 'armor_wear':
        shield(img, MINT)
        # Clear green-to-empty armor durability bar across center
        box(8, 13, 23, 18, INK)
        box(9, 14, 18, 17, LIME)
        line(PURE_WHITE, (9, 14), (17, 14), w=1)
        box(19, 14, 22, 17, DARK)
        return img

    if k == 'off_hand':
        # Dual hotbar slots: recessed muted main slot + glowing gold off-hand slot holding shield!
        plate(img, 14, 6, 28, 22, SLATE, radius=2, depth=2)
        box(16, 8, 26, 18, DARKER)
        plate(img, 3, 9, 19, 27, GOLD, radius=3, depth=3)
        box(6, 12, 16, 22, INK)
        # Proud mini diamond shield emblem inside off-hand slot
        d.polygon([(7, 13), (11, 12), (15, 13), (15, 18), (11, 21), (7, 18)], SKY)
        d.polygon([(7, 13), (11, 12), (11, 21), (7, 18)], RAMPS[SKY][0])
        line(PURE_WHITE, (8, 13), (11, 12), w=1)
        return img

    if k == 'gear_warning':
        shield(img, RED)
        box(14, 8, 17, 16, INK)
        box(14, 18, 17, 21, INK)
        box(15, 9, 16, 15, PURE_WHITE)
        box(15, 19, 16, 20, PURE_WHITE)
        return img

    if k == 'steady_view':
        # Stabilized gyroscope horizon frame (distinct from armor_wear!)
        plate(img, 3, 6, 28, 25, PURPLE, radius=4, depth=3)
        box(6, 9, 25, 20, INK)
        box(7, 10, 24, 19, DARKER)
        line(MINT, (7, 14), (11, 14), w=2)
        line(MINT, (20, 14), (24, 14), w=2)
        disc(15, 14, 4, SKY)
        disc(15, 14, 2, PURE_WHITE)
        return img

    # --- Armor slots (classic blocky MC silhouettes shaded with the same native 32x32 engine) ---
    if k == 'helmet':
        hi, mid, sh, dp = RAMPS[MINT]
        # Clean symmetric Minecraft helmet silhouette with 1px native 32x32 chamfers
        outer = [
            (7, 5), (24, 5), (25, 6), (26, 7), (27, 9), (27, 24),
            (22, 24), (21, 23), (21, 16), (20, 15), (11, 15), (10, 16),
            (10, 23), (9, 24), (4, 24), (4, 9), (5, 7), (6, 6),
        ]
        m_helm = mask_from(lambda md: md.polygon(outer, fill=255))
        fill_diag(img, m_helm, hi, sh)
        inner_bevel(img, m_helm, hi, dp)
        # Subtle recessed inner face rim (clean 1px shadow, no blocky bars)
        line(dp, (10, 16), (11, 15), (20, 15), (21, 16), w=1)
        # Crisp 1px brow crease & subtle specular highlight
        line(sh, (5, 13), (26, 13), w=1)
        line(PURE_WHITE, (8, 6), (16, 6), w=1)
        line(PURE_WHITE, (5, 9), (5, 12), w=1)
        # Clean bottom cheek bevels (matches plate depth across sheet)
        box(4, 23, 9, 24, dp)
        box(22, 23, 27, 24, dp)
        return img

    if k == 'chest':
        hi, mid, sh, dp = RAMPS[MINT]
        # Classic symmetric Minecraft chestplate with 1px chamfered shoulders & U-neckline
        outer = [
            (4, 5), (10, 5), (11, 6), (11, 9), (12, 10), (19, 10), (20, 9), (20, 6), (21, 5),
            (27, 5), (28, 6), (28, 15), (27, 16), (23, 16), (23, 25), (22, 26),
            (9, 26), (8, 25), (8, 16), (4, 16), (3, 15), (3, 6),
        ]
        m_chest = mask_from(lambda md: md.polygon(outer, fill=255))
        fill_diag(img, m_chest, hi, sh)
        inner_bevel(img, m_chest, hi, dp)
        # Subtle recessed 1px collar rim around the neckline
        line(dp, (11, 6), (11, 9), (12, 10), (19, 10), (20, 9), (20, 6), w=1)
        # Clean specular gleams matching neighboring icons
        line(PURE_WHITE, (5, 6), (9, 6), w=1)
        line(PURE_WHITE, (10, 13), (14, 13), w=1)
        # Subtle crisp waist hem & sleeve underside depth
        box(4, 15, 7, 16, dp)
        box(24, 15, 27, 16, dp)
        box(9, 25, 22, 26, dp)
        line(sh, (10, 17), (21, 17), w=1)
        return img

    if k == 'legs':
        hi, mid, sh, dp = RAMPS[MINT]
        # Classic symmetric Minecraft leggings with clean gap & smooth 32x32 bevel
        outer = [
            (7, 5), (24, 5), (25, 6), (25, 25), (24, 26), (19, 26), (18, 25),
            (18, 14), (17, 13), (14, 13), (13, 14), (13, 25), (12, 26),
            (7, 26), (6, 25), (6, 6),
        ]
        m_legs = mask_from(lambda md: md.polygon(outer, fill=255))
        fill_diag(img, m_legs, hi, sh)
        inner_bevel(img, m_legs, hi, dp)
        # Crisp subtle waist seam & sleek 1px-beveled silver clasp
        line(sh, (7, 9), (24, 9), w=1)
        box(14, 6, 17, 9, ICE)
        line(PURE_WHITE, (14, 6), (16, 6), w=1)
        box(15, 8, 16, 8, RAMPS[ICE][2])
        # Subtle specular top-left gleam & clean inner crouch shadow
        line(PURE_WHITE, (8, 6), (12, 6), w=1)
        line(dp, (14, 13), (17, 13), w=1)
        # Clean bottom cuff bevels
        box(7, 25, 12, 26, dp)
        box(19, 25, 24, 26, dp)
        return img

    if k == 'feet':
        hi, mid, sh, dp = RAMPS[MINT]
        # Classic symmetric Minecraft outward L-boots using the same smooth 32x32 engine
        left_pts = [(7, 8), (11, 8), (12, 9), (12, 25), (4, 25), (3, 24), (3, 19), (4, 18), (6, 18), (6, 9)]
        right_pts = [(20, 8), (24, 8), (25, 9), (25, 18), (27, 18), (28, 19), (28, 24), (27, 25), (19, 25), (19, 9)]
        for pts, bx, tx in [(left_pts, 6, 3), (right_pts, 19, 19)]:
            m_boot = mask_from(lambda md: md.polygon(pts, fill=255))
            fill_diag(img, m_boot, hi, sh)
            inner_bevel(img, m_boot, hi, dp)
            # Clean subtle top cuff opening line & crease
            box(bx + 1, 9, bx + 5, 9, dp)
            line(sh, (bx + 1, 12), (bx + 5, 12), w=1)
            # Crisp 1px specular toe & ankle gleams
            line(PURE_WHITE, (bx + 1, 13), (bx + 1, 16), w=1)
            if tx == 3:
                line(PURE_WHITE, (4, 19), (6, 19), w=1)
            else:
                line(PURE_WHITE, (24, 19), (26, 19), w=1)
            # Smooth flat dark sole matching paper_doll boots
            box(tx + 1, 24, tx + 8, 25, DARK)
            line(dp, (tx + 1, 23), (tx + 8, 23), w=1)
        return img

    if k == 'paper_doll':
        # Clean, crisp mini Minecraft player avatar (flat cohesive shading, no stripes)
        box(10, 3, 21, 12, WHITE)
        box(10, 3, 21, 6, WOOD)
        line(RAMPS[WOOD][0], (10, 3), (21, 3), w=1)
        box(12, 8, 13, 9, INK)
        box(18, 8, 19, 9, INK)
        box(10, 11, 21, 12, '#e3caa8')
        # Sleeves & torso
        box(5, 13, 9, 20, RAMPS[MINT][2])
        box(5, 13, 8, 19, MINT)
        box(22, 13, 26, 20, RAMPS[MINT][2])
        box(22, 13, 25, 19, MINT)
        box(10, 13, 21, 21, MINT)
        line(RAMPS[MINT][0], (10, 13), (21, 13), w=1)
        box(14, 13, 17, 14, RAMPS[MINT][3])  # neckline
        # Distinct jeans legs & dark boots
        box(10, 21, 15, 26, SKY)
        box(16, 21, 21, 26, RAMPS[SKY][2])
        box(10, 26, 15, 28, DARK)
        box(16, 26, 21, 28, DARK)
        return img

    # --- Combat & items ---
    if k == 'attack_indicator':
        # Clean subtle swing arc outside blade edge
        d.arc((3, 2, 23, 22), 185, 265, fill=RAMPS[MINT][0], width=2)
        blade(img, MINT)
        return img

    if k == 'durability':
        blade(img, SKY)
        # Classic dark-framed MC durability bar underneath
        box(3, 24, 28, 28, INK)
        box(4, 25, 21, 27, LIME)
        line(PURE_WHITE, (4, 25), (20, 25), w=1)
        box(22, 25, 27, 27, DARK)
        return img

    if k == 'arrow':
        # Crisp diagonal archery arrow: wood shaft, red fletching, steel arrowhead
        line(RAMPS[WOOD][3], (6, 26), (22, 10), w=4)
        line(RAMPS[WOOD][0], (6, 25), (21, 10), w=2)
        # Split crimson fletching feathers
        d.polygon([(3, 22), (9, 22), (9, 28), (5, 28)], RED)
        d.polygon([(3, 22), (6, 22), (6, 25), (3, 25)], RAMPS[RED][0])
        # Sharp beveled steel arrowhead
        d.polygon([(17, 6), (28, 3), (25, 14)], RAMPS[ICE][2])
        d.polygon([(17, 6), (28, 3), (21, 10)], PURE_WHITE)
        return img

    if k == 'combo':
        blade(img, RED)
        star4(7, 8, 4, GOLD)
        spark(24, 23, WHITE, 2)
        return img

    if k == 'pvp_stats':
        blade(img, RED, flip=True)
        blade(img, SKY, flip=False)
        spark(16, 15, PURE_WHITE, 2)
        return img

    if k == 'tnt_timer':
        plate(img, 4, 7, 27, 27, RED, radius=2, depth=3)
        # Subtle vertical dynamite bundle creases
        for cx in (9, 15, 21):
            line(RAMPS[RED][2], (cx, 8), (cx, 25), w=1)
        box(4, 11, 27, 22, PURE_WHITE)
        # Two-pixel stems survive both sampling phases at 16px.
        for x in (4, 22):
            box(x, 12, x + 5, 13, INK)
            box(x + 2, 14, x + 3, 21, INK)
        box(12, 12, 13, 21, INK)
        box(18, 12, 19, 21, INK)
        box(14, 14, 15, 15, INK)
        box(16, 16, 17, 17, INK)
        # Burning fuse & golden star spark
        line(INK, (15, 7), (18, 3), (23, 3), w=2)
        star4(24, 6, 4, GOLD)
        return img

    if k == 'totem_pops':
        # Sculpted golden Totem of Undying with emerald eyes & outstretched arms
        box(3, 12, 9, 18, RAMPS[GOLD][2])
        box(3, 11, 8, 16, GOLD)
        box(22, 12, 28, 18, RAMPS[GOLD][2])
        box(23, 11, 28, 16, GOLD)
        plate(img, 8, 5, 23, 26, GOLD, radius=2, depth=3)
        box(10, 10, 13, 12, MINT)
        box(18, 10, 21, 12, MINT)
        d.point((11, 10), PURE_WHITE)
        d.point((19, 10), PURE_WHITE)
        box(14, 13, 17, 17, RAMPS[GOLD][2])
        spark(15, 21, MINT, 2)
        return img

    if k == 'potion':
        # Round glass Minecraft potion flask with glowing violet elixir
        box(12, 2, 19, 6, WOOD)
        box(12, 2, 18, 3, RAMPS[WOOD][0])
        box(10, 6, 21, 9, ICE)
        box(12, 9, 19, 14, ICE)
        m_flask = mask_from(lambda md: md.ellipse((6, 10, 25, 29), fill=255))
        fill_grad(img, m_flask, PURE_WHITE, RAMPS[ICE][2])
        m_liq = mask_from(lambda md: md.ellipse((8, 12, 23, 27), fill=255))
        fill_grad(img, m_liq, RAMPS[PURPLE][0], RAMPS[PURPLE][2])
        # Curved meniscus sheen & rising bubbles
        d.ellipse((9, 13, 22, 16), RAMPS[PURPLE][0])
        d.arc((8, 12, 23, 27), 160, 235, fill=PURE_WHITE, width=2)
        spark(18, 21, PINK, 2)
        d.point((13, 18), PURE_WHITE)
        return img

    if k == 'air':
        # 3 translucent Minecraft oxygen bubbles with curved specular arcs
        for x, y, r in [(11, 18, 9), (23, 8, 5), (24, 23, 4)]:
            m_bub = mask_from(lambda md: md.ellipse((x - r, y - r, x + r, y + r), fill=255))
            fill_diag(img, m_bub, ICE, RAMPS[SKY][2])
            if r >= 5:
                disc(x, y, r - 2, SKY)
                d.arc((x - r + 2, y - r + 2, x + r - 2, y + r - 2), 195, 270, fill=PURE_WHITE, width=2)
            else:
                d.point((x - 1, y - 1), PURE_WHITE)
        return img

    # --- Input & movement ---
    if k == 'cps':
        plate(img, 7, 3, 24, 28, ICE, radius=6, depth=3)
        box(15, 3, 16, 13, INK)
        box(7, 13, 24, 14, INK)
        # Active glowing left click button
        d.rounded_rectangle((8, 4, 14, 12), 3, SKY)
        d.point((10, 6), PURE_WHITE)
        box(13, 6, 18, 11, INK)
        box(14, 7, 17, 10, RED)
        star4(5, 6, 3, GOLD)
        return img

    if k == 'keystrokes':
        # Crisp beveled WASD keycaps (W highlighted sky!)
        for x, y, c in [(11, 4, SKY), (2, 15, ICE), (11, 15, ICE), (20, 15, ICE)]:
            plate(img, x, y, x + 9, y + 10, c, radius=2, depth=3)
            box(x + 3, y + 3, x + 6, y + 5, RAMPS[c][3])
        return img

    if k == 'sprint_status':
        for i in (0, 10):
            line(RAMPS[SKY][2], (5 + i, 7), (15 + i, 16), (5 + i, 25), w=5)
            line(SKY, (5 + i, 5), (15 + i, 14), (5 + i, 23), w=4)
            line(RAMPS[SKY][0], (5 + i, 4), (14 + i, 13), w=1)
        return img

    if k == 'toggle_sprint':
        # Sleek dark toggle pill housing mint chevrons + active lime dot
        plate(img, 2, 6, 29, 25, DARK, radius=8, depth=2)
        for i in (0, 9):
            line(MINT, (7 + i, 11), (13 + i, 15), (7 + i, 19), w=3)
            line(RAMPS[MINT][0], (7 + i, 10), (12 + i, 14), w=1)
        disc(25, 9, 3, LIME)
        d.point((24, 8), PURE_WHITE)
        return img

    if k == 'motion_blur':
        for ox, col, w in [(6, RAMPS[PURPLE][2], 3), (12, PURPLE, 3), (18, SKY, 4)]:
            line(col, (ox, 6), (ox + 9, 15), (ox, 24), w=w)
        box(4, 8, 9, 9, ICE)
        box(2, 14, 10, 15, PURE_WHITE)
        box(4, 20, 9, 21, ICE)
        return img

    if k == 'jump_reset':
        line(RAMPS[GOLD][2], (6, 17), (15, 8), (24, 17), w=5)
        line(GOLD, (6, 15), (15, 6), (24, 15), w=4)
        line(RAMPS[GOLD][0], (7, 14), (15, 6), w=1)
        plate(img, 4, 21, 27, 26, MINT, radius=2, depth=2)
        return img

    # --- Environment & particles ---
    if k == 'biome':
        # Lush layered Minecraft oak tree with warm shaded bark trunk
        box(13, 14, 18, 28, RAMPS[WOOD][2])
        box(13, 14, 15, 27, WOOD)
        for x, y, r in [(10, 15, 7), (21, 14, 7), (15, 10, 8)]:
            m_leaf = mask_from(lambda md: md.ellipse((x - r, y - r, x + r, y + r), fill=255))
            fill_diag(img, m_leaf, RAMPS[LIME][0], RAMPS[LIME][2])
        d.point((12, 5), PURE_WHITE)
        d.point((8, 12), RAMPS[LIME][0])
        return img

    if k == 'light_level':
        # Match the HUD's torch instead of repeating the weather cloud.
        plate(img, 12, 14, 19, 28, WOOD, radius=1, depth=3)
        box(12, 16, 19, 19, RAMPS[WOOD][3])
        flame = [(8, 12), (10, 6), (13, 9), (16, 2), (22, 8), (23, 13), (20, 17), (11, 17)]
        fill_grad(img, mask_from(lambda md: md.polygon(flame, 255)), GOLD, RAMPS[ORANGE][2])
        disc(15, 13, 4, GOLD)
        d.polygon([(12, 15), (16, 9), (19, 15)], WHITE)
        for x, dx in ((3, 2), (25, -2)):
            box(x, 11, x + 3, 12, RAMPS[GOLD][0])
            line(GOLD, (x + 1, 4), (x + 1 + dx, 6), w=2)
        return img

    if k == 'weather':
        for a in range(8):
            t = pi * a / 4
            line(GOLD, (14 + 7 * cos(t), 11 + 7 * sin(t)), (14 + 9 * cos(t), 11 + 9 * sin(t)), w=2)
        m_sun = mask_from(lambda md: md.ellipse((8, 4, 20, 16), fill=255))
        fill_diag(img, m_sun, RAMPS[GOLD][0], ORANGE)
        for x, y in [(10, 19), (17, 16), (24, 19)]:
            disc(x, y, 5, RAMPS[SKY][2])
            disc(x, y - 2, 5, ICE)
        for rx in (11, 17, 23):
            line(SKY, (rx, 24), (rx - 2, 28), w=2)
        return img

    if k == 'fullbright':
        for a in range(8):
            t = pi * a / 4
            line(GOLD, (15 + 9 * cos(t), 15 + 9 * sin(t)), (15 + 13 * cos(t), 15 + 13 * sin(t)), w=3)
        m_sun = mask_from(lambda md: md.ellipse((7, 7, 23, 23), fill=255))
        fill_diag(img, m_sun, PURE_WHITE, ORANGE)
        disc(13, 12, 3, PURE_WHITE)
        return img

    if k == 'experience':
        # XP orb and partially filled level bar.
        disc(15, 11, 9, RAMPS[LIME][3])
        disc(15, 11, 7, LIME)
        disc(15, 11, 4, RAMPS[GOLD][0])
        disc(13, 9, 2, PURE_WHITE)
        plate(img, 2, 22, 29, 27, SLATE, radius=1, depth=1)
        box(3, 23, 21, 26, LIME)
        box(3, 23, 21, 24, RAMPS[LIME][0])
        return img

    if k == 'particles':
        star4(13, 17, 11, PURPLE)
        star4(24, 7, 5, GOLD)
        star4(24, 23, 4, SKY)
        return img

    # --- Network & system ---
    if k == 'ping':
        for i, col in enumerate([MINT, MINT, MINT, LIME]):
            plate(img, 3 + i * 7, 20 - 5 * i, 8 + i * 7, 27, col, radius=1, depth=2)
        return img

    if k == 'server_address':
        for y in (3, 12, 21):
            plate(img, 3, y, 28, y + 7, SKY, radius=2, depth=2)
            box(6, y + 2, 9, y + 4, MINT)
            d.point((6, y + 2), PURE_WHITE)
            box(11, y + 2, 13, y + 4, RAMPS[SKY][0])
            box(17, y + 2, 25, y + 4, INK)
        return img

    if k in ('memory', 'system_memory'):
        c = MINT if k == 'memory' else PURPLE
        plate(img, 2, 7, 29, 23, c, radius=2, depth=3)
        if k == 'memory':
            # Java heap use, as a meter inset into the RAM stick.
            box(4, 10, 27, 18, INK)
            for x in (6, 10, 14, 18, 22):
                box(x, 12, x + 1, 16, LIME if x < 18 else SLATE)
        else:
            for x in (5, 13, 21):
                box(x, 10, x + 5, 17, INK)
                d.point((x + 1, 11), RAMPS[c][0])
        for x in range(5, 27, 4):
            box(x, 22, x + 1, 26, GOLD)
            box(x, 22, x + 1, 23, RAMPS[GOLD][0])
        return img

    if k == 'system_cpu':
        for i in range(4):
            box(8 + i * 5, 2, 10 + i * 5, 29, GOLD)
            box(2, 8 + i * 5, 29, 10 + i * 5, GOLD)
        plate(img, 5, 5, 26, 26, ICE, radius=2, depth=2)
        box(9, 9, 22, 22, INK)
        fill_diag(img, mask_from(lambda md: md.rectangle((12, 12, 19, 19), fill=255)), RAMPS[PURPLE][0], PURPLE)
        spark(15, 15, PURE_WHITE, 1)
        return img

    if k == 'cpu_temperature':
        plate(img, 11, 3, 20, 23, ICE, radius=4, depth=2)
        disc(15, 22, 7, ICE)
        fill_diag(img, mask_from(lambda md: md.ellipse((10, 17, 20, 27), fill=255)), RAMPS[RED][0], RED)
        box(14, 8, 17, 22, RED)
        line(PURE_WHITE, (13, 6), (13, 18), w=1)
        for i in range(3):
            box(22, 6 + i * 4, 25, 7 + i * 4, ICE)
        return img

    if k == 'battery':
        plate(img, 2, 8, 26, 23, ICE, radius=3, depth=2)
        box(27, 12, 29, 18, ICE)
        box(27, 17, 29, 18, RAMPS[ICE][2])
        for x, col in [(5, MINT), (11, MINT), (17, LIME)]:
            box(x, 11, x + 4, 19, col)
            d.point((x, 11), PURE_WHITE)
        return img

    # --- Calendars, HUD panels, chat ---
    if k in ('day_counter', 'date'):
        hdr = SKY if k == 'day_counter' else RED
        plate(img, 4, 6, 27, 27, WHITE, radius=3, depth=2)
        box(4, 6, 27, 11, hdr)
        line(RAMPS[hdr][0], (5, 6), (26, 6), w=1)
        for x in (9, 21):
            box(x, 2, x + 2, 8, ICE)
        if k == 'day_counter':
            d.pieslice((9, 14, 22, 26), 180, 360, ORANGE)
            box(7, 21, 24, 22, RAMPS[GOLD][2])
        else:
            for x in (8, 14, 20):
                box(x, 14, x + 3, 16, DARK)
                box(x, 20, x + 3, 22, RED)
        return img

    if k == 'inventory_tracker':
        inv_grid(img, MINT, alert=False)
        return img

    if k == 'slot_alerts':
        inv_grid(img, RED, alert=True)
        return img

    if k == 'action_bar':
        plate(img, 2, 9, 29, 18, DARK, radius=3, depth=2)
        box(5, 12, 20, 14, MINT)
        line(PURE_WHITE, (5, 12), (19, 12), w=1)
        for x in (6, 12, 18, 24):
            box(x, 22, x + 3, 25, SLATE)
        box(12, 22, 15, 25, GOLD)
        return img

    if k == 'title':
        plate(img, 3, 6, 28, 25, PURPLE, radius=3, depth=3)
        box(6, 9, 25, 21, INK)
        box(9, 11, 22, 13, PURE_WHITE)
        box(14, 13, 17, 18, PURE_WHITE)
        box(10, 19, 21, 20, SKY)
        return img

    if k == 'scoreboard':
        plate(img, 4, 3, 27, 28, DARK, radius=3, depth=2)
        box(7, 6, 24, 9, GOLD)
        for y in (12, 17, 22):
            box(7, y, 17, y + 2, ICE)
            box(20, y, 24, y + 2, RED)
        return img

    if k == 'chat_time':
        bubble(img, SKY)
        disc(23, 21, 6, INK)
        disc(23, 21, 5, WHITE)
        line(DARK, (23, 17), (23, 21), (26, 23), w=2)
        return img

    if k == 'mentions':
        bubble(img, GOLD)
        alert_badge()
        return img

    if k == 'chat_bubbles':
        bubble(img, MINT)
        return img

    # --- Reticles, directions, lenses, eyes ---
    if k == 'crosshair':
        disc(15, 15, 10, MINT)
        disc(15, 15, 7, INK)
        for i in range(4):
            t = i * pi / 2
            line(MINT, (15 + 5 * cos(t), 15 + 5 * sin(t)), (15 + 13 * cos(t), 15 + 13 * sin(t)), w=3)
        disc(15, 15, 2, PURE_WHITE)
        return img

    if k == 'range':
        # Clear horizontal span / distance ruler arrows
        line(GOLD, (5, 15), (26, 15), w=3)
        d.polygon([(2, 15), (9, 9), (9, 21)], GOLD)
        d.polygon([(29, 15), (22, 9), (22, 21)], GOLD)
        box(12, 8, 13, 12, ICE)
        box(18, 8, 19, 12, ICE)
        box(15, 6, 16, 12, PURE_WHITE)
        return img

    if k == 'hit_markers':
        for i in range(4):
            t = i * pi / 2 + pi / 4
            line(RAMPS[RED][2], (15 + 5 * cos(t), 16 + 5 * sin(t)), (15 + 12 * cos(t), 16 + 12 * sin(t)), w=4)
            line(RED, (15 + 5 * cos(t), 15 + 5 * sin(t)), (15 + 12 * cos(t), 15 + 12 * sin(t)), w=3)
        disc(15, 15, 2, PURE_WHITE)
        return img

    if k == 'damage_direction':
        d.polygon([(15, 3), (27, 17), (21, 17), (15, 10), (9, 17), (3, 17)], RAMPS[RED][2])
        d.polygon([(15, 2), (27, 16), (21, 16), (15, 9), (9, 16), (3, 16)], RED)
        disc(15, 23, 4, PINK)
        disc(15, 23, 2, PURE_WHITE)
        return img

    if k == 'fdirection':
        d.polygon([(15, 3), (26, 26), (15, 20), (4, 26)], RAMPS[SKY][2])
        d.polygon([(15, 3), (15, 20), (4, 26)], SKY)
        line(RAMPS[SKY][0], (15, 5), (6, 24), w=1)
        return img

    if k == 'height_limit':
        box(4, 3, 27, 6, GOLD)
        line(RAMPS[GOLD][0], (5, 3), (26, 3), w=1)
        d.polygon([(15, 8), (24, 17), (19, 17), (19, 27), (11, 27), (11, 17), (6, 17)], RAMPS[PURPLE][2])
        d.polygon([(15, 8), (23, 16), (18, 16), (18, 25), (12, 25), (12, 16), (7, 16)], PURPLE)
        line(RAMPS[PURPLE][0], (15, 9), (9, 15), w=1)
        return img

    if k == 'zoom':
        lens(img, ICE)
        box(11, 8, 13, 16, INK)
        box(8, 11, 16, 13, INK)
        box(11, 8, 12, 15, PURE_WHITE)
        box(8, 11, 15, 12, PURE_WHITE)
        return img

    if k == 'item_search':
        lens(img, GOLD)
        return img

    if k == 'fov_changer':
        for x, edge in ((2, 2), (24, 28)):
            box(x, 5, x + 5, 6, SKY)
            box(x, 25, x + 5, 26, SKY)
            box(edge, 5, edge + 1, 10, SKY)
            box(edge, 21, edge + 1, 26, SKY)
        d.polygon([(3, 15), (11, 7), (20, 7), (28, 15), (20, 23), (11, 23)], ICE)
        disc(15, 15, 7, PURPLE)
        disc(15, 15, 3, INK)
        disc(17, 13, 2, PURE_WHITE)
        return img

    if k == 'clear_view':
        d.polygon([(2, 15), (11, 6), (21, 6), (29, 15), (21, 24), (11, 24)], ICE)
        disc(16, 15, 8, MINT)
        disc(16, 15, 4, INK)
        disc(18, 12, 2, PURE_WHITE)
        d.point((13, 18), RAMPS[MINT][0])
        star4(25, 6, 4, GOLD)
        return img

    # --- Entities, teams, danger ---
    if k == 'player_count':
        disc(21, 9, 5, RAMPS[PURPLE][2])
        disc(21, 8, 4, PURPLE)
        d.rounded_rectangle((14, 14, 28, 25), 4, PURPLE)
        disc(11, 11, 5, INK)
        disc(11, 11, 4, SKY)
        d.rounded_rectangle((3, 17, 19, 27), 4, RAMPS[SKY][2])
        d.rounded_rectangle((3, 16, 19, 25), 4, SKY)
        line(RAMPS[SKY][0], (6, 17), (16, 17), w=1)
        return img

    if k == 'entity_count':
        plate(img, 5, 6, 26, 25, PINK, radius=3, depth=3)
        box(7, 2, 12, 7, PINK)
        box(19, 2, 24, 7, PINK)
        box(9, 11, 12, 14, INK)
        box(19, 11, 22, 14, INK)
        box(13, 15, 18, 18, INK)
        box(12, 18, 19, 21, RED)
        return img

    if k == 'team_directions':
        disc(11, 11, 5, MINT)
        d.rounded_rectangle((4, 17, 18, 26), 4, RAMPS[MINT][2])
        d.rounded_rectangle((4, 16, 18, 24), 4, MINT)
        d.polygon([(19, 7), (29, 12), (21, 19), (21, 14), (17, 14), (17, 10), (21, 10)], GOLD)
        line(RAMPS[GOLD][0], (20, 8), (27, 12), w=1)
        return img

    if k == 'danger_warner':
        d.polygon([(15, 3), (28, 26), (2, 26)], RAMPS[RED][2])
        d.polygon([(15, 4), (27, 25), (3, 25)], RED)
        d.polygon([(15, 8), (23, 23), (7, 23)], GOLD)
        box(14, 12, 16, 18, INK)
        box(14, 20, 16, 22, INK)
        return img

    raise ValueError(f"Unknown icon id: {k}")


def main():
    global d
    if not ids or len(ids) != len(set(ids)) or len(ids) > 90:
        raise ValueError('Expected unique ModArt tile IDs fitting the 10x9 atlas')
    atlas = Image.new('RGBA', (320, 288), (0, 0, 0, 0))
    seen = {}
    for i, key in enumerate(ids):
        img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        sprite = paint(key, img)
        stroke = Image.new('RGBA', sprite.size, rgb(INK) + (255,))
        stroke.putalpha(sprite.getchannel('A').filter(ImageFilter.MaxFilter(3)))
        stroke.alpha_composite(sprite)
        bounds = stroke.getbbox()
        if not bounds or min(bounds[:2]) < 1 or max(bounds[2:]) > 31:
            raise ValueError(f'{key}: expected artwork with a transparent 1px gutter, got {bounds}')
        menu = stroke.resize((16, 16), Image.Resampling.NEAREST).tobytes()
        if menu in seen:
            raise ValueError(f'{key} duplicates {seen[menu]} at menu size')
        seen[menu] = key
        atlas.paste(stroke, (i % 10 * 32, i // 10 * 32))
    out_path = ROOT / 'textures/ui/modules.png'
    atlas.save(out_path, optimize=True)
    print(f"Generated {len(ids)} native 32x32 sprites at {atlas.size} -> {out_path}")


if __name__ == '__main__':
    main()
