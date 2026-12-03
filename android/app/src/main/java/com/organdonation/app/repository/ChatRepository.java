package com.organdonation.app.repository;

import android.content.Context;

import com.organdonation.app.api.ApiClient;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.ChatMessage;
import com.organdonation.app.model.ChatThread;
import com.organdonation.app.util.AppExecutors;
import com.organdonation.app.util.Json;
import com.organdonation.app.util.JsonBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Chat between a user and the administrator. Each user has one conversation thread. */
public final class ChatRepository {
    private final ApiClient api;

    public ChatRepository(Context context) {
        this.api = ApiClient.get(context);
    }

    // ----- User -----

    public void ownThread(Callback<List<ChatMessage>> callback) {
        AppExecutors.async(() -> toMessages(api.requestArray("GET", "/chat", null)), callback);
    }

    /** Delivers the id of the stored message. */
    public void sendAsUser(String body, Callback<Long> callback) {
        AppExecutors.async(() -> Json.lng(api.requestObject("POST", "/chat",
                JsonBuilder.create().put("body", body).build()), "id"), callback);
    }

    // ----- Administrator -----

    public void threads(Callback<List<ChatThread>> callback) {
        AppExecutors.async(() -> {
            List<ChatThread> threads = new ArrayList<>();
            JSONArray array = api.requestArray("GET", "/admin/chats", null);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o != null) {
                    threads.add(ChatThread.fromJson(o));
                }
            }
            return threads;
        }, callback);
    }

    public void threadFor(long userId, Callback<List<ChatMessage>> callback) {
        AppExecutors.async(() -> toMessages(api.requestArray("GET", "/admin/chats/" + userId, null)), callback);
    }

    public void adminSend(long userId, String body, Callback<Long> callback) {
        AppExecutors.async(() -> Json.lng(api.requestObject("POST", "/admin/chats/" + userId,
                JsonBuilder.create().put("body", body).build()), "id"), callback);
    }

    static List<ChatMessage> toMessages(JSONArray array) {
        List<ChatMessage> messages = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o != null) {
                messages.add(ChatMessage.fromJson(o));
            }
        }
        return messages;
    }
}
