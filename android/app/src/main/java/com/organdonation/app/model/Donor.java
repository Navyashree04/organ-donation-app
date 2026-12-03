package com.organdonation.app.model;

import com.organdonation.app.util.Json;

import org.json.JSONObject;

public final class Donor {
    private final long id;
    private final String name;
    private final int age;
    private final String bloodGroup;
    private final String organ;
    private final String contact;
    private final String notes;

    public Donor(long id, String name, int age, String bloodGroup, String organ, String contact, String notes) {
        this.id = id;
        this.name = name;
        this.age = age;
        this.bloodGroup = bloodGroup;
        this.organ = organ;
        this.contact = contact;
        this.notes = notes;
    }

    public static Donor fromJson(JSONObject o) {
        return new Donor(Json.lng(o, "id"), Json.strOr(o, "name", ""), Json.optInt(o, "age"),
                Json.strOr(o, "bloodGroup", ""), Json.strOr(o, "organ", ""), Json.str(o, "contact"),
                Json.str(o, "notes"));
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    /** -1 when no age was recorded. */
    public int getAge() {
        return age;
    }

    public String getBloodGroup() {
        return bloodGroup;
    }

    public String getOrgan() {
        return organ;
    }

    public String getContact() {
        return contact;
    }

    public String getNotes() {
        return notes;
    }
}
