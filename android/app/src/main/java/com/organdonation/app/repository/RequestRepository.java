package com.organdonation.app.repository;

import android.content.Context;

import com.organdonation.app.api.ApiClient;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.OrganRequest;
import com.organdonation.app.util.AppExecutors;
import com.organdonation.app.util.JsonBuilder;
import com.organdonation.app.util.UrlUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Organ requests: recipients manage their own; administrators list, assign and change status. */
public final class RequestRepository {
    private final ApiClient api;

    public RequestRepository(Context context) {
        this.api = ApiClient.get(context);
    }

    // ----- Recipient -----

    public void listOwn(Callback<List<OrganRequest>> callback) {
        AppExecutors.async(() -> toRequests(api.requestArray("GET", "/requests", null)), callback);
    }

    public void getOwn(long id, Callback<OrganRequest> callback) {
        AppExecutors.async(() -> OrganRequest.fromJson(api.requestObject("GET", "/requests/" + id, null)), callback);
    }

    public void create(String organ, String bloodGroup, String hospital, String notes, Callback<OrganRequest> callback) {
        AppExecutors.async(() -> OrganRequest.fromJson(api.requestObject("POST", "/requests", JsonBuilder.create()
                .put("organ", organ)
                .put("bloodGroup", bloodGroup)
                .put("hospital", hospital)
                .put("notes", notes)
                .build())), callback);
    }

    public void updateOwn(long id, JSONObject body, Callback<OrganRequest> callback) {
        AppExecutors.async(() -> OrganRequest.fromJson(api.requestObject("PUT", "/requests/" + id, body)), callback);
    }

    public void cancel(long id, Callback<OrganRequest> callback) {
        updateOwn(id, JsonBuilder.create().put("status", "cancelled").build(), callback);
    }

    // ----- Administrator -----

    /** Pass null for status to list every request. */
    public void adminList(String status, Callback<List<OrganRequest>> callback) {
        AppExecutors.async(() -> {
            String path = "/admin/requests";
            if (status != null) {
                path += "?status=" + UrlUtil.encode(status);
            }
            return toRequests(api.requestArray("GET", path, null));
        }, callback);
    }

    public void adminGet(long id, Callback<OrganRequest> callback) {
        AppExecutors.async(() -> OrganRequest.fromJson(api.requestObject("GET", "/admin/requests/" + id, null)), callback);
    }

    /** Body keys: doctorId, donorId, meetingAt (ISO 8601), meetingNote. A null value clears that field. */
    public void adminAssign(long id, JSONObject body, Callback<OrganRequest> callback) {
        AppExecutors.async(() -> OrganRequest.fromJson(
                api.requestObject("PUT", "/admin/requests/" + id + "/assignment", body)), callback);
    }

    public void adminSetStatus(long id, String status, Callback<OrganRequest> callback) {
        AppExecutors.async(() -> OrganRequest.fromJson(api.requestObject("PUT", "/admin/requests/" + id + "/status",
                JsonBuilder.create().put("status", status).build())), callback);
    }

    static List<OrganRequest> toRequests(JSONArray array) {
        List<OrganRequest> requests = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o != null) {
                requests.add(OrganRequest.fromJson(o));
            }
        }
        return requests;
    }
}
