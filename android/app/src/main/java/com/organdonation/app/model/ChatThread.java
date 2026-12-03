package com.organdonation.app.model;

import com.organdonation.app.util.Json;

import org.json.JSONObject;

/** One user's conversation with the admin, as listed on the admin side. */
public final class ChatThread {
    private final long userId;
    private final String name;
    private final String email;
    private final String lastMessage;
    private final String lastMessageAt;

    public ChatThread(long userId, String name, String email, String lastMessage, String lastMessageAt) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.lastMessage = lastMessage;
        this.lastMessageAt = lastMessageAt;
    }

    public static ChatThread fromJson(JSONObject o) {
        return new ChatThread(Json.lng(o, "userId"), Json.strOr(o, "name", ""), Json.strOr(o, "email", ""),
                Json.strOr(o, "lastMessage", ""), Json.str(o, "lastMessageAt"));
    }

    public long getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getLastMessage() {
        return lastMessage;
    }

    public String getLastMessageAt() {
        return lastMessageAt;
    }
}
