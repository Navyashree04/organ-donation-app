package com.organdonation.app.ui;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.repository.AccountRepository;
import com.organdonation.app.util.Ui;

/** Contact us: the message is stored on the server and emailed to the administrator when mail is configured. */
public class ContactActivity extends BaseActivity {
    private EditText inputSubject;
    private EditText inputMessage;
    private Button btnSend;
    private ProgressBar progress;
    private AccountRepository accounts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!requireSession()) {
            return;
        }
        setContentView(R.layout.activity_contact);
        inputSubject = findViewById(R.id.inputSubject);
        inputMessage = findViewById(R.id.inputMessage);
        btnSend = findViewById(R.id.btnSendContact);
        progress = findViewById(R.id.progressContact);
        accounts = new AccountRepository(this);
        btnSend.setOnClickListener(v -> send());
    }

    private void send() {
        String subject = Ui.text(inputSubject);
        String message = Ui.text(inputMessage);
        if (subject.isEmpty() || message.isEmpty()) {
            Ui.toast(this, "Enter a subject and a message.");
            return;
        }
        setBusy(true);
        accounts.contactAdmin(subject, message, new Callback<String>() {
            @Override
            public void onSuccess(String emailStatus) {
                if (!alive()) {
                    return;
                }
                setBusy(false);
                Ui.toast(ContactActivity.this, describe(emailStatus));
                finish();
            }

            @Override
            public void onError(ApiException error) {
                if (!alive()) {
                    return;
                }
                setBusy(false);
                handleError(error);
            }
        });
    }

    private static String describe(String emailStatus) {
        if ("sent".equals(emailStatus)) {
            return "Your message was sent to the administrator.";
        }
        if ("failed".equals(emailStatus)) {
            return "Your message was saved, but the email could not be delivered.";
        }
        return "Your message was saved.";
    }

    private void setBusy(boolean busy) {
        Ui.setLoading(progress, busy);
        btnSend.setEnabled(!busy);
    }
}
