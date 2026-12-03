package com.organdonation.app.util;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

public final class UrlUtil {
    private UrlUtil() {
    }

    /** URL-encodes a query value as UTF-8. UTF-8 is always supported, so the fallback is never used. */
    public static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return value;
        }
    }
}
