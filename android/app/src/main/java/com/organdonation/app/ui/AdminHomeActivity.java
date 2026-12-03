package com.organdonation.app.ui;

import android.os.Bundle;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.repository.AccountRepository;

/** Administrator dashboard. Every screen behind it checks the role again on the server. */
public class AdminHomeActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!requireSession()) {
            return;
        }
        if (!session.isAdmin()) {
            openHomeFor(false);
            return;
        }
        setContentView(R.layout.activity_admin_home);
        setTitle("Administration");
        findViewById(R.id.btnAdminDoctors).setOnClickListener(v -> openScreen(AdminDoctorsActivity.class));
        findViewById(R.id.btnAdminRequests).setOnClickListener(v -> openScreen(AdminRequestsActivity.class));
        findViewById(R.id.btnAdminDonations).setOnClickListener(v -> openScreen(AdminDonationsActivity.class));
        findViewById(R.id.btnAdminUsers).setOnClickListener(v -> openScreen(AdminUsersActivity.class));
        findViewById(R.id.btnAdminChats).setOnClickListener(v -> openScreen(AdminChatsActivity.class));
        findViewById(R.id.btnAdminLogout).setOnClickListener(v -> logout());
    }

    private void logout() {
        new AccountRepository(this).logout(new Callback<Boolean>() {
            @Override
            public void onSuccess(Boolean value) {
                if (alive()) {
                    openLogin();
                }
            }

            @Override
            public void onError(ApiException error) {
                if (alive()) {
                    openLogin();
                }
            }
        });
    }
}
