package com.organdonation.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.organdonation.app.api.ApiException;
import com.organdonation.app.session.SessionStore;
import com.organdonation.app.util.Ui;

/**
 * Shared behaviour: a session guard for screens that need login, and one place that turns API errors into
 * messages. An expired session clears the stored token and returns the user to the login screen.
 */
public abstract class BaseActivity extends AppCompatActivity {
    protected SessionStore session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        session = SessionStore.get(this);
    }

    /** Returns false, and opens login, when no session is stored. Call at the start of onCreate. */
    protected boolean requireSession() {
        if (session.isLoggedIn()) {
            return true;
        }
        openLogin();
        return false;
    }

    protected void openLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    protected void openScreen(Class<?> target) {
        startActivity(new Intent(this, target));
    }

    /** Opens the administrator dashboard or the user home, and closes the current screen. */
    protected void openHomeFor(boolean admin) {
        Intent intent = new Intent(this, admin ? AdminHomeActivity.class : HomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    /** Callbacks can arrive after the screen has closed. Check this before touching views. */
    protected boolean alive() {
        return !isFinishing() && !isDestroyed();
    }

    protected void handleError(ApiException error) {
        if (!alive()) {
            return;
        }
        if (error.isUnauthorized()) {
            session.clear();
            Ui.toast(this, "Your session has ended. Please log in again.");
            openLogin();
            return;
        }
        Ui.toast(this, error.getMessage());
    }
}
