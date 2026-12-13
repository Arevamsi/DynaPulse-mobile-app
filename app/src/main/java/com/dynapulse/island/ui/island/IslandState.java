package com.dynapulse.island.ui.island;

/**
 * State enums for all Dynamic Island activities and expansion levels.
 */
public final class IslandState {

    private IslandState() {}

    public enum IslandMode {
        IDLE,
        CALL,
        MUSIC,
        NAVIGATION,
        TIMER,
        STOPWATCH,
        TIMER_DONE,
        CHARGING,
        CHARGING_COMPLETE,
        LOW_BATTERY,
        VOLUME,
        CONNECTIVITY,
        SYSTEM_ALERT,
        LIVE_ACTIVITY,
        NOTIFICATION,
        SHORTCUTS
    }

    public enum ExpandLevel {
        COMPACT,
        EXPANDED
    }
}
