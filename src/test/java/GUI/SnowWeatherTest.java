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

        weather.preview(1200);
        assertTrue(weather.update(1201).flakes() > 0);
        assertEquals(SnowWeather.CLEAR, weather.update(1226));

        for (int seconds = 1227; seconds <= 2400; seconds++)
        {
            assertEquals(SnowWeather.CLEAR, weather.update(seconds));
        }

        weather.preview(2400);
        assertTrue(weather.update(2401).flakes() > 0);
    }

    @Test
    void coverBuildsAfterFirstFlakesAndMeltsAfterTheyStop()
    {
        SnowWeather weather = new SnowWeather();
        weather.preview(0);
        assertTrue(weather.update(0.5).flakes() > 0);
        assertEquals(0, weather.update(0.5).cover());
        assertEquals(0.5, weather.update(5).cover());
        assertEquals(1, weather.update(10).cover());
        weather.preview(11);
        assertEquals(0, weather.update(20).flakes());
        assertEquals(1, weather.update(20).cover());
        assertEquals(0.5, weather.update(23).cover());
        assertEquals(SnowWeather.CLEAR, weather.update(26));
    }

    @Test
    void specialScenesCancelSnowUntilAnotherManualRequest()
    {
        SnowWeather weather = new SnowWeather();
        weather.preview(0);
        assertEquals(1, weather.update(12).flakes());
        weather.suspend();
        assertEquals(SnowWeather.CLEAR, weather.update(13));
        assertEquals(SnowWeather.CLEAR, weather.update(27));
        assertEquals(SnowWeather.CLEAR, weather.update(300));
        weather.preview(301);
        assertTrue(weather.update(302).flakes() > 0);
        assertNotNull(getClass().getResource("/music-effects/snow_bells.wav"));
    }
}
