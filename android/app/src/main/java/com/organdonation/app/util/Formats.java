package com.organdonation.app.util;

import com.organdonation.app.model.Doctor;
import com.organdonation.app.model.Donation;
import com.organdonation.app.model.Donor;
import com.organdonation.app.model.OrganRequest;

/** Turns models into display text. Keeping this in one place keeps every screen consistent. */
public final class Formats {
    private Formats() {
    }

    public static String requestTitle(OrganRequest r) {
        return "#" + r.getId() + " · " + Ui.label(r.getOrgan()) + " · " + r.getBloodGroup();
    }

    public static String requestSubtitle(OrganRequest r) {
        StringBuilder sb = new StringBuilder("Status: ").append(Ui.label(r.getStatus()));
        if (r.getDoctor() != null) {
            sb.append(" · Doctor: ").append(r.getDoctor().getName());
        }
        return sb.toString();
    }

    /** Full detail text. Admin views also show the requester. */
    public static String requestDetails(OrganRequest r, boolean admin) {
        StringBuilder sb = new StringBuilder();
        line(sb, "Request", "#" + r.getId());
        line(sb, "Organ", Ui.label(r.getOrgan()));
        line(sb, "Blood group", r.getBloodGroup());
        line(sb, "Status", Ui.label(r.getStatus()));
        line(sb, "Hospital", r.getHospital());
        line(sb, "Notes", r.getNotes());
        if (admin) {
            line(sb, "Requester", r.getRequesterName() + " <" + r.getRequesterEmail() + ">");
        }
        sb.append('\n').append("Assigned doctor\n");
        if (r.getDoctor() == null) {
            sb.append("  Not assigned yet\n");
        } else {
            sb.append("  ").append(r.getDoctor().getName()).append(" (").append(r.getDoctor().getSpecialization()).append(")\n");
            line(sb, "  Hospital", r.getDoctor().getHospital());
            line(sb, "  Phone", r.getDoctor().getPhone());
        }
        sb.append('\n').append("Assigned donor\n");
        if (r.getDonorName() == null) {
            sb.append("  Not assigned yet\n");
        } else {
            sb.append("  ").append(r.getDonorName()).append(" · ").append(r.getDonorBloodGroup())
                    .append(" · ").append(Ui.label(r.getDonorOrgan())).append('\n');
        }
        sb.append('\n').append("Meeting\n");
        if (r.getMeetingAt() == null && r.getMeetingNote() == null) {
            sb.append("  Not scheduled\n");
        } else {
            line(sb, "  Time", r.getMeetingAt());
            line(sb, "  Note", r.getMeetingNote());
        }
        return sb.toString().trim();
    }

    public static String doctorSubtitle(Doctor d) {
        String hospital = d.getHospital();
        return hospital == null ? d.getSpecialization() : d.getSpecialization() + " · " + hospital;
    }

    public static String doctorDetails(Doctor d) {
        StringBuilder sb = new StringBuilder();
        line(sb, "Name", d.getName());
        line(sb, "Specialization", d.getSpecialization());
        line(sb, "Hospital", d.getHospital());
        line(sb, "Phone", d.getPhone());
        line(sb, "Email", d.getEmail());
        return sb.toString().trim();
    }

    public static String donorSubtitle(Donor d) {
        String age = d.getAge() < 0 ? "" : " · age " + d.getAge();
        return d.getBloodGroup() + " · " + Ui.label(d.getOrgan()) + age;
    }

    public static String donationSubtitle(Donation d) {
        return d.getDonatedOn() + " · " + Ui.label(d.getStatus());
    }

    /** Shortens an ISO 8601 timestamp to "yyyy-MM-dd HH:mm" in the server's UTC time. Returns "" for null. */
    public static String shortTime(String iso) {
        if (iso == null || iso.length() < 16) {
            return "";
        }
        return iso.substring(0, 10) + " " + iso.substring(11, 16);
    }

    private static void line(StringBuilder sb, String label, String value) {
        if (value != null && !value.isEmpty()) {
            sb.append(label).append(": ").append(value).append('\n');
        }
    }
}
