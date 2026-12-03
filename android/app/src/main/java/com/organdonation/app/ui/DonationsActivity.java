package com.organdonation.app.ui;

import android.app.AlertDialog;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.Donation;
import com.organdonation.app.repository.DonorRepository;
import com.organdonation.app.util.Constants;
import com.organdonation.app.util.Formats;
import com.organdonation.app.util.JsonBuilder;
import com.organdonation.app.util.Ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Donation records. With a donor id it lists that donor's donations and can record new ones.
 * Without one (id 0) it lists every donation the user owns.
 */
public class DonationsActivity extends ListActivity {
    public static final String EXTRA_DONOR_ID = "donorId";
    public static final String EXTRA_DONOR_NAME = "donorName";

    private DonorRepository donors;
    private long donorId;
    private String donorName;

    @Override
    protected void onListReady() {
        donorId = getIntent().getLongExtra(EXTRA_DONOR_ID, 0L);
        donorName = getIntent().getStringExtra(EXTRA_DONOR_NAME);
        donors = new DonorRepository(this);
        if (donorId > 0) {
            setTitle("Donations: " + (donorName == null ? "" : donorName));
            showAction(action1, "Record donation", v -> showRecordDialog());
        } else {
            setTitle("All donations");
        }
    }

    @Override
    protected void refresh() {
        startLoading();
        donors.listDonations(donorId, new Callback<List<Donation>>() {
            @Override
            public void onSuccess(List<Donation> value) {
                if (!alive()) {
                    return;
                }
                List<RowAdapter.Row> rows = new ArrayList<>();
                for (Donation d : value) {
                    rows.add(new RowAdapter.Row(Ui.label(d.getOrgan()) + " · " + d.getDonorName(),
                            Formats.donationSubtitle(d), d));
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
        Donation donation = (Donation) row.tag;
        new AlertDialog.Builder(this)
                .setTitle("Donation of " + Ui.label(donation.getOrgan()))
                .setItems(new String[]{"Mark as completed", "Mark as cancelled", "Delete"}, (dialog, which) -> {
                    if (which == 2) {
                        confirmDelete(donation);
                    } else {
                        String status = which == 0 ? "completed" : "cancelled";
                        donors.updateDonation(donation.getId(),
                                JsonBuilder.create().put("status", status).build(), new Callback<Donation>() {
                                    @Override
                                    public void onSuccess(Donation value) {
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
                                });
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void showRecordDialog() {
        FormDialog.show(this, "Record a donation", "Save",
                Arrays.asList(
                        FormDialog.Field.choice("organ", "Organ", Constants.ORGANS, Constants.ORGANS[0]),
                        FormDialog.Field.hinted("donatedOn", "Date", today(), "YYYY-MM-DD"),
                        FormDialog.Field.choice("status", "Status", Constants.DONATION_STATUSES, "planned"),
                        FormDialog.Field.multiline("notes", "Notes (optional)", null)),
                new FormDialog.Listener() {
                    @Override
                    public String validate(Map<String, String> values) {
                        return values.get("donatedOn").matches("\\d{4}-\\d{2}-\\d{2}")
                                ? null : "Enter the date as YYYY-MM-DD.";
                    }

                    @Override
                    public void onSubmit(Map<String, String> values) {
                        donors.createDonation(JsonBuilder.create()
                                .put("donorId", donorId)
                                .put("organ", values.get("organ"))
                                .put("donatedOn", values.get("donatedOn"))
                                .put("status", values.get("status"))
                                .put("notes", values.get("notes").isEmpty() ? null : values.get("notes"))
                                .build(), new Callback<Donation>() {
                                    @Override
                                    public void onSuccess(Donation value) {
                                        if (alive()) {
                                            Ui.toast(DonationsActivity.this, "Donation recorded.");
                                            refresh();
                                        }
                                    }

                                    @Override
                                    public void onError(ApiException error) {
                                        if (alive()) {
                                            handleError(error);
                                        }
                                    }
                                });
                    }
                });
    }

    private void confirmDelete(Donation donation) {
        new AlertDialog.Builder(this)
                .setTitle("Delete this donation record?")
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) ->
                        donors.deleteDonation(donation.getId(), new Callback<Boolean>() {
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

    private static String today() {
        Calendar c = Calendar.getInstance();
        return String.format(Locale.US, "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }
}
