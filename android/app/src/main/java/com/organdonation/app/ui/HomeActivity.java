package com.organdonation.app.ui;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.repository.AccountRepository;
import com.organdonation.app.repository.NotificationRepository;

/** Home screen with the three slots from the spec: Recipient, Doctors and Donor. */
public class HomeActivity extends BaseActivity {
    private Button btnNotifications;
    private NotificationRepository notifications;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!requireSession()) {
            return;
        }
        setContentView(R.layout.activity_home);
        TextView welcome = findViewById(R.id.textWelcome);
        welcome.setText("Hello, " + session.getUser().getName());
        notifications = new NotificationRepository(this);
        btnNotifications = findViewById(R.id.btnNotifications);

        findViewById(R.id.btnRecipient).setOnClickListener(v -> openScreen(RequestsActivity.class));
        findViewById(R.id.btnDoctors).setOnClickListener(v -> openScreen(DoctorsActivity.class));
        findViewById(R.id.btnDonor).setOnClickListener(v -> openScreen(DonorsActivity.class));
        btnNotifications.setOnClickListener(v -> openScreen(NotificationsActivity.class));
        findViewById(R.id.btnProfile).setOnClickListener(v -> openScreen(ProfileActivity.class));
        findViewById(R.id.btnContact).setOnClickListener(v -> openScreen(ContactActivity.class));
        findViewById(R.id.btnLogout).setOnClickListener(v -> logout());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!session.isLoggedIn()) {
            return;
        }
        notifications.list(true, new Callback<NotificationRepository.Page>() {
            @Override
            public void onSuccess(NotificationRepository.Page page) {
                if (!alive()) {
                    return;
                }
                int unread = page.getUnreadCount();
                btnNotifications.setText(unread > 0
                        ? getString(R.string.home_notifications) + " (" + unread + ")"
                        : getString(R.string.home_notifications));
            }

            @Override
            public void onError(ApiException error) {
                // The badge is optional; a failed count should not interrupt the home screen.
            }
        });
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
