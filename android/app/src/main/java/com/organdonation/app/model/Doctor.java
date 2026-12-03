package com.organdonation.app.model;

import com.organdonation.app.util.Json;

import org.json.JSONObject;

public final class Doctor {
    private final long id;
    private final String name;
    private final String specialization;
    private final String hospital;
    private final String phone;
    private final String email;

    public Doctor(long id, String name, String specialization, String hospital, String phone, String email) {
        this.id = id;
        this.name = name;
        this.specialization = specialization;
        this.hospital = hospital;
        this.phone = phone;
        this.email = email;
    }

    public static Doctor fromJson(JSONObject o) {
        return new Doctor(Json.lng(o, "id"), Json.strOr(o, "name", ""), Json.strOr(o, "specialization", ""),
                Json.str(o, "hospital"), Json.str(o, "phone"), Json.str(o, "email"));
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSpecialization() {
        return specialization;
    }

    public String getHospital() {
        return hospital;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }
}
