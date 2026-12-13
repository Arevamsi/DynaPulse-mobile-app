package com.dynapulse.island;

import com.dynapulse.island.notification.IslandNotificationData.NavDirection;
import com.dynapulse.island.notification.NotificationBridge;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class NotificationParserTest {

    @Test
    public void parsesNavigationDistanceEtaAndDirection() {
        String title = "Turn left onto Church St";
        String text = "20 m • 7 min to destination";

        assertEquals("20 m", NotificationBridge.extractDistance(title + " " + text));
        assertEquals("7 min", NotificationBridge.extractEta(text));
        assertEquals(NavDirection.LEFT, NotificationBridge.parseNavDirection(title));
        assertEquals(NavDirection.RIGHT, NotificationBridge.parseNavDirection("Turn right ahead"));
        assertEquals(NavDirection.UTURN, NotificationBridge.parseNavDirection("Make a U-turn"));
    }
}
