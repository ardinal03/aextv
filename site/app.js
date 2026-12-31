const MODES = {
  aex: {
    boot: ["13.1 s", 28, "Solid #070a10 splash, sweeping bootanimation, zero carrier auth loop."],
    ram: ["560 MB free", 62, "ro.config.low_ram=true, swappiness=80, 11 mobile-only services stripped."],
    ca: ["112 Mozilla CAs", 96, "ISRG Root X1/X2 and GTS Root R1-R4 installed so modern streaming TLS works."],
    root: ["336 KB aexsud", 12, "Static C daemon + pure-Kotlin R8 Launcher (~237 KB) & Settings (~253 KB)."],
  },
  stock: {
    boot: ["45+ s", 92, "Carrier splash screens, IPTV auth loops, and heavy background middleware."],
    ram: ["~210 MB free", 23, "ZTE SettingsService, SubTitleService, FusedLocation, and carrier daemons eat RAM."],
    ca: ["Expired 2016 CAs", 18, "Modern Let's Encrypt / Google Trust Services HTTPS streams fail handshake."],
    root: ["Locked / Bloated", 85, "No clean root policy, ad-heavy carrier launcher, no HDMI overscan tools."],
  },
};

const MODULES = {
  launcher: {
    kicker: "COM.AEX.TV.LAUNCHER · PURE KOTLIN + R8",
    title: "AEX Launcher v3.0 (~237 KB APK · 29 MB live PSS)",
    pill: "5 Activities",
    desc: "Fast 16:9 TV home screen with a lossless Bayer-dithered 1280x720 WebP backdrop (zero dark banding on older TV panels) and a 3-tier RGB_565 BannerManager capped at 2.5 MB LRU RAM.",
    items: [
      "LauncherActivity & AllAppsActivity: 4-column 16:9 cards, All/Recent/A-Z sorting, and live remote shortcut triggers.",
      "AppInfoActivity: Open, Force Stop, Clear Cache, Uninstall modal, Pin to Home, and Auto-Boot toggles.",
      "RamMonitorActivity: Live /proc/meminfo, ZRAM, S905X SoC temp, and running app killer.",
      "ApkInstallerActivity & PowerMenuDialog: Local /sdcard or USB APK sideload plus Sleep/Restart/Power Off.",
    ],
  },
  settings: {
    kicker: "COM.AEX.TV.SETTINGS · PURE KOTLIN + R8",
    title: "AEX Settings v3.0 (~253 KB APK · 6-Tab Rail)",
    pill: "6 Activities",
    desc: "Deterministic D-Pad settings shell built specifically for 10-foot remotes with Focus Parking so async refreshes never cause focus jumps.",
    items: [
      "NetworkSection & NetworkDiagnosticsActivity: Live Wi-Fi/Eth engine, Android 6 dumpsys wifi scan fallback, real MAC/subnet, ping parser, and Cloudflare/Google/AdGuard DNS switcher.",
      "HdmiCalibrationActivity & OverscanOverlay: Live safe-area overscan (90%-100%), sorted EDID modes with 10s auto-revert safety.",
      "StorageCacheActivity & RemoteMappingActivity: eMMC breakdown, batch cache cleaner, live IR keycode tester, and TV/F1-F4 shortcut mapper.",
      "OtaUpdateActivity & SystemSection: Offline/USB SHA-256 OTA scanner, live EN/ID switch, instant Timezone, persistent ADB Wi-Fi, and AEX Root toggle.",
    ],
  },
  aexsu: {
    kicker: "NATIVE/AEX-SU/AEXSU.C · STATIC ARMV7 C",
    title: "AEX Root Daemon (aexsu / aexsud v1.1 · 336 KB VmRSS)",
    pill: "SO_PEERCRED",
    desc: "Zero-dependency statically-linked C root daemon replacing SuperSU/Magisk bloat on 1 GB RAM Android 6 STBs.",
    items: [
      "Pre-fork SO_PEERCRED peer verification against /data/system/packages.list and /proc/<pid>/comm.",
      "Bounded concurrency (MAX_WORKERS=8), O_NOFOLLOW + fstat file guards, and SO_SNDTIMEO socket timeouts.",
      "Exact child exit-code propagation and clean AEX Settings policy controls.",
    ],
  },
  rom: {
    kicker: "DEVICES/B860H-V1 · OFFLINE EXT4 BUILDER & OTA",
    title: "B860H v1.1 ROM Builder, Flasher & Wi-Fi ADB OTA",
    pill: "loader.sh v3",
    desc: "Reproducible shell scripts that strip carrier bloat, inject 112 Mozilla 2026 Root CAs, wire the Zero-GMS TV suite, and keep bootloader recovery intact.",
    items: [
      "build-rom.sh: +56 MB /system headroom, strips 11 mobile-only packages & dead PicoTTS voices, keeps Bluetooth enabled.",
      "flash-rom.sh: USB 2 burning-mode flasher that preserves irremote_update in U-Boot environment.",
      "deploy-ota.sh: Atomic live Wi-Fi ADB update via /data/local/tmp and remounts /system read-only.",
    ],
  },
};

