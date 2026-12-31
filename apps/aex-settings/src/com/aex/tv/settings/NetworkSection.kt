package com.aex.tv.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkInfo
import android.net.wifi.SupplicantState
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.BufferedReader
import java.io.FileReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.LinkedHashMap

/**
 * Stitch Network & Internet section (Pure Kotlin):
 * - Live BroadcastReceiver for Wi-Fi state, Authenticating/Obtaining IP phases, Wrong Password & Ethernet
 * - Active Connection Hero Card + Details Modal (real wlan0 MAC, real IPv4 subnet mask, Gateway, DNS, Band)
 * - Dual Wi-Fi scan (WifiManager + dumpsys wifi fallback for Android 6) with focus-safe in-place slot update
 * - Saved networks recognition, Add Hidden Network, and Diagnostics & DNS sub-screen link
 */
@Suppress("DEPRECATION")
class NetworkSection(
    private val ctx: Context,
    private val onRefresh: () -> Unit,
    private val host: Host
) {
    interface Host {
        fun isTabActive(): Boolean
        fun runFocusSafeSlotUpdate(updater: () -> Unit)
    }

    private data class WifiEntry(val ssid: String, val freqMhz: Int, val rssi: Int, val secured: Boolean)

    companion object {
        private val DUMPSYS_SCAN_LINE = Regex("^\\s*([0-9a-fA-F:]{17})\\s+(\\d+)\\s+(-?\\d+)\\s+[0-9.+]+\\s+(.*?)\\s*(\\[.*)?$")

        fun resolveRealMac(apiMac: String?): String {
            if (!apiMac.isNullOrEmpty() && apiMac != "02:00:00:00:00:00") return apiMac.uppercase()
            try {
                BufferedReader(FileReader("/sys/class/net/wlan0/address")).use { br ->
                    val line = br.readLine()?.trim()
                    if (!line.isNullOrEmpty()) return line.uppercase()
                }
            } catch (_: Throwable) {}
            try {
                val hw = NetworkInterface.getByName("wlan0")?.hardwareAddress
                if (hw != null && hw.size == 6) {
                    return hw.joinToString(":") { String.format("%02X", it) }
                }
            } catch (_: Throwable) {}
            return "-"
        }

        fun resolveSubnetMask(dhcpMask: Int): String {
            if (dhcpMask != 0) return formatIp(dhcpMask)
            try {
                val nif = NetworkInterface.getByName("wlan0")
                nif?.interfaceAddresses?.forEach { ia ->
                    if (ia.address is Inet4Address && ia.networkPrefixLength in 1..32) {
                        val mask = -1 shl (32 - ia.networkPrefixLength)
                        return "${(mask ushr 24) and 0xFF}.${(mask ushr 16) and 0xFF}.${(mask ushr 8) and 0xFF}.${mask and 0xFF}"
                    }
                }
            } catch (_: Throwable) {}
            return "255.255.255.0"
        }

        fun formatIp(ip: Int): String {
            if (ip == 0) return "-"
            return "${ip and 0xFF}.${(ip shr 8) and 0xFF}.${(ip shr 16) and 0xFF}.${(ip shr 24) and 0xFF}"
        }

        fun formatDns(dhcpDns: Int, propKey: String): String {
            val p = AexStrings.getSystemProp(propKey)
            if (p.isNotEmpty()) return p
            return if (dhcpDns != 0) formatIp(dhcpDns) else "-"
        }
    }

    private val wifi = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connMgr = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val handler = Handler(Looper.getMainLooper())

    private var fallbackEntries: List<WifiEntry> = emptyList()
    private var fallbackFetchInFlight = false
    private var hasFetchedFallbackOnce = false
    private var isScanningUi = false
    private var scanGeneration = 0
    private var connectingSsid: String? = null
    private var connectingPhase: String? = null
    private var activeNetworksSlot: LinearLayout? = null
    private var activeCurrentSsid = ""
    private var receiverRegistered = false

    private val netReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null || !RootShell.isUiAlive(ctx)) return
            when (intent.action) {
                WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                    val st = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)
                    if (st == WifiManager.WIFI_STATE_DISABLED || st == WifiManager.WIFI_STATE_DISABLING) {
                        fallbackEntries = emptyList()
                        hasFetchedFallbackOnce = false
                        isScanningUi = false
                        connectingSsid = null
                        connectingPhase = null
                    } else if (st == WifiManager.WIFI_STATE_ENABLED) {
                        hasFetchedFallbackOnce = false
                        try { wifi?.startScan() } catch (_: Throwable) {}
                    }
                    if (host.isTabActive()) onRefresh()
                }
                WifiManager.SUPPLICANT_STATE_CHANGED_ACTION -> {
                    val err = intent.getIntExtra(WifiManager.EXTRA_SUPPLICANT_ERROR, -1)
                    if (err == WifiManager.ERROR_AUTHENTICATING) {
                        val bad = connectingSsid ?: "Wi-Fi"
                        connectingSsid = null
                        connectingPhase = null
                        Toast.makeText(ctx, AexStrings.t("Wrong Wi-Fi password for ", "Sandi Wi-Fi salah untuk ") + bad, Toast.LENGTH_LONG).show()
                        if (host.isTabActive()) onRefresh()
                        return
                    }
                    val st = intent.getParcelableExtra<SupplicantState>(WifiManager.EXTRA_NEW_STATE)
                    if (st == SupplicantState.AUTHENTICATING || st == SupplicantState.ASSOCIATING || st == SupplicantState.FOUR_WAY_HANDSHAKE) {
                        connectingPhase = AexStrings.t("Authenticating...", "Mengautentikasi...")
                        if (host.isTabActive()) updateNetworksSlotSafely()
                    }
                }
                WifiManager.NETWORK_STATE_CHANGED_ACTION -> {
                    val ni = intent.getParcelableExtra<NetworkInfo>(WifiManager.EXTRA_NETWORK_INFO) ?: return
                    when (ni.detailedState) {
                        NetworkInfo.DetailedState.OBTAINING_IPADDR -> {
                            connectingPhase = AexStrings.t("Obtaining IP...", "Memperoleh IP...")
                            if (host.isTabActive()) updateNetworksSlotSafely()
                        }
                        NetworkInfo.DetailedState.CONNECTED -> {
                            connectingSsid = null
                            connectingPhase = null
                            if (host.isTabActive()) onRefresh()
                        }
                        NetworkInfo.DetailedState.DISCONNECTED -> {
                            if (host.isTabActive()) onRefresh()
                        }
                        else -> {}
                    }
                }
                WifiManager.SCAN_RESULTS_AVAILABLE_ACTION -> {
                    isScanningUi = false
                    if (host.isTabActive()) updateNetworksSlotSafely()
                }
                ConnectivityManager.CONNECTIVITY_ACTION -> {
                    if (host.isTabActive()) onRefresh()
                }
            }
        }
    }

    fun startListening() {
        if (receiverRegistered) return
        val f = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            addAction(ConnectivityManager.CONNECTIVITY_ACTION)
        }
        try {
            ctx.registerReceiver(netReceiver, f)
            receiverRegistered = true
        } catch (_: Throwable) {}
    }

    fun stopListening() {
        if (!receiverRegistered) return
        try { ctx.unregisterReceiver(netReceiver) } catch (_: Throwable) {}
        receiverRegistered = false
    }

    fun getSidebarSummary(): String {
        val ethIp = getEthernetIpIfUp()
        if (ethIp != null) return "Ethernet • ${AexStrings.t("Connected", "Terhubung")}"
        val info = wifi?.connectionInfo
        val ssid = cleanSsid(info?.ssid)
        return if (wifi?.isWifiEnabled == true && ssid.isNotEmpty() && (info?.ipAddress ?: 0) != 0) {
            "$ssid • ${AexStrings.t("Connected", "Terhubung")}"
        } else {
            AexStrings.t("Not connected", "Tidak terhubung")
        }
    }

    fun render(container: LinearLayout) {
        container.addView(SettingsTheme.sectionTitle(ctx, AexStrings.t("Network & Internet", "Jaringan & Internet")))
        container.addView(SettingsTheme.sectionSubtitle(ctx, AexStrings.t(
            "Manage Wi-Fi connections, local IP address, and custom DNS.",
            "Kelola koneksi Wi-Fi, alamat IP lokal, dan DNS pribadi."
        )))

        // 1. Wi-Fi Master Toggle
        val wifiEnabled = wifi?.isWifiEnabled == true
        container.addView(SettingsTheme.toggleRow(
            ctx,
            "Wi-Fi",
            if (wifiEnabled) AexStrings.t("Wireless networking active", "Jaringan nirkabel aktif")
            else AexStrings.t("Turn on Wi-Fi to see nearby networks", "Aktifkan Wi-Fi untuk memindai jaringan sekitar"),
            wifiEnabled
        ) {
            try {
                wifi?.isWifiEnabled = !wifiEnabled
                Toast.makeText(ctx, if (wifiEnabled) AexStrings.t("Disabling Wi-Fi...", "Mematikan Wi-Fi...") else AexStrings.t("Enabling Wi-Fi...", "Mengaktifkan Wi-Fi..."), Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {}
        })

        // 2. Ethernet Hero Card if active
        val ethIp = getEthernetIpIfUp()
        if (ethIp != null) {
            container.addView(buildHeroCard(
                title = "Ethernet (LAN)",
                subtitle = AexStrings.t("Connected • Wired 100 Mbps", "Terhubung • Kabel LAN"),
                rightTop = ethIp,
                rightBottom = "eth0",
                icon = SettingsIcons.ethernet(SettingsTheme.PRIMARY)
            ) {
                AexDialog.showDetailsModal(ctx, "Ethernet (LAN)", listOf(
                    AexStrings.t("Status", "Status") to AexStrings.t("Connected", "Terhubung"),
                    "IPv4" to ethIp,
                    "DNS 1" to formatDns(0, "net.dns1"),
                    "DNS 2" to formatDns(0, "net.dns2")
                ))
            })
        }

        // 3. Active Wi-Fi Hero Card
        val wi = wifi?.connectionInfo
        val curSsid = if (wifiEnabled) cleanSsid(wi?.ssid) else ""
        activeCurrentSsid = curSsid
        if (wifiEnabled && curSsid.isNotEmpty() && wi != null && wi.ipAddress != 0) {
            val dhcp = wifi?.dhcpInfo
            val ip = formatIp(wi.ipAddress)
            val gw = formatIp(dhcp?.gateway ?: 0)
            val mask = resolveSubnetMask(dhcp?.netmask ?: 0)
            val dns1 = formatDns(dhcp?.dns1 ?: 0, "net.dns1")
            val dns2 = formatDns(dhcp?.dns2 ?: 0, "net.dns2")
            val mac = resolveRealMac(wi.macAddress)
            val bars = (WifiManager.calculateSignalLevel(wi.rssi, 4) + 1).coerceIn(1, 4)
            val pct = ((wi.rssi + 100).coerceIn(0, 50) * 2)
            val band = if (wi.frequency >= 4900) "5 GHz" else "2.4 GHz"
            val netId = wi.networkId

            container.addView(buildHeroCard(
                title = curSsid,
                subtitle = "${AexStrings.t("Connected", "Terhubung")} • $band • ${AexStrings.t("Signal", "Sinyal")} ($pct%)",
                rightTop = ip,
                rightBottom = "Gateway $gw",
                icon = SettingsIcons.wifiBars(bars, true)
            ) {
                AexDialog.showDetailsModal(
                    ctx,
                    curSsid,
                    listOf(
                        "IPv4" to ip,
                        "Gateway" to gw,
                        AexStrings.t("Subnet Mask", "Subnet Mask") to mask,
                        "DNS 1" to dns1,
                        "DNS 2" to dns2,
                        AexStrings.t("Band / Speed", "Pita / Kecepatan") to "$band • ${wi.linkSpeed} Mbps",
                        "MAC (wlan0)" to mac
                    ),
                    destructiveActionLabel = AexStrings.t("Forget Network", "Lupakan Jaringan")
                ) {
                    if (netId >= 0) {
                        wifi?.removeNetwork(netId)
                        wifi?.saveConfiguration()
                        Toast.makeText(ctx, AexStrings.t("Forgot ", "Melupakan ") + curSsid, Toast.LENGTH_SHORT).show()
                        onRefresh()
                    }
                }
            })
        }

        // 4. Available Wi-Fi Networks Slot
        if (wifiEnabled) {
            container.addView(SettingsTheme.groupHeader(ctx, AexStrings.t("Available Networks", "Jaringan Tersedia")))

            val slot = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            activeNetworksSlot = slot
            container.addView(slot)
            populateNetworksSlot(slot, curSsid)

            if (!hasFetchedFallbackOnce && !fallbackFetchInFlight) {
                hasFetchedFallbackOnce = true
                try { wifi?.startScan() } catch (_: Throwable) {}
                fetchDumpsysFallback(slot, activeScan = false)
            }

            container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Scan Wi-Fi Networks", "Pindai Ulang Wi-Fi"),
                AexStrings.t("Refresh nearby 2.4 GHz / 5 GHz access points", "Segarkan daftar Wi-Fi di sekitar"),
                if (isScanningUi) "..." else null
            ) {
                isScanningUi = true
                try { wifi?.startScan() } catch (_: Throwable) {}
                fetchDumpsysFallback(slot, activeScan = true)
            })

            container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Add Hidden Network", "Tambah Jaringan Tersembunyi"),
                AexStrings.t("Connect manually by entering SSID & password", "Sambungkan manual dengan SSID & kata sandi")
            ) {
                AexDialog.showHiddenWifiModal(ctx) { ssid, pass -> connectWifi(ssid, pass, hidden = true) }
            })
        }

        // 5. Advanced: Diagnostics & Custom DNS Sub-Screen
        container.addView(SettingsTheme.groupHeader(ctx, AexStrings.t("Advanced & DNS", "Pengaturan Lanjutan & DNS")))
        val activeDns = formatDns(wifi?.dhcpInfo?.dns1 ?: 0, "net.dns1")
        container.addView(SettingsTheme.actionRow(
            ctx,
            AexStrings.t("Network Diagnostics & DNS", "Diagnostik Jaringan & DNS"),
            AexStrings.t("Ping test, latency check & Cloudflare / Google / AdGuard DNS", "Uji ping, cek latensi & pilih Cloudflare / Google / AdGuard DNS"),
            activeDns,
            SettingsTheme.PRIMARY,
            showChevron = true,
            leadingIcon = SettingsIcons.speed(SettingsTheme.PRIMARY)
        ) {
            ctx.startActivity(Intent(ctx, NetworkDiagnosticsActivity::class.java))
        })
    }

    private fun buildHeroCard(
        title: String,
        subtitle: String,
        rightTop: String,
        rightBottom: String,
        icon: android.graphics.drawable.Drawable,
        onClick: () -> Unit
    ): LinearLayout {
        val px = SettingsTheme.dp(ctx, 16f)
        val py = SettingsTheme.dp(ctx, 14f)
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(px, py, px, py)
            background = SettingsTheme.focusableRowBg(ctx, radiusDp = 8f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = SettingsTheme.dp(ctx, 10f)
            }
        }
        val iv = ImageView(ctx).apply {
            setImageDrawable(icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val sz = SettingsTheme.dp(ctx, 26f)
        card.addView(iv, LinearLayout.LayoutParams(sz, sz))

        val left = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        left.addView(TextView(ctx).apply {
            text = title
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        left.addView(TextView(ctx).apply {
            text = subtitle
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        })
        card.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = SettingsTheme.dp(ctx, 14f)
            marginEnd = SettingsTheme.dp(ctx, 12f)
        })

        val right = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }
        right.addView(TextView(ctx).apply {
            text = rightTop
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.MONOSPACE
        })
        right.addView(TextView(ctx).apply {
            text = rightBottom
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
        })
        card.addView(right)
        card.setOnClickListener { onClick() }
        return card
    }

    private fun updateNetworksSlotSafely() {
        val slot = activeNetworksSlot ?: return
        if (!slot.isAttachedToWindow) return
        host.runFocusSafeSlotUpdate { populateNetworksSlot(slot, activeCurrentSsid) }
    }

    private fun populateNetworksSlot(slot: LinearLayout, currentSsid: String) {
        slot.removeAllViews()
        val nets = collectNetworks(currentSsid)
        val savedMap = getSavedNetworksMap()

        if (nets.isEmpty()) {
            slot.addView(TextView(ctx).apply {
                text = if (isScanningUi || fallbackFetchInFlight) AexStrings.t("Scanning nearby Wi-Fi...", "Memindai jaringan Wi-Fi sekitar...")
                else AexStrings.t("No other Wi-Fi networks detected.", "Tidak ada jaringan Wi-Fi lain terdeteksi.")
                setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                val py = SettingsTheme.dp(ctx, 10f)
                setPadding(SettingsTheme.dp(ctx, 4f), py, 0, py)
            })
            return
        }

        for (entry in nets.take(8)) {
            val savedId = savedMap[entry.ssid]
            val bars = (WifiManager.calculateSignalLevel(entry.rssi, 4) + 1).coerceIn(1, 4)
            val band = if (entry.freqMhz >= 4900) "5 GHz" else "2.4 GHz"
            val isConnecting = connectingSsid == entry.ssid
            val sub = when {
                isConnecting -> connectingPhase ?: AexStrings.t("Connecting...", "Menyambungkan...")
                savedId != null -> "${AexStrings.t("Saved", "Tersimpan")} • $band"
                entry.secured -> "${AexStrings.t("Secured WPA/WPA2", "Dilindungi WPA2")} • $band"
                else -> "${AexStrings.t("Open", "Terbuka")} • $band"
            }

            val row = SettingsTheme.actionRow(
                ctx = ctx,
                title = entry.ssid,
                subtitle = sub,
                value = if (isConnecting) "..." else if (savedId != null) AexStrings.t("Saved", "Tersimpan") else null,
                valueColor = SettingsTheme.PRIMARY,
                leadingIcon = SettingsIcons.wifiBars(bars, true, if (isConnecting) SettingsTheme.PRIMARY else SettingsTheme.ON_SURFACE_SOFT)
            ) {
                if (savedId != null) {
                    AexDialog.showPicker(
                        ctx,
                        entry.ssid,
                        AexStrings.t("Saved network", "Jaringan tersimpan"),
                        arrayOf(
                            AexStrings.t("Connect", "Hubungkan"),
                            AexStrings.t("Change Password", "Ubah Sandi"),
                            AexStrings.t("Forget Network", "Lupakan Jaringan")
                        ),
                        -1
                    ) { which ->
                        when (which) {
                            0 -> {
                                connectingSsid = entry.ssid
                                connectingPhase = AexStrings.t("Connecting...", "Menyambungkan...")
                                wifi?.disconnect()
                                wifi?.enableNetwork(savedId, true)
                                wifi?.reconnect()
                                updateNetworksSlotSafely()
                            }
                            1 -> AexDialog.showWifiPasswordModal(ctx, entry.ssid) { p -> connectWifi(entry.ssid, p, false) }
                            2 -> {
                                wifi?.removeNetwork(savedId)
                                wifi?.saveConfiguration()
                                updateNetworksSlotSafely()
                            }
                        }
                    }
                } else if (entry.secured) {
                    AexDialog.showWifiPasswordModal(ctx, entry.ssid) { p -> connectWifi(entry.ssid, p, false) }
                } else {
                    connectWifi(entry.ssid, "", false)
                }
            }
            if (entry.secured) {
                val lock = ImageView(ctx).apply {
                    setImageDrawable(SettingsIcons.padlock(SettingsTheme.ON_SURFACE_MUTED))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                val lsz = SettingsTheme.dp(ctx, 16f)
                row.addView(lock, LinearLayout.LayoutParams(lsz, lsz).apply { marginStart = SettingsTheme.dp(ctx, 8f) })
            }
            slot.addView(row)
        }
    }

    private fun collectNetworks(currentSsid: String): List<WifiEntry> {
        val all = ArrayList<WifiEntry>()
        try {
            wifi?.scanResults?.forEach { sr ->
                val s = sr?.SSID?.trim() ?: ""
                if (s.isNotEmpty() && s != currentSsid) {
                    all.add(WifiEntry(s, sr.frequency, sr.level, isSecured(sr.capabilities)))
                }
            }
        } catch (_: Throwable) {}
        if (all.isEmpty() && fallbackEntries.isNotEmpty()) {
            all.addAll(fallbackEntries.filter { it.ssid != currentSsid })
        }
        all.sortByDescending { it.rssi }
        val dedup = LinkedHashMap<String, WifiEntry>()
        for (e in all) if (!dedup.containsKey(e.ssid)) dedup[e.ssid] = e
        return dedup.values.toList()
    }

    private fun fetchDumpsysFallback(slot: LinearLayout, activeScan: Boolean) {
        if (fallbackFetchInFlight) return
        fallbackFetchInFlight = true
        val gen = ++scanGeneration
        val dumpCmd = "if [ -x /system/xbin/busybox ]; then dumpsys wifi | /system/xbin/busybox sed -n '/Latest scan results:/,/^$/p'; else dumpsys wifi; fi"
        val cmd = if (activeScan) "sleep 1; $dumpCmd" else dumpCmd
        RootShell.execAsync(cmd) { _, out ->
            fallbackFetchInFlight = false
            isScanningUi = false
            if (!RootShell.isUiAlive(ctx) || gen != scanGeneration) return@execAsync
            val parsed = parseDumpsysScanResults(out)
            if (parsed.isNotEmpty()) fallbackEntries = parsed
            if (host.isTabActive() && slot.isAttachedToWindow) updateNetworksSlotSafely()
        }
    }

    private fun parseDumpsysScanResults(out: String): List<WifiEntry> {
        val list = ArrayList<WifiEntry>()
        var inSec = false
        for (line in out.lineSequence()) {
            if (line.contains("Latest scan results:")) { inSec = true; continue }
            if (!inSec) continue
            if (line.trim().isEmpty()) break
            val m = DUMPSYS_SCAN_LINE.matchEntire(line) ?: continue
            val ssid = m.groupValues[4].trim()
            if (ssid.isEmpty() || ssid.startsWith("\\x00")) continue
            val freq = m.groupValues[2].trim().toIntOrNull() ?: 2412
            val rssi = m.groupValues[3].trim().toIntOrNull() ?: -80
            val flags = m.groupValues[5]
            list.add(WifiEntry(ssid, freq, rssi, isSecured(flags)))
        }
        return list
    }

    private fun getSavedNetworksMap(): Map<String, Int> {
        val map = HashMap<String, Int>()
        try {
            wifi?.configuredNetworks?.forEach { cfg ->
                val clean = cleanSsid(cfg?.SSID)
                if (clean.isNotEmpty()) map[clean] = cfg.networkId
            }
        } catch (_: Throwable) {}
        return map
    }

    private fun connectWifi(ssid: String, password: String, hidden: Boolean) {
        try {
            val quoted = quoteWifi(ssid)
            wifi?.configuredNetworks?.forEach { c ->
                if (c.SSID == quoted) wifi.removeNetwork(c.networkId)
            }
            val cfg = WifiConfiguration().apply {
                SSID = quoted
                hiddenSSID = hidden
                status = WifiConfiguration.Status.ENABLED
                if (password.isNotEmpty()) {
                    preSharedKey = quoteWifi(password)
                    allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK)
                } else {
                    allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                }
            }
            val netId = wifi?.addNetwork(cfg) ?: -1
            if (netId == -1) {
                Toast.makeText(ctx, AexStrings.t("Failed to save Wi-Fi config", "Gagal menyimpan konfigurasi Wi-Fi"), Toast.LENGTH_SHORT).show()
                return
            }
            connectingSsid = ssid
            connectingPhase = AexStrings.t("Connecting...", "Menyambungkan...")
            wifi?.disconnect()
            wifi?.enableNetwork(netId, true)
            wifi?.reconnect()
            wifi?.saveConfiguration()
            updateNetworksSlotSafely()
        } catch (e: Throwable) {
            Toast.makeText(ctx, "Wi-Fi error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getEthernetIpIfUp(): String? {
        try {
            var ethUp = connMgr?.activeNetworkInfo?.let { it.isConnected && it.type == ConnectivityManager.TYPE_ETHERNET } == true
            if (!ethUp) {
                try {
                    BufferedReader(FileReader("/sys/class/net/eth0/carrier")).use { ethUp = it.readLine()?.trim() == "1" }
                } catch (_: Throwable) {}
            }
            if (!ethUp) return null
            val eth = NetworkInterface.getByName("eth0") ?: return null
            if (!eth.isUp) return null
            val addrs = eth.inetAddresses
            while (addrs.hasMoreElements()) {
                val a = addrs.nextElement()
                if (!a.isLoopbackAddress && a is Inet4Address) return a.hostAddress
            }
        } catch (_: Throwable) {}
        return null
    }

    private fun quoteWifi(raw: String): String = "\"${raw.replace("\\", "\\\\").replace("\"", "\\\"")}\""
    private fun isSecured(caps: String?): Boolean = caps != null && (caps.contains("WPA") || caps.contains("WEP") || caps.contains("PSK") || caps.contains("EAP"))
    private fun cleanSsid(raw: String?): String {
        val s = raw?.replace("\"", "")?.trim() ?: ""
        return if (s.equals("<unknown ssid>", true)) "" else s
    }
}
