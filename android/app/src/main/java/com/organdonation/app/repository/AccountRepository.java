package com.organdonation.app.repository;

import android.content.Context;

import com.organdonation.app.api.ApiClient;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.User;
import com.organdonation.app.session.SessionStore;
import com.organdonation.app.util.AppExecutors;
import com.organdonation.app.util.Json;
import com.organdonation.app.util.JsonBuilder;

import org.json.JSONObject;

/** Registration, login, password flows, profile and contact-us. */
public final class AccountRepository {
    private final ApiClient api;
    private final SessionStore session;

    public AccountRepository(Context context) {
        this.api = ApiClient.get(context);
        this.session = SessionStore.get(context);
    }

    public void register(String name, String email, String phone, String password, Callback<User> callback) {
        AppExecutors.async(() -> {
            JSONObject data = api.requestObject("POST", "/auth/register", JsonBuilder.create()
                    .put("name", name)
                    .put("email", email)
                    .put("phone", phone)
                    .put("password", password)
                    .build());
            return User.fromJson(data);
        }, callback);
    }

    public void login(String email, String password, Callback<User> callback) {
        AppExecutors.async(() -> {
            JSONObject data = api.requestObject("POST", "/auth/login", JsonBuilder.create()
                    .put("email", email)
                    .put("password", password)
                    .build());
            JSONObject userJson = Json.obj(data, "user");
            String token = Json.str(data, "token");
            if (userJson == null || token == null) {
                throw ApiException.badResponse();
            }
            User user = User.fromJson(userJson);
            session.save(token, user);
            return user;
        }, callback);
    }

    /** Clears the local session whether or not the server call succeeds. */
    public void logout(Callback<Boolean> callback) {
        AppExecutors.async(() -> {
            try {
                api.request("POST", "/auth/logout", null);
            } catch (ApiException ignored) {
                // The token may already be expired; the local session is cleared regardless.
            } finally {
                session.clear();
            }
            return Boolean.TRUE;
        }, callback);
    }

    public void forgotPassword(String email, Callback<String> callback) {
        AppExecutors.async(() -> {
            JSONObject data = api.requestObject("POST", "/auth/forgot-password",
                    JsonBuilder.create().put("email", email).build());
            return Json.strOr(data, "message", "A code has been sent if the account exists.");
        }, callback);
    }

    public void resetPassword(String email, String otp, String newPassword, Callback<String> callback) {
        AppExecutors.async(() -> {
            JSONObject data = api.requestObject("POST", "/auth/reset-password", JsonBuilder.create()
                    .put("email", email)
                    .put("otp", otp)
                    .put("newPassword", newPassword)
                    .build());
            return Json.strOr(data, "message", "Password reset.");
        }, callback);
    }

    public void changePassword(String currentPassword, String newPassword, Callback<String> callback) {
        AppExecutors.async(() -> {
            JSONObject data = api.requestObject("POST", "/auth/change-password", JsonBuilder.create()
                    .put("currentPassword", currentPassword)
                    .put("newPassword", newPassword)
                    .build());
            return Json.strOr(data, "message", "Password changed.");
        }, callback);
    }

    public void getProfile(Callback<User> callback) {
        AppExecutors.async(() -> {
            User user = User.fromJson(api.requestObject("GET", "/me", null));
            session.updateUser(user);
            return user;
        }, callback);
    }

    public void updateProfile(String name, String phone, Callback<User> callback) {
        AppExecutors.async(() -> {
            JSONObject body = JsonBuilder.create().put("name", name).put("phone", phone).build();
            User user = User.fromJson(api.requestObject("PUT", "/me", body));
            session.updateUser(user);
            return user;
        }, callback);
    }

    /** Returns the email delivery status reported by the server: sent, skipped or failed. */
    public void contactAdmin(String subject, String message, Callback<String> callback) {
        AppExecutors.async(() -> {
            JSONObject data = api.requestObject("POST", "/contact", JsonBuilder.create()
                    .put("subject", subject)
                    .put("message", message)
                    .build());
            return Json.strOr(data, "emailStatus", "skipped");
        }, callback);
    }
}
