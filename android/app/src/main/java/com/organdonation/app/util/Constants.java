package com.organdonation.app.util;

/** Enumerations that mirror the backend's allowed values. Keep these in step with backend/src/db/schema.js. */
public final class Constants {
    public static final String[] ORGANS = {
            "kidney", "liver", "heart", "lung", "pancreas", "intestine", "cornea", "bone marrow"
    };

    public static final String[] BLOOD_GROUPS = {"A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"};

    public static final String[] REQUEST_STATUSES = {"pending", "assigned", "completed", "cancelled"};

    public static final String[] DONATION_STATUSES = {"planned", "completed", "cancelled"};

    private Constants() {
    }
}
