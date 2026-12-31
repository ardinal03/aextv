package com.aex.tv.settings

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.net.wifi.WifiManager
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Stitch Sub-Screen: Diagnostik Jaringan & DNS — AEX TV OS.
 * - Left (5 cols): Active Network summary, real live Ping telemetry (Gateway, DNS, 1.1.1.1) & Test CTA
 * - Right (7 cols): DNS Provider switcher (DHCP Auto, Cloudflare 1.1.1.1, Google 8.8.8.8, AdGuard 94.140.14.14)
 */
@Suppress("DEPRECATION")
class NetworkDiagnosticsActivity : Activity() {

    private data class DnsPreset(val id: String, val nameEn: String, val nameId: String, val descEn: String, val descId: String, val dns1: String, val dns2: String)

    private val presets = listOf(
        DnsPreset("dhcp", "Automatic (ISP DHCP)", "Otomatis (DHCP ISP)", "Router / ISP default", "Bawaan router / ISP", "", ""),
        DnsPreset("cloudflare", "Cloudflare DNS", "Cloudflare DNS", "1.1.1.1 / 1.0.0.1 • Lowest latency", "1.1.1.1 / 1.0.0.1 • Latensi terendah", "1.1.1.1", "1.0.0.1"),
        DnsPreset("google", "Google Public DNS", "Google Public DNS", "8.8.8.8 / 8.8.4.4 • Reliable & compatible", "8.8.8.8 / 8.8.4.4 • Stabil & kompatibel", "8.8.8.8", "8.8.4.4"),
        DnsPreset("adguard", "AdGuard DNS", "AdGuard DNS", "94.140.14.14 / 94.140.15.15 • Ad & tracker block", "94.140.14.14 / 94.140.15.15 • Blokir iklan & pelacak", "94.140.14.14", "94.140.15.15")
    )

    private lateinit var netNameTv: TextView
    private lateinit var netIpTv: TextView
    private lateinit var pingGwTv: TextView
    private lateinit var pingDnsTv: TextView
    private lateinit var pingInetTv: TextView
    private lateinit var activeDnsTv: TextView
    private lateinit var testBtn: LinearLayout
    private lateinit var testBtnLabel: TextView
    private lateinit var dnsListBox: LinearLayout

