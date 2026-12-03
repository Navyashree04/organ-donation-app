package com.organdonation.app.ui;

import android.app.AlertDialog;
import android.content.Intent;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.Donor;
import com.organdonation.app.repository.DonorRepository;
import com.organdonation.app.util.Constants;
import com.organdonation.app.util.Formats;
import com.organdonation.app.util.JsonBuilder;
import com.organdonation.app.util.Ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Donor profiles owned by the user. Each profile can have donation records. */
public class DonorsActivity extends ListActivity {
    private DonorRepository donors;

    @Override
    protected void onListReady() {
        setTitle("Donor profiles");
        donors = new DonorRepository(this);
        showAction(action1, "Add donor", v -> showDonorDialog(null));
        showAction(action2, "All donations", v -> {
            Intent intent = new Intent(this, DonationsActivity.class);
            intent.putExtra(DonationsActivity.EXTRA_DONOR_ID, 0L);
            startActivity(intent);
        });
    }

    @Override
    protected void refresh() {
        startLoading();
        donors.listDonors(new Callback<List<Donor>>() {
            @Override
            public void onSuccess(List<Donor> value) {
                if (!alive()) {
                    return;
                }
                List<RowAdapter.Row> rows = new ArrayList<>();
                for (Donor d : value) {
                    rows.add(new RowAdapter.Row(d.getName(), Formats.donorSubtitle(d), d));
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
        Donor donor = (Donor) row.tag;
        new AlertDialog.Builder(this)
                .setTitle(donor.getName())
                .setItems(new String[]{"View donations", "Edit details", "Delete donor"}, (dialog, which) -> {
                    if (which == 0) {
                        Intent intent = new Intent(this, DonationsActivity.class);
                        intent.putExtra(DonationsActivity.EXTRA_DONOR_ID, donor.getId());
                        intent.putExtra(DonationsActivity.EXTRA_DONOR_NAME, donor.getName());
                        startActivity(intent);
                    } else if (which == 1) {
                        showDonorDialog(donor);
                    } else {
                        confirmDelete(donor);
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /** Creates a donor when {@code existing} is null, otherwise edits it. */
    private void showDonorDialog(Donor existing) {
        String age = existing == null || existing.getAge() < 0 ? null : String.valueOf(existing.getAge());
        FormDialog.show(this, existing == null ? "Add donor profile" : "Edit donor profile",
                "Save",
                Arrays.asList(
                        FormDialog.Field.text("name", "Name", existing == null ? null : existing.getName()),
                        FormDialog.Field.number("age", "Age (optional)", age),
                        FormDialog.Field.choice("bloodGroup", "Blood group", Constants.BLOOD_GROUPS,
                                existing == null ? "O+" : existing.getBloodGroup()),
                        FormDialog.Field.choice("organ", "Organ", Constants.ORGANS,
                                existing == null ? Constants.ORGANS[0] : existing.getOrgan()),
                        FormDialog.Field.text("contact", "Contact (optional)", existing == null ? null : existing.getContact()),
                        FormDialog.Field.multiline("notes", "Notes (optional)", existing == null ? null : existing.getNotes())),
                new FormDialog.Listener() {
                    @Override
                    public String validate(Map<String, String> values) {
                        if (values.get("name").length() < 2) {
                            return "Enter the donor's name.";
                        }
                        String ageText = values.get("age");
                        if (!ageText.isEmpty()) {
                            try {
                                int parsed = Integer.parseInt(ageText);
                                if (parsed < 1 || parsed > 120) {
                                    return "Age must be between 1 and 120.";
                                }
                            } catch (NumberFormatException e) {
                                return "Age must be a whole number.";
                            }
                        }
                        return null;
                    }

                    @Override
                    public void onSubmit(Map<String, String> values) {
                        Object ageValue = values.get("age").isEmpty() ? null : Integer.valueOf(values.get("age"));
                        JsonBuilder body = JsonBuilder.create()
                                .put("name", values.get("name"))
                                .put("age", ageValue)
                                .put("bloodGroup", values.get("bloodGroup"))
                                .put("organ", values.get("organ"))
                                .put("contact", emptyToNull(values.get("contact")))
                                .put("notes", emptyToNull(values.get("notes")));
                        Callback<Donor> done = new Callback<Donor>() {
                            @Override
                            public void onSuccess(Donor value) {
                                if (alive()) {
                                    Ui.toast(DonorsActivity.this, "Donor saved.");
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
                            donors.createDonor(body.build(), done);
                        } else {
                            donors.updateDonor(existing.getId(), body.build(), done);
                        }
                    }
                });
    }

    private void confirmDelete(Donor donor) {
        new AlertDialog.Builder(this)
                .setTitle("Delete " + donor.getName() + "?")
                .setMessage("You can only delete a donor with no donation records.")
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) ->
                        donors.deleteDonor(donor.getId(), new Callback<Boolean>() {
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
