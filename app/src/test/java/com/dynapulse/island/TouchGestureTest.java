package com.dynapulse.island;

import com.dynapulse.island.ui.island.DynamicIslandView;
import com.dynapulse.island.ui.island.DynamicIslandView.TouchGestureResult;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TouchGestureTest {

    @Test
    public void crispSingleTapAndForgivingThumbRollClassifyAsTap() {
        assertEquals(
                TouchGestureResult.TAP,
                DynamicIslandView.classifyTouchRelease(2f, 3f, 90L, false, 99f)
        );
        // Slight thumb roll inside the 20dp tap slop still counts as a tap
        assertEquals(
                TouchGestureResult.TAP,
                DynamicIslandView.classifyTouchRelease(18f, 12f, 140L, false, 99f)
        );
    }

    @Test
    public void horizontalAndVerticalSwipesClassifyCorrectly() {
        assertEquals(
                TouchGestureResult.SWIPE_LEFT,
                DynamicIslandView.classifyTouchRelease(-140f, 15f, 180L, true, 99f)
        );
        assertEquals(
                TouchGestureResult.SWIPE_RIGHT,
                DynamicIslandView.classifyTouchRelease(140f, -12f, 180L, true, 99f)
        );
        assertEquals(
                TouchGestureResult.SWIPE_VERTICAL,
                DynamicIslandView.classifyTouchRelease(10f, -130f, 180L, true, 99f)
        );
    }

    @Test
    public void slowMoveOrOverHoldDoesNotTriggerAccidentalTap() {
        assertEquals(
                TouchGestureResult.IGNORED,
                DynamicIslandView.classifyTouchRelease(60f, 20f, 200L, true, 99f)
        );
        assertEquals(
                TouchGestureResult.IGNORED,
                DynamicIslandView.classifyTouchRelease(2f, 2f, 600L, false, 99f)
        );
    }
}
