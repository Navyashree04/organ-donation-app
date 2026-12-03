package com.organdonation.app.model;

import com.organdonation.app.util.Json;

import org.json.JSONObject;

public final class User {
    private final long id;
    private final String name;
    private final String email;
    private final String phone;
    private final String role;

    public User(long id, String name, String email, String phone, String role) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.role = role;
    }

    public static User fromJson(JSONObject o) {
        return new User(Json.lng(o, "id"), Json.strOr(o, "name", ""), Json.strOr(o, "email", ""),
                Json.str(o, "phone"), Json.strOr(o, "role", "user"));
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getRole() {
        return role;
    }

    public boolean isAdmin() {
        return "admin".equals(role);
    }
}
