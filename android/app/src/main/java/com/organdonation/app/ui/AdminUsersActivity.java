package com.organdonation.app.ui;

import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.User;
import com.organdonation.app.repository.AdminRepository;

import java.util.ArrayList;
import java.util.List;

/** Administrator: read-only list of registered accounts. */
public class AdminUsersActivity extends ListActivity {
    private AdminRepository admin;

    @Override
    protected void onListReady() {
        setTitle("Users");
        admin = new AdminRepository(this);
    }

    @Override
    protected void refresh() {
        startLoading();
        admin.users(new Callback<List<User>>() {
            @Override
            public void onSuccess(List<User> value) {
                if (!alive()) {
                    return;
                }
                List<RowAdapter.Row> rows = new ArrayList<>();
                for (User u : value) {
                    rows.add(new RowAdapter.Row(u.getName(), u.getEmail() + " · " + u.getRole(), u));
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
