package com.organdonation.app.repository;

import android.content.Context;

import com.organdonation.app.api.ApiClient;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.Doctor;
import com.organdonation.app.util.AppExecutors;
import com.organdonation.app.util.UrlUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Doctor directory for users, plus create, update and delete for administrators. */
public final class DoctorRepository {
    private final ApiClient api;

    public DoctorRepository(Context context) {
        this.api = ApiClient.get(context);
    }

    public void list(String query, Callback<List<Doctor>> callback) {
        AppExecutors.async(() -> {
            String path = "/doctors";
            if (query != null && !query.trim().isEmpty()) {
                path += "?q=" + UrlUtil.encode(query.trim());
            }
            return toDoctors(api.requestArray("GET", path, null));
        }, callback);
    }

    public void get(long id, Callback<Doctor> callback) {
        AppExecutors.async(() -> Doctor.fromJson(api.requestObject("GET", "/doctors/" + id, null)), callback);
    }

    public void adminCreate(JSONObject body, Callback<Doctor> callback) {
        AppExecutors.async(() -> Doctor.fromJson(api.requestObject("POST", "/admin/doctors", body)), callback);
    }

    public void adminUpdate(long id, JSONObject body, Callback<Doctor> callback) {
        AppExecutors.async(() -> Doctor.fromJson(api.requestObject("PUT", "/admin/doctors/" + id, body)), callback);
    }

    public void adminDelete(long id, Callback<Boolean> callback) {
        AppExecutors.async(() -> {
            api.request("DELETE", "/admin/doctors/" + id, null);
            return Boolean.TRUE;
        }, callback);
    }

    static List<Doctor> toDoctors(JSONArray array) throws ApiException {
        List<Doctor> doctors = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o != null) {
                doctors.add(Doctor.fromJson(o));
            }
        }
        return doctors;
    }
}