    private var gatewayIp = "192.168.1.1"
    private var currentDns1 = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildRoot())
        loadNetworkHeader()
        renderDnsList()
        runPingTests()
        testBtn.post { testBtn.requestFocus() }
    }

    private fun buildRoot(): View {
        val root = FrameLayout(this)
        root.addView(AexDeckBackdropView(this), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val padX = SettingsTheme.dp(this, 32f)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padX, SettingsTheme.dp(this@NetworkDiagnosticsActivity, 24f), padX, SettingsTheme.dp(this@NetworkDiagnosticsActivity, 18f))
        }

        content.addView(SettingsTheme.createBrandTopbar(
            this,
            AexStrings.t("Network Diagnostics & DNS", "Diagnostik Jaringan & DNS"),
            onBack = { finish() }
        ))

        val cols = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }
        cols.addView(buildLeftPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 5f))
        cols.addView(buildRightPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 7f).apply {
            marginStart = SettingsTheme.dp(this@NetworkDiagnosticsActivity, 20f)
        })
        content.addView(cols, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = SettingsTheme.dp(this@NetworkDiagnosticsActivity, 16f)
        })

        // Footer hint
        val footer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        footer.addView(TextView(this).apply {
            text = AexStrings.t("D-Pad to choose DNS • OK to apply", "D-Pad Atas/Bawah untuk memilih DNS • OK untuk menerapkan")
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        footer.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(TextView(this).apply {
            text = AexStrings.t("Back to Settings", "Back kembali ke Pengaturan")
            setTextColor(SettingsTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        content.addView(footer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@NetworkDiagnosticsActivity, 10f)
        })

        root.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return root
    }

    private fun buildLeftPanel(): View {
        val card = SettingsTheme.cardBox(this)
        card.addView(TextView(this).apply {
            text = AexStrings.t("NETWORK STATUS", "STATUS JARINGAN")
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.10f
        })
        netNameTv = TextView(this).apply {
            text = "--"
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        netIpTv = TextView(this).apply {
            text = "--"
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
        }
        card.addView(netNameTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@NetworkDiagnosticsActivity, 4f)
        })
        card.addView(netIpTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@NetworkDiagnosticsActivity, 2f)
        })

        card.addView(SettingsTheme.divider(this))

        pingGwTv = addMetricRow(card, AexStrings.t("Ping Gateway Router", "Ping Gateway Router"))
        pingDnsTv = addMetricRow(card, AexStrings.t("Ping DNS Resolver", "Ping Resolver DNS"))
        pingInetTv = addMetricRow(card, AexStrings.t("Internet Latency (1.1.1.1)", "Latensi Internet (1.1.1.1)"))
        activeDnsTv = addMetricRow(card, AexStrings.t("Active DNS", "DNS Aktif Saat Ini"))

        testBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            isFocusable = true
            isClickable = true
            val py = SettingsTheme.dp(this@NetworkDiagnosticsActivity, 11f)
            setPadding(SettingsTheme.dp(this@NetworkDiagnosticsActivity, 16f), py, SettingsTheme.dp(this@NetworkDiagnosticsActivity, 16f), py)
            background = SettingsTheme.primaryButtonBg(this@NetworkDiagnosticsActivity)
        }
        testBtnLabel = TextView(this).apply {
            text = AexStrings.t("Run Ping & Connection Test", "Uji Ping & Koneksi Sekarang")
            setTextColor(SettingsTheme.ON_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        testBtn.addView(testBtnLabel)
        testBtn.setOnClickListener { runPingTests() }
        card.addView(testBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@NetworkDiagnosticsActivity, 18f)
        })
        return card
    }

    private fun buildRightPanel(): View {
        val card = SettingsTheme.cardBox(this)
        card.addView(TextView(this).apply {
            text = AexStrings.t("Choose DNS Provider", "Pilih Provider DNS")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        card.addView(TextView(this).apply {
            text = AexStrings.t(
                "Speed up domain lookups and reduce streaming buffering without extra apps.",
                "Percepat resolusi domain IPTV & kurangi buffering tanpa aplikasi tambahan."
            )
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@NetworkDiagnosticsActivity, 3f)
        })
        card.addView(SettingsTheme.divider(this))

        dnsListBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        card.addView(dnsListBox)
        return card
    }

    private fun addMetricRow(parent: LinearLayout, label: String): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val py = SettingsTheme.dp(this@NetworkDiagnosticsActivity, 6f)
            setPadding(0, py, 0, py)
        }
        row.addView(TextView(this).apply {
            text = label
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        })
        row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val tv = TextView(this).apply {
            text = "..."
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.MONOSPACE
        }
        row.addView(tv)
        parent.addView(row)
        return tv
    }

    private fun loadNetworkHeader() {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val wi = wm?.connectionInfo
        val dhcp = wm?.dhcpInfo
        val ssid = wi?.ssid?.replace("\"", "")?.trim() ?: ""
        val wifiIp = NetworkSection.formatIp(wi?.ipAddress ?: 0)
        val wifiGw = NetworkSection.formatIp(dhcp?.gateway ?: 0)
        currentDns1 = NetworkSection.formatDns(dhcp?.dns1 ?: 0, "net.dns1")

        if (wifiIp != "-" && ssid.isNotEmpty() && !ssid.equals("<unknown ssid>", true)) {
            if (RootShell.isValidIpv4(wifiGw)) gatewayIp = wifiGw
            netNameTv.text = "$ssid (Wi-Fi)"
            netIpTv.text = "IPv4: $wifiIp • Gateway: $wifiGw"
        } else {
            // Check wired Ethernet (eth0) via NetworkInterface & route table
            val ethIp = resolveEth0Ip()
            if (ethIp != null) {
                netNameTv.text = "Ethernet (eth0)"
                netIpTv.text = "IPv4: $ethIp • Gateway: ..."
                RootShell.execAsync("ip route show dev eth0 2>/dev/null") { _, out ->
                    if (!RootShell.isUiAlive(this)) return@execAsync
                    val gw = Regex("default via ([0-9.]+)").find(out)?.groupValues?.getOrNull(1)
                    if (RootShell.isValidIpv4(gw)) gatewayIp = gw!!
                    netIpTv.text = "IPv4: $ethIp • Gateway: ${gw ?: gatewayIp}"
                    renderDnsList()
                }
            } else {
                netNameTv.text = AexStrings.t("Not Connected", "Tidak Terhubung")
                netIpTv.text = "IPv4: - • Gateway: -"
            }
        }
        activeDnsTv.text = currentDns1
        activeDnsTv.setTextColor(SettingsTheme.PRIMARY)
    }

    private fun resolveEth0Ip(): String? {
        return try {
            val nif = java.net.NetworkInterface.getByName("eth0") ?: return null
            if (!nif.isUp) return null
            val addrs = nif.inetAddresses
            while (addrs.hasMoreElements()) {
                val a = addrs.nextElement()
                if (!a.isLoopbackAddress && a is java.net.Inet4Address) return a.hostAddress
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun renderDnsList() {
        val focusedIdx = (0 until dnsListBox.childCount).firstOrNull { dnsListBox.getChildAt(it).hasFocus() } ?: -1
        dnsListBox.removeAllViews()
        for (p in presets) {
            val isActive = if (p.dns1.isEmpty()) {
                presets.none { it.dns1.isNotEmpty() && it.dns1 == currentDns1 }
            } else {
                currentDns1 == p.dns1
            }
            val title = AexStrings.t(p.nameEn, p.nameId)
            val desc = if (p.id == "dhcp") AexStrings.t("$gatewayIp • Router default", "$gatewayIp • Bawaan router") else AexStrings.t(p.descEn, p.descId)
            dnsListBox.addView(SettingsTheme.actionRow(
                ctx = this,
                title = title,
                subtitle = desc,
                value = if (isActive) AexStrings.t("Active", "Aktif") else AexStrings.t("Select", "Pilih"),
                valueColor = if (isActive) SettingsTheme.PRIMARY else SettingsTheme.ON_SURFACE_VARIANT
            ) {
                applyDnsPreset(p)
            })
        }
        if (focusedIdx >= 0 && dnsListBox.childCount > 0) {
            val target = dnsListBox.getChildAt(focusedIdx.coerceAtMost(dnsListBox.childCount - 1))
            target.post { target.requestFocus() }
        }
    }

    private fun applyDnsPreset(p: DnsPreset) {
        val d1 = if (p.dns1.isEmpty()) gatewayIp else p.dns1
        val d2 = if (p.dns2.isEmpty()) gatewayIp else p.dns2
        if (!RootShell.isValidIpv4(d1) || !RootShell.isValidIpv4(d2)) return
        val cmd = "setprop net.dns1 $d1; setprop net.dns2 $d2; " +
            "NETID=\$(dumpsys connectivity 2>/dev/null | grep 'CONNECTED/CONNECTED' | head -n 1 | sed -n 's/.*Network\\[\\([0-9]*\\)\\].*/\\1/p'); " +
            "[ -z \"\$NETID\" ] && NETID=100; " +
            "ndc resolver setnetdns \"\$NETID\" \"\" $d1 $d2 2>/dev/null || true; " +
            "mkdir -p /data/misc/aexsu && echo \"$d1 $d2\" > /data/misc/aexsu/dns && chmod 644 /data/misc/aexsu/dns"
        RootShell.execAsync(cmd) { _, _ ->
            if (!RootShell.isUiAlive(this)) return@execAsync
            currentDns1 = d1
            activeDnsTv.text = d1
            renderDnsList()
            Toast.makeText(this, AexStrings.t("DNS applied: ", "DNS diterapkan: ") + d1, Toast.LENGTH_SHORT).show()
            runPingTests()
        }
    }

    private fun runPingTests() {
        testBtnLabel.text = AexStrings.t("Testing...", "Menguji...")
        pingGwTv.text = "..."
        pingDnsTv.text = "..."
        pingInetTv.text = "..."

        val gw = if (RootShell.isValidIpv4(gatewayIp)) gatewayIp else "192.168.1.1"
        val dns = if (RootShell.isValidIpv4(currentDns1)) currentDns1 else "1.1.1.1"
        val cmd = "echo ===GW===; ping -c 1 -W 2 $gw 2>&1; echo ===DNS===; ping -c 1 -W 2 $dns 2>&1; echo ===INET===; ping -c 1 -W 2 1.1.1.1 2>&1"

        RootShell.execAsync(cmd) { _, out ->
            if (!RootShell.isUiAlive(this)) return@execAsync
            testBtnLabel.text = AexStrings.t("Run Ping & Connection Test", "Uji Ping & Koneksi Sekarang")
            bindPing(pingGwTv, extractPingMs(out, "===GW===", "===DNS==="))
            bindPing(pingDnsTv, extractPingMs(out, "===DNS===", "===INET==="))
            bindPing(pingInetTv, extractPingMs(out, "===INET===", null))
        }
    }

    private fun extractPingMs(fullOut: String, startMarker: String, endMarker: String?): String? {
        val sIdx = fullOut.indexOf(startMarker)
        if (sIdx < 0) return null
        val from = sIdx + startMarker.length
        val eIdx = if (endMarker != null) fullOut.indexOf(endMarker, from) else -1
        val block = if (eIdx > from) fullOut.substring(from, eIdx) else fullOut.substring(from)
        return Regex("time=([0-9.]+)").find(block)?.groupValues?.getOrNull(1)
    }

    private fun bindPing(tv: TextView, raw: String?) {
        val v = raw?.trim() ?: "timeout"
        val ms = v.toDoubleOrNull()
        if (ms == null) {
            tv.text = AexStrings.t("Timeout", "Gagal")
            tv.setTextColor(SettingsTheme.ERROR)
        } else {
            val rounded = Math.round(ms)
            tv.text = "$rounded ms"
            tv.setTextColor(if (rounded <= 60) SettingsTheme.PRIMARY else if (rounded <= 150) SettingsTheme.WARNING else SettingsTheme.ERROR)
        }
    }
}
