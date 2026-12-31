# Device Profile: ZTE ZXV10 B860H v1.1 (`b860h-v1`)

## Hardware Summary
| Field | Value |
|---|---|
| SoC / Board | Amlogic S905X (`gxl_p212_1g`, `AMLS905X`) |
| RAM / Storage | 1 GB RAM (~904 MB usable) / 8 GB eMMC (~4.2 GB `/data` usable) |
| Base OS | Android 6.0.1 (API 23), Kernel `3.14.29`, ABI `armeabi-v7a` |
| Secure Boot | Disabled (`0xc8100228 == 0x00000000`) |
| USB Burning Port | **USB 2** (USB-A to USB-A direct to host, no hub; USB ID `1b8e:c003`) |

## U-Boot & Flashing Rules
- **Verified Bootloader**: `backup/bootloader_orig_trimmed.bin` (1,245,696 bytes, FIP TOC at `0xc000`), installed on both eMMC `user` (`mmc dev 1 0`) and `boot0` (`mmc dev 1 1`) sector 1. Do NOT overwrite unless recovering a bricked bootloader.
- **Keep USB Recovery Accessible**: Always keep `setenv irremote_update update 1000` saved in U-Boot env (or trigger `reboot update` from AEX Settings / ADB).
- **Amlogic `update` Tool Quirks**:
  - `update identify` returns exit code `4` in U-Boot `0-7-0-16` stage — guard with `|| true`.
  - Send warmup `bulkcmd "echo 12345" || true` before `mwrite dtb` + `disk_initial 0`.
- **Ext4 `/system` Headroom**: Always expand `system.img` by **+56 MB** after `resize2fs -M` so `/system` retains ~50+ MB free for OTA updates & CA certificates.
- **Kernel `3.14.29` `armv8l` `getrandom()` Quirk**: Native libs that require Linux 3.17+ `getrandom()` without graceful fallback — including modern BoringSSL (`libcronet`, modern `libconscrypt_jni`) and modern Rust `std` (`hashmap_random_keys` in Stremio `libstremio_core_android.so`) — abort (`SIGABRT`) on Kernel `3.14.29 armv8l`. Always use standard Android/OkHttp/OpenSSL TLS backed by AEX's 2026 Mozilla Root CAs (`236` CAs); omit `libcronet` from SmartTube and avoid modern Conscrypt/Rust-core APKs (e.g., CloudStream v4.9.x, Stremio v1.6.12+).

## Amlogic Sysfs Interfaces (Used by AEX Settings)
| Feature | Path / Property |
|---|---|
| Active HDMI mode | `/sys/class/display/mode` (e.g. `1080p60hz`) |
| TV EDID supported modes | `/sys/class/amhdmitx/amhdmitx0/disp_cap` |
| Persist HDMI mode | `ubootenv.var.outputmode`, `ubootenv.var.hdmimode` |
| Screen scale / overscan | `/sys/class/graphics/fb0/window_axis` + `echo 0x10001 > /sys/class/graphics/fb0/free_scale` |
| Legacy ZTE Settings fallback | `com.zte.iptvclient.android.settings/.activity.MainActivity` (PIN if prompted: `6321` / `10086`) |

## ZTE `logo.img` Container Spec
- Magic `55667788`, entry table at `0x60` (`count=0x24`, 12-byte big-endian `(id, rel_off, size)`).
- Slots 0..3: `1920x1080`, `1280x720`, `1280x720`, `1920x1080`.
- U-Boot JPEG decoder requires **baseline SOF0 (`0xc0`), `4:4:4` (`subsampling=0`), standard Huffman (`optimize=False`)** — `4:2:0` or custom Huffman produces horizontal stripes.
