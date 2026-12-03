package com.organdonation.app.ui;

import android.content.Intent;

import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.OrganRequest;
import com.organdonation.app.repository.RequestRepository;
import com.organdonation.app.util.Constants;
import com.organdonation.app.util.Formats;
import com.organdonation.app.util.Ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Recipient's own organ requests. Create a new one, or open one to view or change it. */
public class RequestsActivity extends ListActivity {
    private RequestRepository requests;

    @Override
    protected void onListReady() {
        setTitle("My requests");
        requests = new RequestRepository(this);
        showAction(action1, "New request", v -> showCreateDialog());
    }

    @Override
    protected void refresh() {
        startLoading();
        requests.listOwn(new Callback<List<OrganRequest>>() {
            @Override
            public void onSuccess(List<OrganRequest> value) {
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
        Intent intent = new Intent(this, RequestDetailActivity.class);
        intent.putExtra(RequestDetailActivity.EXTRA_REQUEST_ID, ((OrganRequest) row.tag).getId());
        startActivity(intent);
    }

    private void showCreateDialog() {
        FormDialog.show(this, "New organ request", "Submit",
                Arrays.asList(
                        FormDialog.Field.choice("organ", "Organ", Constants.ORGANS, Constants.ORGANS[0]),
                        FormDialog.Field.choice("bloodGroup", "Blood group", Constants.BLOOD_GROUPS, "O+"),
                        FormDialog.Field.text("hospital", "Hospital (optional)", null),
                        FormDialog.Field.multiline("notes", "Notes (optional)", null)),
                new FormDialog.Listener() {
                    @Override
                    public String validate(Map<String, String> values) {
                        return null;
                    }

                    @Override
                    public void onSubmit(Map<String, String> values) {
                        requests.create(values.get("organ"), values.get("bloodGroup"),
                                emptyToNull(values.get("hospital")), emptyToNull(values.get("notes")),
                                new Callback<OrganRequest>() {
                                    @Override
                                    public void onSuccess(OrganRequest value) {
                                        if (alive()) {
                                            Ui.toast(RequestsActivity.this, "Request submitted.");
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

    static List<RowAdapter.Row> toRows(List<OrganRequest> items) {
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (OrganRequest r : items) {
            rows.add(new RowAdapter.Row(Formats.requestTitle(r), Formats.requestSubtitle(r), r));
        }
        return rows;
    }

    static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}
