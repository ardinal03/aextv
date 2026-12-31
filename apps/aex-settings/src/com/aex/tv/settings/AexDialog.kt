package com.aex.tv.settings

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.CountDownTimer
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Stitch Signal Green modals for AEX Settings (Picker, Confirm, Countdown Revert, Wi-Fi Password, Hidden SSID, Details). */
object AexDialog {

    private fun createBaseDialog(ctx: Context, widthDp: Float, destructiveBorder: Boolean = false): Pair<Dialog, LinearLayout> {
        val dlg = Dialog(ctx)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.78f)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        val pad = SettingsTheme.dp(ctx, 22f)
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = SettingsTheme.panelDrawable(
                ctx,
                SettingsTheme.SURFACE_CONTAINER,
                if (destructiveBorder) SettingsTheme.ERROR_BORDER else SettingsTheme.OUTLINE_VARIANT,
                8f, 1f
            )
            setPadding(pad, pad, pad, pad)
        }
        dlg.setContentView(card, ViewGroup.LayoutParams(SettingsTheme.dp(ctx, widthDp), ViewGroup.LayoutParams.WRAP_CONTENT))
        return dlg to card
    }

    private fun addHeader(ctx: Context, card: LinearLayout, title: String, subtitle: String? = null) {
        card.addView(TextView(ctx).apply {
            text = title
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        if (!subtitle.isNullOrEmpty()) {
            card.addView(TextView(ctx).apply {
                text = subtitle
                setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = SettingsTheme.dp(ctx, 4f)
            })
        }
        card.addView(SettingsTheme.divider(ctx), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, SettingsTheme.dp(ctx, 1f))).apply {
            topMargin = SettingsTheme.dp(ctx, 12f)
            bottomMargin = SettingsTheme.dp(ctx, 12f)
        })
    }

    private fun buildBtn(ctx: Context, label: String, primary: Boolean, destructive: Boolean, onClick: () -> Unit): TextView {
        val px = SettingsTheme.dp(ctx, 18f)
        val py = SettingsTheme.dp(ctx, 10f)
        return TextView(ctx).apply {
            text = label
            setTextColor(if (primary && !destructive) SettingsTheme.ON_PRIMARY else SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", if (primary) Typeface.BOLD else Typeface.NORMAL)
            setPadding(px, py, px, py)
            isFocusable = true
            isClickable = true
            background = if (primary) SettingsTheme.primaryButtonBg(ctx, destructive) else SettingsTheme.focusableRowBg(ctx, destructive)
            setOnClickListener { onClick() }
        }
    }

    fun showPicker(
        ctx: Context,
        title: String,
        subtitle: String?,
        items: Array<String>,
        checkedIdx: Int,
        onPick: (Int) -> Unit
    ): Dialog? {
        if (!RootShell.isUiAlive(ctx)) return null
        val (dlg, card) = createBaseDialog(ctx, 480f)
        addHeader(ctx, card, title, subtitle)

        val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
        val list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        var focusTarget: View? = null

        for (i in items.indices) {
            val selected = i == checkedIdx
            val row = SettingsTheme.actionRow(
                ctx = ctx,
                title = items[i],
                value = if (selected) AexStrings.t("Active", "Aktif") else null,
                valueColor = SettingsTheme.PRIMARY
            ) {
                runCatching { dlg.dismiss() }
                onPick(i)
            }
            if (selected || focusTarget == null) focusTarget = row
            list.addView(row)
        }
        scroll.addView(list)
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        dlg.show()
        focusTarget?.post { focusTarget.requestFocus() }
        return dlg
    }

    fun showConfirm(
        ctx: Context,
        title: String,
        message: String,
        confirmLabel: String,
        destructive: Boolean,
        onConfirm: () -> Unit
    ): Dialog? {
        if (!RootShell.isUiAlive(ctx)) return null
        val (dlg, card) = createBaseDialog(ctx, 460f, destructiveBorder = destructive)
        addHeader(ctx, card, title, null)

        card.addView(TextView(ctx).apply {
            text = message
            setTextColor(SettingsTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = SettingsTheme.dp(ctx, 18f)
        })

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        val cancelBtn = buildBtn(ctx, AexStrings.t("Cancel", "Batal"), primary = false, destructive = false) { runCatching { dlg.dismiss() } }
        val okBtn = buildBtn(ctx, confirmLabel, primary = true, destructive = destructive) {
            runCatching { dlg.dismiss() }
            onConfirm()
        }
        row.addView(cancelBtn)
        row.addView(okBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = SettingsTheme.dp(ctx, 10f)
        })
        card.addView(row)
        dlg.show()
        (if (destructive) cancelBtn else okBtn).post { (if (destructive) cancelBtn else okBtn).requestFocus() }
        return dlg
    }

    fun showCountdownRevert(
        ctx: Context,
        title: String,
        keepLabel: String,
        revertLabel: String,
        seconds: Int,
        formatMsg: (Long) -> String,
        onKeep: () -> Unit,
        onRevert: () -> Unit
    ): Dialog? {
        if (!RootShell.isUiAlive(ctx)) return null
        val (dlg, card) = createBaseDialog(ctx, 470f)
        addHeader(ctx, card, title, null)

        val msgTv = TextView(ctx).apply {
            text = formatMsg(seconds.toLong())
            setTextColor(SettingsTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        }
        card.addView(msgTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = SettingsTheme.dp(ctx, 18f)
        })

        var handled = false
        val timer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(ms: Long) {
                if (RootShell.isUiAlive(ctx) && dlg.isShowing) {
                    msgTv.text = formatMsg(Math.max(1L, (ms + 999L) / 1000L))
                }
            }
            override fun onFinish() {
                if (!handled) {
                    handled = true
                    runCatching { if (dlg.isShowing) dlg.dismiss() }
                    onRevert()
                }
            }
        }

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        val revertBtn = buildBtn(ctx, revertLabel, primary = false, destructive = false) {
            if (!handled) {
                handled = true
                timer.cancel()
                runCatching { dlg.dismiss() }
                onRevert()
            }
        }
        val keepBtn = buildBtn(ctx, keepLabel, primary = true, destructive = false) {
            if (!handled) {
                handled = true
                timer.cancel()
                runCatching { dlg.dismiss() }
                onKeep()
            }
        }
        row.addView(revertBtn)
        row.addView(keepBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = SettingsTheme.dp(ctx, 10f)
        })
        card.addView(row)

        dlg.setOnDismissListener {
            timer.cancel()
            if (!handled) {
                handled = true
                onRevert()
            }
        }
        dlg.show()
        timer.start()
        keepBtn.post { keepBtn.requestFocus() }
        return dlg
    }

    fun showWifiPasswordModal(ctx: Context, ssid: String, onSubmit: (String) -> Unit): Dialog? {
        if (!RootShell.isUiAlive(ctx)) return null
        val (dlg, card) = createBaseDialog(ctx, 500f)
        addHeader(ctx, card, ssid, AexStrings.t("Enter Wi-Fi password (min 8 chars)", "Masukkan sandi Wi-Fi (min 8 karakter)"))

        var visible = false
        val inputWrap = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = SettingsTheme.panelDrawable(ctx, SettingsTheme.SURFACE_CONTAINER_LOW, SettingsTheme.OUTLINE_VARIANT, 6f, 1f)
            val px = SettingsTheme.dp(ctx, 12f)
            setPadding(px, SettingsTheme.dp(ctx, 4f), SettingsTheme.dp(ctx, 6f), SettingsTheme.dp(ctx, 4f))
        }
        val input = EditText(ctx).apply {
            hint = AexStrings.t("Password", "Kata sandi")
            setHintTextColor(SettingsTheme.ON_SURFACE_MUTED)
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            background = null
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_DONE
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val eyeBtn = FrameLayout(ctx).apply {
            isFocusable = true
            isClickable = true
            background = SettingsTheme.circleIconBg(ctx, false)
        }
        val eyeIv = ImageView(ctx).apply {
            setImageDrawable(SettingsIcons.eye(false, SettingsTheme.ON_SURFACE_VARIANT))
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        eyeBtn.addView(eyeIv, FrameLayout.LayoutParams(SettingsTheme.dp(ctx, 20f), SettingsTheme.dp(ctx, 20f), Gravity.CENTER))
        eyeBtn.setOnFocusChangeListener { v, f ->
            v.background = SettingsTheme.circleIconBg(ctx, f)
            eyeIv.setImageDrawable(SettingsIcons.eye(visible, if (f) SettingsTheme.PRIMARY else SettingsTheme.ON_SURFACE_VARIANT))
        }
        eyeBtn.setOnClickListener {
            visible = !visible
            input.inputType = InputType.TYPE_CLASS_TEXT or
                if (visible) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD
            input.setSelection(input.text.length)
            eyeIv.setImageDrawable(SettingsIcons.eye(visible, SettingsTheme.PRIMARY))
        }

        inputWrap.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        inputWrap.addView(eyeBtn, LinearLayout.LayoutParams(SettingsTheme.dp(ctx, 36f), SettingsTheme.dp(ctx, 36f)))
        card.addView(inputWrap)

        val errTv = TextView(ctx).apply {
            setTextColor(SettingsTheme.ERROR)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            visibility = View.GONE
        }
        card.addView(errTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(ctx, 6f)
        })

        val submit = {
            val pass = input.text.toString()
            if (pass.length < 8) {
                errTv.text = AexStrings.t("Password must be at least 8 characters.", "Kata sandi minimal 8 karakter.")
                errTv.visibility = View.VISIBLE
            } else {
                dlg.dismiss()
                onSubmit(pass)
            }
        }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }

        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        val cancelBtn = buildBtn(ctx, AexStrings.t("Cancel", "Batal"), primary = false, destructive = false) { dlg.dismiss() }
        val connBtn = buildBtn(ctx, AexStrings.t("Connect", "Hubungkan"), primary = true, destructive = false) { submit() }
        btnRow.addView(cancelBtn)
        btnRow.addView(connBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = SettingsTheme.dp(ctx, 10f)
        })
        card.addView(btnRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(ctx, 16f)
        })

        dlg.show()
        input.post { input.requestFocus() }
        return dlg
    }

    fun showHiddenWifiModal(ctx: Context, onSubmit: (String, String) -> Unit): Dialog? {
        if (!RootShell.isUiAlive(ctx)) return null
        val (dlg, card) = createBaseDialog(ctx, 500f)
        addHeader(ctx, card, AexStrings.t("Add Hidden Network", "Tambah Jaringan Tersembunyi"),
            AexStrings.t("Leave password empty for open Wi-Fi.", "Kosongkan sandi untuk Wi-Fi terbuka."))

        val ssidIn = EditText(ctx).apply {
            hint = "SSID"
            setHintTextColor(SettingsTheme.ON_SURFACE_MUTED)
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            isSingleLine = true
            val px = SettingsTheme.dp(ctx, 12f)
            val py = SettingsTheme.dp(ctx, 10f)
            setPadding(px, py, px, py)
            background = SettingsTheme.panelDrawable(ctx, SettingsTheme.SURFACE_CONTAINER_LOW, SettingsTheme.OUTLINE_VARIANT, 6f, 1f)
        }
        val passIn = EditText(ctx).apply {
            hint = AexStrings.t("Password (optional)", "Kata sandi (opsional)")
            setHintTextColor(SettingsTheme.ON_SURFACE_MUTED)
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            val px = SettingsTheme.dp(ctx, 12f)
            val py = SettingsTheme.dp(ctx, 10f)
            setPadding(px, py, px, py)
            background = SettingsTheme.panelDrawable(ctx, SettingsTheme.SURFACE_CONTAINER_LOW, SettingsTheme.OUTLINE_VARIANT, 6f, 1f)
        }
        val errTv = TextView(ctx).apply {
            setTextColor(SettingsTheme.ERROR)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            visibility = View.GONE
        }

        card.addView(ssidIn)
        card.addView(passIn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(ctx, 10f)
        })
        card.addView(errTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(ctx, 6f)
        })

        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        val cancelBtn = buildBtn(ctx, AexStrings.t("Cancel", "Batal"), primary = false, destructive = false) { dlg.dismiss() }
        val okBtn = buildBtn(ctx, AexStrings.t("Connect", "Hubungkan"), primary = true, destructive = false) {
            val s = ssidIn.text.toString().trim()
            val p = passIn.text.toString()
            if (s.isEmpty()) {
                errTv.text = AexStrings.t("SSID cannot be empty.", "SSID tidak boleh kosong.")
                errTv.visibility = View.VISIBLE
            } else if (p.isNotEmpty() && p.length < 8) {
                errTv.text = AexStrings.t("WPA password requires at least 8 characters.", "Sandi WPA minimal 8 karakter.")
                errTv.visibility = View.VISIBLE
            } else {
                dlg.dismiss()
                onSubmit(s, p)
            }
        }
        btnRow.addView(cancelBtn)
        btnRow.addView(okBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = SettingsTheme.dp(ctx, 10f)
        })
        card.addView(btnRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(ctx, 16f)
        })

        dlg.show()
        ssidIn.post { ssidIn.requestFocus() }
        return dlg
    }

    fun showDetailsModal(
        ctx: Context,
        title: String,
        rows: List<Pair<String, String>>,
        destructiveActionLabel: String? = null,
        onDestructive: (() -> Unit)? = null
    ): Dialog? {
        if (!RootShell.isUiAlive(ctx)) return null
        val (dlg, card) = createBaseDialog(ctx, 500f)
        addHeader(ctx, card, title, null)

        for ((k, v) in rows) {
            card.addView(SettingsTheme.kvRow(ctx, k, v))
        }

        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        if (destructiveActionLabel != null && onDestructive != null) {
            val dBtn = buildBtn(ctx, destructiveActionLabel, primary = false, destructive = true) {
                dlg.dismiss()
                onDestructive()
            }
            btnRow.addView(dBtn)
        }
        val closeBtn = buildBtn(ctx, AexStrings.t("Close", "Tutup"), primary = true, destructive = false) { dlg.dismiss() }
        btnRow.addView(closeBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = SettingsTheme.dp(ctx, 10f)
        })
        card.addView(btnRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(ctx, 16f)
        })

        dlg.show()
        closeBtn.post { closeBtn.requestFocus() }
        return dlg
    }
}
