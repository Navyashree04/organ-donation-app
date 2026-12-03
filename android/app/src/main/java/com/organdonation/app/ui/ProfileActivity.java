package com.organdonation.app.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.User;
import com.organdonation.app.repository.AccountRepository;
import com.organdonation.app.util.Ui;

import java.util.Arrays;
import java.util.Map;

/** View and update the profile, and change the password from a dialog. */
public class ProfileActivity extends BaseActivity {
    private TextView textEmail;
    private EditText inputName;
    private EditText inputPhone;
    private Button btnSave;
    private ProgressBar progress;
    private AccountRepository accounts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!requireSession()) {
            return;
        }
        setContentView(R.layout.activity_profile);
        textEmail = findViewById(R.id.textEmail);
        inputName = findViewById(R.id.inputName);
        inputPhone = findViewById(R.id.inputPhone);
        btnSave = findViewById(R.id.btnSaveProfile);
        progress = findViewById(R.id.progressProfile);
        accounts = new AccountRepository(this);

        showUser(session.getUser());
        btnSave.setOnClickListener(v -> save());
        findViewById(R.id.btnChangePassword).setOnClickListener(v -> openChangePassword());
        loadProfile();
    }

    private void loadProfile() {
        setBusy(true);
        accounts.getProfile(new Callback<User>() {
            @Override
            public void onSuccess(User user) {
                if (!alive()) {
                    return;
                }
                setBusy(false);
                showUser(user);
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

    private void showUser(User user) {
        if (user == null) {
            return;
        }
        textEmail.setText("Email: " + user.getEmail());
        inputName.setText(user.getName());
        inputPhone.setText(user.getPhone() == null ? "" : user.getPhone());
    }

    private void save() {
        String name = Ui.text(inputName);
        if (name.length() < 2) {
            Ui.toast(this, "Name must be at least 2 characters.");
            return;
        }
        setBusy(true);
        accounts.updateProfile(name, Ui.textOrNull(inputPhone), new Callback<User>() {
            @Override
            public void onSuccess(User user) {
                if (!alive()) {
                    return;
                }
                setBusy(false);
                showUser(user);
                Ui.toast(ProfileActivity.this, "Profile saved.");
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

    private void openChangePassword() {
        FormDialog.show(this, "Change password", "Change",
                Arrays.asList(
                        FormDialog.Field.password("current", "Current password"),
                        FormDialog.Field.password("new", "New password (8+ characters, letters and numbers)")),
                new FormDialog.Listener() {
                    @Override
                    public String validate(Map<String, String> values) {
                        if (values.get("current").isEmpty() || values.get("new").length() < 8) {
                            return "Enter your current password and a new one of at least 8 characters.";
                        }
                        return null;
                    }

                    @Override
                    public void onSubmit(Map<String, String> values) {
                        accounts.changePassword(values.get("current"), values.get("new"), new Callback<String>() {
                            @Override
                            public void onSuccess(String message) {
                                if (alive()) {
                                    Ui.toast(ProfileActivity.this, message);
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
                });
    }

    private void setBusy(boolean busy) {
        Ui.setLoading(progress, busy);
        btnSave.setEnabled(!busy);
    }
}
