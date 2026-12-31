#!/usr/bin/env python3
"""
Generate Google Stitch "Boot Screen — AEX TV OS" branding assets for ZTE B860H v1.1:
- Pure matte obsidian background (#09090B) — zero gradients, zero TV banding
- Centered typographic wordmark: Bold White "AEX" + Normal Signal Green (#22C55E) "TV"
- Seamless 24fps bootanimation: identical #09090B screen + smooth indeterminate Signal Green sweeping bar
- ZTE U-Boot compatible baseline 4:4:4 JPEG slots inside logo_aex.img
"""
import io
import os
import struct
import zipfile
from PIL import Image, ImageDraw, ImageFont

OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "out")
ORIG_LOGO = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../devices/b860h-v1/base/logo.img")
FONT_BOLD = "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf"
FONT_REG = "/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf"

BG_BASE = (9, 9, 11)           # #09090B (Stitch surface)
TEXT_WHITE = (255, 255, 255)   # #FFFFFF (Stitch on-surface)
SIGNAL_GREEN = (34, 197, 94)   # #22C55E (Stitch primary/success)
TRACK_BG = (34, 34, 40)        # #222228 (Stitch surface-container-high)


def draw_boot_screen(width, height, sweep_progress=None):
    """Exact Stitch Boot Screen: matte #09090B + 'AEX TV' + optional indeterminate Signal Green bar."""
    img = Image.new("RGBA", (width, height), BG_BASE + (255,))
    scale = height / 1080.0
    cx = width // 2
    cy = int(height * 0.47)
    draw = ImageDraw.Draw(img)

    f_bold = ImageFont.truetype(FONT_BOLD, int(104 * scale))
    f_reg = ImageFont.truetype(FONT_REG if os.path.exists(FONT_REG) else FONT_BOLD, int(104 * scale))

    aex_box = draw.textbbox((0, 0), "AEX", font=f_bold)
    tv_box = draw.textbbox((0, 0), "TV", font=f_reg)
    aex_w = aex_box[2] - aex_box[0]
    tv_w = tv_box[2] - tv_box[0]
    aex_h = aex_box[3] - aex_box[1]
    gap = int(20 * scale)

    total_w = aex_w + gap + tv_w
    start_x = cx - total_w // 2
    text_y = cy - aex_h // 2 - aex_box[1]

    draw.text((start_x - aex_box[0], text_y), "AEX", font=f_bold, fill=TEXT_WHITE + (255,))
    draw.text((start_x + aex_w + gap - tv_box[0], text_y), "TV", font=f_reg, fill=SIGNAL_GREEN + (255,))

    if sweep_progress is not None:
        bar_w = int(280 * scale)
        bar_h = max(4, int(7 * scale))
        bar_x0 = cx - bar_w // 2
        bar_y0 = cy + int(92 * scale)
        bar_x1 = bar_x0 + bar_w
        bar_y1 = bar_y0 + bar_h
        rad = bar_h // 2

        # Rounded track (#222228)
        draw.rounded_rectangle((bar_x0, bar_y0, bar_x1, bar_y1), radius=rad, fill=TRACK_BG + (255,))

        # Indeterminate sweeping Signal Green pill (width = 45% of track, clipped cleanly)
        pill_w = int(bar_w * 0.45)
        # Smooth cubic ease-in-out sweep across [-pill_w .. bar_w]
        t = sweep_progress % 1.0
        eased = t * t * (3.0 - 2.0 * t)
        offset = int(-pill_w + eased * (bar_w + pill_w))
        sx0 = max(bar_x0, bar_x0 + offset)
        sx1 = min(bar_x1, bar_x0 + offset + pill_w)
        if sx1 > sx0:
            draw.rounded_rectangle((sx0, bar_y0, sx1, bar_y1), radius=rad, fill=SIGNAL_GREEN + (255,))

    return img.convert("RGB")


def render_wallpaper(width=1920, height=1080):
    """Pure #09090B obsidian wallpaper with subtle bottom-right AEX TV typography."""
    img = Image.new("RGBA", (width, height), BG_BASE + (255,))
    draw = ImageDraw.Draw(img)
    f_b = ImageFont.truetype(FONT_BOLD, 24)
    f_r = ImageFont.truetype(FONT_REG if os.path.exists(FONT_REG) else FONT_BOLD, 24)
    draw.text((width - 170, height - 64), "AEX", font=f_b, fill=(255, 255, 255, 165))
    draw.text((width - 114, height - 64), "TV", font=f_r, fill=(34, 197, 94, 200))
    return img.convert("RGB")


def to_baseline_jpeg(img, quality=90):
    buf = io.BytesIO()
    img.save(buf, format="JPEG", quality=quality, progressive=False, optimize=False, subsampling=0)
    return buf.getvalue()


def build_logo_img():
    with open(ORIG_LOGO, "rb") as f:
        orig = bytearray(f.read())

    slots = [(0, (1920, 1080)), (1, (1280, 720)), (2, (1280, 720)), (3, (1920, 1080))]
    cache = {}
    for slot_idx, dims in slots:
        if dims not in cache:
            im = draw_boot_screen(dims[0], dims[1], sweep_progress=None)
            cache[dims] = to_baseline_jpeg(im, quality=90)
        jb = cache[dims]

        entry_off = 0x64 + slot_idx * 12
        img_id, rel_off, orig_sz = struct.unpack(">III", orig[entry_off:entry_off + 12])
        abs_off = 0x60 + rel_off
        if len(jb) > orig_sz:
            im = draw_boot_screen(dims[0], dims[1], sweep_progress=None)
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
    """Seamless 30-frame @ 24fps Signal Green indeterminate sweep on pure #09090B obsidian."""
    out_zip = os.path.join(OUT_DIR, "bootanimation.zip")
    frames = 30
    with zipfile.ZipFile(out_zip, "w", compression=zipfile.ZIP_STORED) as zf:
        zf.writestr("desc.txt", "1280 720 24\np 0 0 part0\n")
        for i in range(frames):
            im = draw_boot_screen(1280, 720, sweep_progress=i / float(frames))
            zf.writestr(f"part0/{i:02d}.jpg", to_baseline_jpeg(im, quality=88))
    print(f"Saved {out_zip} ({os.path.getsize(out_zip)} bytes)")


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    draw_boot_screen(1920, 1080, sweep_progress=None).save(os.path.join(OUT_DIR, "preview_splash.png"))
    draw_boot_screen(1280, 720, sweep_progress=0.45).save(os.path.join(OUT_DIR, "preview_bootanim.png"))
    wp = render_wallpaper(1920, 1080)
    wp.save(os.path.join(OUT_DIR, "default_wallpaper.png"), optimize=True)
    wp.save(os.path.join(OUT_DIR, "default_wallpaper.jpg"), quality=92, progressive=False)
    build_logo_img()
    build_bootanimation()


if __name__ == "__main__":
    main()
