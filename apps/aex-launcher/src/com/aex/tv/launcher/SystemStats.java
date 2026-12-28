package com.aex.tv.launcher;

import android.app.ActivityManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Environment;
import android.os.StatFs;

import java.util.Locale;

/** Hardened bilingual network, memory, storage & native su helpers for AEX Launcher. */
public final class SystemStats {
    public static final class NetStatus {
        public final boolean online;
        public final String title;
        public final String detail;

        public NetStatus(boolean online, String title, String detail) {
            this.online = online;
            this.title = title;
            this.detail = detail;
        }
    }

    private SystemStats() {}

    public static NetStatus getNetwork(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm != null ? cm.getActiveNetworkInfo() : null;
            if (ni != null && ni.isConnected()) {
                if (ni.getType() == ConnectivityManager.TYPE_WIFI) {
                    WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                    WifiInfo wi = wm != null ? wm.getConnectionInfo() : null;
                    String ssid = wi != null ? wi.getSSID() : null;
                    if (ssid != null) ssid = ssid.replace("\"", "").trim();
                    String name = (ssid != null && !ssid.isEmpty() && !"<unknown ssid>".equalsIgnoreCase(ssid))
                            ? ssid : "Wi-Fi";
                    String ip = wi != null ? formatIp(wi.getIpAddress()) : "";
                    return new NetStatus(true, name,
                            ip.isEmpty() ? AexLang.t("Wi-Fi Connected", "Wi-Fi Terhubung") : ip);
                }
                if (ni.getType() == ConnectivityManager.TYPE_ETHERNET) {
                    return new NetStatus(true, "Ethernet", AexLang.t("LAN Connected", "LAN Terhubung"));
                }
                return new NetStatus(true, "Online", AexLang.t("Connected", "Terhubung"));
            }
        } catch (Throwable ignored) {}
        return new NetStatus(false, "Offline", AexLang.t("Open Wi-Fi Settings", "Buka Pengaturan Wi-Fi"));
    }

    public static String getRamSummary(Context ctx) {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return "RAM --";
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            long availMb = mi.availMem / (1024L * 1024L);
            long totalMb = mi.totalMem / (1024L * 1024L);
            return availMb + " / " + totalMb + " MB " + AexLang.t("free", "bebas");
        } catch (Throwable ignored) {
            return "RAM --";
        }
    }

    public static String getStorageSummary() {
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            long availBytes = sf.getAvailableBlocksLong() * sf.getBlockSizeLong();
            double availGb = availBytes / (1024.0 * 1024.0 * 1024.0);
            return String.format(Locale.US, "%.1f GB %s",
                    availGb, AexLang.t("Storage Free", "Penyimpanan Bebas"));
        } catch (Throwable ignored) {
            return "Storage --";
        }
    }

    public static void runSuCommand(final String cmd) {
        if (cmd == null || cmd.isEmpty()) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                Process p = null;
                try {
                    p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
                    p.waitFor();
                } catch (Throwable ignored) {
                } finally {
                    if (p != null) p.destroy();
                }
            }
        }).start();
    }

    private static String formatIp(int ip) {
        if (ip == 0) return "";
        return (ip & 0xFF) + "." + ((ip >> 8) & 0xFF) + "." + ((ip >> 16) & 0xFF) + "." + ((ip >> 24) & 0xFF);
    }
}
