package com.organdonation.app.model;

import com.organdonation.app.util.Json;

import org.json.JSONObject;

/** An organ request. Doctor and donor are null until an admin assigns them. */
public final class OrganRequest {
    private final long id;
    private final String organ;
    private final String bloodGroup;
    private final String hospital;
    private final String notes;
    private final String status;
    private final String meetingAt;
    private final String meetingNote;
    private final String createdAt;
    private final Doctor doctor;
    private final long donorId;
    private final String donorName;
    private final String donorBloodGroup;
    private final String donorOrgan;
    private final long requesterId;
    private final String requesterName;
    private final String requesterEmail;

    private OrganRequest(Builder b) {
        this.id = b.id;
        this.organ = b.organ;
        this.bloodGroup = b.bloodGroup;
        this.hospital = b.hospital;
        this.notes = b.notes;
        this.status = b.status;
        this.meetingAt = b.meetingAt;
        this.meetingNote = b.meetingNote;
        this.createdAt = b.createdAt;
        this.doctor = b.doctor;
        this.donorId = b.donorId;
        this.donorName = b.donorName;
        this.donorBloodGroup = b.donorBloodGroup;
        this.donorOrgan = b.donorOrgan;
        this.requesterId = b.requesterId;
        this.requesterName = b.requesterName;
        this.requesterEmail = b.requesterEmail;
    }

    public static OrganRequest fromJson(JSONObject o) {
        Builder b = new Builder();
        b.id = Json.lng(o, "id");
        b.organ = Json.strOr(o, "organ", "");
        b.bloodGroup = Json.strOr(o, "bloodGroup", "");
        b.hospital = Json.str(o, "hospital");
        b.notes = Json.str(o, "notes");
        b.status = Json.strOr(o, "status", "pending");
        b.meetingAt = Json.str(o, "meetingAt");
        b.meetingNote = Json.str(o, "meetingNote");
        b.createdAt = Json.str(o, "createdAt");
        JSONObject doctor = Json.obj(o, "doctor");
        b.doctor = doctor == null ? null : Doctor.fromJson(doctor);
        JSONObject donor = Json.obj(o, "donor");
        if (donor != null) {
            b.donorId = Json.lng(donor, "id");
            b.donorName = Json.str(donor, "name");
            b.donorBloodGroup = Json.str(donor, "bloodGroup");
            b.donorOrgan = Json.str(donor, "organ");
        }
        JSONObject requester = Json.obj(o, "requester");
        if (requester != null) {
            b.requesterId = Json.lng(requester, "id");
            b.requesterName = Json.str(requester, "name");
            b.requesterEmail = Json.str(requester, "email");
        }
        return new OrganRequest(b);
    }

    private static final class Builder {
        long id;
        String organ;
        String bloodGroup;
        String hospital;
        String notes;
        String status;
        String meetingAt;
        String meetingNote;
        String createdAt;
        Doctor doctor;
        long donorId;
        String donorName;
        String donorBloodGroup;
        String donorOrgan;
        long requesterId;
        String requesterName;
        String requesterEmail;
    }

    public long getId() {
        return id;
    }

    public String getOrgan() {
        return organ;
    }

    public String getBloodGroup() {
        return bloodGroup;
    }

    public String getHospital() {
        return hospital;
    }

    public String getNotes() {
        return notes;
    }

    public String getStatus() {
        return status;
    }

    public String getMeetingAt() {
        return meetingAt;
    }

    public String getMeetingNote() {
        return meetingNote;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public Doctor getDoctor() {
        return doctor;
    }

    /** 0 when no donor is assigned. */
    public long getDonorId() {
        return donorId;
    }

    public String getDonorName() {
        return donorName;
    }

    public String getDonorBloodGroup() {
        return donorBloodGroup;
    }

    public String getDonorOrgan() {
        return donorOrgan;
    }

    /** Set on admin views only; 0 for recipient views. */
    public long getRequesterId() {
        return requesterId;
    }

    public String getRequesterName() {
        return requesterName;
    }

    public String getRequesterEmail() {
        return requesterEmail;
    }

    /** Only pending requests can have their details edited. */
    public boolean isPending() {
        return "pending".equals(status);
    }

    /** Pending and assigned requests can still be cancelled. */
    public boolean isCancellable() {
        return "pending".equals(status) || "assigned".equals(status);
    }
}
