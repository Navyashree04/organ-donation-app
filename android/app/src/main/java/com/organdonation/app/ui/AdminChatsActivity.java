package com.organdonation.app.ui;

import android.content.Intent;

import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.ChatThread;
import com.organdonation.app.repository.ChatRepository;
import com.organdonation.app.util.Formats;

import java.util.ArrayList;
import java.util.List;

/** Administrator: one row per user conversation. Tapping a row opens that conversation. */
public class AdminChatsActivity extends ListActivity {
    private ChatRepository chat;

    @Override
    protected void onListReady() {
        setTitle("Chats with users");
        chat = new ChatRepository(this);
    }

    @Override
    protected void refresh() {
        startLoading();
        chat.threads(new Callback<List<ChatThread>>() {
            @Override
            public void onSuccess(List<ChatThread> value) {
                if (!alive()) {
                    return;
                }
                List<RowAdapter.Row> rows = new ArrayList<>();
                for (ChatThread t : value) {
                    String subtitle = t.getLastMessage() + " · " + Formats.shortTime(t.getLastMessageAt());
                    rows.add(new RowAdapter.Row(t.getName(), subtitle, t));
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
        ChatThread thread = (ChatThread) row.tag;
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(ChatActivity.EXTRA_USER_ID, thread.getUserId());
        intent.putExtra(ChatActivity.EXTRA_USER_NAME, thread.getName());
        startActivity(intent);
    }
}
