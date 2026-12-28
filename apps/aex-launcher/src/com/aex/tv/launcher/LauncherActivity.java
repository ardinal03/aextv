package com.aex.tv.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * AEX Launcher v2.0 — Ultra-clean Apple TV / tvOS inspired modern TV launcher.
 * Zero borders/boxes, dynamic adaptive color backdrop, full-bleed 16:10 vivid tiles.
 */
public class LauncherActivity extends Activity {
    private static final int COLUMNS = 5;

    private AppRepository repo;
    private Handler handler;

    private AdaptiveBackdropView backdropView;
    private ImageView wifiIconView;
    private TextView clockView;
    private TextView dateView;
    private LinearLayout gridContainer;
    private ScrollView scrollView;
    private View firstCard;
    private boolean hasRequestedInitialFocus = false;

    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.US);
    private SimpleDateFormat dateFmt = new SimpleDateFormat("EEE, dd MMM", Locale.US);

    private final Runnable clockTicker = new Runnable() {
        @Override
        public void run() {
            updateClockAndWifi();
            handler.postDelayed(this, 15000);
        }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadApps();
        }
    };

    private final BroadcastReceiver netReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateClockAndWifi();
        }
    };

    private final BroadcastReceiver langReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            AexLang.refresh();
            updateDateLocale();
            updateClockAndWifi();
            reloadApps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repo = new AppRepository(this);
        handler = new Handler(Looper.getMainLooper());

        setContentView(buildRootLayout());
        registerReceivers();
        updateDateLocale();
        updateClockAndWifi();
        reloadApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        AexLang.refresh();
        updateDateLocale();
        updateClockAndWifi();
        handler.removeCallbacks(clockTicker);
        handler.postDelayed(clockTicker, 15000);
    }

    private void updateDateLocale() {
        Locale loc = AexLang.isIndonesian() ? new Locale("id", "ID") : Locale.US;
        dateFmt = new SimpleDateFormat("EEE, dd MMM", loc);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(clockTicker);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(clockTicker);
        try { unregisterReceiver(pkgReceiver); } catch (Throwable ignored) {}
        try { unregisterReceiver(netReceiver); } catch (Throwable ignored) {}
        try { unregisterReceiver(langReceiver); } catch (Throwable ignored) {}
    }

    @Override
    public void onBackPressed() {
        if (firstCard != null) {
            firstCard.requestFocus();
            scrollView.smoothScrollTo(0, 0);
        }
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            showSystemMenuDialog();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    private void registerReceivers() {
        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pf.addDataScheme("package");
        registerReceiver(pkgReceiver, pf);

        IntentFilter nf = new IntentFilter();
        nf.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        nf.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        registerReceiver(netReceiver, nf);

        registerReceiver(langReceiver, new IntentFilter(AexLang.ACTION_LANG_CHANGED));
    }

    private View buildRootLayout() {
        FrameLayout root = new FrameLayout(this);

        // Layer 0: Dynamic Adaptive Color Backdrop
        backdropView = new AdaptiveBackdropView(this);
        root.addView(backdropView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 1: Ultra-Clean Floating Content
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipChildren(false);
        content.setClipToPadding(false);
        int padH = AexTheme.dp(this, 56);
        int padTop = AexTheme.dp(this, 34);
        int padBot = AexTheme.dp(this, 28);
        content.setPadding(padH, padTop, padH, padBot);

        // Minimalist floating header
        content.addView(buildMinimalHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Generous tvOS breathing space + scrollable 5-column vivid grid
        scrollView = new ScrollView(this);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setClipChildren(false);
        scrollView.setClipToPadding(false);

        gridContainer = new LinearLayout(this);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        gridContainer.setClipChildren(false);
        gridContainer.setClipToPadding(false);
        int gPadH = AexTheme.dp(this, 10);
        int gPadTop = AexTheme.dp(this, 44);
        int gPadBot = AexTheme.dp(this, 24);
        gridContainer.setPadding(gPadH, gPadTop, gPadH, gPadBot);

        scrollView.addView(gridContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        content.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        return root;
    }

    private View buildMinimalHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setClipChildren(false);
        header.setClipToPadding(false);

        // Left: Clean AEX TV wordmark
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);

        TextView aex = new TextView(this);
        aex.setText("AEX");
        aex.setTextColor(AexTheme.TEXT_PRIMARY);
        aex.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        aex.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        aex.setLetterSpacing(0.16f);
        brand.addView(aex);

        TextView tv = new TextView(this);
        tv.setText("TV");
        tv.setTextColor(AexTheme.BG_BASE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setBackground(AexTheme.brandBadge(this));
        tv.setPadding(AexTheme.dp(this, 7), AexTheme.dp(this, 2), AexTheme.dp(this, 7), AexTheme.dp(this, 2));
        LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tvLp.leftMargin = AexTheme.dp(this, 8);
        brand.addView(tv, tvLp);

        header.addView(brand, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Right: Subtle floating Wi-Fi icon + Settings icon + Clean Clock
        wifiIconView = new ImageView(this);
        wifiIconView.setImageDrawable(AexIcons.wifi(AexTheme.STATUS_OFFLINE));
        View wifiBtn = buildFloatingIconButton(wifiIconView, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SystemStats.NetStatus net = SystemStats.getNetwork(LauncherActivity.this);
                Toast.makeText(LauncherActivity.this,
                        net.online ? (net.title + " (" + net.detail + ")") : "Wi-Fi Offline",
                        Toast.LENGTH_SHORT).show();
                repo.openStbSettings();
            }
        });
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                AexTheme.dp(this, 40), AexTheme.dp(this, 40));
        wLp.rightMargin = AexTheme.dp(this, 6);
        header.addView(wifiBtn, wLp);

        ImageView gearIv = new ImageView(this);
        gearIv.setImageDrawable(AexIcons.settings(0xCCF8FAFC));
        View gearBtn = buildFloatingIconButton(gearIv, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                repo.openStbSettings();
            }
        });
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                AexTheme.dp(this, 40), AexTheme.dp(this, 40));
        gLp.rightMargin = AexTheme.dp(this, 22);
        header.addView(gearBtn, gLp);

        // Clean modern Clock + subtle Date
        LinearLayout clockCol = new LinearLayout(this);
        clockCol.setOrientation(LinearLayout.VERTICAL);
        clockCol.setGravity(Gravity.END);

        clockView = new TextView(this);
        clockView.setTextColor(AexTheme.TEXT_PRIMARY);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25);
        clockView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clockView.setLetterSpacing(0.03f);
        clockCol.addView(clockView);

        dateView = new TextView(this);
        dateView.setTextColor(0x88E2E8F0);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        dateView.setLetterSpacing(0.04f);
        clockCol.addView(dateView);

        header.addView(clockCol);
        return header;
    }

    private View buildFloatingIconButton(ImageView iv, View.OnClickListener onClick) {
        final FrameLayout btn = new FrameLayout(this);
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);
        btn.setBackground(AexTheme.headerIconBg(this, false));

        int iconSize = AexTheme.dp(this, 22);
        btn.addView(iv, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
        btn.setOnClickListener(onClick);
        btn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                btn.setBackground(AexTheme.headerIconBg(LauncherActivity.this, hasFocus));
                v.animate()
                        .scaleX(hasFocus ? 1.10f : 1.0f)
                        .scaleY(hasFocus ? 1.10f : 1.0f)
                        .setDuration(130)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
                if (hasFocus) {
                    backdropView.setAccentColor(AexTheme.ACCENT_BLUE, true);
                }
            }
        });
        return btn;
    }

    private void updateClockAndWifi() {
        if (isFinishing() || isDestroyed()) return;
        Date now = new Date();
        if (clockView != null) clockView.setText(timeFmt.format(now));
        if (dateView != null) dateView.setText(dateFmt.format(now));

        SystemStats.NetStatus net = SystemStats.getNetwork(this);
        if (wifiIconView != null) {
            wifiIconView.setImageDrawable(AexIcons.wifi(
                    net.online ? 0xEEF8FAFC : AexTheme.STATUS_OFFLINE));
        }
    }

    private int computeCardHeightPx() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int totalPad = AexTheme.dp(this, 56 * 2 + 10 * 2);
        int gapTotal = AexTheme.dp(this, 26) * (COLUMNS - 1);
        int cardWidth = Math.max(AexTheme.dp(this, 160), (dm.widthPixels - totalPad - gapTotal) / COLUMNS);
        // True 16:10 widescreen TV card proportion
        return Math.round(cardWidth * 0.625f);
    }

    private void reloadApps() {
        if (isFinishing() || isDestroyed() || gridContainer == null) return;
        List<AppEntry> apps = repo.loadApps(false);
        gridContainer.removeAllViews();
        firstCard = null;

        if (apps.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(AexLang.t("No applications installed.", "Belum ada aplikasi terpasang."));
            empty.setTextColor(AexTheme.TEXT_MUTED);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            gridContainer.addView(empty);
            return;
        }

        int gapH = AexTheme.dp(this, 26);
        int gapV = AexTheme.dp(this, 30);
        int cardH = computeCardHeightPx();
        int rows = (apps.size() + COLUMNS - 1) / COLUMNS;

        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setClipChildren(false);
            row.setClipToPadding(false);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.bottomMargin = gapV;

            for (int c = 0; c < COLUMNS; c++) {
                int idx = r * COLUMNS + c;
                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (c < COLUMNS - 1) cellLp.rightMargin = gapH;

                if (idx < apps.size()) {
                    final AppEntry entry = apps.get(idx);
                    TvCardView card = new TvCardView(this, entry, cardH, new TvCardView.OnFocusCallback() {
                        @Override
                        public void onCardFocused(AppEntry focused) {
                            backdropView.setAccentColor(focused.colors.backdropTint, true);
                        }
                    });
                    card.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (!repo.launchApp(entry)) {
                                Toast.makeText(LauncherActivity.this,
                                        AexLang.t("Failed to open ", "Gagal membuka ") + entry.label,
                                        Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                    card.setOnLongClickListener(new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            showAppOptionsDialog(entry);
                            return true;
                        }
                    });
                    card.setOnKeyListener(new View.OnKeyListener() {
                        @Override
                        public boolean onKey(View v, int keyCode, KeyEvent event) {
                            if (keyCode == KeyEvent.KEYCODE_MENU && event.getAction() == KeyEvent.ACTION_UP) {
                                showAppOptionsDialog(entry);
                                return true;
                            }
                            return false;
                        }
                    });

                    if (firstCard == null) {
                        firstCard = card;
                        backdropView.setAccentColor(entry.colors.backdropTint, false);
                    }
                    row.addView(card, cellLp);
                } else {
                    View spacer = new View(this);
                    spacer.setFocusable(false);
                    row.addView(spacer, cellLp);
                }
            }
            gridContainer.addView(row, rowLp);
        }

        if (firstCard != null) {
            firstCard.post(new Runnable() {
                @Override
                public void run() {
                    if (firstCard != null && (!hasRequestedInitialFocus || getCurrentFocus() == null)) {
                        hasRequestedInitialFocus = true;
                        firstCard.requestFocus();
                    }
                }
            });
        }
    }

    private void showAppOptionsDialog(final AppEntry entry) {
        final List<String> labels = new ArrayList<String>();
        final List<Runnable> actions = new ArrayList<Runnable>();

        labels.add(entry.isPinned ? AexLang.t("Unpin", "Lepas Pin") : AexLang.t("Pin to Top", "Pin ke Awal"));
        actions.add(new Runnable() {
            @Override
            public void run() {
                repo.togglePin(entry.packageName);
                reloadApps();
            }
        });

        labels.add(AexLang.t("App Info", "Info Aplikasi"));
        actions.add(new Runnable() {
            @Override
            public void run() {
                try {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    i.setData(Uri.parse("package:" + entry.packageName));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Throwable ignored) {}
            }
        });

        labels.add(AexLang.t("Hide", "Sembunyikan"));
        actions.add(new Runnable() {
            @Override
            public void run() {
                repo.hideApp(entry.packageName);
                reloadApps();
            }
        });

        if (!entry.isSystemApp) {
            labels.add(AexLang.t("Uninstall", "Hapus Aplikasi"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    try {
                        Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + entry.packageName));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                    } catch (Throwable ignored) {}
                }
            });
        }

        if (!repo.getHidden().isEmpty()) {
            labels.add(AexLang.t("Show All Hidden Apps", "Tampilkan Semua Aplikasi Tersembunyi"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repo.unhideAll();
                    reloadApps();
                }
            });
        }

        labels.add(AexLang.t("Restart STB", "Restart STB"));
        actions.add(new Runnable() {
            @Override
            public void run() {
                confirmPowerAction(
                        AexLang.t("Restart STB?", "Restart STB?"),
                        AexLang.t("Restarting STB...", "Me-restart STB..."),
                        "reboot");
            }
        });

        labels.add(AexLang.t("Power Off", "Matikan STB"));
        actions.add(new Runnable() {
            @Override
            public void run() {
                confirmPowerAction(
                        AexLang.t("Power Off STB?", "Matikan STB?"),
                        AexLang.t("Powering off...", "Mematikan STB..."),
                        "reboot -p");
            }
        });

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(entry.label)
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        actions.get(which).run();
                    }
                })
                .show();
    }

    private void showSystemMenuDialog() {
        final List<String> labels = new ArrayList<String>();
        final List<Runnable> actions = new ArrayList<Runnable>();

        labels.add(AexLang.t("AEX Settings", "Pengaturan AEX"));
        actions.add(new Runnable() {
            @Override public void run() { repo.openStbSettings(); }
        });

        if (!repo.getHidden().isEmpty()) {
            labels.add(AexLang.t("Show All Hidden Apps", "Tampilkan Semua Aplikasi Tersembunyi"));
            actions.add(new Runnable() {
                @Override public void run() { repo.unhideAll(); reloadApps(); }
            });
        }

        labels.add(AexLang.t("Restart STB", "Restart STB"));
        actions.add(new Runnable() {
            @Override public void run() {
                confirmPowerAction(
                        AexLang.t("Restart STB?", "Restart STB?"),
                        AexLang.t("Restarting STB...", "Me-restart STB..."),
                        "reboot");
            }
        });

        labels.add(AexLang.t("Power Off", "Matikan STB"));
        actions.add(new Runnable() {
            @Override public void run() {
                confirmPowerAction(
                        AexLang.t("Power Off STB?", "Matikan STB?"),
                        AexLang.t("Powering off...", "Mematikan STB..."),
                        "reboot -p");
            }
        });

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("AEX TV")
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        actions.get(which).run();
                    }
                })
                .show();
    }

    private void confirmPowerAction(String title, final String toastMsg, final String cmd) {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(title)
                .setMessage(AexLang.t("Confirm power action on this STB.", "Konfirmasi aksi daya pada STB ini."))
                .setPositiveButton(AexLang.t("Confirm", "Lanjutkan"), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Toast.makeText(LauncherActivity.this, toastMsg, Toast.LENGTH_SHORT).show();
                        SystemStats.runSuCommand(cmd);
                    }
                })
                .setNegativeButton(AexLang.t("Cancel", "Batal"), null)
                .show();
    }
}
