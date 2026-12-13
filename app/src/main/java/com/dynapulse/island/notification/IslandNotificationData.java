package com.dynapulse.island.notification;

import android.app.PendingIntent;
import android.graphics.Bitmap;

/**
 * Immutable in-memory snapshot of a notification, call activity, navigation prompt,
 * or ongoing live activity. Never persisted or transmitted off-device.
 */
public class IslandNotificationData {

    public enum Category {
        GENERAL,
        CALL,
        NAVIGATION,
        LIVE_ACTIVITY
    }

    public enum NavDirection {
        STRAIGHT,
        LEFT,
        RIGHT,
        UTURN
    }

    public final String key;
    public final String packageName;
    public final String appName;
    public final String title;
    public final String text;
    public final Bitmap appIcon;
    public final Bitmap largeIcon;
    public final PendingIntent contentIntent;
    public final boolean isSensitive;
    public final long postedTimeMs;
    public final Category category;

    // Call fields (extracted from permitted Notification.CATEGORY_CALL / CallStyle)
    public final boolean isIncomingCall;
    public final long callStartWhenMs;
    public final String primaryActionLabel;
    public final PendingIntent primaryActionIntent;
    public final String secondaryActionLabel;
    public final PendingIntent secondaryActionIntent;

    // Navigation fields (extracted from real ongoing navigation notifications)
    public final String navDistance;
    public final String navEta;
    public final NavDirection navDirection;

    // Live activity / progress fields
    public final int progress;
    public final int progressMax;
    public final boolean progressIndeterminate;
    public final String liveBadge;

    public IslandNotificationData(
            String key,
            String packageName,
            String appName,
            String title,
            String text,
            Bitmap appIcon,
            Bitmap largeIcon,
            PendingIntent contentIntent,
            boolean isSensitive,
            long postedTimeMs,
            Category category,
            boolean isIncomingCall,
            long callStartWhenMs,
            String primaryActionLabel,
            PendingIntent primaryActionIntent,
            String secondaryActionLabel,
            PendingIntent secondaryActionIntent,
            String navDistance,
            String navEta,
            NavDirection navDirection,
            int progress,
            int progressMax,
            boolean progressIndeterminate,
            String liveBadge
    ) {
        this.key = key;
        this.packageName = packageName;
        this.appName = appName;
        this.title = title;
        this.text = text;
        this.appIcon = appIcon;
        this.largeIcon = largeIcon;
        this.contentIntent = contentIntent;
        this.isSensitive = isSensitive;
        this.postedTimeMs = postedTimeMs;
        this.category = category;
        this.isIncomingCall = isIncomingCall;
        this.callStartWhenMs = callStartWhenMs;
        this.primaryActionLabel = primaryActionLabel;
        this.primaryActionIntent = primaryActionIntent;
        this.secondaryActionLabel = secondaryActionLabel;
        this.secondaryActionIntent = secondaryActionIntent;
        this.navDistance = navDistance;
        this.navEta = navEta;
        this.navDirection = navDirection;
        this.progress = progress;
        this.progressMax = progressMax;
        this.progressIndeterminate = progressIndeterminate;
        this.liveBadge = liveBadge;
    }
}