document.querySelectorAll(".cmp-btn").forEach((btn) => {
  btn.addEventListener("click", () => {
    const mode = MODES[btn.dataset.mode];
    if (!mode) return;
    document.querySelectorAll(".cmp-btn").forEach((b) => {
      const active = b === btn;
      b.classList.toggle("active", active);
      b.setAttribute("aria-selected", String(active));
    });
    for (const key of ["boot", "ram", "ca", "root"]) {
      const [val, pct, desc] = mode[key];
      document.getElementById(`m-${key}`).textContent = val;
      document.getElementById(`b-${key}`).style.width = `${pct}%`;
      document.getElementById(`d-${key}`).textContent = desc;
    }
  });
});

document.querySelectorAll(".mod-btn").forEach((btn) => {
  btn.addEventListener("click", () => {
    const mod = MODULES[btn.dataset.mod];
    if (!mod) return;
    document.querySelectorAll(".mod-btn").forEach((b) => {
      const active = b === btn;
      b.classList.toggle("active", active);
      b.setAttribute("aria-selected", String(active));
    });
    document.getElementById("mod-kicker").textContent = mod.kicker;
    document.getElementById("mod-title").textContent = mod.title;
    document.getElementById("mod-pill").textContent = mod.pill;
    document.getElementById("mod-desc").textContent = mod.desc;
    document.getElementById("mod-list").innerHTML = mod.items.map((x) => `<li>${x}</li>`).join("");
  });
});

document.querySelectorAll(".copy-btn").forEach((btn) => {
  btn.addEventListener("click", async () => {
    const target = document.getElementById(btn.dataset.copyTarget);
    if (!target) return;
    try {
      await navigator.clipboard.writeText(target.textContent);
      btn.textContent = "Copied";
      setTimeout(() => { btn.textContent = "Copy"; }, 1600);
    } catch {
      btn.textContent = "Select";
    }
  });
});

const menuToggle = document.getElementById("menu-toggle");
const navLinks = document.getElementById("nav-links");
if (menuToggle && navLinks) {
  menuToggle.addEventListener("click", () => {
    const open = navLinks.classList.toggle("open");
    menuToggle.setAttribute("aria-expanded", String(open));
  });
  navLinks.querySelectorAll("a").forEach((a) => {
    a.addEventListener("click", () => {
      navLinks.classList.remove("open");
      menuToggle.setAttribute("aria-expanded", "false");
    });
  });
}

// AEXDeck-style smooth ambient cursor spotlight & scroll reveal
const prefersReduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
const finePointer = window.matchMedia("(hover: hover) and (pointer: fine)").matches;
const ambientCursor = document.getElementById("ambient-cursor");
if (ambientCursor && !prefersReduced && finePointer) {
  let tx = 0, ty = 0, cx = 0, cy = 0, init = false, raf = null;
  const tick = () => {
    cx += (tx - cx) * 0.08;
    cy += (ty - cy) * 0.08;
    ambientCursor.style.setProperty("--cursor-x", `${cx.toFixed(1)}px`);
    ambientCursor.style.setProperty("--cursor-y", `${cy.toFixed(1)}px`);
    if (Math.abs(tx - cx) < 0.4 && Math.abs(ty - cy) < 0.4) { raf = null; return; }
    raf = requestAnimationFrame(tick);
  };
  window.addEventListener("pointermove", (e) => {
    tx = e.clientX; ty = e.clientY;
    if (!init) { cx = tx; cy = ty; init = true; }
    ambientCursor.classList.add("is-visible");
    if (!raf) raf = requestAnimationFrame(tick);
  });
  document.documentElement.addEventListener("pointerleave", () => ambientCursor.classList.remove("is-visible"));
}
const reveals = document.querySelectorAll("[data-reveal]");
if (reveals.length) {
  if (prefersReduced || !("IntersectionObserver" in window)) {
    reveals.forEach((el) => el.classList.add("is-visible"));
  } else {
    const io = new IntersectionObserver((entries) => {
      entries.forEach((en) => { if (en.isIntersecting) { en.target.classList.add("is-visible"); io.unobserve(en.target); } });
    }, { threshold: 0.12 });
    reveals.forEach((el) => io.observe(el));
  }
}
