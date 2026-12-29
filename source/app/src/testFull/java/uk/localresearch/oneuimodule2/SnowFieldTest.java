package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;

public class SnowFieldTest {
    private static SnowField snowy() {
        SnowField snow = new SnowField(1f, SnowField.flakeCount(384, false), 1, new Random(1225));
        snow.bounds(0, 0, 384, 800);
        snow.ledge(0, 100, 500, 280);
        for (int i = 0; i < 600; i++) snow.step(.016f, i * .016f);
        assertTrue(snow.settledCount() > 0);
        return snow;
    }

    @Test public void heavierOnAPhoneAndHalvedOnLowMemory() {
        assertEquals(461, SnowField.flakeCount(384, false));
        assertEquals(230, SnowField.flakeCount(384, true));
        assertEquals(700, SnowField.flakeCount(900, false));
    }

    @Test public void tappingAButtonTipsItsSnowOff() {
        SnowField snow = snowy();
        int drift = snow.settledCount();
        snow.touchDown(190, 520, 0);
        snow.touchUp(190, 520, 90);
        assertEquals(0, snow.settledCount());
        assertTrue(snow.looseCount() >= drift + 32);
    }

    @Test public void swipingStirsUpWind() {
        SnowField snow = snowy();
        snow.touchDown(40, 300, 1000);
        for (int i = 1; i <= 8; i++) snow.touchMove(40 + i * 30, 300, 1000 + i * 16);
        snow.touchUp(280, 300, 1140);
        assertTrue(snow.wind() > 20);
    }

    @Test public void quickScrollShakesSnowLoose() {
        SnowField snow = snowy();
        snow.ledge(0, 100, 440, 280);
        assertEquals(0, snow.settledCount());
    }

    @Test public void ordinaryScrollAt120HzShakesButWobbleDoesNot() {
        SnowField snow = snowy();
        int before = snow.settledCount();
        snow.ledge(0, 100, 499, 280);
        assertEquals(before, snow.settledCount());
        for (int i = 1; i <= 12; i++) {
            snow.ledge(0, 100, 499 - i * 2, 280);
            snow.step(.008f, i * .008f);
        }
        assertTrue(snow.settledCount() < before / 2);
    }

    @Test public void insetChangeKeepsSnowInsteadOfReseeding() {
        SnowField snow = snowy();
        int drift = snow.settledCount();
        float[] before = new float[snow.falling.length];
        for (int i = 0; i < before.length; i++) before[i] = snow.falling[i].y;
        snow.bounds(0, 0, 384, 520); // keyboard opens
        snow.step(.001f, 10f);
        assertTrue(snow.settledCount() >= drift);
        int same = 0;
        for (int i = 0; i < before.length; i++) if (Math.abs(before[i] - snow.falling[i].y) < 1f) same++;
        // Flakes above the new bottom stay put; a reseed would have scattered all of them.
        assertTrue(same > before.length / 2);
    }

    @Test public void shrinkingTheWindowKeepsFlakesInside() {
        SnowField snow = snowy();
        snow.bounds(0, 0, 120, 800);
        snow.step(.016f, 10f);
        for (SnowField.Flake f : snow.falling) assertTrue(f.x >= 0 && f.x < 120);
    }

    @Test public void driftNeverFloatsAfterSnowBelowIsKnockedOff() {
        SnowField snow = snowy();
        for (SnowField.Settled s : snow.settled) {
            if (s.ledge < 0) continue;
            float floor = snow.ledges[0].top - s.radius * .55f;
            float stack = snow.ledges[0].heights[s.bin];
            assertTrue(floor - snow.settledY(s) <= Math.max(0, stack - 1.3f) + 1e-3f);
        }
    }

    @Test public void quietPhaseKeepsOneQuarterAndEarlyTouchesAreBounded() {
        assertEquals(10_000, SnowField.LIFE_MS);
        assertEquals(11_000, SnowField.extend(10_000, 9_000));
        assertEquals(10_000, SnowField.extend(10_000, 12_000));
        assertEquals(15_000, SnowField.extend(14_000, 13_900));
        assertEquals(461, SnowField.visibleCount(461, 10_000, 10_000));
        assertEquals(115, SnowField.visibleCount(461, 11_200, 10_000));
        assertEquals(115, SnowField.visibleCount(461, 900_000, 10_000));
        SnowField snow = snowy();
        snow.density(20000, 10000);
        int shown = 0;
        for (int layer = 0; layer < 3; layer++) shown += snow.points(layer, new float[461 * 4]);
        assertEquals(115 * 2, shown);
    }

    @Test public void movingLedgesLeaveNoStripOfRestingOrLooseFlakes() {
        SnowField snow = snowy();
        int loose = snow.looseCount();
        snow.moving(0);
        assertEquals(0, snow.settledCount());
        assertEquals(loose, snow.looseCount());
        for (int i = 0; i < 120; i++) snow.step(.016f, 10f + i * .016f);
        assertEquals(0, snow.settledCount());
        for (float h : snow.ledges[0].heights) assertEquals(0f, h, .0001f);
    }
}
