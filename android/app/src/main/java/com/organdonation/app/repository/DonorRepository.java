package com.organdonation.app.repository;

import android.content.Context;

import com.organdonation.app.api.ApiClient;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.Donation;
import com.organdonation.app.model.Donor;
import com.organdonation.app.util.AppExecutors;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Donor profiles and donation records for users; all donations for administrators. */
public final class DonorRepository {
    private final ApiClient api;

    public DonorRepository(Context context) {
        this.api = ApiClient.get(context);
    }

    // ----- Donor profiles -----

    public void listDonors(Callback<List<Donor>> callback) {
        AppExecutors.async(() -> {
            List<Donor> donors = new ArrayList<>();
            JSONArray array = api.requestArray("GET", "/donors", null);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o != null) {
                    donors.add(Donor.fromJson(o));
                }
            }
            return donors;
        }, callback);
    }

    public void createDonor(JSONObject body, Callback<Donor> callback) {
        AppExecutors.async(() -> Donor.fromJson(api.requestObject("POST", "/donors", body)), callback);
    }

    public void updateDonor(long id, JSONObject body, Callback<Donor> callback) {
        AppExecutors.async(() -> Donor.fromJson(api.requestObject("PUT", "/donors/" + id, body)), callback);
    }

    public void deleteDonor(long id, Callback<Boolean> callback) {
        AppExecutors.async(() -> {
            api.request("DELETE", "/donors/" + id, null);
            return Boolean.TRUE;
        }, callback);
    }

    // ----- Donations -----

    /** Pass donorId 0 (or less) to list the donations of every donor profile the user owns. */
    public void listDonations(long donorId, Callback<List<Donation>> callback) {
        AppExecutors.async(() -> {
            String path = donorId > 0 ? "/donations?donorId=" + donorId : "/donations";
            return toDonations(api.requestArray("GET", path, null));
        }, callback);
    }

    public void createDonation(JSONObject body, Callback<Donation> callback) {
        AppExecutors.async(() -> Donation.fromJson(api.requestObject("POST", "/donations", body)), callback);
    }

    public void updateDonation(long id, JSONObject body, Callback<Donation> callback) {
        AppExecutors.async(() -> Donation.fromJson(api.requestObject("PUT", "/donations/" + id, body)), callback);
    }

    public void deleteDonation(long id, Callback<Boolean> callback) {
        AppExecutors.async(() -> {
            api.request("DELETE", "/donations/" + id, null);
            return Boolean.TRUE;
        }, callback);
    }

    /** Every donor profile, so an administrator can assign one to a request. */
    public void adminListDonors(Callback<List<Donor>> callback) {
        AppExecutors.async(() -> {
            List<Donor> donors = new ArrayList<>();
            JSONArray array = api.requestArray("GET", "/admin/donors", null);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o != null) {
                    donors.add(Donor.fromJson(o));
                }
            }
            return donors;
        }, callback);
    }

    public void adminListDonations(Callback<List<Donation>> callback) {
        AppExecutors.async(() -> toDonations(api.requestArray("GET", "/admin/donations", null)), callback);
    }

    static List<Donation> toDonations(JSONArray array) {
        List<Donation> donations = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o != null) {
                donations.add(Donation.fromJson(o));
            }
        }
        return donations;
    }
}
