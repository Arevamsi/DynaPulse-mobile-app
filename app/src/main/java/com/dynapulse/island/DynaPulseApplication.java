package com.dynapulse.island;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;

import com.dynapulse.island.util.ThemeHelper;

/**
 * Application entry point configuring themes and notification channels.
 */
public class DynaPulseApplication extends Application {

    public static final String CHANNEL_ISLAND_SERVICE = "dynapulse_island_service";
    public static final String CHANNEL_ALERTS = "dynapulse_alerts";

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeHelper.applyNightMode(this);
        createNotificationChannels();
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null) {
            return;
        }

        NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_ISLAND_SERVICE,
                getString(R.string.channel_island_service_name),
                NotificationManager.IMPORTANCE_LOW
        );
        serviceChannel.setDescription(getString(R.string.channel_island_service_desc));
        serviceChannel.setShowBadge(false);
        serviceChannel.enableLights(false);
        serviceChannel.enableVibration(false);
        nm.createNotificationChannel(serviceChannel);

        NotificationChannel alertsChannel = new NotificationChannel(
                CHANNEL_ALERTS,
                getString(R.string.channel_alerts_name),
                NotificationManager.IMPORTANCE_DEFAULT
        );
        alertsChannel.setDescription(getString(R.string.channel_alerts_desc));
        nm.createNotificationChannel(alertsChannel);
    }
}
