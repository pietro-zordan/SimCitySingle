package GUI;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TsunamiWaveTest
{
    @Test
    void frontPassesThePierThenEachRowAndWithdrawsWithoutOvershooting()
    {
        var wave = new TsunamiWave();
        wave.begin("UP", 4, 619, 619, 0);
        assertEquals(-0.82, wave.front(1), 0.001);
        for (int i = 1; i <= 4; i++) assertEquals(i, wave.front(1 + i), 0.001);
        double previous = wave.front(0);
        for (int ms = 10; ms < wave.durationMillis(); ms += 10)
        {
            double current = wave.front(ms / 500.0);
            assertTrue(ms <= 2500 ? current >= previous : current <= previous);
            assertTrue(current <= 4);
            previous = current;
        }
        assertTrue(previous < 0);
    }

    @Test
    void aLatePulseDoesNotSkipTheWaveOrFreezeTheFollowingFrames()
    {
        var wave = new TsunamiWave();
        wave.begin("DOWN", 4, 619, 619, 0);
        long now = 0;
        assertEquals(0, wave.frameFraction(now));
        double elapsed = 0;
        for (int i = 0; i < 250; i++)
        {
            now += (i == 35 || i == 155) ? 370_000_000L : 16_000_000L;
            double next = wave.frameFraction(now) * wave.durationMillis();
            assertTrue(next >= elapsed && next - elapsed <= 42.001);
            assertTrue(Math.abs(wave.front(next / 500) - wave.front(elapsed / 500)) < 0.37);
            elapsed = next;
        }
        assertEquals(wave.durationMillis(), elapsed);
        wave.begin("LEFT", 4, 619, 619, 0);
        assertEquals(0, wave.frameFraction(now));
    }

    @Test
    void consistentlySlowFramesDoNotDoubleTheDuration()
    {
        var wave = new TsunamiWave();
        wave.begin("RIGHT", 4, 619, 619, 0);
        for (long ms = 0; ms <= 3680; ms += 80) wave.frameFraction(ms * 1_000_000);
        assertEquals(1, wave.frameFraction(3_760_000_000L));
    }

    @Test
    void sameCrestRotatesOntoEachCoastAndCanBeStopped()
    {
        var wave = new TsunamiWave();
        var sides = new String[]{"UP", "DOWN", "LEFT", "RIGHT"};
        var origins = new Point2D[]{Point2D.ZERO, new Point2D(0, 619), Point2D.ZERO, new Point2D(929, 0)};
        int[] first = {0, 19, 0, 29};
        int[] last = {3, 16, 3, 26};
        for (int i = 0; i < sides.length; i++)
        {
            wave.begin(sides[i], 4, 929, 619, i % 2);
            assertEquals(origins[i], wave.land.localToParent(0, 0));
            assertEquals(first[i], wave.line(0));
            assertEquals(last[i], wave.line(3));
            assertEquals(i < 2, wave.horizontal());
            assertTrue(wave.land.isMouseTransparent() && !wave.land.isManaged());
            assertTrue(wave.sea.isMouseTransparent() && !wave.sea.isManaged());
            wave.clear();
            assertFalse(wave.land.isVisible());
            assertFalse(wave.sea.isVisible());
        }
    }
}
