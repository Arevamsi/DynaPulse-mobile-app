package com.dynapulse.island.shortcut;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;

import com.dynapulse.island.notification.NotificationBridge;
import com.dynapulse.island.prefs.DynaPrefs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Discovers launchable installed applications (via manifest &lt;queries&gt;),
 * persists ordered favorite app shortcuts, and launches selected apps safely.
 */
public final class AppShortcutManager {

    public static final class AppEntry {
        public final String packageName;
        public final String label;
        public final Bitmap icon;
        public boolean selected;

        public AppEntry(String packageName, String label, Bitmap icon, boolean selected) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
            this.selected = selected;
        }
    }

    private static volatile AppShortcutManager instance;
    private final Map<String, AppEntry> cachedEntries = new HashMap<>();

    private AppShortcutManager() {}

    public static AppShortcutManager getInstance() {
        if (instance == null) {
            synchronized (AppShortcutManager.class) {
                if (instance == null) {
                    instance = new AppShortcutManager();
                }
            }
        }
        return instance;
    }

    public List<AppEntry> loadAllLaunchableApps(Context context, DynaPrefs prefs) {
        PackageManager pm = context.getPackageManager();
        Intent launcherIntent = new Intent(Intent.ACTION_MAIN, null);
        launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = pm.queryIntentActivities(launcherIntent, 0);
        List<String> favorites = getOrSeedFavorites(context, prefs, resolved);
        Set<String> favSet = new LinkedHashSet<>(favorites);

        Map<String, AppEntry> byPkg = new HashMap<>();
        String selfPkg = context.getPackageName();

        for (ResolveInfo ri : resolved) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (TextUtils.isEmpty(pkg) || pkg.equals(selfPkg) || byPkg.containsKey(pkg)) {
                continue;
            }
            CharSequence cs = ri.loadLabel(pm);
            String label = cs != null ? cs.toString() : pkg;
            Drawable iconDrawable = null;
            try {
                iconDrawable = ri.loadIcon(pm);
            } catch (Throwable ignored) {
            }
            Bitmap bmp = NotificationBridge.drawableToScaledBitmap(iconDrawable, 96);
            AppEntry entry = new AppEntry(pkg, label, bmp, favSet.contains(pkg));
            byPkg.put(pkg, entry);
            cachedEntries.put(pkg, entry);
        }

        // Order: favorites in persisted order first, then remaining apps alphabetically
        List<AppEntry> ordered = new ArrayList<>();
        for (String favPkg : favorites) {
            AppEntry e = byPkg.remove(favPkg);
            if (e != null) {
                ordered.add(e);
            }
        }
        List<AppEntry> rest = new ArrayList<>(byPkg.values());
        Collections.sort(rest, (a, b) -> a.label.compareToIgnoreCase(b.label));
        ordered.addAll(rest);
        return ordered;
    }

    public List<AppEntry> getFavoriteShortcuts(Context context, DynaPrefs prefs) {
        PackageManager pm = context.getPackageManager();
        List<String> saved = prefs.getFavoriteAppPackages();
        if (saved == null) {
            Intent launcherIntent = new Intent(Intent.ACTION_MAIN, null);
            launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(launcherIntent, 0);
            saved = getOrSeedFavorites(context, prefs, resolved);
        }

        List<AppEntry> result = new ArrayList<>();
        for (String pkg : saved) {
            if (TextUtils.isEmpty(pkg)) continue;
            AppEntry cached = cachedEntries.get(pkg);
            if (cached != null) {
                result.add(cached);
                continue;
            }
            try {
                Intent launch = pm.getLaunchIntentForPackage(pkg);
                if (launch == null) continue;
                CharSequence labelCs = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
                String label = labelCs != null ? labelCs.toString() : pkg;
                Drawable d = pm.getApplicationIcon(pkg);
                Bitmap bmp = NotificationBridge.drawableToScaledBitmap(d, 96);
                AppEntry entry = new AppEntry(pkg, label, bmp, true);
                cachedEntries.put(pkg, entry);
                result.add(entry);
            } catch (Throwable ignored) {
            }
        }
        return result;
    }

    public boolean launchApp(Context context, String packageName) {
        if (TextUtils.isEmpty(packageName)) {
            return false;
        }
        try {
            Intent launchIntent = context.getPackageManager().getLaunchIntentForPackage(packageName);
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(launchIntent);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private List<String> getOrSeedFavorites(
            Context context,
            DynaPrefs prefs,
            List<ResolveInfo> resolved
    ) {
        List<String> existing = prefs.getFavoriteAppPackages();
        if (existing != null) {
            return existing;
        }
        // Seed up to 6 sensible installed apps without hardcoding fake entries
        List<String> defaults = new ArrayList<>();
        String selfPkg = context.getPackageName();
        for (ResolveInfo ri : resolved) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (TextUtils.isEmpty(pkg) || pkg.equals(selfPkg) || defaults.contains(pkg)) {
                continue;
            }
            defaults.add(pkg);
            if (defaults.size() >= 6) {
                break;
            }
        }
        prefs.setFavoriteAppPackages(defaults);
        return defaults;
    }
}
