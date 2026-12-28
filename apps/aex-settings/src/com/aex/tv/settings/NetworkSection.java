package com.aex.tv.settings;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.DhcpInfo;
import android.net.NetworkInfo;
import android.net.wifi.ScanResult;
import android.net.wifi.SupplicantState;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AEX Settings v2.2 — Surgical Hardened Network & Wi-Fi Section:
 * - Real-time BroadcastReceiver for Wi-Fi state, connecting phases, wrong-password errors, scan & Ethernet
 * - Sleek Active Connection Hero Card (Wi-Fi & Ethernet) + full details modal (IP/GW/Subnet/DNS/MAC/Band)
 * - Crisp vector signal arcs & padlock icons (zero ASCII blocks), Saved network recognition
 * - Focus-safe in-place scan slot updates (never jumps focus even when focused inside the Wi-Fi list)
 * - Add Hidden Network support & inline-validated password modal
 */
public final class NetworkSection {
    public interface Host {
        boolean isTabActive();
        void runFocusSafeSlotUpdate(Runnable updater);
    }

    private static final Pattern DUMPSYS_SCAN_LINE = Pattern.compile(
            "^\\s*([0-9a-fA-F:]{17})\\s+(\\d+)\\s+(-?\\d+)\\s+[0-9.+]+\\s+(.*?)\\s*(\\[.*)?$");
    private static final DecelerateInterpolator INTERP = new DecelerateInterpolator();

    private static final class WifiEntry {
        final String ssid;
        final int freqMhz;
        final int rssi;
        final boolean secured;

        WifiEntry(String ssid, int freqMhz, int rssi, boolean secured) {
            this.ssid = ssid;
            this.freqMhz = freqMhz;
            this.rssi = rssi;
            this.secured = secured;
        }
    }

    private final Context ctx;
    private final WifiManager wifi;
    private final ConnectivityManager connMgr;
    private final Runnable onRefresh;
    private final Host host;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private List<WifiEntry> fallbackEntries = new ArrayList<WifiEntry>();
    private boolean fallbackFetchInFlight = false;
    private boolean hasFetchedFallbackOnce = false;
    private boolean isScanningUi = false;
    private int scanGeneration = 0;

    private String connectingSsid = null;
    private String connectingPhase = null;
    private LinearLayout activeNetworksSlot = null;
    private TextView activeScanBadge = null;
    private TextView activeAvailHeader = null;
    private String activeCurrentSsid = "";
    private boolean receiverRegistered = false;

