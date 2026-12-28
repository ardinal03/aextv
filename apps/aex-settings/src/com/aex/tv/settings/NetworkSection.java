package com.aex.tv.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.net.DhcpInfo;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hardened Network & Wi-Fi settings panel:
 * - Live scan via WifiManager + root `dumpsys wifi` fallback (works on Android 6 even with Location off)
 * - Validated WPA-PSK password escaping & length checks
 * - Confirmation dialogs before forgetting networks
 */
public final class NetworkSection {
    private static final Pattern DUMPSYS_SCAN_LINE = Pattern.compile(
            "^\\s*([0-9a-fA-F:]{17})\\s+\\d+\\s+(-?\\d+)\\s+[0-9.+]+\\s+(.*?)\\s*(\\[.*)?$");
    private static final class WifiEntry {
        final String ssid;
        final int rssi;
        final boolean secured;

        WifiEntry(String ssid, int rssi, boolean secured) {
            this.ssid = ssid;
            this.rssi = rssi;
            this.secured = secured;
        }
    }

    private final Context ctx;
    private final WifiManager wifi;
    private final Runnable onRefresh;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private List<WifiEntry> fallbackEntries = new ArrayList<WifiEntry>();
    private boolean fallbackFetchInFlight = false;

    public NetworkSection(Context ctx, Runnable onRefresh) {
        this.ctx = ctx;
        this.wifi = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        this.onRefresh = onRefresh;
    }

