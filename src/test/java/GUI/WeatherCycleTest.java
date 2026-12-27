package GUI;

import java.util.EnumSet;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static GUI.WeatherCycle.Type.*;
import static org.junit.jupiter.api.Assertions.*;

class WeatherCycleTest
{
    @Test
    void allWeatherAppearsWithClearIntervalsAndNoOverlap()
    {
        var cycle = new WeatherCycle(new Random(5));
        var seen = EnumSet.noneOf(WeatherCycle.Type.class);
        WeatherCycle.Type previous = CLEAR;
        WeatherCycle.Type last = CLEAR;
        for (int i = 0; i < 25000; i++)
        {
            cycle.update(i * 0.1);
            var type = cycle.type();
            seen.add(type);
            if (i < 350) assertEquals(CLEAR, type);
            if (type != previous && type != CLEAR)
            {
                assertEquals(CLEAR, previous);
                assertNotEquals(last, type);
                last = type;
            }
            if (type != FOG) assertEquals(0, cycle.fog());
            if (type != SNOW) assertEquals(SnowWeather.CLEAR, cycle.snow());
            if (type != STORM && type != RAIN) assertEquals(RainWeather.CLEAR, cycle.rain());
            previous = type;
        }
        assertEquals(EnumSet.allOf(WeatherCycle.Type.class), seen);
    }

    @Test
    void glowPrecedesTheSameStrikeWithoutTriggeringItsThunder()
    {
        var cycle = new WeatherCycle(new Random(10));
        cycle.toggle(STORM, 0);
        cycle.update(5.35);
        var bolt = cycle.flash(5.35);
        assertNotNull(bolt);
        assertNull(cycle.charging(bolt.time() - 0.8));
        assertSame(bolt, cycle.charging(bolt.time() - 0.5));
        assertNull(cycle.flash(bolt.time() - 0.5));
        assertNull(cycle.thunder(bolt.time() - 0.5));
        assertNull(cycle.charging(bolt.time()));
        assertSame(bolt, cycle.flash(bolt.time()));
        assertSame(bolt, cycle.thunder(bolt.thunderTime()));
        assertNull(cycle.thunder(bolt.thunderTime()));
    }

    @Test
    void clearingTheStormDuringTheGlowCancelsTheStrike()
    {
        var cycle = new WeatherCycle(new Random(42));
        cycle.toggle(STORM, 0);
        double time = 3.2;
        while (time < 5.4 && cycle.charging(time) == null) time += 0.05;
        var upcoming = cycle.charging(time);
        assertNotNull(upcoming);
        cycle.toggle(STORM, time);
        assertNull(cycle.charging(time));
        assertNull(cycle.flash(upcoming.time()));
        assertNull(cycle.thunder(upcoming.thunderTime()));
    }

    @Test
    void threeStrikesHaveSeparateDelayedThunder()
    {
        var cycle = new WeatherCycle(new Random(123));
        cycle.toggle(STORM, 0);
        WeatherCycle.Strike last = null;
        int flashes = 0, sounds = 0;
        for (int i = 0; i <= 360; i++)
        {
            double t = i * 0.1;
            cycle.update(t);
            var bolt = cycle.flash(t);
            if (bolt != null && bolt != last)
            {
                flashes++;
                last = bolt;
            }
            var thunder = cycle.thunder(t);
            if (thunder != null)
            {
                assertSame(last, thunder);
                assertTrue(t >= thunder.thunderTime() && t - thunder.thunderTime() < 0.101);
                assertNull(cycle.thunder(t));
                sounds++;
            }
        }
        assertEquals(3, flashes);
        assertEquals(3, sounds);
        assertEquals(CLEAR, cycle.type());
        assertNotNull(getClass().getResource("/music-effects/thunder.wav"));
    }

    @Test
    void singleBoltWorksInClearWeatherWithOneDelayedThunder()
    {
        var cycle = new WeatherCycle(new Random(25));
        cycle.strikeAt(1, 0.42, 0.27);
        var strike = cycle.manualFlash(1);
        assertEquals(0.42, strike.x());
        assertEquals(0.27, strike.y());
        assertEquals(CLEAR, cycle.type());
        assertNull(cycle.thunder(1));
        cycle.strikeAt(1.05, 0.51, 0.32);
        assertSame(strike, cycle.manualFlash(1.05));
        assertSame(strike, cycle.thunder(strike.thunderTime()));
        assertNull(cycle.thunder(strike.thunderTime()));
        assertNull(cycle.manualFlash(2.2));
        cycle.strikeAt(3, 0.32, 0.46);
        assertNotSame(strike, cycle.manualFlash(3));
        cycle.suspend(3.1);
        assertNull(cycle.manualFlash(3.2));
        assertNull(cycle.thunder(4.1));
    }

    @Test
    void shortcutPreservesStormAndItsOwnLightning()
    {
        var cycle = new WeatherCycle(new Random(10));
        cycle.toggle(STORM, 0);
        cycle.update(5.35);
        var natural = cycle.flash(5.35);
        assertNotNull(natural);
        cycle.strikeAt(5.35, 0.4, 0.3);
        assertNotNull(cycle.manualFlash(5.35));
        assertSame(natural, cycle.flash(5.35));
        assertEquals(STORM, cycle.type());
    }

    @Test
    void forcedSwitchClearsLightningAndSuspensionCancelsWeather()
    {
        var cycle = new WeatherCycle(new Random(4));
        cycle.toggle(STORM, 0);
        cycle.update(5);
        cycle.toggle(FOG, 5);
        cycle.update(12);
        assertEquals(1, cycle.fog());
        assertNull(cycle.thunder(12));
        assertNull(cycle.flash(13));
        cycle.toggle(FOG, 12);
        cycle.update(17);
        assertEquals(CLEAR, cycle.type());
        cycle.toggle(SNOW, 18);
        cycle.update(28);
        cycle.suspend(29);
        assertEquals(SnowWeather.CLEAR, cycle.snow());
        assertEquals(0, cycle.storm());
    }
}
