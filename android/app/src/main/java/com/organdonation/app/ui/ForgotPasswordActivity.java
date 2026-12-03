package com.organdonation.app.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.repository.AccountRepository;
import com.organdonation.app.util.Ui;

/** Two steps: request a one-time code by email, then enter the code with a new password. */
public class ForgotPasswordActivity extends BaseActivity {
    private EditText inputEmail;
    private EditText inputOtp;
    private EditText inputNewPassword;
    private Button btnSendCode;
    private Button btnReset;
    private LinearLayout groupReset;
    private TextView textInfo;
    private ProgressBar progress;
    private AccountRepository accounts;
    private String emailForReset;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);
        inputEmail = findViewById(R.id.inputEmail);
        inputOtp = findViewById(R.id.inputOtp);
        inputNewPassword = findViewById(R.id.inputNewPassword);
        btnSendCode = findViewById(R.id.btnSendCode);
        btnReset = findViewById(R.id.btnReset);
        groupReset = findViewById(R.id.groupReset);
        textInfo = findViewById(R.id.textInfo);
        progress = findViewById(R.id.progressForgot);
        accounts = new AccountRepository(this);

        btnSendCode.setOnClickListener(v -> sendCode());
        btnReset.setOnClickListener(v -> resetPassword());
    }

    private void sendCode() {
        String email = Ui.text(inputEmail);
        if (email.isEmpty()) {
            Ui.toast(this, "Enter your email address.");
            return;
        }
        setBusy(true);
        accounts.forgotPassword(email, new Callback<String>() {
            @Override
            public void onSuccess(String message) {
                if (!alive()) {
                    return;
                }
                setBusy(false);
                emailForReset = email;
                groupReset.setVisibility(View.VISIBLE);
                textInfo.setText(message + " Enter the 6-digit code below.");
                Ui.toast(ForgotPasswordActivity.this, message);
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

    private void resetPassword() {
        String otp = Ui.text(inputOtp);
        String password = inputNewPassword.getText().toString();
        if (!otp.matches("\\d{6}")) {
            Ui.toast(this, "The code must be 6 digits.");
            return;
        }
        if (password.length() < 8) {
            Ui.toast(this, "The new password must be at least 8 characters.");
            return;
        }
        setBusy(true);
        accounts.resetPassword(emailForReset, otp, password, new Callback<String>() {
            @Override
            public void onSuccess(String message) {
                if (!alive()) {
                    return;
                }
                setBusy(false);
                Ui.toast(ForgotPasswordActivity.this, message);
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
        btnSendCode.setEnabled(!busy);
        btnReset.setEnabled(!busy);
    }
}
