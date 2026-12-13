package com.dynapulse.island.service;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import com.dynapulse.island.notification.NotificationBridge;

/**
 * Listens for device notifications & authorizes MediaSessionManager access.
 * Processes notification data strictly in-memory without persistence or transmission.
 */
public class DynaNotificationListenerService extends NotificationListenerService {

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        NotificationBridge.getInstance().attachService(this, true);
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        NotificationBridge.getInstance().detachService();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        NotificationBridge.getInstance().handleNotificationPosted(getApplicationContext(), sbn);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        NotificationBridge.getInstance().handleNotificationRemoved(sbn);
    }

    @Override
    public void onDestroy() {
        NotificationBridge.getInstance().detachService();
        super.onDestroy();
    }
}
