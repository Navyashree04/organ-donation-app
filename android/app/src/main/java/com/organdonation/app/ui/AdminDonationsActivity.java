package com.organdonation.app.ui;

import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.Donation;
import com.organdonation.app.repository.DonorRepository;
import com.organdonation.app.util.Formats;
import com.organdonation.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/** Administrator: read-only list of every donation record. */
public class AdminDonationsActivity extends ListActivity {
    private DonorRepository donors;

    @Override
    protected void onListReady() {
        setTitle("All donations");
        donors = new DonorRepository(this);
    }

    @Override
    protected void refresh() {
        startLoading();
        donors.adminListDonations(new Callback<List<Donation>>() {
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
        // Read-only for administrators.
    }
}
