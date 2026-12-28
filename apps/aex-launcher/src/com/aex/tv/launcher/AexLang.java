package com.aex.tv.launcher;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** Shared bilingual EN (primary) / ID helper reading persist.sys.aex_lang. */
public final class AexLang {
    public static final String ACTION_LANG_CHANGED = "com.aex.tv.ACTION_LANGUAGE_CHANGED";
    private static String cached = null;

    private AexLang() {}

    public static void refresh() {
        cached = null;
    }

    public static boolean isIndonesian() {
        if (cached == null) {
            String prop = readProp("persist.sys.aex_lang");
            cached = "en".equalsIgnoreCase(prop) ? "en" : "id";
        }
        return "id".equals(cached);
    }

    public static String t(String en, String id) {
        return isIndonesian() ? id : en;
    }

    private static String readProp(String key) {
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
