package com.aex.tv.settings;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.regex.Pattern;

/**
 * Hardened non-blocking wrapper around native AEX Root (`su -c`)
 * with strict input validators to prevent command injection.
 */
public final class RootShell {
    public interface Callback {
        void onResult(int exitCode, String output);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Pattern PKG_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$");
    private static final Pattern MODE_PATTERN = Pattern.compile("^[0-9]{3,4}[ip][0-9]{2}hz$");
    private static final Pattern TZ_PATTERN = Pattern.compile("^[A-Za-z0-9_/+\\-]{2,64}$");
    private static final Pattern AXIS_PATTERN = Pattern.compile("^[0-9]{1,4} [0-9]{1,4} [0-9]{1,4} [0-9]{1,4}$");

    private RootShell() {}

    public static boolean isValidPackageName(String pkg) {
        return pkg != null && pkg.length() <= 128 && !pkg.contains("..") && PKG_PATTERN.matcher(pkg).matches();
    }

    public static boolean isValidDisplayMode(String mode) {
        return mode != null && MODE_PATTERN.matcher(mode).matches();
    }

    public static boolean isValidTimezone(String tz) {
        return tz != null && !tz.contains("..") && TZ_PATTERN.matcher(tz).matches();
    }

    public static boolean isValidAxis(String axis) {
        return axis != null && AXIS_PATTERN.matcher(axis).matches();
    }

    public static boolean isUiAlive(Context ctx) {
        if (ctx instanceof Activity) {
            Activity a = (Activity) ctx;
            return !a.isFinishing() && !a.isDestroyed();
        }
        return ctx != null;
    }

    public static String execSync(String cmd) {
        if (cmd == null || cmd.isEmpty()) return "";
        Process p = null;
        BufferedReader br = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(line);
            }
            p.waitFor();
            return sb.toString().trim();
        } catch (Throwable ignored) {
            return "";
        } finally {
            try { if (br != null) br.close(); } catch (Throwable ignored) {}
            if (p != null) p.destroy();
        }
    }

    public static void execAsync(final String cmd, final Callback cb) {
        if (cmd == null || cmd.isEmpty()) {
            if (cb != null) {
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.onResult(-1, ""); }
                });
            }
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                int code = -1;
                StringBuilder sb = new StringBuilder();
                Process p = null;
                BufferedReader br = null;
                try {
                    p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
                    br = new BufferedReader(new InputStreamReader(p.getInputStream()));
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (sb.length() > 0) sb.append('\n');
                        sb.append(line);
                    }
                    code = p.waitFor();
                } catch (Throwable ignored) {
                } finally {
                    try { if (br != null) br.close(); } catch (Throwable ignored) {}
                    if (p != null) p.destroy();
                }
                final int finalCode = code;
                final String finalOut = sb.toString().trim();
                if (cb != null) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(finalCode, finalOut);
                        }
                    });
                }
            }
        }).start();
    }
}
