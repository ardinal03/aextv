# AEX TV OS — UI Design Specification ("AEXDeck Obsidian + Signal Green")

Canonical 10-foot Android TV design constitution aligned 100% with the **Google Stitch (`Android TV Launcher`)** Design System, engineered for low-RAM (~1 GB) legacy STBs with zero ANR and crisp D-pad navigation.

## 1. Core Principles
1. **AEXDeck Architectural Canvas**: Deep matte obsidian (`#09090B`) layered with subtle Blue-Obsidian (`rgba(28,78,128,0.28)`) + Soft Green (`rgba(34,197,94,0.15)`) radial ambient glows, a 2× supersampled 2D architectural grid, and edge vignette—shipped as a pre-rendered lossless Bayer-dithered `1280×720` WebP (`bg_aexdeck.webp`) decoded once into a shared `ARGB_8888` bitmap for zero gradient banding on older TVs and zero per-frame GPU overhead.
2. **Signal Green D-Pad Precision**: Focused interactive elements use **Signal Green (`#22C55E`)** `2dp` active rings / borders with `15%` green surface tint and instant **`100ms`** ease-out transitions.
3. **1px Hairline Tonal Hierarchy**: Cards, dialogs, and action rows sit on elevated dark containers (`#111114` → `#18181C` → `#222228`) separated by crisp `1px` hairline borders (`#27272A`)—zero heavy blur or drop-shadows.
4. **Sharp Architectural Geometry**: Tight radii (`2dp` badges, `4dp–6dp` buttons/rows/cards, `8dp` modal panels, `999dp` pill switches & circular icon buttons).
5. **10-Foot Typographic Clarity**: Tight sans-serif display/headlines (`38sp` Hero, `24–28sp` Page Titles, `14–16sp` Rows) paired with **Monospace** (`tabular-nums`) for clocks (`22:45`), package IDs, RAM/ZRAM counters, and storage metrics.
6. **Strict Bilingual Sync**: English (primary) & Bahasa Indonesia (default on STB), live-synced via `persist.sys.aex_lang` and `com.aex.tv.ACTION_LANGUAGE_CHANGED`.

## 2. Color & Typography Tokens
| Token | Value | Usage |
|---|---|---|
| `SURFACE_LOWEST` | `#000000` | Modal dim scrim (`75–80%` opacity) |
| `SURFACE` | `#09090B` | Root AEXDeck obsidian canvas |
| `SURFACE_CONTAINER_LOW` | `#111114` | Fallback app tiles, idle rows, recessed sub-containers |
| `SURFACE_CONTAINER` | `#18181C` | Info panels, RAM telemetry cards, modal surfaces |
| `SURFACE_CONTAINER_HIGH` | `#222228` | Progress bar tracks, OFF toggle tracks |
| `ON_SURFACE` | `#FFFFFF` | Brand `AEX`, primary titles, focused labels |
| `ON_SURFACE_VARIANT` | `#A1A1AA` | Subtitles, secondary metadata, idle icons |
| `PRIMARY` / `SUCCESS` | `#22C55E` | Brand `TV`, D-pad focus rings, active Wi-Fi bars, primary CTA, ON switches |
| `ON_PRIMARY` | `#052E16` | Foreground text/icons on solid `#22C55E` buttons & `PINNED` tags |
| `PRIMARY_CONTAINER` | `#0D2818` | Focused circular icon buttons & active subtle chips |
| `OUTLINE_VARIANT` | `#27272A` | `1px` architectural hairlines & dividers |
| `WARNING` | `#F59E0B` | Busy RAM pressure (`65–81%`), warm SoC thermal state |
| `ERROR` | `#EF4444` | Destructive actions (`Uninstall`, `Matikan Perangkat`, `Hentikan`, `≥82%` RAM) |

## 3. Component Contract
| Component | Idle State | Focused State (`100ms`) | Shape |
|---|---|---|---|
| **16:9 App Card (`TvAppCardView`)** | `1dp #27272A` hairline, `0.88` alpha; full-bleed TV banner or `#111114` tinted icon+title tile | `2.5dp #22C55E` Signal Green ring, `1.0` alpha, `1.045×` scale lift | `6dp` |
| **Circular Topbar Icon** | Transparent, `#A1A1AA` vector icon | `15% #22C55E` fill + `2dp #22C55E` ring, `#22C55E` icon, `1.08×` lift | Circle (`999dp`) |
| **Action / Toggle Row** | `#111114` (`80%`) + `1dp #27272A` hairline (or red border if destructive) | `15% #22C55E` fill + `2dp #22C55E` border (or `15% #EF4444` + `2dp #EF4444`) | `6dp` |
| **Primary CTA Button** | Solid `#22C55E`, `#052E16` bold text | Bright `#4ADE80` + `2dp #FFFFFF` outer ring | `6dp` |
| **Sort Tab** | Inactive `#111114` + `1dp #27272A`; Selected `15% #22C55E` + `1dp #22C55E` | `15% #22C55E` + `2dp #22C55E` ring, crisp `#FFFFFF` text | `6dp` |
| **Toggle Switch** | Pill track (`42×22dp`): `#22C55E` ON (`#052E16` thumb) / `#222228` OFF (`#A1A1AA` thumb) | Inherits parent row focus | Pill (`999dp`) |
| **Modal Dialog** | Centered `#18181C` (`450–460dp` max), `1dp #27272A` (or red for destructive) over `76–80%` scrim | First action row auto-focused | `8dp` |

## 4. Layout Structure (16:9 TV)
- **Home (`Beranda`)**: Full-bleed canvas without sidebar → Seamless Topbar (`AEX TV` | Clock/Date, 4-bar Wi-Fi, RAM, Settings, Power) → Centered Contextual Hero Focus area → 4-column `16:9` `Pinned Apps` & `All Apps` rows.
- **Secondary Pages (`Semua Aplikasi`, `Info Aplikasi`, `Monitor RAM`)**: Contextual Topbar (`← AEX TV / <Page>`) + focused 4-column grid or `5:7` 2-column split + bottom D-pad hint bar.
