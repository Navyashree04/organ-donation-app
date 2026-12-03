package com.organdonation.app.repository;

import android.content.Context;

import com.organdonation.app.api.ApiClient;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.User;
import com.organdonation.app.util.AppExecutors;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Administrator-only reads that do not belong to another repository. */
public final class AdminRepository {
    private final ApiClient api;

    public AdminRepository(Context context) {
        this.api = ApiClient.get(context);
    }

    public void users(Callback<List<User>> callback) {
        AppExecutors.async(() -> {
            List<User> users = new ArrayList<>();
            JSONArray array = api.requestArray("GET", "/admin/users", null);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o != null) {
                    users.add(User.fromJson(o));
                }
            }
            return users;
        }, callback);
    }
}
