package com.organdonation.app.util;

import org.json.JSONObject;

/** Null-aware accessors. org.json's optString turns JSON null into the text "null", so use these instead. */
public final class Json {
    private Json() {
    }

    public static String str(JSONObject o, String key) {
        if (o == null || o.isNull(key) || !o.has(key)) {
            return null;
        }
        return o.optString(key, null);
    }

    public static String strOr(JSONObject o, String key, String fallback) {
        String value = str(o, key);
        return value == null ? fallback : value;
    }

    public static long lng(JSONObject o, String key) {
        return o == null ? 0L : o.optLong(key, 0L);
    }

    /** Returns -1 when the value is absent or null. */
    public static int optInt(JSONObject o, String key) {
        if (o == null || o.isNull(key) || !o.has(key)) {
            return -1;
        }
        return o.optInt(key, -1);
    }

    public static boolean bool(JSONObject o, String key) {
        return o != null && o.optBoolean(key, false);
    }

    public static JSONObject obj(JSONObject o, String key) {
        return o == null ? null : o.optJSONObject(key);
    }
}
