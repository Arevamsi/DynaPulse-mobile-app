package com.dynapulse.island;

import com.dynapulse.island.timer.TimerStopwatchManager;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TimerStopwatchManagerTest {

    @Test
    public void formatDurationFormatsMinutesAndHoursCleanly() {
        assertEquals("0:00", TimerStopwatchManager.formatDuration(0L));
        assertEquals("1:05", TimerStopwatchManager.formatDuration(65_000L));
        assertEquals("1:02:03", TimerStopwatchManager.formatDuration(3_723_000L));
    }
}
