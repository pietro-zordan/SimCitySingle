package GUI;

import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SnowWeatherTest
{
    @Test
    void firstSnowIsRandomAndThereIsAQuietIntervalAfterThaw()
    {
        Random expected = new Random(7);
        SnowWeather weather = new SnowWeather(new Random(7));
        double first = expected.nextDouble(15, 35);
        assertEquals(SnowWeather.CLEAR, weather.update(first - 0.1));
        assertTrue(weather.update(first + 1).flakes() > 0);
        double after = first + 26.1;
        assertEquals(SnowWeather.CLEAR, weather.update(after));
        double next = after + expected.nextDouble(55, 115);
        assertEquals(SnowWeather.CLEAR, weather.update(next - 0.1));
        assertTrue(weather.update(next + 1).flakes() > 0);
    }

    @Test
    void coverBuildsAfterFirstFlakesAndMeltsAfterTheyStop()
    {
        SnowWeather weather = new SnowWeather(new Random(42));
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
    void specialScenesCancelSnowAndLeaveTimeBeforeTheNextStorm()
    {
        SnowWeather weather = new SnowWeather(new Random(42));
        weather.preview(0);
        assertEquals(1, weather.update(12).flakes());
        weather.suspend();
        assertEquals(SnowWeather.CLEAR, weather.update(13));
        assertEquals(SnowWeather.CLEAR, weather.update(27));
        assertNotNull(getClass().getResource("/music-effects/snow_bells.wav"));
    }
}
