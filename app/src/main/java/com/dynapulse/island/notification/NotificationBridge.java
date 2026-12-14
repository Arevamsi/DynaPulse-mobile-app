package com.dynapulse.island.notification;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import com.dynapulse.island.notification.IslandNotificationData.Category;
import com.dynapulse.island.notification.IslandNotificationData.NavDirection;
import com.dynapulse.island.service.DynaNotificationListenerService;

import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bridges NotificationListenerService events into structured in-memory models
 * for Notifications, Call Activities, Navigation Live Activities, and Ongoing Progress.
 */
public final class NotificationBridge {

    public interface Listener {
        void onNotificationPosted(IslandNotificationData data);
        void onNotificationRemoved(String key);
        void onNotificationListenerConnectedChanged(boolean connected);
    }

    private static final Pattern NAV_DISTANCE_PATTERN =
            Pattern.compile("(\\d+(?:[.,]\\d+)?\\s*(?:m|km|ft|mi|yd))", Pattern.CASE_INSENSITIVE);
    private static final Pattern NAV_ETA_PATTERN =
            Pattern.compile("(\\d+\\s*(?:min|hr|h|mins|hours))", Pattern.CASE_INSENSITIVE);

    private static volatile NotificationBridge instance;

    private WeakReference<DynaNotificationListenerService> serviceRef = new WeakReference<>(null);
    private WeakReference<Listener> listenerRef = new WeakReference<>(null);
    private boolean listenerConnected = false;

    private NotificationBridge() {}

    public static NotificationBridge getInstance() {
        if (instance == null) {
            synchronized (NotificationBridge.class) {
                if (instance == null) {
                    instance = new NotificationBridge();
                }
            }
        }
        return instance;
    }

    public void attachService(DynaNotificationListenerService service, boolean connected) {
        this.serviceRef = new WeakReference<>(service);
        this.listenerConnected = connected;
        Listener l = listenerRef.get();
        if (l != null) {
            l.onNotificationListenerConnectedChanged(connected);
        }
    }

    public void detachService() {
        this.serviceRef = new WeakReference<>(null);
        this.listenerConnected = false;
        Listener l = listenerRef.get();
        if (l != null) {
            l.onNotificationListenerConnectedChanged(false);
        }
    }

    public void setListener(Listener listener) {
        this.listenerRef = new WeakReference<>(listener);
    }

    public boolean isListenerConnected() {
        return listenerConnected;
    }

    public void handleNotificationPosted(Context context, StatusBarNotification sbn) {
        if (sbn == null || sbn.getNotification() == null) {
            return;
        }
        String pkg = sbn.getPackageName();
        if (TextUtils.isEmpty(pkg) || pkg.equals(context.getPackageName())) {
            return;
        }

        Notification n = sbn.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) {
            return;
        }

        Bundle extras = n.extras;
        if (extras != null && extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) {
            return;
        }

        String title = extractCharSequence(extras, Notification.EXTRA_TITLE);
        String text = extractCharSequence(extras, Notification.EXTRA_TEXT);
        if (TextUtils.isEmpty(text)) {
            text = extractCharSequence(extras, Notification.EXTRA_BIG_TEXT);
        }
        String subText = extractCharSequence(extras, Notification.EXTRA_SUB_TEXT);

        Category category = classifyNotification(n, pkg, title, text);
        boolean isOngoing = (n.flags & Notification.FLAG_ONGOING_EVENT) != 0;

