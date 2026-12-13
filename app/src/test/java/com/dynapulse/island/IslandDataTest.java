package com.dynapulse.island;

import com.dynapulse.island.notification.IslandNotificationData;
import com.dynapulse.island.notification.IslandNotificationData.Category;
import com.dynapulse.island.notification.IslandNotificationData.NavDirection;
import com.dynapulse.island.ui.island.IslandData;
import com.dynapulse.island.ui.island.IslandState.IslandMode;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class IslandDataTest {

    private IslandNotificationData makeSample(String key, Category cat) {
        return new IslandNotificationData(
                key, "com.example", "Example", "Title " + key, "Body",
                null, null, null, false, 1000L, cat,
                false, 1000L, null, null, null, null,
                "", "", NavDirection.STRAIGHT, 0, 0, false, ""
        );
    }

    @Test
    public void transientVolumeOverridesMusicAndCharging() {
        IslandData data = new IslandData();
        data.isCharging = true;
        data.hasActiveMedia = true;
        data.isMediaPlaying = true;
        data.transientVolumeActive = true;

        IslandMode mode = data.resolveActiveMode(
                true, true, true, true, true, true, true, true, true, true, true);
        assertEquals(IslandMode.VOLUME, mode);
    }

    @Test
    public void activeCallAndPlayingMusicTakePriorityOverCharging() {
        IslandData data = new IslandData();
        data.isCharging = true;
        data.hasActiveMedia = true;
        data.isMediaPlaying = true;

        assertEquals(
                IslandMode.MUSIC,
                data.resolveActiveMode(true, true, true, true, true, true, true, true, true, true, true)
        );

        data.activeCall = makeSample("call1", Category.CALL);
        assertEquals(
                IslandMode.CALL,
                data.resolveActiveMode(true, true, true, true, true, true, true, true, true, true, true)
        );
    }

    @Test
    public void disabledMusicFallsBackToChargingOrIdle() {
        IslandData data = new IslandData();
        data.isCharging = true;
        data.hasActiveMedia = true;
        data.isMediaPlaying = true;

        assertEquals(
                IslandMode.CHARGING,
                data.resolveActiveMode(true, true, true, true, true, false, true, true, true, true, true)
        );

        data.isCharging = false;
        assertEquals(
                IslandMode.IDLE,
                data.resolveActiveMode(true, true, true, true, true, false, true, true, true, true, true)
        );
    }

    @Test
    public void simultaneousActivitiesAndNotificationQueueCycleProperly() {
        IslandData data = new IslandData();
        data.isCharging = true;
        data.hasActiveMedia = true;
        data.isMediaPlaying = true;
        data.pushNotification(makeSample("n1", Category.GENERAL));
        data.pushNotification(makeSample("n2", Category.GENERAL));

        assertEquals("n2", data.getCurrentNotification().key);
        data.cycleNotification(1);
        assertEquals("n1", data.getCurrentNotification().key);

        List<IslandMode> modes = data.getActiveActivities(
                true, true, true, true, true, true, true, true, true, true, true);
        assertTrue(modes.contains(IslandMode.MUSIC));
        assertTrue(modes.contains(IslandMode.CHARGING));
        assertTrue(modes.contains(IslandMode.NOTIFICATION));
        assertTrue(modes.contains(IslandMode.SHORTCUTS));
    }
}
