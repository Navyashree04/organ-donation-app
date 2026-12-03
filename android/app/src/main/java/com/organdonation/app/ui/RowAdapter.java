package com.organdonation.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Generic two-line list using the platform's simple_list_item_2 layout. */
public final class RowAdapter extends RecyclerView.Adapter<RowAdapter.Holder> {

    /** One row. {@code tag} carries the model object that a click should act on. */
    public static final class Row {
        public final String title;
        public final String subtitle;
        public final Object tag;

        public Row(String title, String subtitle, Object tag) {
            this.title = title;
            this.subtitle = subtitle;
            this.tag = tag;
        }
    }

    public interface OnRowClick {
        void onRowClick(Row row);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView subtitle;

        Holder(View itemView) {
            super(itemView);
            title = itemView.findViewById(android.R.id.text1);
            subtitle = itemView.findViewById(android.R.id.text2);
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private final OnRowClick listener;

    public RowAdapter(OnRowClick listener) {
        this.listener = listener;
    }

    public void setRows(List<Row> newRows) {
        rows.clear();
        rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(android.R.layout.simple_list_item_2, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        final Row row = rows.get(position);
        holder.title.setText(row.title);
        holder.subtitle.setText(row.subtitle == null ? "" : row.subtitle);
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onRowClick(row);
            }
        });
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }
}
