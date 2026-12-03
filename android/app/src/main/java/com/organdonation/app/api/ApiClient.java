package com.organdonation.app.api;

import android.content.Context;

import com.organdonation.app.BuildConfig;
import com.organdonation.app.session.SessionStore;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Minimal JSON client over HttpURLConnection. It unwraps the backend's {@code {"data": ...}} envelope and
 * converts {@code {"error": {...}}} responses into {@link ApiException}. Call only from a background thread.
 */
public final class ApiClient {
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 20_000;

    private static ApiClient instance;

    private final String baseUrl;
    private final SessionStore session;

    private ApiClient(String baseUrl, SessionStore session) {
        this.baseUrl = baseUrl;
        this.session = session;
    }

    public static synchronized ApiClient get(Context context) {
        if (instance == null) {
            instance = new ApiClient(BuildConfig.API_BASE_URL, SessionStore.get(context));
        }
        return instance;
    }

    /** Performs a request and returns the unwrapped "data" value (a JSONObject, JSONArray or null). */
    public Object request(String method, String path, JSONObject body) throws ApiException {
        HttpURLConnection connection = null;
        int status = 0;
        try {
            connection = (HttpURLConnection) new URL(baseUrl + path).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            String token = session.getToken();
            if (token != null) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (body != null) {
                byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setFixedLengthStreamingMode(payload.length);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(payload);
                }
            }
            status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String text = readAll(stream);
            JSONObject json = text.isEmpty() ? new JSONObject() : new JSONObject(text);
            if (status >= 400) {
                throw toApiException(status, json);
            }
            return json.opt("data");
        } catch (IOException e) {
            throw new ApiException(0, ApiException.CODE_NETWORK,
                    "Could not reach the server. Check your connection and try again.");
        } catch (JSONException e) {
            throw new ApiException(status, "BAD_RESPONSE", "The server sent an unexpected response.");
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    public JSONObject requestObject(String method, String path, JSONObject body) throws ApiException {
        Object data = request(method, path, body);
        if (data instanceof JSONObject) {
            return (JSONObject) data;
        }
        throw new ApiException(0, "BAD_RESPONSE", "The server sent an unexpected response.");
    }

    public JSONArray requestArray(String method, String path, JSONObject body) throws ApiException {
        Object data = request(method, path, body);
        if (data instanceof JSONArray) {
            return (JSONArray) data;
        }
        throw new ApiException(0, "BAD_RESPONSE", "The server sent an unexpected response.");
    }

    private static ApiException toApiException(int status, JSONObject json) {
        JSONObject error = json.optJSONObject("error");
        if (error == null) {
            return new ApiException(status, "HTTP_" + status, "Request failed (" + status + ").");
        }
        String code = error.optString("code", "HTTP_" + status);
        StringBuilder message = new StringBuilder(error.optString("message", "Request failed."));
        JSONArray details = error.optJSONArray("details");
        if (details != null) {
            for (int i = 0; i < details.length(); i++) {
                JSONObject d = details.optJSONObject(i);
                if (d != null) {
                    message.append('\n').append(d.optString("message"));
                }
            }
        }
        return new ApiException(status, code, message.toString());
    }

    private static String readAll(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        try (InputStream in = stream) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int read;
            while ((read = in.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toString(StandardCharsets.UTF_8.name());
        }
    }
}
