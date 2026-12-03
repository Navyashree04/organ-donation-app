package com.organdonation.app.util;

import org.json.JSONException;
import org.json.JSONObject;

/** Builds request bodies without checked exceptions. A null value is sent as JSON null, which clears a field. */
public final class JsonBuilder {
    private final JSONObject object = new JSONObject();

    private JsonBuilder() {
    }

    public static JsonBuilder create() {
        return new JsonBuilder();
    }

    public JsonBuilder put(String key, Object value) {
        try {
            object.put(key, value == null ? JSONObject.NULL : value);
        } catch (JSONException e) {
            throw new IllegalArgumentException("Invalid JSON value for " + key, e);
        }
        return this;
    }

    public JSONObject build() {
        return object;
    }
}
