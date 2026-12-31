package com.aex.tv.launcher

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Screen 4: Menu Daya — AEX TV OS (Google Stitch Centered Power Modal).
 * 3 direct 10-foot TV actions: Tidur/Standby, Mulai Ulang, Matikan Perangkat.
 */
object PowerMenuDialog {

    fun show(ctx: Context): Dialog {
        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.76f)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }

        val pad = AexTheme.dp(ctx, 22f)
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = AexTheme.panelDrawable(ctx, AexTheme.SURFACE_CONTAINER, AexTheme.OUTLINE_VARIANT, 8f, 1f)
            setPadding(pad, pad, pad, AexTheme.dp(ctx, 18f))
        }

        // Header
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val titleTv = TextView(ctx).apply {
            text = AexLang.t("Power Menu", "Menu Daya")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val subTv = TextView(ctx).apply {
            text = AexLang.t("AEX TV OS • Choose device action", "AEX TV OS • Pilih tindakan perangkat")
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
        }
        titleCol.addView(titleTv)
        titleCol.addView(subTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(ctx, 3f)
        })
        header.addView(titleCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val closeBtn = AexTheme.createIconButton(
            ctx,
            AexIcons.close(AexTheme.ON_SURFACE_VARIANT),
            AexIcons.close(AexTheme.PRIMARY),
            AexLang.t("Close", "Tutup")
        ) { dialog.dismiss() }
        header.addView(closeBtn)

        card.addView(header)
        card.addView(AexTheme.divider(ctx), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, AexTheme.dp(ctx, 1f))).apply {
            topMargin = AexTheme.dp(ctx, 14f)
            bottomMargin = AexTheme.dp(ctx, 14f)
        })

        // 3 Power Action Rows
        val sleepRow = buildActionRow(
            ctx = ctx,
            icon = AexIcons.bedtime(AexTheme.PRIMARY),
            title = AexLang.t("Sleep / Standby", "Tidur / Standby"),
            subtitle = AexLang.t("Turn off display briefly, wake fast", "Matikan layar sementara, cepat bangun"),
            destructive = false
        ) {
            dialog.dismiss()
            Toast.makeText(ctx, AexLang.t("Entering standby...", "Masuk mode standby..."), Toast.LENGTH_SHORT).show()
            SystemStats.runSuAsync("input keyevent 223")
        }

        val restartRow = buildActionRow(
            ctx = ctx,
            icon = AexIcons.restart(AexTheme.ON_SURFACE_SOFT),
            title = AexLang.t("Restart", "Mulai Ulang"),
            subtitle = AexLang.t("Reboot system to refresh RAM", "Reboot sistem untuk segarkan RAM"),
            destructive = false
        ) {
            subTv.text = AexLang.t("Restarting STB...", "Memulai ulang STB...")
            subTv.setTextColor(AexTheme.PRIMARY)
            Toast.makeText(ctx, AexLang.t("Restarting STB...", "Memulai ulang STB..."), Toast.LENGTH_SHORT).show()
            SystemStats.runSuAsync("reboot")
            dialog.dismiss()
        }

        val shutdownRow = buildActionRow(
            ctx = ctx,
            icon = AexIcons.power(AexTheme.ERROR),
            title = AexLang.t("Power Off", "Matikan Perangkat"),
            subtitle = AexLang.t("Shut down STB power completely", "Matikan daya STB / TV sepenuhnya"),
            destructive = true
        ) {
            subTv.text = AexLang.t("Shutting down STB...", "Mematikan perangkat...")
            subTv.setTextColor(AexTheme.ERROR)
            Toast.makeText(ctx, AexLang.t("Powering off STB...", "Mematikan perangkat..."), Toast.LENGTH_SHORT).show()
            SystemStats.runSuAsync("reboot -p")
            dialog.dismiss()
        }

        val gap = AexTheme.dp(ctx, 10f)
        card.addView(sleepRow)
        card.addView(restartRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        card.addView(shutdownRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })

        // Footer Hint
        val footer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val hintL = TextView(ctx).apply {
            text = AexLang.t("D-Pad Up/Down • OK select", "D-Pad Atas/Bawah • OK pilih")
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        }
        val hintR = TextView(ctx).apply {
            text = AexLang.t("Back cancel", "Back batal")
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        }
        footer.addView(hintL)
        footer.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(hintR)
        card.addView(footer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(ctx, 16f)
        })

        dialog.setContentView(card, ViewGroup.LayoutParams(AexTheme.dp(ctx, 450f), ViewGroup.LayoutParams.WRAP_CONTENT))
        dialog.show()
        sleepRow.post { sleepRow.requestFocus() }
        return dialog
    }

    private fun buildActionRow(
        ctx: Context,
        icon: Drawable,
        title: String,
        subtitle: String,
        destructive: Boolean,
        onClick: () -> Unit
    ): LinearLayout {
        val px = AexTheme.dp(ctx, 14f)
        val py = AexTheme.dp(ctx, 13f)
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(px, py, px, py)
            background = AexTheme.focusableRowBg(ctx, destructive = destructive)
        }

        val iv = ImageView(ctx).apply {
            setImageDrawable(icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val iconSz = AexTheme.dp(ctx, 22f)
        row.addView(iv, LinearLayout.LayoutParams(iconSz, iconSz))

        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val titleTv = TextView(ctx).apply {
            text = title
            setTextColor(if (destructive) AexTheme.ERROR else AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val subTv = TextView(ctx).apply {
            text = subtitle
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        }
        col.addView(titleTv)
        col.addView(subTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(ctx, 2f)
        })
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = AexTheme.dp(ctx, 14f)
            marginEnd = AexTheme.dp(ctx, 10f)
        })

        val chev = ImageView(ctx).apply {
            setImageDrawable(AexIcons.chevronRight(if (destructive) AexTheme.ERROR else AexTheme.ON_SURFACE_MUTED))
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val chevSz = AexTheme.dp(ctx, 18f)
        row.addView(chev, LinearLayout.LayoutParams(chevSz, chevSz))

        row.setOnFocusChangeListener { _, hasFocus ->
            if (!destructive) {
                chev.setImageDrawable(AexIcons.chevronRight(if (hasFocus) AexTheme.PRIMARY else AexTheme.ON_SURFACE_MUTED))
            }
        }
        row.setOnClickListener { onClick() }
        return row
    }
}
