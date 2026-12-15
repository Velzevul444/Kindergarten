package ru.mirea.kindergarten.android.ui;

import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import ru.mirea.kindergarten.android.model.Models;

final class EnrollmentAdapter extends RecyclerView.Adapter<EnrollmentAdapter.Row> {
    interface Listener {
        void open(Models.Enrollment item);
        void selectionChanged(Set<String> selected);
    }

    private final Listener listener;
    private final Set<String> selected;
    private final List<Models.Enrollment> items = new ArrayList<>();

    EnrollmentAdapter(Listener listener, Set<String> selected) {
        this.listener = listener;
        this.selected = selected;
    }

    void submit(List<Models.Enrollment> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
        listener.selectionChanged(new HashSet<>(selected));
    }

    Set<String> selectedIds() {
        return new HashSet<>(selected);
    }

    void clearSelection() {
        selected.clear();
        notifyDataSetChanged();
        listener.selectionChanged(new HashSet<>());
    }

    @NonNull
    @Override
    public Row onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LinearLayout row = Ui.horizontal(parent.getContext());
        row.setPadding(Ui.dp(parent.getContext(), 8), Ui.dp(parent.getContext(), 12),
                Ui.dp(parent.getContext(), 12), Ui.dp(parent.getContext(), 12));
        MaterialCardView card = Ui.card(parent.getContext());
        card.addView(row);
        RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, Ui.dp(parent.getContext(), 4), 0, Ui.dp(parent.getContext(), 4));
        card.setLayoutParams(params);
        return new Row(card, row);
    }

    @Override
    public void onBindViewHolder(@NonNull Row holder, int position) {
        Models.Enrollment item = items.get(position);
        holder.bind(item);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    final class Row extends RecyclerView.ViewHolder {
        private final LinearLayout row;

        Row(MaterialCardView card, LinearLayout row) {
            super(card);
            this.row = row;
        }

        void bind(Models.Enrollment item) {
            row.removeAllViews();
            CheckBox checkBox = new CheckBox(row.getContext());
            checkBox.setChecked(selected.contains(item.id));
            checkBox.setOnCheckedChangeListener((button, checked) -> {
                if (checked) selected.add(item.id);
                else selected.remove(item.id);
                listener.selectionChanged(new HashSet<>(selected));
            });
            row.addView(checkBox);

            LinearLayout details = Ui.vertical(row.getContext());
            android.widget.TextView name = Ui.text(row.getContext(),
                    nullToEmpty(item.childFullName), 17);
            name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            Ui.add(details, name, row.getContext());
            Ui.add(details, Ui.text(row.getContext(),
                    nullToEmpty(item.parentFullName) + " · " + nullToEmpty(item.groupName), 13), row.getContext());
            LinearLayout metadata = Ui.horizontal(row.getContext());
            Ui.addWrap(metadata, Ui.pill(row.getContext(), status(item.status), item.archived), row.getContext());
            Ui.addWrap(metadata, Ui.text(row.getContext(),
                    "Приоритет " + item.priorityScore, 13), row.getContext());
            Ui.add(details, metadata, row.getContext());
            Ui.add(details, Ui.text(row.getContext(),
                    nullToEmpty(item.externalCode), 12), row.getContext());
            row.addView(details, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            itemView.setOnClickListener(view -> listener.open(item));
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    static String status(String value) {
        if (value == null) return "Неизвестно";
        return switch (value) {
            case "NEW" -> "Новая";
            case "REVIEW" -> "На рассмотрении";
            case "APPROVED" -> "Одобрена";
            case "REJECTED" -> "Отклонена";
            case "ENROLLED" -> "Зачислена";
            case "ARCHIVED" -> "В архиве";
            default -> value;
        };
    }
}
