package com.aex.tv.settings;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * AEX Settings v2.0 — Async Application Manager:
 * - Loads installed packages + labels + real app icons off the UI thread (zero lag)
 * - Custom AEX Midnight action picker & destructive confirmation modals
 * - Checks actual root exit code so toasts accurately report success/failure
 */
public final class AppsSection {
    private static final class AppItem {
        final String pkg;
        final String label;
        final String version;
        final boolean isSystem;
        final Drawable icon;

        AppItem(String pkg, String label, String version, boolean isSystem, Drawable icon) {
            this.pkg = pkg;
            this.label = label;
            this.version = version;
            this.isSystem = isSystem;
            this.icon = icon;
        }
    }

    private final Context ctx;
    private final PackageManager pm;
    private final Runnable onRefresh;
    private final Runnable onFocusRewire;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean showSystem = false;
    private int loadGeneration = 0;

    public AppsSection(Context ctx, Runnable onRefresh, Runnable onFocusRewire) {
        this.ctx = ctx;
        this.pm = ctx.getPackageManager();
        this.onRefresh = onRefresh;
        this.onFocusRewire = onFocusRewire;
    }

    public void render(LinearLayout container) {
        container.addView(SettingsTheme.sectionTitle(ctx,
                AexStrings.t("Applications", "Aplikasi")));
        container.addView(SettingsTheme.sectionSubtitle(ctx,
                AexStrings.t("Manage installed apps, clear cache/data, force stop, or uninstall.",
                        "Kelola aplikasi terpasang, bersihkan cache/data, paksa berhenti, atau hapus.")));

        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("App Filter", "Filter Aplikasi"),
                showSystem
                        ? AexStrings.t("Showing all installed & system apps", "Menampilkan semua aplikasi & sistem")
                        : AexStrings.t("Showing user-installed apps only", "Menampilkan aplikasi pengguna saja"),
                showSystem ? AexStrings.t("ALL", "SEMUA") : AexStrings.t("USER", "PENGGUNA"),
                SettingsTheme.ACCENT_CYAN,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showSystem = !showSystem;
                        onRefresh.run();
                    }
                }));

        final LinearLayout listSlot = new LinearLayout(ctx);
        listSlot.setOrientation(LinearLayout.VERTICAL);
        listSlot.addView(SettingsTheme.groupHeader(ctx,
                AexStrings.t("LOADING APPS...", "MEMUAT APLIKASI...")));
        container.addView(listSlot);

        final int gen = ++loadGeneration;
        final boolean includeSys = showSystem;

        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<AppItem> loaded = loadInstalled(includeSys);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!RootShell.isUiAlive(ctx) || gen != loadGeneration) return;
                        if (!listSlot.isAttachedToWindow()) return;
                        populateList(listSlot, loaded);
                        if (onFocusRewire != null) onFocusRewire.run();
                    }
                });
            }
        }).start();
    }

    private List<AppItem> loadInstalled(boolean includeSys) {
        List<AppItem> out = new ArrayList<AppItem>();
        try {
            List<PackageInfo> pkgs = pm.getInstalledPackages(0);
            for (PackageInfo pi : pkgs) {
                if (pi.applicationInfo == null) continue;
                boolean isSys = (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                if (!includeSys && isSys) continue;
                String label = String.valueOf(pi.applicationInfo.loadLabel(pm));
                String ver = pi.versionName != null ? ("v" + pi.versionName) : "";
                Drawable icon = null;
                try { icon = pi.applicationInfo.loadIcon(pm); } catch (Throwable ignored) {}
                out.add(new AppItem(pi.packageName, label, ver, isSys, icon));
            }
            Collections.sort(out, new Comparator<AppItem>() {
                @Override
                public int compare(AppItem a, AppItem b) {
                    return a.label.compareToIgnoreCase(b.label);
                }
            });
        } catch (Throwable ignored) {}
        return out;
    }

    private void populateList(LinearLayout listSlot, List<AppItem> items) {
        listSlot.removeAllViews();
        listSlot.addView(SettingsTheme.groupHeader(ctx,
                AexStrings.t("INSTALLED", "TERPASANG") + " (" + items.size() + ")"));

        if (items.isEmpty()) {
            listSlot.addView(SettingsTheme.actionRow(
                    ctx,
                    AexStrings.t("No user apps installed", "Belum ada aplikasi pengguna"),
                    AexStrings.t("Switch App Filter above to view system apps", "Ubah Filter Aplikasi di atas untuk melihat app sistem"),
                    null,
                    SettingsTheme.TEXT_MUTED,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { showSystem = true; onRefresh.run(); }
                    }));
            return;
        }

        for (int i = 0; i < items.size(); i++) {
            final AppItem item = items.get(i);
            if (i > 0) listSlot.addView(SettingsTheme.divider(ctx));

            listSlot.addView(SettingsTheme.actionRow(
                    ctx,
                    item.icon,
                    item.label,
                    item.pkg + (item.version.isEmpty() ? "" : "  •  " + item.version),
                    item.isSystem ? AexStrings.t("SYSTEM", "SISTEM") : AexStrings.t("APP", "APP"),
                    item.isSystem ? SettingsTheme.TEXT_SECONDARY : SettingsTheme.ACCENT_BLUE,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showAppActions(item);
                        }
                    }));
        }
    }

    private boolean isProtectedAexCore(String pkg) {
        return "com.aex.tv.settings".equals(pkg) || "com.aex.tv.launcher".equals(pkg);
    }

    private void showAppActions(final AppItem item) {
        if (!RootShell.isValidPackageName(item.pkg)) return;

        final List<String> labels = new ArrayList<String>();
        final List<Runnable> actions = new ArrayList<Runnable>();
        final boolean protectedCore = isProtectedAexCore(item.pkg);

        final Intent launch = pm.getLaunchIntentForPackage(item.pkg);
        if (launch != null && !"com.aex.tv.settings".equals(item.pkg)) {
            labels.add(AexStrings.t("Open App", "Buka Aplikasi"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    try {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(launch);
                    } catch (Throwable ignored) {}
                }
            });
        }

        if (!protectedCore) {
            labels.add(AexStrings.t("Force Stop", "Paksa Berhenti"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    RootShell.execAsync("am force-stop " + item.pkg, new RootShell.Callback() {
                        @Override
                        public void onResult(int code, String out) {
                            if (!RootShell.isUiAlive(ctx)) return;
                            Toast.makeText(ctx,
                                    code == 0 ? (item.label + " " + AexStrings.t("stopped", "dihentikan"))
                                            : AexStrings.t("Failed to stop app", "Gagal menghentikan aplikasi"),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });
        }

        labels.add(AexStrings.t("Clear Cache", "Hapus Cache"));
        actions.add(new Runnable() {
            @Override
            public void run() {
                RootShell.execAsync("rm -rf /data/data/" + item.pkg + "/cache/* /data/data/" + item.pkg + "/code_cache/*",
                        new RootShell.Callback() {
                            @Override
                            public void onResult(int code, String out) {
                                if (!RootShell.isUiAlive(ctx)) return;
                                Toast.makeText(ctx,
                                        code == 0 ? AexStrings.t("Cache cleared", "Cache dibersihkan")
                                                : AexStrings.t("Failed to clear cache", "Gagal membersihkan cache"),
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });

        if (!protectedCore) {
            labels.add(AexStrings.t("Clear Data", "Hapus Data"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    AexDialog.showConfirm(
                            ctx,
                            AexStrings.t("Clear App Data?", "Hapus Data Aplikasi?"),
                            AexStrings.t("All saved accounts and settings for " + item.label + " will be erased.",
                                    "Semua data dan pengaturan tersimpan milik " + item.label + " akan dihapus."),
                            AexStrings.t("Clear Data", "Hapus Data"),
                            true,
                            new Runnable() {
                                @Override
                                public void run() {
                                    RootShell.execAsync("pm clear " + item.pkg, new RootShell.Callback() {
                                        @Override
                                        public void onResult(int code, String out) {
                                            if (!RootShell.isUiAlive(ctx)) return;
                                            Toast.makeText(ctx,
                                                    code == 0 ? AexStrings.t("Data cleared", "Data dibersihkan")
                                                            : AexStrings.t("Failed to clear data", "Gagal menghapus data"),
                                                    Toast.LENGTH_SHORT).show();
                                        }
                                    });
                                }
                            });
                }
            });
        }

        if (!item.isSystem) {
            labels.add(AexStrings.t("Uninstall", "Hapus Aplikasi"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    AexDialog.showConfirm(
                            ctx,
                            AexStrings.t("Uninstall App?", "Hapus Aplikasi?"),
                            AexStrings.t("Remove " + item.label + " from this STB?",
                                    "Hapus " + item.label + " dari STB ini?"),
                            AexStrings.t("Uninstall", "Hapus"),
                            true,
                            new Runnable() {
                                @Override
                                public void run() {
                                    RootShell.execAsync("pm uninstall " + item.pkg, new RootShell.Callback() {
                                        @Override
                                        public void onResult(int code, String out) {
                                            if (!RootShell.isUiAlive(ctx)) return;
                                            Toast.makeText(ctx,
                                                    code == 0 ? (item.label + " " + AexStrings.t("uninstalled", "dihapus"))
                                                            : AexStrings.t("Uninstall failed", "Gagal menghapus aplikasi"),
                                                    Toast.LENGTH_SHORT).show();
                                            onRefresh.run();
                                        }
                                    });
                                }
                            });
                }
            });
        }

        AexDialog.showPicker(ctx, item.label, item.pkg,
                labels.toArray(new String[0]), -1, new AexDialog.OnPickListener() {
                    @Override
                    public void onPick(int which) {
                        actions.get(which).run();
                    }
                });
    }
}
