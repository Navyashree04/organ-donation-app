package com.organdonation.app.ui;

import android.app.AlertDialog;
import android.content.Intent;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.OrganRequest;
import com.organdonation.app.repository.RequestRepository;
import com.organdonation.app.util.Formats;
import com.organdonation.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/** Administrator: all organ requests, optionally filtered by status. */
public class AdminRequestsActivity extends ListActivity {
    private static final String ALL = "All statuses";
    private static final String[] FILTERS = {ALL, "pending", "assigned", "completed", "cancelled"};

    private RequestRepository requests;
    private String statusFilter;

    @Override
    protected void onListReady() {
        setTitle("Organ requests");
        requests = new RequestRepository(this);
        showAction(action1, "Filter: " + ALL, v -> chooseFilter());
    }

    @Override
    protected void refresh() {
        startLoading();
        requests.adminList(statusFilter, new Callback<List<OrganRequest>>() {
            @Override
            public void onSuccess(List<OrganRequest> value) {
                if (!alive()) {
                    return;
                }
                List<RowAdapter.Row> rows = new ArrayList<>();
                for (OrganRequest r : value) {
                    String subtitle = Formats.requestSubtitle(r) + " · " + r.getRequesterName();
                    rows.add(new RowAdapter.Row(Formats.requestTitle(r), subtitle, r));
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
        Intent intent = new Intent(this, AdminRequestDetailActivity.class);
        intent.putExtra(RequestDetailActivity.EXTRA_REQUEST_ID, ((OrganRequest) row.tag).getId());
        startActivity(intent);
    }

    private void chooseFilter() {
        new AlertDialog.Builder(this)
                .setTitle("Show requests")
                .setItems(FILTERS, (dialog, which) -> {
                    statusFilter = which == 0 ? null : FILTERS[which];
                    action1.setText("Filter: " + (statusFilter == null ? ALL : Ui.label(statusFilter)));
                    refresh();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }
}
