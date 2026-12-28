#!/usr/bin/env python3
"""
Generate ultra-clean AEX Ecosystem Style branding assets for AEX TV (ZTE B860H v1.1):
- Pure solid Midnight Obsidian background (#070a10) — ZERO ambient glow / gradients
- Crisp AEX TV wordmark (#f8fafc + #4f8cff/#38bdf8 pill)
- Seamless bootanimation: identical clean background + smooth infinite circular loading spinner
"""
import io
import os
import struct
import zipfile
from PIL import Image, ImageDraw, ImageFont

OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "out")
ORIG_LOGO = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../devices/b860h-v1/base/logo.img")
FONT_BOLD = "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf"

BG_BASE = (7, 10, 16)          # #070a10
ACCENT = (79, 140, 255)        # #4f8cff
ACCENT_CYAN = (56, 189, 248)   # #38bdf8
TEXT_PRIMARY = (248, 250, 252) # #f8fafc
SPINNER_TRACK = (26, 35, 54)   # #1a2336


def draw_gradient_pill(img, box, radius, c1, c2):
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    grad = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gdraw = ImageDraw.Draw(grad)
    for x in range(w):
        t = x / max(1, w - 1)
        r = int(c1[0] * (1 - t) + c2[0] * t)
        g = int(c1[1] * (1 - t) + c2[1] * t)
        b = int(c1[2] * (1 - t) + c2[2] * t)
        gdraw.line([(x, 0), (x, h)], fill=(r, g, b, 255))
    mask = Image.new("L", (w, h), 0)
    mdraw = ImageDraw.Draw(mask)
    mdraw.rounded_rectangle((0, 0, w - 1, h - 1), radius=radius, fill=255)
    img.paste(grad, (x0, y0), mask)