    private final BroadcastReceiver netReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !RootShell.isUiAlive(ctx)) return;
            String action = intent.getAction();
            if (action == null) return;

            if (WifiManager.WIFI_STATE_CHANGED_ACTION.equals(action)) {
                int state = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN);
                if (state == WifiManager.WIFI_STATE_DISABLED || state == WifiManager.WIFI_STATE_DISABLING) {
                    fallbackEntries = new ArrayList<WifiEntry>();
                    hasFetchedFallbackOnce = false;
                    isScanningUi = false;
                    connectingSsid = null;
                    connectingPhase = null;
                } else if (state == WifiManager.WIFI_STATE_ENABLED) {
                    hasFetchedFallbackOnce = false;
                    try { wifi.startScan(); } catch (Throwable ignored) {}
                }
                if (host.isTabActive()) onRefresh.run();
                return;
            }

            if (WifiManager.SUPPLICANT_STATE_CHANGED_ACTION.equals(action)) {
                int err = intent.getIntExtra(WifiManager.EXTRA_SUPPLICANT_ERROR, -1);
                if (err == WifiManager.ERROR_AUTHENTICATING) {
                    String badSsid = connectingSsid != null ? connectingSsid : "Wi-Fi";
                    connectingSsid = null;
                    connectingPhase = null;
                    Toast.makeText(ctx,
                            AexStrings.t("Wrong Wi-Fi password for ", "Sandi Wi-Fi salah untuk ") + badSsid,
                            Toast.LENGTH_LONG).show();
                    if (host.isTabActive()) onRefresh.run();
                    return;
                }
                SupplicantState st = intent.getParcelableExtra(WifiManager.EXTRA_NEW_STATE);
                if (st == SupplicantState.AUTHENTICATING || st == SupplicantState.ASSOCIATING || st == SupplicantState.FOUR_WAY_HANDSHAKE) {
                    connectingPhase = AexStrings.t("Authenticating...", "Mengautentikasi...");
                    if (host.isTabActive()) updateNetworksSlotSafely();
                }
                return;
            }

            if (WifiManager.NETWORK_STATE_CHANGED_ACTION.equals(action)) {
                NetworkInfo ni = intent.getParcelableExtra(WifiManager.EXTRA_NETWORK_INFO);
                if (ni == null) return;
                NetworkInfo.DetailedState ds = ni.getDetailedState();
                if (ds == NetworkInfo.DetailedState.OBTAINING_IPADDR) {
                    connectingPhase = AexStrings.t("Obtaining IP...", "Memperoleh IP...");
                    if (host.isTabActive()) updateNetworksSlotSafely();
                } else if (ds == NetworkInfo.DetailedState.CONNECTED) {
                    connectingSsid = null;
                    connectingPhase = null;
                    if (host.isTabActive()) onRefresh.run();
                } else if (ds == NetworkInfo.DetailedState.DISCONNECTED) {
                    if (host.isTabActive()) onRefresh.run();
                }
                return;
            }

            if (WifiManager.SCAN_RESULTS_AVAILABLE_ACTION.equals(action)) {
                isScanningUi = false;
                if (host.isTabActive()) updateNetworksSlotSafely();
                return;
            }

            if (ConnectivityManager.CONNECTIVITY_ACTION.equals(action)) {
                if (host.isTabActive()) onRefresh.run();
            }
        }
    };

    public NetworkSection(Context ctx, Runnable onRefresh, Host host) {
        this.ctx = ctx;
        this.wifi = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        this.connMgr = (ConnectivityManager) ctx.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        this.onRefresh = onRefresh;
        this.host = host;
    }

    public void onStart() {
        if (receiverRegistered) return;
        try {
            IntentFilter f = new IntentFilter();
            f.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
            f.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
            f.addAction(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION);
            f.addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION);
            f.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
            ctx.registerReceiver(netReceiver, f);
            receiverRegistered = true;
        } catch (Throwable ignored) {}
    }

    public void onStop() {
        if (!receiverRegistered) return;
        try { ctx.unregisterReceiver(netReceiver); } catch (Throwable ignored) {}
        receiverRegistered = false;
    }

    public void render(LinearLayout container) {
        container.addView(SettingsTheme.sectionTitle(ctx,
                AexStrings.t("Network & Wi-Fi", "Jaringan & Wi-Fi")));
        container.addView(SettingsTheme.sectionSubtitle(ctx,
                AexStrings.t("Manage wireless & Ethernet connections, saved networks, and IP details.",
                        "Atur koneksi Wi-Fi & Ethernet, jaringan tersimpan, dan detail alamat IP.")));

        // 1. Ethernet Hero Card (shown automatically if LAN cable is active)
        String ethIp = getEthernetIpIfUp();
        if (ethIp != null) {
            container.addView(buildEthernetHeroCard(ethIp));
        }

        // 2. Wi-Fi state & Active Wi-Fi Connection Hero Card
        int wifiState = wifi != null ? wifi.getWifiState() : WifiManager.WIFI_STATE_DISABLED;
        final boolean enabled = (wifiState == WifiManager.WIFI_STATE_ENABLED
                || wifiState == WifiManager.WIFI_STATE_ENABLING);
        final boolean transitioning = (wifiState == WifiManager.WIFI_STATE_ENABLING
                || wifiState == WifiManager.WIFI_STATE_DISABLING);

        WifiInfo info = (wifi != null && wifiState == WifiManager.WIFI_STATE_ENABLED)
                ? wifi.getConnectionInfo() : null;
        final String currentSsid = cleanSsid(info != null ? info.getSSID() : null);
        activeCurrentSsid = currentSsid;
        boolean connected = (wifiState == WifiManager.WIFI_STATE_ENABLED)
                && info != null && info.getNetworkId() != -1
                && !currentSsid.isEmpty() && info.getIpAddress() != 0;

        if (connected) {
            container.addView(buildWifiHeroCard(info, currentSsid));
        }

        // 3. Wi-Fi Power Toggle
        String wifiSub;
        if (wifiState == WifiManager.WIFI_STATE_ENABLING) {
            wifiSub = AexStrings.t("Turning on Wi-Fi...", "Mengaktifkan Wi-Fi...");
        } else if (wifiState == WifiManager.WIFI_STATE_DISABLING) {
            wifiSub = AexStrings.t("Turning off Wi-Fi...", "Mematikan Wi-Fi...");
        } else if (connected) {
            wifiSub = AexStrings.t("Connected to ", "Terhubung ke ") + currentSsid;
        } else if (connectingSsid != null) {
            wifiSub = (connectingPhase != null ? connectingPhase : AexStrings.t("Connecting...", "Menyambungkan..."))
                    + " (" + connectingSsid + ")";
        } else if (enabled) {
            wifiSub = AexStrings.t("Enabled — Choose a network below", "Aktif — Pilih jaringan di bawah");
        } else {
            wifiSub = AexStrings.t("Turned off", "Nonaktif");
        }

        container.addView(SettingsTheme.toggleRow(
                ctx,
                "Wi-Fi",
                wifiSub,
                enabled,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (wifi == null || transitioning) return;
                        boolean target = !enabled;
                        if (!target) {
                            fallbackEntries = new ArrayList<WifiEntry>();
                            hasFetchedFallbackOnce = false;
                            connectingSsid = null;
                            connectingPhase = null;
                        }
                        wifi.setWifiEnabled(target);
                        Toast.makeText(ctx,
                                target ? AexStrings.t("Enabling Wi-Fi...", "Mengaktifkan Wi-Fi...")
                                        : AexStrings.t("Disabling Wi-Fi...", "Mematikan Wi-Fi..."),
                                Toast.LENGTH_SHORT).show();
                    }
                }));

        if (wifiState != WifiManager.WIFI_STATE_ENABLED) {
            activeNetworksSlot = null;
            activeScanBadge = null;
            activeAvailHeader = null;
            return;
        }

        // 4. Scan & Add Hidden Network Controls
        final LinearLayout networksSlot = new LinearLayout(ctx);
        networksSlot.setOrientation(LinearLayout.VERTICAL);
        activeNetworksSlot = networksSlot;

        container.addView(SettingsTheme.divider(ctx));
        LinearLayout scanRow = buildScanRow(networksSlot, currentSsid);
        container.addView(scanRow);

        container.addView(SettingsTheme.divider(ctx));
        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Add Hidden Network", "Tambah Jaringan Tersembunyi"),
                AexStrings.t("Manually connect to a Wi-Fi network that hides its SSID",
                        "Sambungkan manual ke Wi-Fi yang menyembunyikan nama SSID"),
                AexStrings.t("ADD", "TAMBAH"),
                SettingsTheme.ACCENT_BLUE,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        NetworkModals.showHiddenNetworkModal(ctx, new NetworkModals.OnHiddenNetworkSubmit() {
                            @Override
                            public void onSubmit(String ssid, boolean secured, String password) {
                                connectWifi(ssid, secured ? password : null, true);
                            }
                        });
                    }
                }));

        // 5. Available Networks Group Header & Focus-Safe In-Place Slot
        List<WifiEntry> entries = collectNetworks(currentSsid);
        TextView availHeader = SettingsTheme.groupHeader(ctx, buildAvailHeaderText(entries.size()));
        activeAvailHeader = availHeader;
        container.addView(availHeader);
        container.addView(networksSlot);

        populateNetworksSlot(networksSlot, currentSsid, entries);

        if (entries.isEmpty() && !hasFetchedFallbackOnce && !fallbackFetchInFlight) {
            hasFetchedFallbackOnce = true;
            fetchDumpsysFallback(networksSlot, currentSsid, false);
        }
    }

    private LinearLayout buildWifiHeroCard(final WifiInfo info, final String ssid) {
        final DhcpInfo dhcp = wifi.getDhcpInfo();
        final String ip = formatIp(info.getIpAddress());
        final String gw = dhcp != null ? formatIp(dhcp.gateway) : "-";
        final String mask = resolveSubnetMask(dhcp != null ? dhcp.netmask : 0);
        final String dns1 = formatDns(dhcp != null ? dhcp.dns1 : 0, "net.dns1");
        final String mac = resolveRealMac(info.getMacAddress());
        final int freq = info.getFrequency();
        final String band = formatBand(freq);
        final int speed = info.getLinkSpeed();
        final int rssi = info.getRssi();
        final int netId = info.getNetworkId();
        final int level = WifiManager.calculateSignalLevel(rssi, 5);

        final LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setFocusable(true);
        card.setFocusableInTouchMode(false);
        card.setClickable(true);
        card.setPadding(SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 16),
                SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 16));

        final Drawable idleBg = SettingsTheme.surfaceCardBg(ctx, false);
        final Drawable focusBg = SettingsTheme.surfaceCardBg(ctx, true);
        card.setBackground(idleBg);

        // Leading Wi-Fi signal icon
        ImageView sigIv = new ImageView(ctx);
        sigIv.setImageDrawable(NetworkIcons.wifiSignal(level, SettingsTheme.STATUS_OK, 0x33FFFFFF));
        int iconSz = SettingsTheme.dp(ctx, 28);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(iconSz, iconSz);
        ilp.rightMargin = SettingsTheme.dp(ctx, 16);
        card.addView(sigIv, ilp);

        // Center text column
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout topLine = new LinearLayout(ctx);
        topLine.setOrientation(LinearLayout.HORIZONTAL);
        topLine.setGravity(Gravity.CENTER_VERTICAL);

        ImageView dot = new ImageView(ctx);
        dot.setImageDrawable(NetworkIcons.statusDot(SettingsTheme.STATUS_OK));
        int dotSz = SettingsTheme.dp(ctx, 10);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dotSz, dotSz);
        dlp.rightMargin = SettingsTheme.dp(ctx, 8);
        topLine.addView(dot, dlp);

        TextView tvSsid = new TextView(ctx);
        tvSsid.setText(ssid);
        tvSsid.setTextColor(SettingsTheme.TEXT_PRIMARY);
        tvSsid.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvSsid.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tvSsid.setMaxLines(1);
        tvSsid.setEllipsize(TextUtils.TruncateAt.END);
        topLine.addView(tvSsid);
        col.addView(topLine);

        TextView tvMeta = new TextView(ctx);
        tvMeta.setText("IP " + ip + "   •   GW " + gw + "   •   " + band + "   •   " + speed + " Mbps");
        tvMeta.setTextColor(SettingsTheme.TEXT_SECONDARY);
        tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvMeta.setMaxLines(1);
        tvMeta.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = SettingsTheme.dp(ctx, 4);
        col.addView(tvMeta, mlp);

        card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Right CONNECTED badge
        TextView badge = new TextView(ctx);
        badge.setText(AexStrings.t("CONNECTED", "TERHUBUNG"));
        badge.setTextColor(SettingsTheme.STATUS_OK);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        badge.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        badge.setBackground(SettingsTheme.pillBadge(ctx, (SettingsTheme.STATUS_OK & 0x00FFFFFF) | 0x22000000));
        badge.setPadding(SettingsTheme.dp(ctx, 10), SettingsTheme.dp(ctx, 5),
                SettingsTheme.dp(ctx, 10), SettingsTheme.dp(ctx, 5));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = SettingsTheme.dp(ctx, 14);
        card.addView(badge, blp);

        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                card.setBackground(hasFocus ? focusBg : idleBg);
                v.animate()
                        .scaleX(hasFocus ? 1.015f : 1.0f)
                        .scaleY(hasFocus ? 1.015f : 1.0f)
                        .setDuration(110)
                        .setInterpolator(INTERP)
                        .start();
            }
        });

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String[][] details = new String[][]{
                        {AexStrings.t("IP Address", "Alamat IP"), ip},
                        {"Gateway", gw},
                        {"Subnet Mask", mask},
                        {"DNS", dns1},
                        {AexStrings.t("Frequency", "Frekuensi"), band + (freq > 0 ? (" (" + freq + " MHz)") : "")},
                        {AexStrings.t("Link Speed", "Kecepatan"), speed + " Mbps"},
                        {AexStrings.t("Signal", "Sinyal"), rssi + " dBm"},
                        {"MAC Address", mac}
                };
                NetworkModals.showConnectionDetailsModal(
                        ctx,
                        ssid,
                        details,
                        new Runnable() {
                            @Override
                            public void run() {
                                wifi.disconnect();
                                Toast.makeText(ctx, AexStrings.t("Disconnected", "Koneksi diputus"),
                                        Toast.LENGTH_SHORT).show();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                confirmForget(ssid, netId);
                            }
                        });
            }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = SettingsTheme.dp(ctx, 16);
        lp.rightMargin = SettingsTheme.dp(ctx, 16);
        lp.bottomMargin = SettingsTheme.dp(ctx, 14);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout buildEthernetHeroCard(String ethIp) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(SettingsTheme.surfaceCardBg(ctx, false));
        card.setPadding(SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 14),
                SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 14));

        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(NetworkIcons.ethernet(SettingsTheme.ACCENT_CYAN));
        int sz = SettingsTheme.dp(ctx, 26);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(sz, sz);
        ilp.rightMargin = SettingsTheme.dp(ctx, 14);
        card.addView(iv, ilp);

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView t = new TextView(ctx);
        t.setText("Ethernet (LAN)");
        t.setTextColor(SettingsTheme.TEXT_PRIMARY);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        col.addView(t);

        TextView s = new TextView(ctx);
        s.setText("IP " + ethIp + "   •   " + AexStrings.t("Wired cable connected", "Kabel LAN terhubung"));
        s.setTextColor(SettingsTheme.TEXT_SECONDARY);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        col.addView(s);
        card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = new TextView(ctx);
        badge.setText("LAN");
        badge.setTextColor(SettingsTheme.ACCENT_CYAN);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        badge.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        badge.setBackground(SettingsTheme.pillBadge(ctx, (SettingsTheme.ACCENT_CYAN & 0x00FFFFFF) | 0x22000000));
        badge.setPadding(SettingsTheme.dp(ctx, 10), SettingsTheme.dp(ctx, 5),
                SettingsTheme.dp(ctx, 10), SettingsTheme.dp(ctx, 5));
        card.addView(badge);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = SettingsTheme.dp(ctx, 16);
        lp.rightMargin = SettingsTheme.dp(ctx, 16);
        lp.bottomMargin = SettingsTheme.dp(ctx, 12);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout buildScanRow(final LinearLayout networksSlot, final String currentSsid) {
        LinearLayout row = SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Scan Wi-Fi Networks", "Pindai Jaringan Wi-Fi"),
                AexStrings.t("Refresh available nearby wireless networks", "Segarkan daftar Wi-Fi di sekitar"),
                isScanningUi ? AexStrings.t("SCANNING...", "MEMINDAI...") : AexStrings.t("SCAN", "PINDAI"),
                isScanningUi ? SettingsTheme.STATUS_WARN : SettingsTheme.ACCENT_CYAN,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        triggerScan(networksSlot, currentSsid);
                    }
                });
        // Capture trailing pill reference for live SCANNING... state updates without rebuilding row
        if (row.getChildCount() >= 2 && row.getChildAt(row.getChildCount() - 1) instanceof TextView) {
            activeScanBadge = (TextView) row.getChildAt(row.getChildCount() - 1);
        }
        return row;
    }

    private void updateScanBadgeVisual() {
        if (activeScanBadge == null) return;
        int col = isScanningUi ? SettingsTheme.STATUS_WARN : SettingsTheme.ACCENT_CYAN;
        activeScanBadge.setText(isScanningUi
                ? AexStrings.t("SCANNING...", "MEMINDAI...")
                : AexStrings.t("SCAN", "PINDAI"));
        activeScanBadge.setTextColor(col);
        activeScanBadge.setBackground(SettingsTheme.pillBadge(ctx, (col & 0x00FFFFFF) | 0x22000000));
    }

    private void updateNetworksSlotSafely() {
        if (activeNetworksSlot == null || !activeNetworksSlot.isAttachedToWindow()) return;
        updateScanBadgeVisual();
        host.runFocusSafeSlotUpdate(new Runnable() {
            @Override
            public void run() {
                if (activeNetworksSlot == null || !activeNetworksSlot.isAttachedToWindow()) return;
                List<WifiEntry> merged = collectNetworks(activeCurrentSsid);
                if (activeAvailHeader != null) {
                    activeAvailHeader.setText(buildAvailHeaderText(merged.size()));
                }
                populateNetworksSlot(activeNetworksSlot, activeCurrentSsid, merged);
            }
        });
    }

    private String buildAvailHeaderText(int count) {
        return AexStrings.t("AVAILABLE NETWORKS", "JARINGAN TERSEDIA") + " (" + count + ")";
    }

    private void populateNetworksSlot(
            final LinearLayout networksSlot,
            final String currentSsid,
            List<WifiEntry> entries) {
        networksSlot.removeAllViews();

        if (entries.isEmpty()) {
            networksSlot.addView(SettingsTheme.actionRow(
                    ctx,
                    isScanningUi
                            ? AexStrings.t("Scanning nearby networks...", "Memindai jaringan sekitar...")
                            : AexStrings.t("No other networks found", "Tidak ada jaringan lain ditemukan"),
                    AexStrings.t("Press Scan Wi-Fi Networks above to refresh", "Tekan Pindai Jaringan Wi-Fi di atas"),
                    null,
                    SettingsTheme.TEXT_MUTED,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { triggerScan(networksSlot, currentSsid); }
                    }));
            return;
        }

        Map<String, Integer> savedMap = getSavedNetworksMap();

        for (int i = 0; i < entries.size(); i++) {
            final WifiEntry entry = entries.get(i);
            if (i > 0) networksSlot.addView(SettingsTheme.divider(ctx));

            final Integer savedNetId = savedMap.get(entry.ssid);
            final boolean isSaved = (savedNetId != null);
            final boolean isConnecting = entry.ssid.equals(connectingSsid);

            networksSlot.addView(buildAvailableNetworkRow(entry, isSaved, isConnecting, savedNetId));
        }
    }

    private LinearLayout buildAvailableNetworkRow(
            final WifiEntry entry,
            final boolean isSaved,
            final boolean isConnecting,
            final Integer savedNetId) {

        final LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        row.setFocusableInTouchMode(false);
        row.setClickable(true);
        row.setPadding(SettingsTheme.dp(ctx, 16), SettingsTheme.dp(ctx, 13),
                SettingsTheme.dp(ctx, 16), SettingsTheme.dp(ctx, 13));

        final Drawable idleBg = SettingsTheme.floatingRowBg(ctx, false);
        final Drawable focusBg = SettingsTheme.floatingRowBg(ctx, true);
        row.setBackground(idleBg);

        // Leading crisp vector Wi-Fi signal icon
        int level = WifiManager.calculateSignalLevel(entry.rssi, 5);
        int sigColor = isConnecting ? SettingsTheme.ACCENT_CYAN
                : (level >= 3 ? SettingsTheme.TEXT_PRIMARY : SettingsTheme.TEXT_SECONDARY);
        ImageView sigIv = new ImageView(ctx);
        sigIv.setImageDrawable(NetworkIcons.wifiSignal(level, sigColor, 0x28FFFFFF));
        int sigSz = SettingsTheme.dp(ctx, 22);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(sigSz, sigSz);
        slp.rightMargin = SettingsTheme.dp(ctx, 14);
        row.addView(sigIv, slp);

        // SSID + Subtitle (band + security / connecting phase)
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView tvSsid = new TextView(ctx);
        tvSsid.setText(entry.ssid);
        tvSsid.setTextColor(SettingsTheme.TEXT_PRIMARY);
        tvSsid.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvSsid.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tvSsid.setMaxLines(1);
        tvSsid.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(tvSsid);

        String band = formatBand(entry.freqMhz);
        String sub;
        if (isConnecting) {
            sub = connectingPhase != null ? connectingPhase : AexStrings.t("Connecting...", "Menyambungkan...");
        } else {
            String secText = entry.secured
                    ? AexStrings.t("WPA/WPA2", "WPA/WPA2")
                    : AexStrings.t("Open", "Terbuka");
            sub = (band.isEmpty() ? secText : (band + "  •  " + secText));
        }

        TextView tvSub = new TextView(ctx);
        tvSub.setText(sub);
        tvSub.setTextColor(isConnecting ? SettingsTheme.ACCENT_CYAN : SettingsTheme.TEXT_SECONDARY);
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvSub.setMaxLines(1);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = SettingsTheme.dp(ctx, 2);
        col.addView(tvSub, subLp);

        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Optional SAVED or CONNECTING pill
        if (isConnecting) {
            TextView pill = makeMiniPill(AexStrings.t("CONNECTING", "MENYAMBUNG"), SettingsTheme.ACCENT_CYAN);
            row.addView(pill);
        } else if (isSaved) {
            TextView pill = makeMiniPill(AexStrings.t("SAVED", "TERSIMPAN"), SettingsTheme.STATUS_OK);
            row.addView(pill);
        }

        // Crisp vector padlock icon if secured
        if (entry.secured) {
            ImageView lockIv = new ImageView(ctx);
            lockIv.setImageDrawable(NetworkIcons.padlock(0x99CBD5E1));
            int lsz = SettingsTheme.dp(ctx, 16);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(lsz, lsz);
            llp.leftMargin = SettingsTheme.dp(ctx, 12);
            row.addView(lockIv, llp);
        }

        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                row.setBackground(hasFocus ? focusBg : idleBg);
                v.animate()
                        .scaleX(hasFocus ? 1.015f : 1.0f)
                        .scaleY(hasFocus ? 1.015f : 1.0f)
                        .setDuration(110)
                        .setInterpolator(INTERP)
                        .start();
            }
        });

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isSaved && savedNetId != null) {
                    showSavedNetworkMenu(entry, savedNetId);
                } else if (entry.secured) {
                    promptPasswordAndConnect(entry.ssid, false);
                } else {
                    connectWifi(entry.ssid, null, false);
                }
            }
        });

        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = SettingsTheme.dp(ctx, 4);
        row.setLayoutParams(rlp);
        return row;
    }

    private TextView makeMiniPill(String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setBackground(SettingsTheme.pillBadge(ctx, (color & 0x00FFFFFF) | 0x22000000));
        tv.setPadding(SettingsTheme.dp(ctx, 8), SettingsTheme.dp(ctx, 4),
                SettingsTheme.dp(ctx, 8), SettingsTheme.dp(ctx, 4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = SettingsTheme.dp(ctx, 10);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void showSavedNetworkMenu(final WifiEntry entry, final int netId) {
        final List<String> items = new ArrayList<String>();
        items.add(AexStrings.t("Connect Now", "Sambungkan Sekarang"));
        if (entry.secured) {
            items.add(AexStrings.t("Change Password", "Ubah Sandi"));
        }
        items.add(AexStrings.t("Forget Network", "Lupakan Jaringan"));

        AexDialog.showPicker(ctx, entry.ssid,
                AexStrings.t("Saved Wi-Fi network", "Jaringan Wi-Fi tersimpan"),
                items.toArray(new String[0]), -1, new AexDialog.OnPickListener() {
                    @Override
                    public void onPick(int which) {
                        if (which == 0) {
                            reconnectSavedNetwork(entry.ssid, netId);
                        } else if (entry.secured && which == 1) {
                            promptPasswordAndConnect(entry.ssid, false);
                        } else {
                            confirmForget(entry.ssid, netId);
                        }
                    }
                });
    }

    private void reconnectSavedNetwork(String ssid, int netId) {
        connectingSsid = ssid;
        connectingPhase = AexStrings.t("Connecting...", "Menyambungkan...");
        wifi.disconnect();
        wifi.enableNetwork(netId, true);
        wifi.reconnect();
        updateNetworksSlotSafely();
        Toast.makeText(ctx, AexStrings.t("Connecting to ", "Menyambungkan ke ") + ssid + "...",
                Toast.LENGTH_SHORT).show();
    }

    private void confirmForget(final String ssid, final int netId) {
        AexDialog.showConfirm(
                ctx,
                AexStrings.t("Forget Network?", "Lupakan Jaringan?"),
                AexStrings.t("Remove saved password for " + ssid + "?",
                        "Hapus sandi tersimpan untuk " + ssid + "?"),
                AexStrings.t("Forget", "Lupakan"),
                true,
                new Runnable() {
                    @Override
                    public void run() {
                        wifi.disconnect();
                        wifi.removeNetwork(netId);
                        wifi.saveConfiguration();
                        if (ssid.equals(connectingSsid)) {
                            connectingSsid = null;
                            connectingPhase = null;
                        }
                        Toast.makeText(ctx, ssid + " " + AexStrings.t("forgotten", "dilupakan"),
                                Toast.LENGTH_SHORT).show();
                        handler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                if (RootShell.isUiAlive(ctx) && host.isTabActive()) onRefresh.run();
                            }
                        }, 600);
                    }
                });
    }

    private void triggerScan(LinearLayout networksSlot, String currentSsid) {
        if (isScanningUi || fallbackFetchInFlight) return;
        isScanningUi = true;
        updateScanBadgeVisual();
        try { wifi.startScan(); } catch (Throwable ignored) {}
        fetchDumpsysFallback(networksSlot, currentSsid, true);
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
                    all.add(new WifiEntry(s, sr.frequency, sr.level, isSecured(sr.capabilities)));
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

    private void fetchDumpsysFallback(
            final LinearLayout networksSlot,
            final String currentSsid,
            final boolean activeScan) {
        if (fallbackFetchInFlight) return;
        fallbackFetchInFlight = true;
        final int gen = ++scanGeneration;
        String dumpCmd = "if [ -x /system/xbin/busybox ]; then dumpsys wifi | /system/xbin/busybox sed -n '/Latest scan results:/,/^$/p'; else dumpsys wifi; fi";
        String cmd = activeScan ? ("sleep 1; " + dumpCmd) : dumpCmd;
        RootShell.execAsync(cmd, new RootShell.Callback() {
            @Override
            public void onResult(int code, String out) {
                fallbackFetchInFlight = false;
                isScanningUi = false;
                if (!RootShell.isUiAlive(ctx) || gen != scanGeneration) return;
                List<WifiEntry> parsed = parseDumpsysScanResults(out);
                if (!parsed.isEmpty()) {
                    fallbackEntries = parsed;
                }
                if (host.isTabActive() && networksSlot.isAttachedToWindow()) {
                    updateNetworksSlotSafely();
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
            String ssid = m.group(4) != null ? m.group(4).trim() : "";
            if (ssid.isEmpty() || ssid.startsWith("\\x00")) continue;
            int freq = 2412;
            int rssi = -80;
            try { freq = Integer.parseInt(m.group(2).trim()); } catch (Throwable ignored) {}
            try { rssi = Integer.parseInt(m.group(3).trim()); } catch (Throwable ignored) {}
            String flags = m.group(5) != null ? m.group(5) : "";
            list.add(new WifiEntry(ssid, freq, rssi, isSecured(flags)));
        }
        return list;
    }

    private Map<String, Integer> getSavedNetworksMap() {
        Map<String, Integer> map = new HashMap<String, Integer>();
        try {
            List<WifiConfiguration> list = wifi.getConfiguredNetworks();
            if (list != null) {
                for (WifiConfiguration cfg : list) {
                    if (cfg == null || cfg.SSID == null) continue;
                    String clean = cleanSsid(cfg.SSID);
                    if (!clean.isEmpty()) map.put(clean, cfg.networkId);
                }
            }
        } catch (Throwable ignored) {}
        return map;
    }

    private void promptPasswordAndConnect(final String ssid, final boolean hidden) {
        NetworkModals.showPasswordModal(ctx, ssid, null, new NetworkModals.OnPasswordSubmit() {
            @Override
            public void onSubmit(String pass) {
                connectWifi(ssid, pass, hidden);
            }
        });
    }

    private void connectWifi(final String ssid, String password, boolean hidden) {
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
            cfg.hiddenSSID = hidden;
            cfg.status = WifiConfiguration.Status.ENABLED;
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
            connectingSsid = ssid;
            connectingPhase = AexStrings.t("Connecting...", "Menyambungkan...");
            wifi.disconnect();
            wifi.enableNetwork(netId, true);
            wifi.reconnect();
            wifi.saveConfiguration();
            updateNetworksSlotSafely();
            Toast.makeText(ctx, AexStrings.t("Connecting to ", "Menyambungkan ke ") + ssid + "...",
                    Toast.LENGTH_SHORT).show();
        } catch (Throwable e) {
            Toast.makeText(ctx, AexStrings.t("Wi-Fi error: ", "Gagal Wi-Fi: ") + e.getMessage(),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private String getEthernetIpIfUp() {
        try {
            boolean ethActive = false;
            if (connMgr != null) {
                NetworkInfo ni = connMgr.getActiveNetworkInfo();
                if (ni != null && ni.isConnected() && ni.getType() == ConnectivityManager.TYPE_ETHERNET) {
                    ethActive = true;
                }
            }
            if (!ethActive) {
                BufferedReader br = null;
                try {
                    br = new BufferedReader(new FileReader("/sys/class/net/eth0/carrier"));
                    String line = br.readLine();
                    ethActive = "1".equals(line != null ? line.trim() : "");
                } catch (Throwable ignored) {
                } finally {
                    try { if (br != null) br.close(); } catch (Throwable ignored) {}
                }
            }
            if (!ethActive) return null;

            NetworkInterface eth = NetworkInterface.getByName("eth0");
            if (eth == null || !eth.isUp()) return null;
            Enumeration<InetAddress> addrs = eth.getInetAddresses();
            while (addrs.hasMoreElements()) {
                InetAddress a = addrs.nextElement();
                if (!a.isLoopbackAddress() && a instanceof Inet4Address) {
                    return a.getHostAddress();
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String resolveRealMac(String apiMac) {
        if (apiMac != null && !apiMac.isEmpty() && !"02:00:00:00:00:00".equals(apiMac)) {
            return apiMac.toUpperCase();
        }
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader("/sys/class/net/wlan0/address"));
            String line = br.readLine();
            if (line != null && !line.trim().isEmpty()) {
                return line.trim().toUpperCase();
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (br != null) br.close(); } catch (Throwable ignored) {}
        }
        try {
            NetworkInterface nif = NetworkInterface.getByName("wlan0");
            if (nif != null) {
                byte[] hw = nif.getHardwareAddress();
                if (hw != null && hw.length == 6) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < hw.length; i++) {
                        if (i > 0) sb.append(':');
                        sb.append(String.format("%02X", hw[i]));
                    }
                    return sb.toString();
                }
            }
        } catch (Throwable ignored) {}
        return "-";
    }

    private static String resolveSubnetMask(int dhcpMask) {
        if (dhcpMask != 0) return formatIp(dhcpMask);
        try {
            NetworkInterface nif = NetworkInterface.getByName("wlan0");
            if (nif != null) {
                for (InterfaceAddress ia : nif.getInterfaceAddresses()) {
                    if (ia != null && ia.getAddress() instanceof Inet4Address) {
                        int prefix = ia.getNetworkPrefixLength();
                        if (prefix > 0 && prefix <= 32) {
                            int mask = 0xFFFFFFFF << (32 - prefix);
                            return ((mask >>> 24) & 0xFF) + "."
                                    + ((mask >>> 16) & 0xFF) + "."
                                    + ((mask >>> 8) & 0xFF) + "."
                                    + (mask & 0xFF);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        return "255.255.255.0";
    }

    private static String formatBand(int freqMhz) {
        if (freqMhz >= 4900) return "5 GHz";
        if (freqMhz >= 2400) return "2.4 GHz";
        return "";
    }

    private static String formatDns(int dhcpDns, String propKey) {
        if (dhcpDns != 0) return formatIp(dhcpDns);
        String p = AexStrings.getSystemProp(propKey);
        return p.isEmpty() ? "-" : p;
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
