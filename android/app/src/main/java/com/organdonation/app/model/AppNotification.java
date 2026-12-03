package com.organdonation.app.model;

import com.organdonation.app.util.Json;

import org.json.JSONObject;

public final class AppNotification {
    private final long id;
    private final String type;
    private final String title;
    private final String body;
    private final boolean read;
    private final String createdAt;

    public AppNotification(long id, String type, String title, String body, boolean read, String createdAt) {
        this.id = id;
        this.type = type;
        this.title = title;
        this.body = body;
        this.read = read;
        this.createdAt = createdAt;
    }

    public static AppNotification fromJson(JSONObject o) {
        return new AppNotification(Json.lng(o, "id"), Json.strOr(o, "type", ""), Json.strOr(o, "title", ""),
                Json.strOr(o, "body", ""), Json.bool(o, "read"), Json.str(o, "createdAt"));
    }

    public long getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public boolean isRead() {
        return read;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
