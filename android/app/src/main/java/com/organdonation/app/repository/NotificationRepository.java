package com.organdonation.app.repository;

import android.content.Context;

import com.organdonation.app.api.ApiClient;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.AppNotification;
import com.organdonation.app.util.AppExecutors;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** In-app notifications for assignments, status changes and chat messages. */
public final class NotificationRepository {

    /** One page of notifications with the unread count the server computed. */
    public static final class Page {
        private final List<AppNotification> items;
        private final int unreadCount;

        Page(List<AppNotification> items, int unreadCount) {
            this.items = items;
            this.unreadCount = unreadCount;
        }

        public List<AppNotification> getItems() {
            return items;
        }

        public int getUnreadCount() {
            return unreadCount;
        }
    }

    private final ApiClient api;

    public NotificationRepository(Context context) {
        this.api = ApiClient.get(context);
    }

    public void list(boolean unreadOnly, Callback<Page> callback) {
        AppExecutors.async(() -> {
            JSONObject data = api.requestObject("GET", unreadOnly ? "/notifications?unread=true" : "/notifications", null);
            JSONArray array = data.optJSONArray("items");
            List<AppNotification> items = new ArrayList<>();
            if (array != null) {
                for (int i = 0; i < array.length(); i++) {
                    JSONObject o = array.optJSONObject(i);
                    if (o != null) {
                        items.add(AppNotification.fromJson(o));
                    }
                }
            }
            return new Page(items, data.optInt("unreadCount", 0));
        }, callback);
    }

    public void markRead(long id, Callback<Boolean> callback) {
        AppExecutors.async(() -> {
            api.request("POST", "/notifications/" + id + "/read", null);
            return Boolean.TRUE;
        }, callback);
    }

    public void markAllRead(Callback<Boolean> callback) {
        AppExecutors.async(() -> {
            api.request("POST", "/notifications/read-all", null);
            return Boolean.TRUE;
        }, callback);
    }
}
