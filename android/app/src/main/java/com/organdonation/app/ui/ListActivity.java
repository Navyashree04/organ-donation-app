package com.organdonation.app.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.organdonation.app.R;
import com.organdonation.app.api.ApiException;
import com.organdonation.app.util.Ui;

import java.util.List;

/**
 * Base for screens that show a list. It supplies the loading indicator, the empty state, up to two action
 * buttons, and refreshes whenever the screen comes back to the foreground.
 */
public abstract class ListActivity extends BaseActivity {
    protected RowAdapter adapter;
    protected Button action1;
    protected Button action2;
    private ProgressBar progress;
    private TextView empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!requireSession()) {
            return;
        }
        setContentView(R.layout.activity_list);
        progress = findViewById(R.id.progressList);
        empty = findViewById(R.id.textEmpty);
        action1 = findViewById(R.id.btnAction);
        action2 = findViewById(R.id.btnAction2);
        RecyclerView list = findViewById(R.id.recyclerList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RowAdapter(this::onRowClicked);
        list.setAdapter(adapter);
        onListReady();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null && session.isLoggedIn()) {
            refresh();
        }
    }

    /** Called once the views exist. Set titles and action buttons here. */
    protected void onListReady() {
    }

    /** Loads the data and calls showRows or failLoading. */
    protected abstract void refresh();

    protected abstract void onRowClicked(RowAdapter.Row row);

    protected void showAction(Button button, String label, View.OnClickListener listener) {
        button.setText(label);
        button.setOnClickListener(listener);
        button.setVisibility(View.VISIBLE);
    }

    protected void startLoading() {
        Ui.setLoading(progress, true);
    }

    protected void showRows(List<RowAdapter.Row> rows) {
        Ui.setLoading(progress, false);
        adapter.setRows(rows);
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    protected void failLoading(ApiException error) {
        Ui.setLoading(progress, false);
        handleError(error);
    }
}
