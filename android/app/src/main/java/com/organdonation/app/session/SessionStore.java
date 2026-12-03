package com.organdonation.app.session;

import android.content.Context;
import android.content.SharedPreferences;

import com.organdonation.app.model.User;

/**
 * Keeps the bearer token and the signed-in user's basic details in private SharedPreferences.
 * The token is cleared on logout, on password reset, and whenever the server reports it invalid.
 */
public final class SessionStore {
    private static final String PREFS = "organ_donation_session";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_ID = "user_id";
    private static final String KEY_NAME = "name";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_PHONE = "phone";
    private static final String KEY_ROLE = "role";

    private static SessionStore instance;

    private final SharedPreferences prefs;

    private SessionStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized SessionStore get(Context context) {
        if (instance == null) {
            instance = new SessionStore(context);
        }
        return instance;
    }

    public void save(String token, User user) {
        prefs.edit()
                .putString(KEY_TOKEN, token)
                .putLong(KEY_ID, user.getId())
                .putString(KEY_NAME, user.getName())
                .putString(KEY_EMAIL, user.getEmail())
                .putString(KEY_PHONE, user.getPhone())
                .putString(KEY_ROLE, user.getRole())
                .apply();
    }

    public void updateUser(User user) {
        prefs.edit()
                .putLong(KEY_ID, user.getId())
                .putString(KEY_NAME, user.getName())
                .putString(KEY_EMAIL, user.getEmail())
                .putString(KEY_PHONE, user.getPhone())
                .putString(KEY_ROLE, user.getRole())
                .apply();
    }

    public String getToken() {
        return prefs.getString(KEY_TOKEN, null);
    }

    public boolean isLoggedIn() {
        return getToken() != null;
    }

    public boolean isAdmin() {
        return "admin".equals(prefs.getString(KEY_ROLE, null));
    }

    public User getUser() {
        if (!isLoggedIn()) {
            return null;
        }
        return new User(
                prefs.getLong(KEY_ID, 0),
                prefs.getString(KEY_NAME, ""),
                prefs.getString(KEY_EMAIL, ""),
                prefs.getString(KEY_PHONE, null),
                prefs.getString(KEY_ROLE, "user"));
    }

    public void clear() {
        prefs.edit().clear().apply();
    }
}