        // Ignore generic ongoing clutter unless it is a Call, Navigation, or Progress/Live activity
        int progress = extras != null ? extras.getInt(Notification.EXTRA_PROGRESS, 0) : 0;
        int progressMax = extras != null ? extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) : 0;
        boolean indeterminate = extras != null && extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false);

        if (isOngoing && category == Category.GENERAL) {
            if (progressMax > 0 || indeterminate || isRecognizedLiveActivity(pkg, title, text)) {
                category = Category.LIVE_ACTIVITY;
            } else {
                return;
            }
        }

        if (TextUtils.isEmpty(title) && TextUtils.isEmpty(text)) {
            return;
        }

        boolean deviceLocked = isDeviceLocked(context);
        boolean isSensitive = n.visibility == Notification.VISIBILITY_SECRET
                || (deviceLocked && n.visibility == Notification.VISIBILITY_PRIVATE);

        String appName = resolveAppName(context, pkg);
        Bitmap appIcon = resolveAppIconBitmap(context, pkg);
        Bitmap largeIcon = resolveLargeIconBitmap(context, n);
        PendingIntent contentIntent = n.contentIntent;

        // Extract Call actions (Answer / Decline / Hang up) OR Notification inline Reply / Mark as read
        String primaryLabel = null;
        PendingIntent primaryIntent = null;
        String secondaryLabel = null;
        PendingIntent secondaryIntent = null;
        RemoteInput replyRemoteInput = null;
        PendingIntent replyIntent = null;
        String replyLabel = null;
        PendingIntent markReadIntent = null;
        String markReadLabel = null;
        boolean hasAnswerAction = false;
        if (n.actions != null) {
            for (Notification.Action act : n.actions) {
                if (act == null || act.actionIntent == null) continue;
                String actTitle = act.title != null ? act.title.toString().trim() : "";
                String lower = actTitle.toLowerCase(Locale.US);
                if (category == Category.CALL) {
                    if (lower.contains("answer") || lower.contains("accept") || lower.contains("join")) {
                        hasAnswerAction = true;
                        primaryLabel = actTitle;
                        primaryIntent = act.actionIntent;
                    } else if (lower.contains("decline") || lower.contains("hang") || lower.contains("end") || lower.contains("reject")) {
                        secondaryLabel = actTitle;
                        secondaryIntent = act.actionIntent;
                    } else if (primaryIntent == null) {
                        primaryLabel = actTitle;
                        primaryIntent = act.actionIntent;
                    } else if (secondaryIntent == null) {
                        secondaryLabel = actTitle;
                        secondaryIntent = act.actionIntent;
                    }
                } else {
                    RemoteInput[] inputs = act.getRemoteInputs();
                    if (inputs != null && inputs.length > 0 && replyRemoteInput == null) {
                        replyRemoteInput = inputs[0];
                        replyIntent = act.actionIntent;
                        replyLabel = !TextUtils.isEmpty(actTitle) ? actTitle : "Reply";
                    } else if ((lower.contains("read") || lower.contains("seen") || lower.contains("mark"))
                            && markReadIntent == null) {
                        markReadIntent = act.actionIntent;
                        markReadLabel = !TextUtils.isEmpty(actTitle) ? actTitle : "Mark as read";
                    }
                }
            }
        }

        int callType = extras != null ? extras.getInt("android.callType", -1) : -1;
        boolean usesChronometer = extras != null && extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false);
        boolean isIncomingCall = category == Category.CALL && (
                callType == 1
                        || hasAnswerAction
                        || (!usesChronometer && text != null && text.toLowerCase(Locale.US).contains("incoming"))
        );
        long callWhen = n.when > 0 ? n.when : sbn.getPostTime();

        // Parse Navigation details from notification text without fabricating values
        String navDistance = "";
        String navEta = "";
        NavDirection navDirection = NavDirection.STRAIGHT;
        if (category == Category.NAVIGATION) {
            navDistance = extractDistance(title + " " + text);
            navEta = extractEta(text + " " + subText);
            navDirection = parseNavDirection(title + " " + text);
        }

        String liveBadge = "";
        if (category == Category.LIVE_ACTIVITY) {
            liveBadge = inferLiveBadge(pkg, title, text, progressMax > 0);
        }

        IslandNotificationData data = new IslandNotificationData(
                sbn.getKey(),
                pkg,
                appName,
                TextUtils.isEmpty(title) ? appName : title,
                TextUtils.isEmpty(text) ? "" : text,
                appIcon,
                largeIcon,
                contentIntent,
                isSensitive,
                sbn.getPostTime(),
                category,
                isIncomingCall,
                callWhen,
                primaryLabel,
                primaryIntent,
                secondaryLabel,
                secondaryIntent,
                replyRemoteInput,
                replyIntent,
                replyLabel,
                markReadIntent,
                markReadLabel,
                navDistance,
                navEta,
                navDirection,
                progress,
                progressMax,
                indeterminate,
                liveBadge
        );

        Listener listener = listenerRef.get();
        if (listener != null) {
            listener.onNotificationPosted(data);
        }
    }

    public void handleNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null) return;
        Listener listener = listenerRef.get();
        if (listener != null) {
            listener.onNotificationRemoved(sbn.getKey());
        }
    }

    public void dismissNotification(String key) {
        if (TextUtils.isEmpty(key)) return;
        DynaNotificationListenerService service = serviceRef.get();
        if (service != null) {
            try {
                service.cancelNotification(key);
            } catch (Throwable ignored) {
            }
        }
    }

    public boolean sendInlineReply(Context context, IslandNotificationData data, String replyText) {
        if (context == null || data == null || data.replyRemoteInput == null || data.replyIntent == null
                || TextUtils.isEmpty(replyText)) {
            return false;
        }
        try {
            Intent fillIn = new Intent();
            Bundle results = new Bundle();
            results.putCharSequence(data.replyRemoteInput.getResultKey(), replyText);
            RemoteInput.addResultsToIntent(new RemoteInput[]{data.replyRemoteInput}, fillIn, results);
            data.replyIntent.send(context, 0, fillIn);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean triggerMarkRead(IslandNotificationData data) {
        if (data == null || data.markReadIntent == null) {
            return false;
        }
        try {
            data.markReadIntent.send();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static Category classifyNotification(Notification n, String pkg, String title, String text) {
        String cat = n.category;
        if (Notification.CATEGORY_CALL.equals(cat)) {
            return Category.CALL;
        }
        if (Notification.CATEGORY_NAVIGATION.equals(cat)) {
            return Category.NAVIGATION;
        }
        String lowerPkg = pkg != null ? pkg.toLowerCase(Locale.US) : "";
        if (lowerPkg.contains("maps") || lowerPkg.contains("waze")) {
            String combined = (title + " " + text).toLowerCase(Locale.US);
            if (combined.contains("turn ") || combined.contains("min") || combined.contains("head ") || combined.contains("exit")) {
                return Category.NAVIGATION;
            }
        }
        return Category.GENERAL;
    }

    private static boolean isRecognizedLiveActivity(String pkg, String title, String text) {
        String combined = (pkg + " " + title + " " + text).toLowerCase(Locale.US);
        return combined.contains("recording")
                || combined.contains("delivery")
                || combined.contains("arriving")
                || combined.contains("score")
                || combined.contains("vs ")
                || combined.contains("download")
                || combined.contains("transfer")
                || combined.contains("sharing");
    }

    private static String inferLiveBadge(String pkg, String title, String text, boolean hasProgress) {
        String combined = (pkg + " " + title + " " + text).toLowerCase(Locale.US);
        if (combined.contains("record")) return "Recording";
        if (combined.contains("transfer") || combined.contains("share") || combined.contains("bluetooth")) return "Transfer";
        if (combined.contains("download")) return "Download";
        if (combined.contains("delivery") || combined.contains("order") || combined.contains("arriving")) return "Delivery";
        if (combined.contains("score") || combined.contains("vs ")) return "Live Score";
        return hasProgress ? "Progress" : "Live";
    }

    public static String extractDistance(String source) {
        if (source == null || source.trim().isEmpty()) return "";
        Matcher m = NAV_DISTANCE_PATTERN.matcher(source);
        return m.find() ? m.group(1).trim() : "";
    }

    public static String extractEta(String source) {
        if (source == null || source.trim().isEmpty()) return "";
        Matcher m = NAV_ETA_PATTERN.matcher(source);
        return m.find() ? m.group(1).trim() : "";
    }

    public static NavDirection parseNavDirection(String source) {
        if (source == null || source.trim().isEmpty()) return NavDirection.STRAIGHT;
        String lower = source.toLowerCase(Locale.US);
        if (lower.contains("u-turn") || lower.contains("u turn")) return NavDirection.UTURN;
        if (lower.contains("left")) return NavDirection.LEFT;
        if (lower.contains("right")) return NavDirection.RIGHT;
        return NavDirection.STRAIGHT;
    }

    private static String extractCharSequence(Bundle extras, String key) {
        if (extras == null) return "";
        CharSequence cs = extras.getCharSequence(key);
        return cs != null ? cs.toString().trim() : "";
    }

    private static boolean isDeviceLocked(Context context) {
        KeyguardManager km = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
        return km != null && km.isKeyguardLocked();
    }

    private static String resolveAppName(Context context, String pkg) {
        try {
            PackageManager pm = context.getPackageManager();
            ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
            CharSequence label = pm.getApplicationLabel(info);
            return label != null ? label.toString() : pkg;
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private static Bitmap resolveAppIconBitmap(Context context, String pkg) {
        try {
            PackageManager pm = context.getPackageManager();
            Drawable drawable = pm.getApplicationIcon(pkg);
            return drawableToScaledBitmap(drawable, 72);
        } catch (Throwable e) {
            return null;
        }
    }

    private static Bitmap resolveLargeIconBitmap(Context context, Notification n) {
        try {
            Icon icon = n.getLargeIcon();
            if (icon != null) {
                Drawable d = icon.loadDrawable(context);
                return drawableToScaledBitmap(d, 96);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static Bitmap drawableToScaledBitmap(Drawable drawable, int maxSizePx) {
        if (drawable == null) {
            return null;
        }
        if (drawable instanceof BitmapDrawable) {
            Bitmap bmp = ((BitmapDrawable) drawable).getBitmap();
            if (bmp != null && !bmp.isRecycled()) {
                return Bitmap.createScaledBitmap(bmp, maxSizePx, maxSizePx, true);
            }
        }
        Bitmap bitmap = Bitmap.createBitmap(maxSizePx, maxSizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
        drawable.draw(canvas);
        return bitmap;
    }
}
