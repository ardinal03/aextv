package com.aex.tv.settings;

import android.content.Context;
import android.content.Intent;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * Bilingual EN (primary) / ID localization synchronized across AEX TV OS via persist.sys.aex_lang.
 * Default on initial setup: "id" (Indonesian), switchable live to "en" (English).
 */
public final class AexStrings {
    public static final String ACTION_LANG_CHANGED = "com.aex.tv.ACTION_LANGUAGE_CHANGED";
    private static String cachedLang = null;

    private AexStrings() {}

    public static void refresh() {
        cachedLang = null;
    }

    public static String getLang() {
        if (cachedLang != null) return cachedLang;
        String prop = getSystemProp("persist.sys.aex_lang");
        if ("en".equalsIgnoreCase(prop)) {
            cachedLang = "en";
        } else if ("id".equalsIgnoreCase(prop)) {
            cachedLang = "id";
        } else {
            cachedLang = "id";
        }
        return cachedLang;
    }

    public static boolean isIndonesian() {
        return "id".equals(getLang());
    }

    public static void setLang(final Context ctx, final String lang, final Runnable onDone) {
        cachedLang = "en".equalsIgnoreCase(lang) ? "en" : "id";
        final String locale = "en".equals(cachedLang) ? "en-US" : "id-ID";
        final String shortLang = cachedLang;
        final String country = "en".equals(cachedLang) ? "US" : "ID";
        RootShell.execAsync(
                "setprop persist.sys.aex_lang " + shortLang
                        + "; setprop persist.sys.locale " + locale
                        + "; setprop persist.sys.language " + shortLang
                        + "; setprop persist.sys.country " + country,
                new RootShell.Callback() {
                    @Override
                    public void onResult(int code, String output) {
                        try {
                            Intent b = new Intent(ACTION_LANG_CHANGED);
                            b.putExtra("lang", shortLang);
                            ctx.sendBroadcast(b);
                        } catch (Throwable ignored) {}
                        if (onDone != null) onDone.run();
                    }
                });
    }

    public static String t(String en, String id) {
        return isIndonesian() ? id : en;
    }

    public static String getSystemProp(String key) {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"getprop", key});
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = br.readLine();
            br.close();
            return line != null ? line.trim() : "";
        } catch (Throwable ignored) {
            return "";
        } finally {
            if (p != null) p.destroy();
        }
    }
}