def draw_spinner(img, cx, cy, radius, thickness, angle_deg):
    """Draw a razor-sharp anti-aliased infinite loading ring using 4x supersampling."""
    ss = 4
    pad = int((radius + thickness) * ss) + 8
    size = pad * 2
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ldraw = ImageDraw.Draw(layer)

    r_ss = radius * ss
    t_ss = max(ss, int(thickness * ss))
    bbox = (pad - r_ss, pad - r_ss, pad + r_ss, pad + r_ss)

    # Subtle background ring track
    ldraw.arc(bbox, start=0, end=360, fill=SPINNER_TRACK + (255,), width=t_ss)
    # Active rotating arc (100 deg sweep in AEX Electric Blue)
    start_a = angle_deg % 360
    end_a = (start_a + 100) % 360
    ldraw.arc(bbox, start=start_a, end=end_a, fill=ACCENT + (255,), width=t_ss)
    # Leading cyan tip (24 deg) for subtle AEX polish
    tip_start = (start_a + 76) % 360
    ldraw.arc(bbox, start=tip_start, end=end_a, fill=ACCENT_CYAN + (255,), width=t_ss)

    down = layer.resize((size // ss, size // ss), Image.Resampling.LANCZOS)
    img.alpha_composite(down, (cx - down.width // 2, cy - down.height // 2))


def render_base_screen(width, height, spinner_angle=None):
    """Pure solid #070a10 background + crisp AEX TV logo + optional infinite spinner."""
    img = Image.new("RGBA", (width, height), BG_BASE + (255,))
    scale = height / 1080.0
    cx, cy = width // 2, int(height * 0.46)
    draw = ImageDraw.Draw(img)

    f_main = ImageFont.truetype(FONT_BOLD, int(108 * scale))
    f_tv = ImageFont.truetype(FONT_BOLD, int(50 * scale))

    tr = int(16 * scale)
    aex_chars = "AEX"
    aex_ws = [draw.textbbox((0, 0), c, font=f_main)[2] - draw.textbbox((0, 0), c, font=f_main)[0] for c in aex_chars]
    aex_w = sum(aex_ws) + tr * (len(aex_chars) - 1)
    aex_box = draw.textbbox((0, 0), "AEX", font=f_main)
    aex_h = aex_box[3] - aex_box[1]

    tv_box = draw.textbbox((0, 0), "TV", font=f_tv)
    tv_w = tv_box[2] - tv_box[0]
    tv_h = tv_box[3] - tv_box[1]
    pad_x = int(20 * scale)
    pad_y = int(13 * scale)
    pill_w = tv_w + pad_x * 2
    pill_h = tv_h + pad_y * 2
    gap = int(24 * scale)

    total_w = aex_w + gap + pill_w
    start_x = cx - total_w // 2

    # Crisp "AEX"
    cur_x = start_x
    text_y = cy - aex_h // 2 - aex_box[1]
    for c, w in zip(aex_chars, aex_ws):
        draw.text((cur_x, text_y), c, font=f_main, fill=TEXT_PRIMARY + (255,))
        cur_x += w + tr

    # Crisp "TV" pill
    pill_x0 = start_x + aex_w + gap
    pill_y0 = cy - pill_h // 2 + int(4 * scale)
    pill_x1 = pill_x0 + pill_w
    pill_y1 = pill_y0 + pill_h
    draw_gradient_pill(img, (pill_x0, pill_y0, pill_x1, pill_y1), int(10 * scale), ACCENT, ACCENT_CYAN)
    draw = ImageDraw.Draw(img)
    draw.text(
        (pill_x0 + pad_x - tv_box[0], pill_y0 + pad_y - tv_box[1]),
        "TV",
        font=f_tv,
        fill=BG_BASE + (255,),
    )

    # Optional clean infinite circular loading spinner below wordmark
    if spinner_angle is not None:
        spin_y = cy + int(120 * scale)
        draw_spinner(img, cx, spin_y, radius=int(24 * scale), thickness=max(3, int(4 * scale)), angle_deg=spinner_angle)

    return img.convert("RGB")


def render_wallpaper(width=1920, height=1080):
    """Pure solid #070a10 background with subtle minimal bottom-right AEX TV mark (NO ambient glow)."""
    img = Image.new("RGBA", (width, height), BG_BASE + (255,))
    draw = ImageDraw.Draw(img)

    f_sig = ImageFont.truetype(FONT_BOLD, 24)
    f_tv = ImageFont.truetype(FONT_BOLD, 16)
    draw.text((width - 200, height - 68), "AEX", font=f_sig, fill=(248, 250, 252, 180))
    draw_gradient_pill(img, (width - 140, height - 64, width - 96, height - 41), 5, ACCENT, ACCENT_CYAN)
    draw = ImageDraw.Draw(img)
    draw.text((width - 129, height - 62), "TV", font=f_tv, fill=BG_BASE + (255,))

    return img.convert("RGB")


def to_baseline_jpeg(img, quality=90):
    buf = io.BytesIO()
    # ZTE U-Boot compatible baseline SOF0 (0xc0), 4:4:4 (1x1,1x1,1x1), standard Huffman tables
    img.save(buf, format="JPEG", quality=quality, progressive=False, optimize=False, subsampling=0)
    return buf.getvalue()


def build_logo_img():
    with open(ORIG_LOGO, "rb") as f:
        orig = bytearray(f.read())

    slots = [
        (0, (1920, 1080)),
        (1, (1280, 720)),
        (2, (1280, 720)),
        (3, (1920, 1080)),
    ]

    cache = {}
    for slot_idx, dims in slots:
        if dims not in cache:
            # Static splash: pure #070a10 + crisp AEX TV (no ambient, no fake bar)
            im = render_base_screen(dims[0], dims[1], spinner_angle=None)
            cache[dims] = to_baseline_jpeg(im, quality=90)
        jb = cache[dims]

        entry_off = 0x64 + slot_idx * 12
        img_id, rel_off, orig_sz = struct.unpack(">III", orig[entry_off:entry_off + 12])
        abs_off = 0x60 + rel_off
        if len(jb) > orig_sz:
            im = render_base_screen(dims[0], dims[1], spinner_angle=None)
            jb = to_baseline_jpeg(im, quality=78)
        assert len(jb) <= orig_sz, f"Slot {slot_idx}: {len(jb)} > {orig_sz}"

        orig[abs_off:abs_off + len(jb)] = jb
        orig[abs_off + len(jb):abs_off + orig_sz] = b"\x00" * (orig_sz - len(jb))
        struct.pack_into(">I", orig, entry_off + 8, len(jb))
        print(f"Patched logo slot {slot_idx} (id={img_id}, {dims[0]}x{dims[1]}): {len(jb)} bytes")

    out_path = os.path.join(OUT_DIR, "logo_aex.img")
    with open(out_path, "wb") as f:
        f.write(orig)
    print(f"Saved {out_path}")


def build_bootanimation():
    """Seamless infinite circular loading animation (24 frames @ 24fps, pure #070a10 bg)."""
    out_zip = os.path.join(OUT_DIR, "bootanimation.zip")
    frames = 24
    with zipfile.ZipFile(out_zip, "w", compression=zipfile.ZIP_STORED) as zf:
        zf.writestr("desc.txt", "1280 720 24\np 0 0 part0\n")
        for i in range(frames):
            angle = (i * 360) / frames
            im = render_base_screen(1280, 720, spinner_angle=angle)
            zf.writestr(f"part0/{i:02d}.jpg", to_baseline_jpeg(im, quality=88))
    print(f"Saved {out_zip} ({os.path.getsize(out_zip)} bytes)")


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    render_base_screen(1920, 1080, spinner_angle=None).save(os.path.join(OUT_DIR, "preview_splash.png"))
    render_base_screen(1280, 720, spinner_angle=30).save(os.path.join(OUT_DIR, "preview_bootanim.png"))
    wp = render_wallpaper(1920, 1080)
    wp.save(os.path.join(OUT_DIR, "default_wallpaper.png"), optimize=True)
    wp.save(os.path.join(OUT_DIR, "default_wallpaper.jpg"), quality=92, progressive=False)
    build_logo_img()
    build_bootanimation()


if __name__ == "__main__":
    main()
