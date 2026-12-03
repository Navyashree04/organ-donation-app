package com.organdonation.app.ui;

import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.AppNotification;
import com.organdonation.app.repository.NotificationRepository;
import com.organdonation.app.util.Formats;
import com.organdonation.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/** In-app notifications. Tapping an unread notification marks it as read. */
public class NotificationsActivity extends ListActivity {
    private NotificationRepository notifications;

    @Override
    protected void onListReady() {
        setTitle("Notifications");
        notifications = new NotificationRepository(this);
        showAction(action1, "Mark all as read", v -> markAllRead());
    }

    @Override
    protected void refresh() {
        startLoading();
        notifications.list(false, new Callback<NotificationRepository.Page>() {
            @Override
            public void onSuccess(NotificationRepository.Page page) {
                if (!alive()) {
                    return;
                }
                List<RowAdapter.Row> rows = new ArrayList<>();
                for (AppNotification n : page.getItems()) {
                    String title = (n.isRead() ? "" : "• ") + n.getTitle();
                    rows.add(new RowAdapter.Row(title, n.getBody() + " · " + Formats.shortTime(n.getCreatedAt()), n));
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
        AppNotification n = (AppNotification) row.tag;
        if (n.isRead()) {
            return;
        }
        notifications.markRead(n.getId(), new Callback<Boolean>() {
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
        });
    }

    private void markAllRead() {
        notifications.markAllRead(new Callback<Boolean>() {
            @Override
            public void onSuccess(Boolean value) {
                if (alive()) {
                    Ui.toast(NotificationsActivity.this, "All notifications marked as read.");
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
}
