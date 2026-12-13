package com.dynapulse.island.prefs;

/**
 * Available touch & swipe actions assignable to any Dynamic Island gesture.
 * All actions are unlocked without paywalls.
 */
public enum GestureAction {
    NONE("Nothing"),
    TOGGLE_EXPAND("Expand / Collapse"),
    NEXT_ACTIVITY("Next activity"),
    PREV_ACTIVITY("Previous activity"),
    PLAY_PAUSE("Play / Pause music"),
    NEXT_TRACK("Next track"),
    PREV_TRACK("Previous track"),
    TOGGLE_FLASHLIGHT("Toggle flashlight"),
    CYCLE_RINGER("Cycle sound / vibrate / silent"),
    OPEN_SHORTCUTS("Open favorite apps"),
    OPEN_APP("Open DynaPulse");

    public final String label;

    GestureAction(String label) {
        this.label = label;
    }

    public static GestureAction fromKey(String name, GestureAction fallback) {
        if (name == null) return fallback;
        try {
            return GestureAction.valueOf(name);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
