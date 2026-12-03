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
import com.organdonation.app.model.Doctor;
import com.organdonation.app.model.Donor;
import com.organdonation.app.model.OrganRequest;
import com.organdonation.app.repository.DoctorRepository;
import com.organdonation.app.repository.DonorRepository;
import com.organdonation.app.repository.RequestRepository;
import com.organdonation.app.util.Constants;
import com.organdonation.app.util.Formats;
import com.organdonation.app.util.JsonBuilder;
import com.organdonation.app.util.Ui;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Administrator view of one request. Assigns a doctor, a donor and meeting details, changes the status,
 * and opens the chat with the requester.
 */
public class AdminRequestDetailActivity extends BaseActivity {
    private static final String NONE = "None";

    private long requestId;
    private OrganRequest current;
    private RequestRepository requests;
    private DoctorRepository doctorRepo;
    private DonorRepository donorRepo;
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
        if (!session.isAdmin()) {
            openHomeFor(false);
            return;
        }
        setContentView(R.layout.activity_detail);
        requestId = getIntent().getLongExtra(RequestDetailActivity.EXTRA_REQUEST_ID, 0);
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
        doctorRepo = new DoctorRepository(this);
        donorRepo = new DonorRepository(this);
        load();
    }

    private void load() {
        Ui.setLoading(progress, true);
        requests.adminGet(requestId, new Callback<OrganRequest>() {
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
        textDetail.setText(Formats.requestDetails(current, true));
        showAction(action1, "Assign doctor, donor and meeting", v -> loadChoicesThenAssign());
        showAction(action2, "Change status", v -> chooseStatus());
        showAction(action3, "Message the requester", v -> {
            Intent intent = new Intent(this, ChatActivity.class);
            intent.putExtra(ChatActivity.EXTRA_USER_ID, current.getRequesterId());
            intent.putExtra(ChatActivity.EXTRA_USER_NAME, current.getRequesterName());
            startActivity(intent);
        });
    }

    private void showAction(Button button, String label, View.OnClickListener listener) {
        button.setText(label);
        button.setOnClickListener(listener);
        button.setVisibility(View.VISIBLE);
    }

    /** Fetches the doctor and donor lists, then opens the assignment form with them. */
    private void loadChoicesThenAssign() {
        Ui.setLoading(progress, true);
        doctorRepo.list(null, new Callback<List<Doctor>>() {
            @Override
            public void onSuccess(List<Doctor> doctors) {
                if (!alive()) {
                    return;
                }
                donorRepo.adminListDonors(new Callback<List<Donor>>() {
                    @Override
                    public void onSuccess(List<Donor> donors) {
                        if (!alive()) {
                            return;
                        }
                        Ui.setLoading(progress, false);
                        showAssignDialog(doctors, donors);
                    }

                    @Override
                    public void onError(ApiException error) {
                        if (alive()) {
                            Ui.setLoading(progress, false);
                            handleError(error);
                        }
                    }
                });
            }

            @Override
            public void onError(ApiException error) {
                if (alive()) {
                    Ui.setLoading(progress, false);
                    handleError(error);
                }
            }
        });
    }

    private void showAssignDialog(List<Doctor> doctors, List<Donor> donors) {
        final String[] doctorLabels = new String[doctors.size() + 1];
        final long[] doctorIds = new long[doctors.size() + 1];
        doctorLabels[0] = NONE;
        for (int i = 0; i < doctors.size(); i++) {
            Doctor d = doctors.get(i);
            doctorLabels[i + 1] = "#" + d.getId() + " " + d.getName() + " (" + d.getSpecialization() + ")";
            doctorIds[i + 1] = d.getId();
        }
        final String[] donorLabels = new String[donors.size() + 1];
        final long[] donorIds = new long[donors.size() + 1];
        donorLabels[0] = NONE;
        for (int i = 0; i < donors.size(); i++) {
            Donor d = donors.get(i);
            donorLabels[i + 1] = "#" + d.getId() + " " + d.getName() + " · " + d.getBloodGroup() + " · "
                    + Ui.label(d.getOrgan());
            donorIds[i + 1] = d.getId();
        }

        String currentDoctor = current.getDoctor() == null ? NONE : labelFor(doctorLabels, current.getDoctor().getId());
        String currentDonor = current.getDonorId() == 0 ? NONE : labelFor(donorLabels, current.getDonorId());

        FormDialog.show(this, "Assign to request", "Save",
                Arrays.asList(
                        FormDialog.Field.choice("doctor", "Doctor", doctorLabels, currentDoctor),
                        FormDialog.Field.choice("donor", "Donor", donorLabels, currentDonor),
                        FormDialog.Field.hinted("meetingAt", "Meeting time (optional)",
                                current.getMeetingAt(), "2026-12-10T10:00:00+05:30"),
                        FormDialog.Field.multiline("meetingNote", "Meeting note (optional)", current.getMeetingNote())),
                new FormDialog.Listener() {
                    @Override
                    public String validate(Map<String, String> values) {
                        return null;
                    }

                    @Override
                    public void onSubmit(Map<String, String> values) {
                        long doctorId = idFor(doctorLabels, doctorIds, values.get("doctor"));
                        long donorId = idFor(donorLabels, donorIds, values.get("donor"));
                        // Sending null clears a field; the form always describes the full assignment state.
                        requests.adminAssign(requestId, JsonBuilder.create()
                                .put("doctorId", doctorId == 0 ? null : doctorId)
                                .put("donorId", donorId == 0 ? null : donorId)
                                .put("meetingAt", emptyToNull(values.get("meetingAt")))
                                .put("meetingNote", emptyToNull(values.get("meetingNote")))
                                .build(), new Callback<OrganRequest>() {
                                    @Override
                                    public void onSuccess(OrganRequest value) {
                                        if (alive()) {
                                            Ui.toast(AdminRequestDetailActivity.this, "Assignment saved.");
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

    private void chooseStatus() {
        new AlertDialog.Builder(this)
                .setTitle("Set status")
                .setItems(Constants.REQUEST_STATUSES, (dialog, which) ->
                        requests.adminSetStatus(requestId, Constants.REQUEST_STATUSES[which], new Callback<OrganRequest>() {
                            @Override
                            public void onSuccess(OrganRequest value) {
                                if (alive()) {
                                    Ui.toast(AdminRequestDetailActivity.this, "Status updated.");
                                    load();
                                }
                            }

                            @Override
                            public void onError(ApiException error) {
                                if (alive()) {
                                    handleError(error);
                                }
                            }
                        }))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private static String labelFor(String[] labels, long id) {
        String prefix = "#" + id + " ";
        for (String label : labels) {
            if (label.startsWith(prefix)) {
                return label;
            }
        }
        return NONE;
    }

    private static long idFor(String[] labels, long[] ids, String selected) {
        for (int i = 0; i < labels.length; i++) {
            if (labels[i].equals(selected)) {
                return ids[i];
            }
        }
        return 0;
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}
