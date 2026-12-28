package com.aex.tv.settings;

import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** Clean non-blocking wrapper around native AEX Root (`su -c`). */
public final class RootShell {
    public interface Callback {
        void onResult(int exitCode, String output);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private RootShell() {}

    public static String execSync(String cmd) {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(line);
            }
            br.close();
            p.waitFor();
            return sb.toString().trim();
        } catch (Throwable ignored) {
            return "";
        } finally {
            if (p != null) p.destroy();
        }
    }

    public static void execAsync(final String cmd, final Callback cb) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                int code = -1;
                StringBuilder sb = new StringBuilder();
                Process p = null;
                try {
                    p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
                    BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (sb.length() > 0) sb.append('\n');
                        sb.append(line);
                    }
                    br.close();
                    code = p.waitFor();
                } catch (Throwable ignored) {
                } finally {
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
