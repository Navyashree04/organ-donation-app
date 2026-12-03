package com.organdonation.app.util;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

/** Small presentation helpers shared by activities. */
public final class Ui {
    private Ui() {
    }

    public static void toast(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show();
    }

    public static void setLoading(View progress, boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    /** Shows the message, or hides the view when there is nothing to show. */
    public static void setOptionalText(TextView view, String value, String prefix) {
        if (value == null || value.trim().isEmpty()) {
            view.setVisibility(View.GONE);
        } else {
            view.setVisibility(View.VISIBLE);
            view.setText(prefix + value);
        }
    }

    public static String text(EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    /** Returns null for blank input, so the server clears the field rather than storing an empty string. */
    public static String textOrNull(EditText field) {
        String value = text(field);
        return value.isEmpty() ? null : value;
    }

    /** Converts a backend status or enum value into a readable label, e.g. "in_progress" becomes "In progress". */
    public static String label(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String spaced = raw.replace('_', ' ');
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }
}
