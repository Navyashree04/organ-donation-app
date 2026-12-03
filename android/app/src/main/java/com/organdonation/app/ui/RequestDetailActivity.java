package com.organdonation.app.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;
import com.organdonation.app.model.OrganRequest;
import com.organdonation.app.repository.RequestRepository;
import com.organdonation.app.util.Constants;
import com.organdonation.app.util.Formats;
import com.organdonation.app.util.JsonBuilder;
import com.organdonation.app.util.Ui;

import java.util.Arrays;
import java.util.Map;

/** One request: its details, the assigned doctor and donor, and actions allowed in its current state. */
public class RequestDetailActivity extends BaseActivity {
    public static final String EXTRA_REQUEST_ID = "requestId";

    private long requestId;
    private OrganRequest current;
    private RequestRepository requests;
    private TextView textDetail;
    private ProgressBar progress;
    private Button action1;
    private Button action2;
    private Button action3;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!requireSession()) {
            return;
        }
        setContentView(R.layout.activity_detail);
        requestId = getIntent().getLongExtra(EXTRA_REQUEST_ID, 0);
        if (requestId <= 0) {
            Ui.toast(this, "Request not found.");
            finish();
            return;
        }
        setTitle("Request #" + requestId);
        textDetail = findViewById(R.id.textDetail);
        progress = findViewById(R.id.progressDetail);
        action1 = findViewById(R.id.btnAction1);
        action2 = findViewById(R.id.btnAction2);
        action3 = findViewById(R.id.btnAction3);
        requests = new RequestRepository(this);
        load();
    }

    private void load() {
        Ui.setLoading(progress, true);
        requests.getOwn(requestId, new Callback<OrganRequest>() {
            @Override
            public void onSuccess(OrganRequest value) {
                if (!alive()) {
                    return;
                }
                Ui.setLoading(progress, false);
                current = value;
                render();
            }

            @Override
            public void onError(ApiException error) {
                if (!alive()) {
                    return;
                }
                Ui.setLoading(progress, false);
                handleError(error);
            }
        });
    }

    private void render() {
        textDetail.setText(Formats.requestDetails(current, false));
        hideActions();
        showAction(action1, "Message the administrator", v -> {
            Intent intent = new Intent(this, ChatActivity.class);
            startActivity(intent);
        });
        if (current.isPending()) {
            showAction(action2, "Edit details", v -> showEditDialog());
        }
        if (current.isCancellable()) {
            showAction(action3, "Cancel request", v -> confirmCancel());
        }
    }

    private void hideActions() {
        action1.setVisibility(View.GONE);
        action2.setVisibility(View.GONE);
        action3.setVisibility(View.GONE);
    }

    private void showAction(Button button, String label, View.OnClickListener listener) {
        button.setText(label);
        button.setOnClickListener(listener);
        button.setVisibility(View.VISIBLE);
    }

    private void showEditDialog() {
        FormDialog.show(this, "Edit request", "Save",
                Arrays.asList(
                        FormDialog.Field.choice("organ", "Organ", Constants.ORGANS, current.getOrgan()),
                        FormDialog.Field.choice("bloodGroup", "Blood group", Constants.BLOOD_GROUPS, current.getBloodGroup()),
                        FormDialog.Field.text("hospital", "Hospital", current.getHospital()),
                        FormDialog.Field.multiline("notes", "Notes", current.getNotes())),
                new FormDialog.Listener() {
                    @Override
                    public String validate(Map<String, String> values) {
                        return null;
                    }

                    @Override
                    public void onSubmit(Map<String, String> values) {
                        requests.updateOwn(requestId, JsonBuilder.create()
                                .put("organ", values.get("organ"))
                                .put("bloodGroup", values.get("bloodGroup"))
                                .put("hospital", emptyToNull(values.get("hospital")))
                                .put("notes", emptyToNull(values.get("notes")))
                                .build(), new Callback<OrganRequest>() {
                                    @Override
                                    public void onSuccess(OrganRequest value) {
                                        if (alive()) {
                                            Ui.toast(RequestDetailActivity.this, "Request updated.");
                                            load();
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

    private void confirmCancel() {
        new AlertDialog.Builder(this)
                .setTitle("Cancel this request?")
                .setMessage("A cancelled request cannot be reopened.")
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton("Cancel request", (dialog, which) -> cancelRequest())
                .show();
    }

    private void cancelRequest() {
        requests.cancel(requestId, new Callback<OrganRequest>() {
            @Override
            public void onSuccess(OrganRequest value) {
                if (alive()) {
                    Ui.toast(RequestDetailActivity.this, "Request cancelled.");
                    load();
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

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}
