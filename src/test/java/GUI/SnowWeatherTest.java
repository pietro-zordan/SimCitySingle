package GUI;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SnowWeatherTest
{
    @Test
    void snowNeverStartsAutomatically()
    {
        SnowWeather weather = new SnowWeather();
        for (int seconds = 0; seconds <= 1200; seconds++)
        {
            assertEquals(SnowWeather.CLEAR, weather.update(seconds));
        }

        weather.toggle(1200);
        assertTrue(weather.update(1201).flakes() > 0);
        assertEquals(SnowWeather.CLEAR, weather.update(1226));

        for (int seconds = 1227; seconds <= 2400; seconds++)
        {
            assertEquals(SnowWeather.CLEAR, weather.update(seconds));
        }

        weather.toggle(2400);
        assertTrue(weather.update(2401).flakes() > 0);
    }

    @Test
    void coverBuildsAfterFirstFlakesAndMeltsAfterTheyStop()
    {
        SnowWeather weather = new SnowWeather();
        weather.toggle(0);
        assertTrue(weather.update(0.5).flakes() > 0);
        assertEquals(0, weather.update(0.5).cover());
        assertEquals(0.5, weather.update(5).cover());
        assertEquals(1, weather.update(10).cover());
        assertEquals(0, weather.update(20).flakes());
        assertEquals(1, weather.update(20).cover());
        assertEquals(0.5, weather.update(23).cover());
        assertEquals(SnowWeather.CLEAR, weather.update(26));
    }

    @Test
    void secondPressStopsSnowAndMeltsCover()
    {
        SnowWeather weather = new SnowWeather();
        weather.toggle(0);
        SnowWeather.Frame full = weather.update(10);
        weather.toggle(10);
        assertEquals(full, weather.update(10));
        assertEquals(0.5, weather.update(11).flakes(), 1e-9);
        assertEquals(0, weather.update(12).flakes(), 1e-9);
        assertEquals(0.5, weather.update(13).cover(), 1e-9);
        assertEquals(0, weather.update(14).clouds(), 1e-9);
        assertEquals(SnowWeather.CLEAR, weather.update(16));
        assertEquals(SnowWeather.CLEAR, weather.update(300));
    }

    @Test
    void thirdPressResumesSmoothlyDuringThaw()
    {
        SnowWeather weather = new SnowWeather();
        weather.toggle(0);
        weather.toggle(10);
        SnowWeather.Frame thawing = weather.update(13);
        weather.toggle(13);
        assertEquals(thawing, weather.update(13));
        assertTrue(weather.update(15).flakes() > thawing.flakes());
        assertTrue(weather.update(15).cover() > thawing.cover());
        assertEquals(SnowWeather.CLEAR, weather.update(39));
    }

    @Test
    void manualStopDoesNotExtendNaturalDuration()
    {
        SnowWeather weather = new SnowWeather();
        weather.toggle(0);
        weather.toggle(24);
        assertEquals(SnowWeather.CLEAR, weather.update(26));
    }

    @Test
    void specialScenesCancelSnowUntilAnotherManualRequest()
    {
        SnowWeather weather = new SnowWeather();
        weather.toggle(0);
        assertEquals(1, weather.update(12).flakes());
        weather.suspend();
        assertEquals(SnowWeather.CLEAR, weather.update(13));
        assertEquals(SnowWeather.CLEAR, weather.update(27));
        assertEquals(SnowWeather.CLEAR, weather.update(300));
        weather.toggle(301);
        assertTrue(weather.update(302).flakes() > 0);
        assertNotNull(getClass().getResource("/music-effects/snow_bells.wav"));
    }
}
