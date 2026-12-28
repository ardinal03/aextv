package com.aex.tv.settings;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Dedicated AEX Midnight Network Modals:
 * - Password Modal with INLINE validation BEFORE dismiss (never wipes typed password on typo!)
 * - Add Hidden Network Modal (SSID + Open/WPA toggle + Password)
 * - Active Connection Details Modal (IP, Gateway, Subnet, DNS, MAC, Band, Speed + actions)
 */
public final class NetworkModals {
    public interface OnPasswordSubmit {
        void onSubmit(String password);
    }

    public interface OnHiddenNetworkSubmit {
        void onSubmit(String ssid, boolean secured, String password);
    }

    private NetworkModals() {}

    public static void showPasswordModal(
            final Context ctx,
            String ssid,
            String subtitle,
            final OnPasswordSubmit onSubmit) {
        if (!RootShell.isUiAlive(ctx)) return;

        final Dialog dlg = AexDialog.createModal(ctx, 500);
        LinearLayout card = AexDialog.buildCard(ctx, ssid,
                subtitle != null ? subtitle
                        : AexStrings.t("Enter Wi-Fi password (8–63 characters)",
                        "Masukkan sandi Wi-Fi (8–63 karakter)"));

        final EditText input = makeStyledInput(ctx, AexStrings.t("Wi-Fi password", "Sandi Wi-Fi"), true);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.bottomMargin = SettingsTheme.dp(ctx, 8);
        card.addView(input, ilp);

        final TextView errorView = new TextView(ctx);
        errorView.setTextColor(SettingsTheme.STATUS_DANGER);
        errorView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        errorView.setVisibility(View.GONE);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.bottomMargin = SettingsTheme.dp(ctx, 12);
        card.addView(errorView, elp);

        final boolean[] visible = new boolean[]{false};
        LinearLayout btnBar = new LinearLayout(ctx);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = SettingsTheme.dp(ctx, 6);

        final TextView toggleBtn = AexDialog.makeButton(ctx, AexStrings.t("Show", "Lihat"), false, false, null);
        toggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                visible[0] = !visible[0];
                input.setInputType(InputType.TYPE_CLASS_TEXT | (visible[0]
                        ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        : InputType.TYPE_TEXT_VARIATION_PASSWORD));
                input.setSelection(input.getText() != null ? input.getText().length() : 0);
                toggleBtn.setText(visible[0]
                        ? AexStrings.t("Hide", "Sembunyikan")
                        : AexStrings.t("Show", "Lihat"));
            }
        });
        btnBar.addView(toggleBtn);
        btnBar.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 1f));

        TextView cancelBtn = AexDialog.makeButton(ctx, AexStrings.t("Cancel", "Batal"), false, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { dlg.dismiss(); }
                });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.rightMargin = SettingsTheme.dp(ctx, 10);
        btnBar.addView(cancelBtn, clp);

        final TextView connectBtn = AexDialog.makeButton(ctx, AexStrings.t("Connect", "Sambungkan"), true, false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String pass = input.getText() != null ? input.getText().toString() : "";
                        if (pass.length() < 8 || pass.length() > 63) {
                            errorView.setText(AexStrings.t(
                                    "Password must be between 8 and 63 characters (" + pass.length() + " entered).",
                                    "Sandi harus 8–63 karakter (terisi " + pass.length() + " karakter)."));
                            errorView.setVisibility(View.VISIBLE);
                            input.requestFocus();
                            return;
                        }
                        hideIme(ctx, input);
                        dlg.dismiss();
                        if (onSubmit != null) onSubmit.onSubmit(pass);
                    }
                });
        btnBar.addView(connectBtn);
        card.addView(btnBar, blp);

        // Strict locked D-pad wiring
        input.setId(0x7C1000);
        toggleBtn.setId(0x7C1001);
        cancelBtn.setId(0x7C1002);
        connectBtn.setId(0x7C1003);
        input.setNextFocusDownId(0x7C1003);
        input.setNextFocusUpId(0x7C1000);
        toggleBtn.setNextFocusUpId(0x7C1000);
        toggleBtn.setNextFocusDownId(0x7C1001);
        toggleBtn.setNextFocusLeftId(0x7C1001);
        toggleBtn.setNextFocusRightId(0x7C1002);
        cancelBtn.setNextFocusUpId(0x7C1000);
        cancelBtn.setNextFocusDownId(0x7C1002);
        cancelBtn.setNextFocusLeftId(0x7C1001);
        cancelBtn.setNextFocusRightId(0x7C1003);
        connectBtn.setNextFocusUpId(0x7C1000);
        connectBtn.setNextFocusDownId(0x7C1003);
        connectBtn.setNextFocusLeftId(0x7C1002);
        connectBtn.setNextFocusRightId(0x7C1003);

        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    hideIme(ctx, input);
                    connectBtn.requestFocus();
                    return true;
                }
                return false;
            }
        });

        dlg.setContentView(wrapFixedModal(ctx, card, 500));
        if (dlg.getWindow() != null) {
            dlg.getWindow().setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            dlg.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
        }
        dlg.show();
        input.post(new Runnable() { @Override public void run() { input.requestFocus(); } });
    }

    public static void showHiddenNetworkModal(
            final Context ctx,
            final OnHiddenNetworkSubmit onSubmit) {
        if (!RootShell.isUiAlive(ctx)) return;

        final Dialog dlg = AexDialog.createModal(ctx, 500);
        LinearLayout card = AexDialog.buildCard(ctx,
                AexStrings.t("Add Hidden Network", "Tambah Jaringan Tersembunyi"),
                AexStrings.t("Enter exact SSID name and security mode.",
                        "Masukkan nama SSID persis dan jenis keamanan."));

        final EditText ssidInput = makeStyledInput(ctx, AexStrings.t("Network name (SSID)", "Nama jaringan (SSID)"), false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = SettingsTheme.dp(ctx, 10);
        card.addView(ssidInput, slp);

        final boolean[] secured = new boolean[]{true};
        final EditText passInput = makeStyledInput(ctx, AexStrings.t("Password (8–63 chars)", "Sandi (8–63 karakter)"), true);

        final TextView secBtn = AexDialog.makeButton(ctx,
                AexStrings.t("Security: WPA / WPA2", "Keamanan: WPA / WPA2"), false, false, null);
        secBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                secured[0] = !secured[0];
                secBtn.setText(secured[0]
                        ? AexStrings.t("Security: WPA / WPA2", "Keamanan: WPA / WPA2")
                        : AexStrings.t("Security: Open (No Password)", "Keamanan: Terbuka (Tanpa Sandi)"));
                passInput.setVisibility(secured[0] ? View.VISIBLE : View.GONE);
            }
        });
        LinearLayout.LayoutParams seclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        seclp.bottomMargin = SettingsTheme.dp(ctx, 10);
        card.addView(secBtn, seclp);

        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.bottomMargin = SettingsTheme.dp(ctx, 8);
        card.addView(passInput, plp);

        final TextView errorView = new TextView(ctx);
        errorView.setTextColor(SettingsTheme.STATUS_DANGER);
        errorView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        errorView.setVisibility(View.GONE);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.bottomMargin = SettingsTheme.dp(ctx, 10);
        card.addView(errorView, elp);

        LinearLayout btnBar = new LinearLayout(ctx);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);

        TextView cancelBtn = AexDialog.makeButton(ctx, AexStrings.t("Cancel", "Batal"), false, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { dlg.dismiss(); }
                });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.rightMargin = SettingsTheme.dp(ctx, 10);
        btnBar.addView(cancelBtn, clp);

        TextView addBtn = AexDialog.makeButton(ctx, AexStrings.t("Connect", "Sambungkan"), true, false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String ssid = ssidInput.getText() != null ? ssidInput.getText().toString().trim() : "";
                        String pass = passInput.getText() != null ? passInput.getText().toString() : "";
                        if (ssid.isEmpty() || ssid.length() > 32) {
                            errorView.setText(AexStrings.t("Enter a valid SSID (1–32 characters).",
                                    "Masukkan nama SSID valid (1–32 karakter)."));
                            errorView.setVisibility(View.VISIBLE);
                            ssidInput.requestFocus();
                            return;
                        }
                        if (secured[0] && (pass.length() < 8 || pass.length() > 63)) {
                            errorView.setText(AexStrings.t("WPA password must be 8–63 characters.",
                                    "Sandi WPA harus 8–63 karakter."));
                            errorView.setVisibility(View.VISIBLE);
                            passInput.requestFocus();
                            return;
                        }
                        hideIme(ctx, passInput);
                        dlg.dismiss();
                        if (onSubmit != null) onSubmit.onSubmit(ssid, secured[0], secured[0] ? pass : null);
                    }
                });
        btnBar.addView(addBtn);
        card.addView(btnBar);

        ssidInput.setId(0x7C2001);
        secBtn.setId(0x7C2002);
        passInput.setId(0x7C2003);
        cancelBtn.setId(0x7C2004);
        addBtn.setId(0x7C2005);
        cancelBtn.setNextFocusLeftId(0x7C2004);
        cancelBtn.setNextFocusRightId(0x7C2005);
        addBtn.setNextFocusLeftId(0x7C2004);
        addBtn.setNextFocusRightId(0x7C2005);

        dlg.setContentView(wrapFixedModal(ctx, card, 500));
        if (dlg.getWindow() != null) {
            dlg.getWindow().setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            dlg.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
        }
        dlg.show();
        ssidInput.post(new Runnable() { @Override public void run() { ssidInput.requestFocus(); } });
    }

    public static void showConnectionDetailsModal(
            Context ctx,
            String ssid,
            String[][] kvRows,
            final Runnable onDisconnect,
            final Runnable onForget) {
        if (!RootShell.isUiAlive(ctx)) return;

        final Dialog dlg = AexDialog.createModal(ctx, 500);
        LinearLayout card = AexDialog.buildCard(ctx, ssid,
                AexStrings.t("Active wireless connection details", "Detail koneksi nirkabel aktif"));

        LinearLayout infoBox = new LinearLayout(ctx);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setBackground(SettingsTheme.surfaceCardBg(ctx, false));
        int p = SettingsTheme.dp(ctx, 14);
        infoBox.setPadding(p, p, p, p);

        for (int i = 0; i < kvRows.length; i++) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView k = new TextView(ctx);
            k.setText(kvRows[i][0]);
            k.setTextColor(SettingsTheme.TEXT_SECONDARY);
            k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            row.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView v = new TextView(ctx);
            v.setText(kvRows[i][1]);
            v.setTextColor(SettingsTheme.TEXT_PRIMARY);
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            v.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            row.addView(v);

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < kvRows.length - 1) rlp.bottomMargin = SettingsTheme.dp(ctx, 8);
            infoBox.addView(row, rlp);
        }

        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.bottomMargin = SettingsTheme.dp(ctx, 18);
        card.addView(infoBox, ilp);

        LinearLayout btnBar = new LinearLayout(ctx);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);

        TextView closeBtn = AexDialog.makeButton(ctx, AexStrings.t("Close", "Tutup"), false, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { dlg.dismiss(); }
                });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.rightMargin = SettingsTheme.dp(ctx, 10);
        btnBar.addView(closeBtn, clp);

        TextView discBtn = AexDialog.makeButton(ctx, AexStrings.t("Disconnect", "Putuskan"), false, false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        if (onDisconnect != null) onDisconnect.run();
                    }
                });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.rightMargin = SettingsTheme.dp(ctx, 10);
        btnBar.addView(discBtn, dlp);

        TextView forgetBtn = AexDialog.makeButton(ctx, AexStrings.t("Forget", "Lupakan"), true, true,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        if (onForget != null) onForget.run();
                    }
                });
        btnBar.addView(forgetBtn);
        card.addView(btnBar);

        closeBtn.setId(0x7C3001);
        discBtn.setId(0x7C3002);
        forgetBtn.setId(0x7C3003);
        closeBtn.setNextFocusLeftId(0x7C3001);
        closeBtn.setNextFocusRightId(0x7C3002);
        closeBtn.setNextFocusUpId(0x7C3001);
        closeBtn.setNextFocusDownId(0x7C3001);
        discBtn.setNextFocusLeftId(0x7C3001);
        discBtn.setNextFocusRightId(0x7C3003);
        discBtn.setNextFocusUpId(0x7C3002);
        discBtn.setNextFocusDownId(0x7C3002);
        forgetBtn.setNextFocusLeftId(0x7C3002);
        forgetBtn.setNextFocusRightId(0x7C3003);
        forgetBtn.setNextFocusUpId(0x7C3003);
        forgetBtn.setNextFocusDownId(0x7C3003);

        dlg.setContentView(card);
        dlg.show();
        closeBtn.post(new Runnable() { @Override public void run() { closeBtn.requestFocus(); } });
    }

    private static View wrapFixedModal(Context ctx, View card, int widthDp) {
        FrameLayout wrapper = new FrameLayout(ctx);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                SettingsTheme.dp(ctx, widthDp), ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        lp.topMargin = SettingsTheme.dp(ctx, 44);
        wrapper.addView(card, lp);
        return wrapper;
    }

    private static EditText makeStyledInput(Context ctx, String hint, boolean password) {
        final EditText input = new EditText(ctx);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setInputType(password
                ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD)
                : InputType.TYPE_CLASS_TEXT);
        input.setTextColor(SettingsTheme.TEXT_PRIMARY);
        input.setHintTextColor(SettingsTheme.TEXT_MUTED);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        input.setHint(hint);
        input.setPadding(SettingsTheme.dp(ctx, 14), SettingsTheme.dp(ctx, 12),
                SettingsTheme.dp(ctx, 14), SettingsTheme.dp(ctx, 12));

        final Drawable inIdle = SettingsTheme.surfaceCardBg(ctx, false);
        final Drawable inFocus = SettingsTheme.surfaceCardBg(ctx, true);
        input.setBackground(inIdle);
        input.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                input.setBackground(hasFocus ? inFocus : inIdle);
            }
        });
        return input;
    }

    private static void hideIme(Context ctx, View view) {
        try {
            InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && view != null) imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        } catch (Throwable ignored) {}
    }
}
