package com.organdonation.app.ui;

import android.app.AlertDialog;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.Doctor;
import com.organdonation.app.repository.DoctorRepository;
import com.organdonation.app.util.Formats;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Doctors directory with search. Tapping a doctor shows the details. */
public class DoctorsActivity extends ListActivity {
    private DoctorRepository doctors;
    private String query = "";

    @Override
    protected void onListReady() {
        setTitle("Doctors");
        doctors = new DoctorRepository(this);
        showAction(action1, "Search doctors", v -> showSearchDialog());
    }

    @Override
    protected void refresh() {
        startLoading();
        doctors.list(query, new Callback<List<Doctor>>() {
            @Override
            public void onSuccess(List<Doctor> value) {
                if (alive()) {
                    showRows(toRows(value));
                }
            }

            @Override
            public void onError(ApiException error) {
                if (alive()) {
                    failLoading(error);
                }
            }
        });
    }

    @Override
    protected void onRowClicked(RowAdapter.Row row) {
        new AlertDialog.Builder(this)
                .setTitle(((Doctor) row.tag).getName())
                .setMessage(Formats.doctorDetails((Doctor) row.tag))
                .setPositiveButton(R.string.action_cancel, null)
                .show();
    }

    private void showSearchDialog() {
        FormDialog.show(this, "Search doctors", "Search",
                Arrays.asList(FormDialog.Field.text("q", "Name, specialization or hospital", query)),
                new FormDialog.Listener() {
                    @Override
                    public String validate(Map<String, String> values) {
                        return null;
                    }

                    @Override
                    public void onSubmit(Map<String, String> values) {
                        query = values.get("q");
                        refresh();
                    }
                });
    }

    static List<RowAdapter.Row> toRows(List<Doctor> items) {
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (Doctor d : items) {
            rows.add(new RowAdapter.Row(d.getName(), Formats.doctorSubtitle(d), d));
        }
        return rows;
    }
}
