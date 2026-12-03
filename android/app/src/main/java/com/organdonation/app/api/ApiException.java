package com.organdonation.app.api;

/** A failed API call. {@code status} is 0 when the server could not be reached. */
public class ApiException extends Exception {
    public static final String CODE_NETWORK = "NETWORK";
    public static final String CODE_UNAUTHORIZED = "UNAUTHORIZED";

    private final int status;
    private final String code;

    public ApiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public boolean isUnauthorized() {
        return CODE_UNAUTHORIZED.equals(code);
    }

    /** Used when a response does not have the shape the app expects. */
    public static ApiException badResponse() {
        return new ApiException(0, "BAD_RESPONSE", "The server sent an unexpected response.");
    }
}
