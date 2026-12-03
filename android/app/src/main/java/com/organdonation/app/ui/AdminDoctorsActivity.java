package com.organdonation.app.ui;

import android.app.AlertDialog;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.Doctor;
import com.organdonation.app.repository.DoctorRepository;
import com.organdonation.app.util.Formats;
import com.organdonation.app.util.JsonBuilder;
import com.organdonation.app.util.Ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Administrator: add, edit and delete doctors. */
public class AdminDoctorsActivity extends ListActivity {
    private DoctorRepository doctors;

    @Override
    protected void onListReady() {
        setTitle("Manage doctors");
        doctors = new DoctorRepository(this);
        showAction(action1, "Add doctor", v -> showDoctorDialog(null));
    }

    @Override
    protected void refresh() {
        startLoading();
        doctors.list(null, new Callback<List<Doctor>>() {
            @Override
            public void onSuccess(List<Doctor> value) {
                if (!alive()) {
                    return;
                }
                List<RowAdapter.Row> rows = new ArrayList<>();
                for (Doctor d : value) {
                    rows.add(new RowAdapter.Row(d.getName(), Formats.doctorSubtitle(d), d));
                }
                showRows(rows);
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
        Doctor doctor = (Doctor) row.tag;
        new AlertDialog.Builder(this)
                .setTitle(doctor.getName())
                .setItems(new String[]{"Edit", "Delete"}, (dialog, which) -> {
                    if (which == 0) {
                        showDoctorDialog(doctor);
                    } else {
                        confirmDelete(doctor);
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void showDoctorDialog(Doctor existing) {
        FormDialog.show(this, existing == null ? "Add doctor" : "Edit doctor", "Save",
                Arrays.asList(
                        FormDialog.Field.text("name", "Name", existing == null ? null : existing.getName()),
                        FormDialog.Field.text("specialization", "Specialization",
                                existing == null ? null : existing.getSpecialization()),
                        FormDialog.Field.text("hospital", "Hospital (optional)", existing == null ? null : existing.getHospital()),
                        FormDialog.Field.phone("phone", "Phone (optional)", existing == null ? null : existing.getPhone()),
                        FormDialog.Field.text("email", "Email (optional)", existing == null ? null : existing.getEmail())),
                new FormDialog.Listener() {
                    @Override
                    public String validate(Map<String, String> values) {
                        if (values.get("name").length() < 2 || values.get("specialization").length() < 2) {
                            return "Name and specialization are required.";
                        }
                        return null;
                    }

                    @Override
                    public void onSubmit(Map<String, String> values) {
                        JsonBuilder body = JsonBuilder.create()
                                .put("name", values.get("name"))
                                .put("specialization", values.get("specialization"))
                                .put("hospital", emptyToNull(values.get("hospital")))
                                .put("phone", emptyToNull(values.get("phone")))
                                .put("email", emptyToNull(values.get("email")));
                        Callback<Doctor> done = new Callback<Doctor>() {
                            @Override
                            public void onSuccess(Doctor value) {
                                if (alive()) {
                                    Ui.toast(AdminDoctorsActivity.this, "Doctor saved.");
                                    refresh();
                                }
                            }

                            @Override
                            public void onError(ApiException error) {
                                if (alive()) {
                                    handleError(error);
                                }
                            }
                        };
                        if (existing == null) {
                            doctors.adminCreate(body.build(), done);
                        } else {
                            doctors.adminUpdate(existing.getId(), body.build(), done);
                        }
                    }
                });
    }

    private void confirmDelete(Doctor doctor) {
        new AlertDialog.Builder(this)
                .setTitle("Delete " + doctor.getName() + "?")
                .setMessage("A doctor assigned to an open request cannot be deleted.")
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) ->
                        doctors.adminDelete(doctor.getId(), new Callback<Boolean>() {
                            @Override
                            public void onSuccess(Boolean value) {
                                if (alive()) {
                                    refresh();
                                }
                            }

                            @Override
                            public void onError(ApiException error) {
                                if (alive()) {
                                    handleError(error);
                                }
                            }
                        }))
                .show();
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}
