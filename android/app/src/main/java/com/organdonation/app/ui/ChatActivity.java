package com.organdonation.app.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.ChatMessage;
import com.organdonation.app.repository.ChatRepository;
import com.organdonation.app.util.Formats;
import com.organdonation.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Conversation with the administrator. A user sees their own thread. An administrator opens a thread by
 * passing EXTRA_USER_ID, which switches the screen to admin mode.
 */
public class ChatActivity extends BaseActivity {
    public static final String EXTRA_USER_ID = "userId";
    public static final String EXTRA_USER_NAME = "userName";

    private long userId;
    private boolean adminMode;
    private ChatRepository chat;
    private RowAdapter adapter;
    private EditText inputMessage;
    private Button btnSend;
    private ProgressBar progress;
    private TextView empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!requireSession()) {
            return;
        }
        setContentView(R.layout.activity_chat);
        userId = getIntent().getLongExtra(EXTRA_USER_ID, 0L);
        adminMode = userId > 0;
        if (adminMode && !session.isAdmin()) {
            Ui.toast(this, "Only administrators can open another user's chat.");
            finish();
            return;
        }
        String name = getIntent().getStringExtra(EXTRA_USER_NAME);
        setTitle(adminMode ? "Chat: " + (name == null ? "user" : name) : "Chat with the administrator");

        progress = findViewById(R.id.progressChat);
        empty = findViewById(R.id.textEmpty);
        inputMessage = findViewById(R.id.inputMessage);
        btnSend = findViewById(R.id.btnSend);
        RecyclerView list = findViewById(R.id.recyclerChat);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RowAdapter(null);
        list.setAdapter(adapter);

        chat = new ChatRepository(this);
        btnSend.setOnClickListener(v -> send());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (chat != null && session.isLoggedIn()) {
            load();
        }
    }

    private void load() {
        Ui.setLoading(progress, true);
        Callback<List<ChatMessage>> callback = new Callback<List<ChatMessage>>() {
            @Override
            public void onSuccess(List<ChatMessage> value) {
                if (!alive()) {
                    return;
                }
                Ui.setLoading(progress, false);
                adapter.setRows(toRows(value));
                empty.setVisibility(value.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(ApiException error) {
                if (!alive()) {
                    return;
                }
                Ui.setLoading(progress, false);
                handleError(error);
            }
        };
        if (adminMode) {
            chat.threadFor(userId, callback);
        } else {
            chat.ownThread(callback);
        }
    }

    private void send() {
        String body = Ui.text(inputMessage);
        if (body.isEmpty()) {
            return;
        }
        btnSend.setEnabled(false);
        Callback<Long> sent = new Callback<Long>() {
            @Override
            public void onSuccess(Long id) {
                if (!alive()) {
                    return;
                }
                btnSend.setEnabled(true);
                inputMessage.setText("");
                load();
            }

            @Override
            public void onError(ApiException error) {
                if (!alive()) {
                    return;
                }
                btnSend.setEnabled(true);
                handleError(error);
            }
        };
        if (adminMode) {
            chat.adminSend(userId, body, sent);
        } else {
            chat.sendAsUser(body, sent);
        }
    }

    private List<RowAdapter.Row> toRows(List<ChatMessage> messages) {
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (ChatMessage m : messages) {
            boolean mine = adminMode ? "admin".equals(m.getSenderRole()) : "user".equals(m.getSenderRole());
            String title = (mine ? "You" : m.getSenderName()) + " · " + Formats.shortTime(m.getCreatedAt());
            rows.add(new RowAdapter.Row(title, m.getBody(), m));
        }
        return rows;
    }
}
