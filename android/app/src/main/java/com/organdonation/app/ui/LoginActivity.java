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

public class LoginActivity extends BaseActivity {
    private EditText inputEmail;
    private EditText inputPassword;
    private Button btnLogin;
    private ProgressBar progress;
    private AccountRepository accounts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (session.isLoggedIn()) {
            openHomeFor(session.isAdmin());
            return;
        }
        setContentView(R.layout.activity_login);
        inputEmail = findViewById(R.id.inputEmail);
        inputPassword = findViewById(R.id.inputPassword);
        btnLogin = findViewById(R.id.btnLogin);
        progress = findViewById(R.id.progressLogin);
        accounts = new AccountRepository(this);

        btnLogin.setOnClickListener(v -> attemptLogin());
        findViewById(R.id.btnRegister).setOnClickListener(v -> openScreen(RegisterActivity.class));
        findViewById(R.id.btnForgot).setOnClickListener(v -> openScreen(ForgotPasswordActivity.class));
    }

    private void attemptLogin() {
        String email = Ui.text(inputEmail);
        String password = inputPassword.getText().toString();
        if (email.isEmpty() || password.isEmpty()) {
            Ui.toast(this, "Enter your email and password.");
            return;
        }
        setBusy(true);
        accounts.login(email, password, new Callback<User>() {
            @Override
            public void onSuccess(User user) {
                if (!alive()) {
                    return;
                }
                setBusy(false);
                openHomeFor(user.isAdmin());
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
        btnLogin.setEnabled(!busy);
    }
}
