package com.dynapulse.island.service;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

/**
 * AccessibilityService providing a TYPE_ACCESSIBILITY_OVERLAY window context so the
 * Dynamic Island renders and receives touch events across the entire pill area—including
 * directly over the front camera cutout and status bar region—without reading screen content.
 */
public class DynaAccessibilityOverlayService extends AccessibilityService {

    private static volatile DynaAccessibilityOverlayService activeInstance;

    public static DynaAccessibilityOverlayService getActiveInstance() {
        return activeInstance;
    }

    public static boolean isConnected() {
        return activeInstance != null;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        activeInstance = this;
        DynamicIslandService.notifyAccessibilityOverlayStateChanged();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Deliberately unused: canRetrieveWindowContent is false; only overlay layering is used.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        if (activeInstance == this) {
            activeInstance = null;
            DynamicIslandService.notifyAccessibilityOverlayStateChanged();
        }
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        if (activeInstance == this) {
            activeInstance = null;
            DynamicIslandService.notifyAccessibilityOverlayStateChanged();
        }
        super.onDestroy();
    }
}
