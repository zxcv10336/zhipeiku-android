#!/usr/bin/env python3
"""把透明底的图标主体（tools/icon-source.png）生成各密度启动图标与自适应前景。
用法：python3 tools/gen_launcher.py <透明底主体png>"""
import sys, os
from PIL import Image, ImageDraw
src_path = sys.argv[1] if len(sys.argv) > 1 else 'tools/icon-source.png'
R = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main', 'res')
SOLID = len(sys.argv) > 2 and sys.argv[2] == 'solid'
SOLID_HEX = sys.argv[3] if len(sys.argv) > 3 else '6C5CE7'
SOLID_RGB = tuple(int(SOLID_HEX[i:i+2], 16) for i in (0, 2, 4))
GLYPH_SCALE = 0.60 if SOLID else 0.76   # 纯色底时符号略小，留出呼吸感
src = Image.open(src_path).convert('RGBA')
bbox = src.getchannel('A').point(lambda v: 255 if v > 24 else 0).getbbox()
src = src.crop(bbox)
side = max(src.size)
sq = Image.new('RGBA', (side, side), (0, 0, 0, 0))
sq.paste(src, ((side - src.width) // 2, (side - src.height) // 2), src)

def grad(size, top=(0xEF, 0xE9, 0xFF), mid=(0xDC, 0xD2, 0xFF), bottom=(0xFF, 0xE6, 0xDC)):
    if SOLID:
        im = Image.new('RGBA', (size, size), SOLID_RGB + (255,)); return im
    im = Image.new('RGBA', (size, size)); px = im.load()
    for y in range(size):
        t = y / (size - 1)
        k = t / 0.5 if t < 0.5 else (t - 0.5) / 0.5
        a, b = (top, mid) if t < 0.5 else (mid, bottom)
        c = tuple(int(a[i] + (b[i] - a[i]) * k) for i in range(3))
        for x in range(size): px[x, y] = c + (255,)
    return im
def mask_round(s, r):
    m = Image.new('L', (s, s), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, s-1, s-1), radius=r, fill=255); return m
def mask_circle(s):
    m = Image.new('L', (s, s), 0); ImageDraw.Draw(m).ellipse((0, 0, s-1, s-1), fill=255); return m

for d, s in {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}.items():
    base = grad(s); m = sq.copy(); m.thumbnail((int(s * GLYPH_SCALE), int(s * GLYPH_SCALE)), Image.LANCZOS)
    pos = ((s - m.width) // 2, (s - m.height) // 2 - s // 40)
    base.paste(m, pos, m)
    if not SOLID:
        ring = Image.new('RGBA', (s, s), (0, 0, 0, 0))
        ImageDraw.Draw(ring).rounded_rectangle((0, 0, s-1, s-1), radius=int(s * 0.24), outline=(255, 255, 255, 150), width=max(1, s // 64))
        base.alpha_composite(ring)
    base.putalpha(mask_round(s, int(s * 0.24)))
    base.save(f'{R}/mipmap-{d}/ic_launcher.png')
    rc = grad(s); rc.paste(m, pos, m); rc.putalpha(mask_circle(s)); rc.save(f'{R}/mipmap-{d}/ic_launcher_round.png')
S = 432; fg = Image.new('RGBA', (S, S), (0, 0, 0, 0))
m = sq.copy(); m.thumbnail((int(S * (0.56 if SOLID else 0.62)), int(S * (0.56 if SOLID else 0.62))), Image.LANCZOS)
fg.paste(m, ((S - m.width) // 2, (S - m.height) // 2 + S // 40), m)
os.makedirs(f'{R}/drawable-nodpi', exist_ok=True); fg.save(f'{R}/drawable-nodpi/ic_launcher_foreground.png')
print('icons generated')
