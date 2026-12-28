package com.aex.tv.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Installed application manager: Open, Force Stop, Clear Cache/Data, Uninstall. */
public final class AppsSection {
    private final Context ctx;
    private final PackageManager pm;
    private final Runnable onRefresh;
    private boolean showSystem = false;

    public AppsSection(Context ctx, Runnable onRefresh) {
        this.ctx = ctx;
        this.pm = ctx.getPackageManager();
        this.onRefresh = onRefresh;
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

        List<PackageInfo> pkgs = pm.getInstalledPackages(0);
        List<PackageInfo> filtered = new ArrayList<PackageInfo>();
        for (PackageInfo pi : pkgs) {
            if (pi.applicationInfo == null) continue;
            boolean isSys = (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (!showSystem && isSys) continue;
            filtered.add(pi);
        }

        Collections.sort(filtered, new Comparator<PackageInfo>() {
            @Override
            public int compare(PackageInfo a, PackageInfo b) {
                String la = String.valueOf(a.applicationInfo.loadLabel(pm));
                String lb = String.valueOf(b.applicationInfo.loadLabel(pm));
                return la.compareToIgnoreCase(lb);
            }
        });

        container.addView(SettingsTheme.groupHeader(ctx,
                AexStrings.t("INSTALLED", "TERPASANG") + " (" + filtered.size() + ")"));

        if (filtered.isEmpty()) {
            container.addView(SettingsTheme.actionRow(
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

        for (final PackageInfo pi : filtered) {
            final String pkg = pi.packageName;
            final String label = String.valueOf(pi.applicationInfo.loadLabel(pm));
            final boolean isSys = (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            String ver = pi.versionName != null ? ("v" + pi.versionName) : "";

            container.addView(SettingsTheme.actionRow(
                    ctx,
                    label,
                    pkg + (ver.isEmpty() ? "" : "  •  " + ver),
                    isSys ? AexStrings.t("SYSTEM", "SISTEM") : AexStrings.t("APP", "APP"),
                    isSys ? SettingsTheme.TEXT_SECONDARY : SettingsTheme.ACCENT_BLUE,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showAppActions(label, pkg, isSys);
                        }
                    }));
        }
    }

    private void showAppActions(final String label, final String pkg, boolean isSys) {
        final List<String> items = new ArrayList<String>();
        final List<Runnable> actions = new ArrayList<Runnable>();

        final Intent launch = pm.getLaunchIntentForPackage(pkg);
        if (launch != null) {
            items.add(AexStrings.t("Open App", "Buka Aplikasi"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(launch);
                }
            });
        }

        items.add(AexStrings.t("Force Stop", "Paksa Berhenti"));
        actions.add(new Runnable() {
            @Override
            public void run() {
                RootShell.execAsync("am force-stop " + pkg, new RootShell.Callback() {
                    @Override
                    public void onResult(int code, String out) {
                        Toast.makeText(ctx, label + " " + AexStrings.t("stopped", "dihentikan"), Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });

        items.add(AexStrings.t("Clear Cache", "Hapus Cache"));
        actions.add(new Runnable() {
            @Override
            public void run() {
                RootShell.execAsync("rm -rf /data/data/" + pkg + "/cache/* /data/data/" + pkg + "/code_cache/*",
                        new RootShell.Callback() {
                            @Override
                            public void onResult(int code, String out) {
                                Toast.makeText(ctx, AexStrings.t("Cache cleared", "Cache dibersihkan"), Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });

        items.add(AexStrings.t("Clear Data", "Hapus Data"));
        actions.add(new Runnable() {
            @Override
            public void run() {
                RootShell.execAsync("pm clear " + pkg, new RootShell.Callback() {
                    @Override
                    public void onResult(int code, String out) {
                        Toast.makeText(ctx, AexStrings.t("Data cleared", "Data dibersihkan"), Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });

        if (!isSys) {
            items.add(AexStrings.t("Uninstall", "Hapus Aplikasi"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    RootShell.execAsync("pm uninstall " + pkg, new RootShell.Callback() {
                        @Override
                        public void onResult(int code, String out) {
                            Toast.makeText(ctx, label + " " + AexStrings.t("uninstalled", "dihapus"), Toast.LENGTH_SHORT).show();
                            onRefresh.run();
                        }
                    });
                }
            });
        }

        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(label)
                .setItems(items.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        actions.get(which).run();
                    }
                })
                .show();
    }
}
