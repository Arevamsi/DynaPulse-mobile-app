package com.dynapulse.island.ui.activities;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dynapulse.island.R;
import com.dynapulse.island.prefs.DynaPrefs;
import com.dynapulse.island.shortcut.AppShortcutManager;
import com.dynapulse.island.shortcut.AppShortcutManager.AppEntry;
import com.dynapulse.island.util.ThemeHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Allows the user to select, remove, and reorder favorite application shortcuts
 * displayed inside the expanded Dynamic Island.
 */
public class AppShortcutsActivity extends AppCompatActivity {

    private DynaPrefs prefs;
    private final List<AppEntry> entries = new ArrayList<>();
    private PickerAdapter adapter;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = new DynaPrefs(this);
        ThemeHelper.applyActivityTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_shortcuts);

        MaterialToolbar toolbar = findViewById(R.id.toolbarShortcuts);
        toolbar.setNavigationOnClickListener(v -> finish());

        RecyclerView recycler = findViewById(R.id.recyclerAllApps);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PickerAdapter();
        recycler.setAdapter(adapter);

        new Thread(() -> {
            List<AppEntry> loaded = AppShortcutManager.getInstance().loadAllLaunchableApps(this, prefs);
            mainHandler.post(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    entries.clear();
                    entries.addAll(loaded);
                    adapter.notifyDataSetChanged();
                }
            });
        }).start();
    }

    private void persistSelections() {
        List<String> selected = new ArrayList<>();
        for (AppEntry e : entries) {
            if (e.selected) {
                selected.add(e.packageName);
            }
        }
        prefs.setFavoriteAppPackages(selected);
    }

    private final class PickerAdapter extends RecyclerView.Adapter<PickerAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_app_picker, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            AppEntry item = entries.get(position);
            holder.name.setText(item.label);
            holder.pkg.setText(item.packageName);
            if (item.icon != null && !item.icon.isRecycled()) {
                holder.icon.setImageBitmap(item.icon);
            } else {
                holder.icon.setImageResource(R.drawable.ic_apps);
            }

            holder.toggle.setOnCheckedChangeListener(null);
            holder.toggle.setChecked(item.selected);
            holder.toggle.setOnCheckedChangeListener((buttonView, isChecked) -> {
                item.selected = isChecked;
                persistSelections();
                notifyItemChanged(holder.getAdapterPosition());
            });

            holder.btnUp.setVisibility(item.selected ? View.VISIBLE : View.INVISIBLE);
            holder.btnDown.setVisibility(item.selected ? View.VISIBLE : View.INVISIBLE);

            holder.btnUp.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (pos > 0 && entries.get(pos - 1).selected) {
                    Collections.swap(entries, pos, pos - 1);
                    notifyItemMoved(pos, pos - 1);
                    persistSelections();
                }
            });

            holder.btnDown.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (pos >= 0 && pos < entries.size() - 1 && entries.get(pos + 1).selected) {
                    Collections.swap(entries, pos, pos + 1);
                    notifyItemMoved(pos, pos + 1);
                    persistSelections();
                }
            });
        }

        @Override
        public int getItemCount() {
            return entries.size();
        }

        final class Holder extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView name;
            final TextView pkg;
            final TextView btnUp;
            final TextView btnDown;
            final MaterialSwitch toggle;

            Holder(@NonNull View itemView) {
                super(itemView);
                icon = itemView.findViewById(R.id.pickerAppIcon);
                name = itemView.findViewById(R.id.pickerAppName);
                pkg = itemView.findViewById(R.id.pickerAppPackage);
                btnUp = itemView.findViewById(R.id.btnMoveUp);
                btnDown = itemView.findViewById(R.id.btnMoveDown);
                toggle = itemView.findViewById(R.id.switchAppSelected);
            }
        }
    }
}
