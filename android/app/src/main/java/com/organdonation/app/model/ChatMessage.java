package com.organdonation.app.model;

import com.organdonation.app.util.Json;

import org.json.JSONObject;

public final class ChatMessage {
    private final long id;
    private final long senderId;
    private final String senderName;
    private final String senderRole;
    private final String body;
    private final String createdAt;

    public ChatMessage(long id, long senderId, String senderName, String senderRole, String body, String createdAt) {
        this.id = id;
        this.senderId = senderId;
        this.senderName = senderName;
        this.senderRole = senderRole;
        this.body = body;
        this.createdAt = createdAt;
    }

    public static ChatMessage fromJson(JSONObject o) {
        return new ChatMessage(Json.lng(o, "id"), Json.lng(o, "senderId"), Json.strOr(o, "senderName", ""),
                Json.strOr(o, "senderRole", "user"), Json.strOr(o, "body", ""), Json.str(o, "createdAt"));
    }

    public long getId() {
        return id;
    }

    public long getSenderId() {
        return senderId;
    }

    public String getSenderName() {
        return senderName;
    }

    public String getSenderRole() {
        return senderRole;
    }

    public String getBody() {
        return body;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
