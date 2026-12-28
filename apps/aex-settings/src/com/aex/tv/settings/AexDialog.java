package com.aex.tv.settings;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.CountDownTimer;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 100% Custom AEX Midnight TV Overlay Modals — zero stock Android 6 AlertDialogs.
 * Crisp Electric Blue D-pad focus rings, readable typography, and Back-key safety.
 */
public final class AexDialog {
    public interface OnPickListener {
        void onPick(int index);
    }

    public interface MessageFormatter {
        String format(long secondsLeft);
    }

    private AexDialog() {}

    public static void showPicker(
            Context ctx,
            String title,
            String subtitle,
            final String[] items,
            int checkedIndex,
            final OnPickListener listener) {
        if (!RootShell.isUiAlive(ctx) || items == null || items.length == 0) return;

        final Dialog dlg = createModal(ctx, 460);
        LinearLayout card = buildCard(ctx, title, subtitle);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setFocusable(false);
        scroll.setFocusableInTouchMode(false);
        scroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);

        final int baseId = 0x7B1000;
        View firstFocus = null;
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            boolean checked = (i == checkedIndex);
            LinearLayout row = SettingsTheme.actionRow(
                    ctx,
                    items[i],
                    null,
                    checked ? "✓" : null,
                    SettingsTheme.ACCENT_CYAN,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dlg.dismiss();
                            if (listener != null) listener.onPick(idx);
                        }
                    });
            int id = baseId + i;
            row.setId(id);
            row.setNextFocusLeftId(id);
            row.setNextFocusRightId(id);
            row.setNextFocusUpId(i == 0 ? id : (baseId + i - 1));
            row.setNextFocusDownId(i == items.length - 1 ? id : (baseId + i + 1));
            list.addView(row);
            if (checked || firstFocus == null) firstFocus = row;
        }
        scroll.addView(list, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (items.length > 7) {
            slp.height = SettingsTheme.dp(ctx, 340);
        }
        card.addView(scroll, slp);

        dlg.setContentView(card);
        dlg.show();
        if (firstFocus != null) {
            final View target = firstFocus;
            target.post(new Runnable() { @Override public void run() { target.requestFocus(); } });
        }
    }

    public static void showConfirm(
            Context ctx,
            String title,
            String message,
            String confirmLabel,
            boolean destructive,
            final Runnable onConfirm) {
        if (!RootShell.isUiAlive(ctx)) return;

        final Dialog dlg = createModal(ctx, 440);
        LinearLayout card = buildCard(ctx, title, message);

        LinearLayout btnBar = new LinearLayout(ctx);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barLp.topMargin = SettingsTheme.dp(ctx, 18);

        TextView cancelBtn = makeButton(ctx, AexStrings.t("Cancel", "Batal"), false, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { dlg.dismiss(); }
                });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.rightMargin = SettingsTheme.dp(ctx, 10);
        btnBar.addView(cancelBtn, clp);

        TextView okBtn = makeButton(ctx, confirmLabel, true, destructive,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        if (onConfirm != null) onConfirm.run();
                    }
                });
        cancelBtn.setId(0x7B2001);
        okBtn.setId(0x7B2002);
        cancelBtn.setNextFocusLeftId(0x7B2001);
        cancelBtn.setNextFocusRightId(0x7B2002);
        cancelBtn.setNextFocusUpId(0x7B2001);
        cancelBtn.setNextFocusDownId(0x7B2001);
        okBtn.setNextFocusLeftId(0x7B2001);
        okBtn.setNextFocusRightId(0x7B2002);
        okBtn.setNextFocusUpId(0x7B2002);
        okBtn.setNextFocusDownId(0x7B2002);
        btnBar.addView(okBtn);
        card.addView(btnBar, barLp);

        dlg.setContentView(card);
        dlg.show();
        final View defaultFocus = destructive ? cancelBtn : okBtn;
        defaultFocus.post(new Runnable() { @Override public void run() { defaultFocus.requestFocus(); } });
    }

    public static void showCountdownRevert(
            Context ctx,
            String title,
            String keepLabel,
            String revertLabel,
            int seconds,
            final MessageFormatter formatter,
            final Runnable onKeep,
            final Runnable onRevert) {
        if (!RootShell.isUiAlive(ctx)) return;

        final boolean[] decided = new boolean[]{false};
        final Dialog dlg = createModal(ctx, 450);
        LinearLayout card = buildCard(ctx, title, null);

        final TextView msgView = new TextView(ctx);
        msgView.setText(formatter.format(seconds));
        msgView.setTextColor(SettingsTheme.TEXT_SECONDARY);
        msgView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.bottomMargin = SettingsTheme.dp(ctx, 20);
        card.addView(msgView, mlp);

        LinearLayout btnBar = new LinearLayout(ctx);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);

        TextView revertBtn = makeButton(ctx, revertLabel, false, false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (decided[0]) return;
                decided[0] = true;
                dlg.dismiss();
                if (onRevert != null) onRevert.run();
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.rightMargin = SettingsTheme.dp(ctx, 10);
        btnBar.addView(revertBtn, rlp);

        TextView keepBtn = makeButton(ctx, keepLabel, true, false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (decided[0]) return;
                decided[0] = true;
                dlg.dismiss();
                if (onKeep != null) onKeep.run();
            }
        });
        revertBtn.setId(0x7B4001);
        keepBtn.setId(0x7B4002);
        revertBtn.setNextFocusLeftId(0x7B4001);
        revertBtn.setNextFocusRightId(0x7B4002);
        revertBtn.setNextFocusUpId(0x7B4001);
        revertBtn.setNextFocusDownId(0x7B4001);
        keepBtn.setNextFocusLeftId(0x7B4001);
        keepBtn.setNextFocusRightId(0x7B4002);
        keepBtn.setNextFocusUpId(0x7B4002);
        keepBtn.setNextFocusDownId(0x7B4002);
        btnBar.addView(keepBtn);
        card.addView(btnBar);

        final CountDownTimer timer = new CountDownTimer(seconds * 1000L, 1000L) {
            @Override
            public void onTick(long msLeft) {
                if (decided[0] || !dlg.isShowing()) return;
                msgView.setText(formatter.format((msLeft + 999L) / 1000L));
            }

            @Override
            public void onFinish() {
                if (decided[0]) return;
                decided[0] = true;
                try { if (dlg.isShowing()) dlg.dismiss(); } catch (Throwable ignored) {}
                if (onRevert != null) onRevert.run();
            }
        };

        dlg.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface dialog) {
                if (decided[0]) return;
                decided[0] = true;
                if (onRevert != null) onRevert.run();
            }
        });
        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                timer.cancel();
            }
        });

        dlg.setContentView(card);
        dlg.show();
        keepBtn.post(new Runnable() { @Override public void run() { keepBtn.requestFocus(); } });
        timer.start();
    }

    public static Dialog createModal(Context ctx, int widthDp) {
        Dialog dlg = new Dialog(ctx);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(0.72f);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = SettingsTheme.dp(ctx, widthDp);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            w.setAttributes(lp);
        }
        return dlg;
    }

    public static LinearLayout buildCard(Context ctx, String title, String subtitle) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(SettingsTheme.modalBg(ctx));
        int p = SettingsTheme.dp(ctx, 24);
        card.setPadding(p, p, p, p);

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextColor(SettingsTheme.TEXT_PRIMARY);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        tvTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = SettingsTheme.dp(ctx, subtitle != null ? 6 : 16);
        card.addView(tvTitle, tlp);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(ctx);
            tvSub.setText(subtitle);
            tvSub.setTextColor(SettingsTheme.TEXT_SECONDARY);
            tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.bottomMargin = SettingsTheme.dp(ctx, 14);
            card.addView(tvSub, slp);
        }
        return card;
    }

    public static TextView makeButton(
            Context ctx,
            String label,
            boolean primary,
            boolean destructive,
            View.OnClickListener onClick) {
        final TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextColor(SettingsTheme.TEXT_PRIMARY);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);
        btn.setPadding(SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 10),
                SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 10));

        final Drawable idleBg = SettingsTheme.buttonBg(ctx, primary, destructive, false);
        final Drawable focusBg = SettingsTheme.buttonBg(ctx, primary, destructive, true);
        btn.setBackground(idleBg);
        btn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                btn.setBackground(hasFocus ? focusBg : idleBg);
            }
        });
        if (onClick != null) btn.setOnClickListener(onClick);
        return btn;
    }
}
