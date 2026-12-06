package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudLayoutTest {

    @TempDir
    Path dir;

    private static List<HudLayout.Op> build(RangeConfig c, int guiW, int guiH) {
        return HudLayout.build(c, RangeStats.EMPTY, Arrays.asList(RangeType.values()),
                args -> String.valueOf(args[0]), text -> text.length() * 6, 9, guiW, guiH);
    }

    private static void assertInside(RangeConfig c, List<HudLayout.Op> ops, int guiW, int guiH, String what) {
        float s = HudLayout.scale(c);
        for (HudLayout.Op op : ops) {
            int x2 = op.isText() ? op.x1 : op.x2;
            int y2 = op.isText() ? op.y1 : op.y2;
            assertTrue(op.x1 * s >= -1 && op.y1 * s >= -1 && x2 * s <= guiW + 1 && y2 * s <= guiH + 1,
                    what + ": " + op.x1 + "," + op.y1 + " - " + x2 + "," + y2 + " at scale " + s);
        }
    }

    @Test
    void bigHudOnASmallScreenShrinksToFitInEveryCorner() {
        RangeConfig c = new RangeConfig(dir);
        c.hudEnabled = true;
        c.hudScale = 300;
        for (RangeType t : RangeType.values()) {
            c.setEnabled(t, true);
        }
        // a small window: every range listed at 300% is taller than the screen
        for (String corner : RangeConfig.CORNERS) {
            for (int offset : new int[]{0, 40, 1000}) {
                c.hudCorner = corner;
                c.hudOffsetX = offset;
                c.hudOffsetY = offset;
                List<HudLayout.Op> ops = build(c, 200, 100);
                assertTrue(HudLayout.scale(c) < 3f, "should have shrunk");
                assertInside(c, ops, 200, 100, corner + " offset " + offset);
            }
        }
    }

    @Test
    void hudThatFitsKeepsItsSize() {
        RangeConfig c = new RangeConfig(dir);
        c.hudEnabled = true;
        c.hudScale = 150;
        build(c, 1920, 1080);
        assertEquals(1.5f, HudLayout.scale(c), 0.0001f);
        c.hudScale = 100;
        assertEquals(1f, HudLayout.scale(c), 0.0001f);   // a changed size is used even before the next layout
    }
}
