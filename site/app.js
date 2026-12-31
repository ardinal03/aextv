(() => {
  'use strict';

  // Mobile navigation toggle
  const menuToggle = document.getElementById('menu-toggle');
  const navLinks = document.getElementById('nav-links');
  const siteHeader = document.querySelector('.site-header');

  if (menuToggle && navLinks) {
    const closeMenu = () => {
      navLinks.classList.remove('open');
      menuToggle.setAttribute('aria-expanded', 'false');
    };

    menuToggle.addEventListener('click', () => {
      const expanded = navLinks.classList.toggle('open');
      menuToggle.setAttribute('aria-expanded', expanded ? 'true' : 'false');
    });

    navLinks.querySelectorAll('a').forEach((link) => {
      link.addEventListener('click', closeMenu);
    });

    document.addEventListener('click', (event) => {
      if (navLinks.classList.contains('open') && siteHeader && !siteHeader.contains(event.target)) {
        closeMenu();
      }
    });

    document.addEventListener('keydown', (event) => {
      if (event.key === 'Escape' && navLinks.classList.contains('open')) {
        closeMenu();
        menuToggle.focus();
      }
    });

    const desktopMedia = window.matchMedia('(min-width: 721px)');
    if (desktopMedia.addEventListener) {
      desktopMedia.addEventListener('change', (e) => { if (e.matches) closeMenu(); });
    }
  }

  const prefersReducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const hasFinePointer = window.matchMedia('(hover: hover) and (pointer: fine)').matches;

  // Soft cursor spotlight
  const ambientCursor = document.getElementById('ambient-cursor');
  if (ambientCursor && !prefersReducedMotion && hasFinePointer) {
    let tx = 0, ty = 0, cx = 0, cy = 0, init = false, raf = null;
    const tick = () => {
      cx += (tx - cx) * 0.08;
      cy += (ty - cy) * 0.08;
      ambientCursor.style.setProperty('--cursor-x', `${cx.toFixed(1)}px`);
      ambientCursor.style.setProperty('--cursor-y', `${cy.toFixed(1)}px`);
      if (Math.abs(tx - cx) < 0.4 && Math.abs(ty - cy) < 0.4) { raf = null; return; }
      raf = window.requestAnimationFrame(tick);
    };
    window.addEventListener('pointermove', (e) => {
      tx = e.clientX; ty = e.clientY;
      if (!init) { cx = tx; cy = ty; init = true; }
      ambientCursor.classList.add('is-visible');
      if (raf === null) raf = window.requestAnimationFrame(tick);
    });
    const hide = () => ambientCursor.classList.remove('is-visible');
    document.documentElement.addEventListener('pointerleave', hide);
    window.addEventListener('blur', hide);
  }

  // Headline rotator ("fast" <-> "clean")
  const rotator = document.getElementById('device-rotator');
  if (rotator && !prefersReducedMotion) {
    const items = Array.from(rotator.querySelectorAll('.rotator-item'));
    if (items.length >= 2) {
      let activeIndex = 0;
      let timer = null;
      const step = () => {
        const prev = items[activeIndex];
        const nextIndex = (activeIndex + 1) % items.length;
        const next = items[nextIndex];
        next.classList.remove('is-exiting');
        prev.classList.remove('is-active');
        prev.classList.add('is-exiting');
        prev.setAttribute('aria-hidden', 'true');
        next.classList.add('is-active');
        next.removeAttribute('aria-hidden');
        activeIndex = nextIndex;
        window.setTimeout(() => {
          prev.classList.add('no-transition');
          prev.classList.remove('is-exiting');
          void prev.offsetWidth;
          prev.classList.remove('no-transition');
        }, 560);
      };
      timer = window.setInterval(step, 3000);
      document.addEventListener('visibilitychange', () => {
        if (document.hidden) { window.clearInterval(timer); timer = null; }
        else if (!timer) { timer = window.setInterval(step, 3000); }
      });
    }
  }

  // Subtle 3D tilt on Hero STB emblem
  const heroStage = document.getElementById('hero-stage');
  if (heroStage && !prefersReducedMotion && hasFinePointer) {
    heroStage.addEventListener('pointermove', (e) => {
      const r = heroStage.getBoundingClientRect();
      if (!r.width || !r.height) return;
      const nx = (e.clientX - r.left) / r.width - 0.5;
      const ny = (e.clientY - r.top) / r.height - 0.5;
      heroStage.style.setProperty('--tilt-x', `${(-ny * 6).toFixed(2)}deg`);
      heroStage.style.setProperty('--tilt-y', `${(nx * 6).toFixed(2)}deg`);
    });
    heroStage.addEventListener('pointerleave', () => {
      heroStage.style.setProperty('--tilt-x', '0deg');
      heroStage.style.setProperty('--tilt-y', '0deg');
    });
  }

  // Stock vs AEX TV OS Benchmarks
  const MODES = {
    aex: {
      status: 'Hardened · Zero Carrier Bloat',
      boot: ['13.1 s', 28, 'Clean dark splash, smooth boot animation, and zero carrier auth loops.'],
      ram: ['560 MB free', 62, 'Low-RAM tuning, ZRAM swappiness=80, and 11 mobile-only services stripped.'],
      ca: ['112 Mozilla CAs', 96, 'ISRG Root X1/X2 and GTS Root R1–R4 installed so modern streaming TLS works.'],
      root: ['336 KB aexsud', 12, 'Static C root daemon plus pure-Kotlin R8 Launcher (~237 KB) and Settings (~253 KB).'],
    },
    stock: {
      status: 'Stock Carrier Firmware',
      boot: ['45+ s', 92, 'Carrier splash screens, IPTV auth loops, and heavy background middleware.'],
      ram: ['~210 MB free', 23, 'ZTE SettingsService, SubTitleService, FusedLocation, and carrier daemons eat RAM.'],
      ca: ['Expired 2016 CAs', 18, 'Modern Let\'s Encrypt and Google Trust Services HTTPS streams fail handshake.'],
      root: ['Locked / Bloated', 85, 'No clean root policy, ad-heavy carrier launcher, and no HDMI overscan tools.'],
    },
  };

  const cmpShell = document.querySelector('.cmp-shell');
  const cmpStatus = document.getElementById('cmp-status');
  const cmpTabs = Array.from(document.querySelectorAll('.cmp-tab'));

  cmpTabs.forEach((tab) => {
    tab.addEventListener('click', () => {
      const id = tab.dataset.mode;
      const mode = MODES[id];
      if (!mode) return;
      cmpTabs.forEach((t) => {
        const active = t === tab;
        t.classList.toggle('is-active', active);
        t.setAttribute('aria-selected', active ? 'true' : 'false');
      });
      if (cmpShell) cmpShell.classList.toggle('is-stock', id === 'stock');
      if (cmpStatus) {
        cmpStatus.textContent = mode.status;
        cmpStatus.classList.toggle('is-stock', id === 'stock');
      }
      ['boot', 'ram', 'ca', 'root'].forEach((key) => {
        const [val, pct, desc] = mode[key];
        const mEl = document.getElementById(`m-${key}`);
        const bEl = document.getElementById(`b-${key}`);
        const dEl = document.getElementById(`d-${key}`);
        if (mEl) mEl.textContent = val;
        if (bEl) bEl.style.width = `${pct}%`;
        if (dEl) dEl.textContent = desc;
      });
    });
  });

  // Interactive 3-Node System Stack
  const STAGE_NODES = {
    shell: {
      kicker: 'LAUNCHER & SETTINGS',
      title: '237 KB Launcher and 253 KB Settings built strictly for 10-foot remotes',
      desc: 'Fast 16:9 home screen with a Bayer-dithered dark backdrop (zero color banding on older TVs), 2.5 MB LRU banner cache, and deterministic Focus Parking across all settings tabs.',
      points: [
        'Built-in RAM monitor, S905X temperature readout, and local USB/sdcard APK sideloader',
        'Live HDMI safe-area overscan (90%–100%) and EDID mode picker with 10s auto-revert',
        'Remote keycode mapper, Wi-Fi/Ethernet diagnostics, and Cloudflare/AdGuard DNS switcher',
      ],
    },
    aexsu: {
      kicker: 'AEX ROOT DAEMON (AEXSU)',
      title: '336 KB static C root daemon replacing heavy Magisk or SuperSU stacks',
      desc: 'Zero-dependency statically-linked ARMv7 C daemon engineered for 1 GB RAM Android 6 STBs with strict per-caller verification and clean policy toggles inside AEX Settings.',
      points: [
        'Pre-fork SO_PEERCRED verification against packages.list and /proc/<pid>/comm',
        'Bounded worker concurrency (MAX_WORKERS=8) and O_NOFOLLOW file guards',
        'Socket timeouts and exact child exit-code propagation',
      ],
    },
    rom: {
      kicker: 'B860H ROM & LIVE OTA',
      title: 'Reproducible ext4 ROM scripts, USB burning flasher, and Wi-Fi ADB OTA',
      desc: 'Shell scripts strip carrier bloat, inject 112 current Mozilla Root CAs, wire the Zero-GMS TV suite, and preserve U-Boot IR remote configuration on flash.',
      points: [
        '+56 MB /system headroom by stripping 11 mobile-only services while keeping Bluetooth',
        'USB burning-mode flasher preserves irremote_update in U-Boot environment',
        'Atomic live Wi-Fi ADB OTA remounts /system read-only automatically',
      ],
    },
  };

  const nodeBtns = Array.from(document.querySelectorAll('[data-stage-node]'));
  const dKicker = document.getElementById('stage-detail-kicker');
  const dTitle = document.getElementById('stage-detail-title');
  const dDesc = document.getElementById('stage-detail-desc');
  const dList = document.getElementById('stage-detail-highlights');

  nodeBtns.forEach((btn) => {
    btn.addEventListener('click', () => {
      const data = STAGE_NODES[btn.dataset.stageNode];
      if (!data) return;
      nodeBtns.forEach((b) => {
        const active = b === btn;
        b.classList.toggle('is-selected', active);
        b.setAttribute('aria-selected', active ? 'true' : 'false');
      });
      if (dKicker) dKicker.textContent = data.kicker;
      if (dTitle) dTitle.textContent = data.title;
      if (dDesc) dDesc.textContent = data.desc;
      if (dList) dList.innerHTML = data.points.map((p) => `<li>${p}</li>`).join('');
    });
  });

  // CLI Tabs + Copy
  const cliTabs = Array.from(document.querySelectorAll('.cli-tab'));
  const cliPanels = Array.from(document.querySelectorAll('.cli-code'));
  const copyBtn = document.getElementById('copy-active-code');

  cliTabs.forEach((tab) => {
    tab.addEventListener('click', () => {
      const target = tab.dataset.tab;
      cliTabs.forEach((t) => {
        const active = t === tab;
        t.classList.toggle('is-active', active);
        t.setAttribute('aria-selected', active ? 'true' : 'false');
      });
      cliPanels.forEach((p) => p.classList.toggle('is-active', p.id === `panel-${target}`));
    });
  });

  if (copyBtn) {
    copyBtn.addEventListener('click', async () => {
      const activePanel = document.querySelector('.cli-code.is-active');
      if (!activePanel) return;
      try {
        await navigator.clipboard.writeText(activePanel.textContent.trim());
        copyBtn.textContent = 'Copied';
        window.setTimeout(() => { copyBtn.textContent = 'Copy'; }, 1600);
      } catch (_err) {
        copyBtn.textContent = 'Select text';
      }
    });
  }

  // Floating Dock Visibility
  const heroSection = document.querySelector('.hero');
  const footerSection = document.getElementById('site-footer');
  const floatingDock = document.getElementById('floating-dock');

  if (floatingDock && 'IntersectionObserver' in window && (heroSection || footerSection)) {
    let heroVisible = Boolean(heroSection);
    let footerVisible = false;

    const syncDock = () => {
      const visible = !heroVisible && !footerVisible;
      floatingDock.classList.toggle('is-visible', visible);
      floatingDock.setAttribute('aria-hidden', visible ? 'false' : 'true');
      floatingDock.inert = !visible;
    };

    const dockObserver = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.target === heroSection) heroVisible = entry.isIntersecting;
          else if (entry.target === footerSection) footerVisible = entry.isIntersecting;
        });
        syncDock();
      },
      { threshold: 0.08 }
    );

    if (heroSection) dockObserver.observe(heroSection);
    if (footerSection) dockObserver.observe(footerSection);
  }

  // Navbar Scroll-Spy
  if (navLinks && 'IntersectionObserver' in window) {
    const sections = Array.from(document.querySelectorAll('main section[id]'));
    const navAnchors = Array.from(navLinks.querySelectorAll('a[href^="#"]'));
    if (sections.length && navAnchors.length) {
      const spy = new IntersectionObserver(
        (entries) => {
          entries.forEach((entry) => {
            if (!entry.isIntersecting) return;
            const id = `#${entry.target.id}`;
            navAnchors.forEach((a) => a.classList.toggle('active', a.getAttribute('href') === id));
          });
        },
        { rootMargin: '-35% 0px -55% 0px' }
      );
      sections.forEach((s) => spy.observe(s));
    }
  }

  // Gradual Scroll Fade Reveal & Soft Viewport Bottom Fade
  const revealEls = Array.from(document.querySelectorAll('[data-reveal]'));
  const bottomFade = document.getElementById('viewport-bottom-fade');

  if (revealEls.length && !prefersReducedMotion) {
    document.documentElement.classList.add('js-reveal');
  }

  if (revealEls.length || bottomFade) {
    let scrollRaf = null;

    const updateScrollFade = () => {
      scrollRaf = null;
      const vh = window.innerHeight || 800;
      const docHeight = document.documentElement.scrollHeight;
      const atBottom = window.scrollY + vh >= docHeight - 24;
      const canScroll = docHeight > vh + 32;

      if (bottomFade) {
        bottomFade.classList.toggle('is-hidden', !canScroll || atBottom);
      }

      if (!prefersReducedMotion && revealEls.length) {
        const startY = vh * 0.98;
        const endY = vh * 0.64;
        const span = Math.max(1, startY - endY);
        revealEls.forEach((el) => {
          if (atBottom) {
            el.style.setProperty('--reveal', '1');
            return;
          }
          const rect = el.getBoundingClientRect();
          const raw = Math.max(0, Math.min(1, (startY - rect.top) / span));
          const eased = raw * raw * (3 - 2 * raw);
          el.style.setProperty('--reveal', eased.toFixed(3));
        });
      }
    };

    const onScroll = () => {
      if (scrollRaf === null) scrollRaf = window.requestAnimationFrame(updateScrollFade);
    };

    updateScrollFade();
    window.addEventListener('scroll', onScroll, { passive: true });
    window.addEventListener('resize', onScroll, { passive: true });
  }
})();