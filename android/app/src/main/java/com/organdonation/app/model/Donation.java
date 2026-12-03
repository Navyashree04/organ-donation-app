package com.organdonation.app.model;

import com.organdonation.app.util.Json;

import org.json.JSONObject;

public final class Donation {
    private final long id;
    private final long donorId;
    private final String donorName;
    private final String organ;
    private final String donatedOn;
    private final String status;
    private final String notes;

    public Donation(long id, long donorId, String donorName, String organ, String donatedOn, String status,
                    String notes) {
        this.id = id;
        this.donorId = donorId;
        this.donorName = donorName;
        this.organ = organ;
        this.donatedOn = donatedOn;
        this.status = status;
        this.notes = notes;
    }

    public static Donation fromJson(JSONObject o) {
        return new Donation(Json.lng(o, "id"), Json.lng(o, "donorId"), Json.strOr(o, "donorName", ""),
                Json.strOr(o, "organ", ""), Json.strOr(o, "donatedOn", ""), Json.strOr(o, "status", "planned"),
                Json.str(o, "notes"));
    }

    public long getId() {
        return id;
    }

    public long getDonorId() {
        return donorId;
    }

    public String getDonorName() {
        return donorName;
    }

    public String getOrgan() {
        return organ;
    }

    public String getDonatedOn() {
        return donatedOn;
    }

    public String getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }
}
