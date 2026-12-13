package com.dynapulse.island;

import com.dynapulse.island.prefs.DynaPrefs;
import com.dynapulse.island.ui.island.CutoutHelper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CutoutHelperTest {

    @Test
    public void centeredPunchHoleWrapComputesSpacerTouchCushionAndSafeWidth() {
        // Simulates Redmi K50i 1080p screen with centered top punch-hole (density = 2.75)
        CutoutHelper.CutoutInfo info = new CutoutHelper.CutoutInfo(
                true,
                true,
                1080,
                102,
                504,
                24,
                576,
                92,
                102
        );

        CutoutHelper.Placement placement = CutoutHelper.computePlacement(
                2.75f,
                info,
                DynaPrefs.DEFAULT_PILL_WIDTH_DP,
                DynaPrefs.DEFAULT_PILL_HEIGHT_DP,
                356,
                24,
                0,
                DynaPrefs.DEFAULT_OFFSET_Y_DP,
                DynaPrefs.ALIGN_CUTOUT_WRAP,
                DynaPrefs.EXPAND_SEPARATE_CARD
        );

        assertEquals(0, placement.xOffsetPx);
        assertTrue("Cutout spacer should reserve width for camera hole", placement.cutoutSpacerWidthPx > 72);
        assertTrue("Y offset should wrap the punch-hole", placement.yOffsetPx < info.statusBarHeightPx);
        assertTrue("Touch cushion should extend past status bar height",
                placement.yOffsetPx + placement.compactHeightPx + placement.touchBottomPadPx > info.statusBarHeightPx);
        int activeRightEdge = (info.screenWidthPx / 2) + placement.compactActiveXOffsetPx + (placement.compactActiveWidthPx / 2);
        int activeLeftEdge = (info.screenWidthPx / 2) + placement.compactActiveXOffsetPx - (placement.compactActiveWidthPx / 2);
        assertTrue("Compact active right edge should stay clear of right status bar icons",
                activeRightEdge <= Math.round(info.screenWidthPx * 0.605f));
        assertTrue("Camera punch-hole must remain enclosed inside active compact pill",
                activeLeftEdge < info.cutoutLeftPx && activeRightEdge > info.cutoutRightPx);
        assertTrue("Expanded separate card Y should sit cleanly below status bar icons",
                placement.expandedYOffsetPx > info.statusBarHeightPx);
    }

    @Test
    public void belowCutoutModePlacesPillBelowStatusBarAndCutout() {
        CutoutHelper.CutoutInfo info = new CutoutHelper.CutoutInfo(
                true,
                true,
                1080,
                102,
                504,
                24,
                576,
                92,
                102
        );

        CutoutHelper.Placement placement = CutoutHelper.computePlacement(
                2.75f,
                info,
                104,
                34,
                24,
                0,
                4,
                DynaPrefs.ALIGN_BELOW_CUTOUT
        );

        assertEquals(0, placement.cutoutSpacerWidthPx);
        assertTrue("Below cutout Y offset should exceed safe inset top", placement.yOffsetPx > info.safeInsetTopPx);
        assertEquals("No extra touch cushion needed below status bar", 0, placement.touchBottomPadPx);
    }

    @Test
    public void smallScreenAndLandscapeClampExpandedDimensionsWithinBounds() {
        CutoutHelper.CutoutInfo compactPhone = new CutoutHelper.CutoutInfo(
                true,
                true,
                720,
                960,
                72,
                336,
                0,
                384,
                72,
                72
        );

        CutoutHelper.Placement placement = CutoutHelper.computePlacement(
                2.0f,
                compactPhone,
                DynaPrefs.DEFAULT_PILL_WIDTH_DP,
                DynaPrefs.DEFAULT_PILL_HEIGHT_DP,
                410,
                24,
                0,
                DynaPrefs.DEFAULT_OFFSET_Y_DP,
                DynaPrefs.ALIGN_CUTOUT_WRAP,
                DynaPrefs.EXPAND_SEPARATE_CARD
        );

        assertTrue("Expanded width must keep at least 24dp combined screen margin",
                placement.expandedWidthPx <= compactPhone.screenWidthPx - Math.round(24 * 2.0f));
        assertTrue("Expanded height must clamp safely above bottom screen margin",
                placement.expandedYOffsetPx + placement.maxExpandedHeightPx <= compactPhone.screenHeightPx);
        assertTrue("Top bezel cutout rect (top=0) should leave small positive top margin",
                placement.yOffsetPx >= Math.round(3 * 2.0f));
    }
}
