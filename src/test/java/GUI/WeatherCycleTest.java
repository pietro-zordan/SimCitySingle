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
