package com.aex.tv.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.net.DhcpInfo;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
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

/** Network & Wi-Fi settings panel with live scan, connect, forget, and IP details. */
public final class NetworkSection {
    private final Context ctx;
    private final WifiManager wifi;
    private final Runnable onRefresh;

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

        // Wi-Fi Power toggle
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
                        v.postDelayed(onRefresh, 1200);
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
                        wifi.startScan();
                        Toast.makeText(ctx, AexStrings.t("Scanning...", "Memindai..."), Toast.LENGTH_SHORT).show();
                        v.postDelayed(onRefresh, 1500);
                    }
                }));

        container.addView(SettingsTheme.groupHeader(ctx,
                AexStrings.t("AVAILABLE NETWORKS", "JARINGAN TERSEDIA")));

        List<ScanResult> raw = null;
        try {
            raw = wifi.getScanResults();
        } catch (Throwable ignored) {}

        Map<String, ScanResult> dedup = new LinkedHashMap<String, ScanResult>();
        if (raw != null) {
            Collections.sort(raw, new Comparator<ScanResult>() {
                @Override
                public int compare(ScanResult a, ScanResult b) {
                    return Integer.compare(b.level, a.level);
                }
            });
            for (ScanResult sr : raw) {
                if (sr == null || sr.SSID == null) continue;
                String s = sr.SSID.trim();
                if (s.isEmpty() || s.equals(currentSsid)) continue;
                if (!dedup.containsKey(s)) dedup.put(s, sr);
            }
        }

        if (dedup.isEmpty()) {
            container.addView(SettingsTheme.actionRow(
                    ctx,
                    AexStrings.t("No other networks found", "Tidak ada jaringan lain ditemukan"),
                    AexStrings.t("Press Scan Wi-Fi Networks above to refresh", "Tekan Pindai Jaringan Wi-Fi di atas"),
                    null,
                    SettingsTheme.TEXT_MUTED,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { wifi.startScan(); v.postDelayed(onRefresh, 1500); }
                    }));
            return;
        }

        for (final ScanResult sr : dedup.values()) {
            final boolean secured = isSecured(sr.capabilities);
            int level = WifiManager.calculateSignalLevel(sr.level, 4);
            String sig = (level >= 3 ? "████" : level == 2 ? "███░" : level == 1 ? "██░░" : "█░░░")
                    + (secured ? "  WPA" : "  OPEN");

            container.addView(SettingsTheme.actionRow(
                    ctx,
                    sr.SSID,
                    secured ? AexStrings.t("Secured network", "Dilindungi sandi")
                            : AexStrings.t("Open network", "Jaringan terbuka"),
                    sig,
                    SettingsTheme.ACCENT_BLUE,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (secured) {
                                promptPasswordAndConnect(sr.SSID);
                            } else {
                                connectWifi(sr.SSID, null);
                            }
                        }
                    }));
        }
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
                        } else {
                            wifi.disconnect();
                            wifi.removeNetwork(netId);
                            wifi.saveConfiguration();
                        }
                        onRefresh.run();
                    }
                })
                .show();
    }

    private void promptPasswordAndConnect(final String ssid) {
        final EditText input = new EditText(ctx);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        input.setHint(AexStrings.t("Enter Wi-Fi password", "Masukkan sandi Wi-Fi"));

        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(ssid)
                .setView(input)
                .setPositiveButton(AexStrings.t("Connect", "Sambungkan"), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String pass = input.getText() != null ? input.getText().toString() : "";
                        connectWifi(ssid, pass);
                    }
                })
                .setNegativeButton(AexStrings.t("Cancel", "Batal"), null)
                .show();
    }

    private void connectWifi(String ssid, String password) {
        try {
            // Remove any stale config for the same SSID first
            List<WifiConfiguration> existing = wifi.getConfiguredNetworks();
            if (existing != null) {
                for (WifiConfiguration c : existing) {
                    if (c.SSID != null && c.SSID.equals("\"" + ssid + "\"")) {
                        wifi.removeNetwork(c.networkId);
                    }
                }
            }

            WifiConfiguration cfg = new WifiConfiguration();
            cfg.SSID = "\"" + ssid + "\"";
            if (password != null && !password.isEmpty()) {
                cfg.preSharedKey = "\"" + password + "\"";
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
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(onRefresh, 3000);
        } catch (Throwable e) {
            Toast.makeText(ctx, AexStrings.t("Wi-Fi error: ", "Gagal Wi-Fi: ") + e.getMessage(),
                    Toast.LENGTH_SHORT).show();
        }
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
