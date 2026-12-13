package com.dynapulse.island.ui.island;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dynapulse.island.R;
import com.dynapulse.island.shortcut.AppShortcutManager.AppEntry;

import java.util.ArrayList;
import java.util.List;

/**
 * Horizontal RecyclerView adapter displaying user-selected favorite apps inside the expanded Dynamic Island.
 */
public class IslandShortcutAdapter extends RecyclerView.Adapter<IslandShortcutAdapter.Holder> {

    public interface OnShortcutClickListener {
        void onShortcutClicked(AppEntry entry);
    }

    private final List<AppEntry> items = new ArrayList<>();
    private final OnShortcutClickListener listener;

    public IslandShortcutAdapter(OnShortcutClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<AppEntry> entries) {
        items.clear();
        if (entries != null) {
            items.addAll(entries);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_island_shortcut, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        AppEntry entry = items.get(position);
        holder.label.setText(entry.label);
        if (entry.icon != null && !entry.icon.isRecycled()) {
            holder.icon.setImageBitmap(entry.icon);
        } else {
            holder.icon.setImageResource(R.drawable.ic_apps);
        }
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onShortcutClicked(entry);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView label;

        Holder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.shortcutIcon);
            label = itemView.findViewById(R.id.shortcutLabel);
        }
    }
}
