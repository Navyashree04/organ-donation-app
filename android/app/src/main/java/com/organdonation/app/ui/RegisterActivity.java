package com.organdonation.app.ui;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.User;
import com.organdonation.app.repository.AccountRepository;
import com.organdonation.app.util.Ui;

public class RegisterActivity extends BaseActivity {
    private EditText inputName;
    private EditText inputEmail;
    private EditText inputPhone;
    private EditText inputPassword;
    private Button btnSubmit;
    private ProgressBar progress;
    private AccountRepository accounts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        inputName = findViewById(R.id.inputName);
        inputEmail = findViewById(R.id.inputEmail);
        inputPhone = findViewById(R.id.inputPhone);
        inputPassword = findViewById(R.id.inputPassword);
        btnSubmit = findViewById(R.id.btnSubmitRegister);
        progress = findViewById(R.id.progressRegister);
        accounts = new AccountRepository(this);
        btnSubmit.setOnClickListener(v -> submit());
    }

    private void submit() {
        String name = Ui.text(inputName);
        String email = Ui.text(inputEmail);
        String password = inputPassword.getText().toString();
        if (name.length() < 2 || email.isEmpty() || password.isEmpty()) {
            Ui.toast(this, "Enter your name, email and a password.");
            return;
        }
        setBusy(true);
        accounts.register(name, email, Ui.textOrNull(inputPhone), password, new Callback<User>() {
            @Override
            public void onSuccess(User user) {
                if (!alive()) {
                    return;
                }
                setBusy(false);
                Ui.toast(RegisterActivity.this, "Account created. Please log in.");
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

    private void setBusy(boolean busy) {
        Ui.setLoading(progress, busy);
        btnSubmit.setEnabled(!busy);
    }
}