    public void render(LinearLayout container) {
        container.addView(SettingsTheme.sectionTitle(ctx,
                AexStrings.t("Network & Wi-Fi", "Jaringan & Wi-Fi")));
        container.addView(SettingsTheme.sectionSubtitle(ctx,
                AexStrings.t("Manage wireless connection, scan nearby networks, and check IP address.",
                        "Atur koneksi nirkabel, pindai Wi-Fi sekitar, dan lihat alamat IP.")));

        final boolean enabled = wifi != null && wifi.isWifiEnabled();
        WifiInfo info = (wifi != null && enabled) ? wifi.getConnectionInfo() : null;
        String currentSsid = cleanSsid(info != null ? info.getSSID() : null);
        boolean connected = enabled && info != null && info.getNetworkId() != -1 && !currentSsid.isEmpty();

        container.addView(SettingsTheme.actionRow(
                ctx,
                "Wi-Fi",
                connected
                        ? AexStrings.t("Connected to ", "Terhubung ke ") + currentSsid
                        : (enabled ? AexStrings.t("Enabled — Not connected", "Aktif — Belum terhubung")
                        : AexStrings.t("Turned off", "Nonaktif")),
                enabled ? "ON" : "OFF",
                enabled ? SettingsTheme.STATUS_OK : SettingsTheme.TEXT_MUTED,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (wifi == null) return;
                        wifi.setWifiEnabled(!enabled);
                        Toast.makeText(ctx,
                                !enabled ? AexStrings.t("Enabling Wi-Fi...", "Mengaktifkan Wi-Fi...")
                                        : AexStrings.t("Disabling Wi-Fi...", "Mematikan Wi-Fi..."),
                                Toast.LENGTH_SHORT).show();
                        handler.postDelayed(safeRefresh(), 1300);
                    }
                }));

        if (connected) {
            DhcpInfo dhcp = wifi.getDhcpInfo();
            String ip = formatIp(info.getIpAddress());
            String gw = dhcp != null ? formatIp(dhcp.gateway) : "-";
            String detail = "IP: " + ip + "   •   Gateway: " + gw + "   •   " + info.getLinkSpeed() + " Mbps";
            final int netId = info.getNetworkId();
            final String ssidFinal = currentSsid;

            container.addView(SettingsTheme.actionRow(
                    ctx,
                    currentSsid,
                    detail,
                    AexStrings.t("CONNECTED", "TERHUBUNG"),
                    SettingsTheme.STATUS_OK,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showConnectedMenu(ssidFinal, netId);
                        }
                    }));
        }

        if (!enabled) return;

        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Scan Wi-Fi Networks", "Pindai Jaringan Wi-Fi"),
                AexStrings.t("Refresh available nearby wireless networks", "Segarkan daftar Wi-Fi di sekitar"),
                AexStrings.t("SCAN", "PINDAI"),
                SettingsTheme.ACCENT_CYAN,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        triggerScan();
                    }
                }));

        container.addView(SettingsTheme.groupHeader(ctx,
                AexStrings.t("AVAILABLE NETWORKS", "JARINGAN TERSEDIA")));

        List<WifiEntry> entries = collectNetworks(currentSsid);
        if (entries.isEmpty() && !fallbackFetchInFlight) {
            fetchWpaCliFallback(false);
        }

        if (entries.isEmpty()) {
            container.addView(SettingsTheme.actionRow(
                    ctx,
                    AexStrings.t("No other networks found", "Tidak ada jaringan lain ditemukan"),
                    AexStrings.t("Press Scan Wi-Fi Networks above to refresh", "Tekan Pindai Jaringan Wi-Fi di atas"),
                    null,
                    SettingsTheme.TEXT_MUTED,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { triggerScan(); }
                    }));
            return;
        }

        for (final WifiEntry entry : entries) {
            int level = WifiManager.calculateSignalLevel(entry.rssi, 4);
            String sig = (level >= 3 ? "████" : level == 2 ? "███░" : level == 1 ? "██░░" : "█░░░")
                    + (entry.secured ? "  WPA" : "  OPEN");

            container.addView(SettingsTheme.actionRow(
                    ctx,
                    entry.ssid,
                    entry.secured ? AexStrings.t("Secured network", "Dilindungi sandi")
                            : AexStrings.t("Open network", "Jaringan terbuka"),
                    sig,
                    SettingsTheme.ACCENT_BLUE,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (entry.secured) {
                                promptPasswordAndConnect(entry.ssid);
                            } else {
                                connectWifi(entry.ssid, null);
                            }
                        }
                    }));
        }
    }

    private void triggerScan() {
        try {
            wifi.startScan();
        } catch (Throwable ignored) {}
        Toast.makeText(ctx, AexStrings.t("Scanning...", "Memindai..."), Toast.LENGTH_SHORT).show();
        fetchWpaCliFallback(true);
    }

    private List<WifiEntry> collectNetworks(String currentSsid) {
        Map<String, WifiEntry> dedup = new LinkedHashMap<String, WifiEntry>();
        List<WifiEntry> all = new ArrayList<WifiEntry>();

        try {
            List<ScanResult> raw = wifi.getScanResults();
            if (raw != null) {
                for (ScanResult sr : raw) {
                    if (sr == null || sr.SSID == null) continue;
                    String s = sr.SSID.trim();
                    if (s.isEmpty() || s.equals(currentSsid)) continue;
                    all.add(new WifiEntry(s, sr.level, isSecured(sr.capabilities)));
                }
            }
        } catch (Throwable ignored) {}

        if (all.isEmpty() && !fallbackEntries.isEmpty()) {
            for (WifiEntry fe : fallbackEntries) {
                if (!fe.ssid.equals(currentSsid)) all.add(fe);
            }
        }

        Collections.sort(all, new Comparator<WifiEntry>() {
            @Override
            public int compare(WifiEntry a, WifiEntry b) {
                return Integer.compare(b.rssi, a.rssi);
            }
        });
        for (WifiEntry e : all) {
            if (!dedup.containsKey(e.ssid)) dedup.put(e.ssid, e);
        }
        return new ArrayList<WifiEntry>(dedup.values());
    }

    private void fetchWpaCliFallback(final boolean activeScan) {
        if (fallbackFetchInFlight) return;
        fallbackFetchInFlight = true;
        String dumpCmd = "if [ -x /system/xbin/busybox ]; then dumpsys wifi | /system/xbin/busybox sed -n '/Latest scan results:/,/^$/p'; else dumpsys wifi; fi";
        String cmd = activeScan ? ("sleep 1; " + dumpCmd) : dumpCmd;
        RootShell.execAsync(cmd, new RootShell.Callback() {
            @Override
            public void onResult(int code, String out) {
                fallbackFetchInFlight = false;
                if (!RootShell.isUiAlive(ctx)) return;
                List<WifiEntry> parsed = parseDumpsysScanResults(out);
                if (!parsed.isEmpty()) {
                    fallbackEntries = parsed;
                    onRefresh.run();
                } else if (activeScan) {
                    onRefresh.run();
                }
            }
        });
    }

    private static List<WifiEntry> parseDumpsysScanResults(String out) {
        List<WifiEntry> list = new ArrayList<WifiEntry>();
        if (out == null || out.isEmpty()) return list;
        String[] lines = out.split("\n");
        boolean inSection = false;
        for (String line : lines) {
            if (line == null) continue;
            if (line.contains("Latest scan results:")) {
                inSection = true;
                continue;
            }
            if (!inSection) continue;
            if (line.trim().isEmpty()) break;
            Matcher m = DUMPSYS_SCAN_LINE.matcher(line);
            if (!m.matches()) continue;
            String ssid = m.group(3) != null ? m.group(3).trim() : "";
            if (ssid.isEmpty() || ssid.startsWith("\\x00")) continue;
            int rssi = -80;
            try { rssi = Integer.parseInt(m.group(2).trim()); } catch (Throwable ignored) {}
            String flags = m.group(4) != null ? m.group(4) : "";
            list.add(new WifiEntry(ssid, rssi, isSecured(flags)));
        }
        return list;
    }

    private void showConnectedMenu(final String ssid, final int netId) {
        String[] items = new String[]{
                AexStrings.t("Disconnect", "Putuskan"),
                AexStrings.t("Forget Network", "Lupakan Jaringan")
        };
        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(ssid)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            wifi.disconnect();
                            handler.postDelayed(safeRefresh(), 800);
                        } else {
                            confirmForget(ssid, netId);
                        }
                    }
                })
                .show();
    }

    private void confirmForget(final String ssid, final int netId) {
        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(AexStrings.t("Forget Network?", "Lupakan Jaringan?"))
                .setMessage(AexStrings.t("Remove saved password for ", "Hapus sandi tersimpan untuk ") + ssid + "?")
                .setPositiveButton(AexStrings.t("Forget", "Lupakan"), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        wifi.disconnect();
                        wifi.removeNetwork(netId);
                        wifi.saveConfiguration();
                        handler.postDelayed(safeRefresh(), 800);
                    }
                })
                .setNegativeButton(AexStrings.t("Cancel", "Batal"), null)
                .show();
    }

    private void promptPasswordAndConnect(final String ssid) {
        final EditText input = new EditText(ctx);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        input.setHint(AexStrings.t("Enter Wi-Fi password (min 8 chars)", "Masukkan sandi Wi-Fi (min 8 karakter)"));

        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(ssid)
                .setView(input)
                .setPositiveButton(AexStrings.t("Connect", "Sambungkan"), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String pass = input.getText() != null ? input.getText().toString() : "";
                        if (pass.length() < 8 || pass.length() > 63) {
                            Toast.makeText(ctx,
                                    AexStrings.t("Password must be 8–63 characters", "Sandi harus 8–63 karakter"),
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        connectWifi(ssid, pass);
                    }
                })
                .setNegativeButton(AexStrings.t("Cancel", "Batal"), null)
                .show();
    }

    private void connectWifi(String ssid, String password) {
        try {
            String quotedSsid = quoteWifiString(ssid);
            List<WifiConfiguration> existing = wifi.getConfiguredNetworks();
            if (existing != null) {
                for (WifiConfiguration c : existing) {
                    if (c.SSID != null && c.SSID.equals(quotedSsid)) {
                        wifi.removeNetwork(c.networkId);
                    }
                }
            }

            WifiConfiguration cfg = new WifiConfiguration();
            cfg.SSID = quotedSsid;
            if (password != null && !password.isEmpty()) {
                cfg.preSharedKey = quoteWifiString(password);
                cfg.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK);
            } else {
                cfg.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
            }

            int netId = wifi.addNetwork(cfg);
            if (netId == -1) {
                Toast.makeText(ctx, AexStrings.t("Failed to save Wi-Fi config", "Gagal menyimpan konfigurasi Wi-Fi"),
                        Toast.LENGTH_SHORT).show();
                return;
            }
            wifi.disconnect();
            wifi.enableNetwork(netId, true);
            wifi.reconnect();
            wifi.saveConfiguration();
            Toast.makeText(ctx, AexStrings.t("Connecting to ", "Menyambungkan ke ") + ssid + "...",
                    Toast.LENGTH_SHORT).show();
            handler.postDelayed(safeRefresh(), 3000);
        } catch (Throwable e) {
            Toast.makeText(ctx, AexStrings.t("Wi-Fi error: ", "Gagal Wi-Fi: ") + e.getMessage(),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private Runnable safeRefresh() {
        return new Runnable() {
            @Override
            public void run() {
                if (RootShell.isUiAlive(ctx)) onRefresh.run();
            }
        };
    }

    private static String quoteWifiString(String raw) {
        String escaped = raw.replace("\\", "\\\\").replace("\"", "\\\"");
        return "\"" + escaped + "\"";
    }

    private static boolean isSecured(String caps) {
        if (caps == null) return false;
        return caps.contains("WPA") || caps.contains("WEP") || caps.contains("PSK") || caps.contains("EAP");
    }

    private static String cleanSsid(String raw) {
        if (raw == null) return "";
        String s = raw.replace("\"", "").trim();
        return "<unknown ssid>".equalsIgnoreCase(s) ? "" : s;
    }

    private static String formatIp(int ip) {
        if (ip == 0) return "-";
        return (ip & 0xFF) + "." + ((ip >> 8) & 0xFF) + "." + ((ip >> 16) & 0xFF) + "." + ((ip >> 24) & 0xFF);
    }
}
