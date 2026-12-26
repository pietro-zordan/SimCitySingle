package GUI;

import javafx.geometry.BoundingBox;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RainWeatherTest
{
    @Test
    void rainbowStaysAboveTheVisibleMapAndInsideTheSkyCanvas()
    {
        for (var map : new BoundingBox[]{new BoundingBox(456, 144, 565, 565),
                new BoundingBox(82, 62, 407, 407), new BoundingBox(280, 390, 320, 320)})
        {
            var arc = SkylineView.rainbowAbove(map, 360);
            double margin = (arc.band() + 0.5) / 2;
            assertTrue(arc.band() > 0.5);
            assertEquals(map.getCenterX(), arc.center());
            assertTrue(arc.center() - arc.radiusX() - margin >= map.getMinX());
            assertTrue(arc.center() + arc.radiusX() + margin <= map.getMaxX());
            assertTrue(arc.base() - arc.radiusY() - margin >= 0);
            assertTrue(arc.base() + margin < Math.min(map.getMinY(), 360));
        }
    }

    @Test
    void rainStartsOnlyOnRequestAndRoadsDryLast()
    {
        RainWeather weather = new RainWeather();
        assertEquals(RainWeather.CLEAR, weather.update(600));
        weather.toggle(600);
        assertEquals(RainWeather.CLEAR, weather.update(600));
        var onset = weather.update(602);
        assertTrue(onset.clouds() > onset.drops());
        assertTrue(onset.drops() > onset.wet());
        assertEquals(1, weather.update(607).wet());
        assertEquals(1, weather.update(625).drops());
        var clearing = weather.update(632);
        assertEquals(0, clearing.drops());
        assertTrue(clearing.wet() > 0);
        assertTrue(clearing.rainbow() > 0);
        assertEquals(RainWeather.CLEAR, weather.update(600 + RainWeather.DURATION));
        assertEquals(RainWeather.CLEAR, weather.update(1800));
    }

    @Test
    void manualStopAndRestartKeepTheCurrentIntensity()
    {
        RainWeather weather = new RainWeather();
        weather.toggle(0);
        var peak = weather.update(10);
        weather.toggle(10);
        assertEquals(peak, weather.update(10));
        var fading = weather.update(11);
        assertTrue(fading.drops() < peak.drops());
        assertTrue(fading.drops() > 0);
        weather.toggle(11);
        assertEquals(fading, weather.update(11));
        assertEquals(1, weather.update(16).drops());
        weather.toggle(17);
        assertEquals(0, weather.update(20).drops());
        assertEquals(RainWeather.CLEAR, weather.update(26));
    }

    @Test
    void otherWeatherAndSpecialScenesCanCancelTheShower()
    {
        RainWeather weather = new RainWeather();
        weather.toggle(1);
        assertEquals(1, weather.update(12).drops());
        weather.suspend();
        assertEquals(RainWeather.CLEAR, weather.update(12));
        assertEquals(RainWeather.CLEAR, weather.update(35));
        assertNotNull(getClass().getResource("/music-effects/city_rain.wav"));
    }

    @Test
    void cloudsDimTheSunWithoutMakingNightBrighterThanDay()
    {
        var day = DayNightView.lightingAt(80);
        var night = DayNightView.lightingAt(230);
        assertEquals(day, DayNightView.rainLight(day, 0));
        var rainyDay = DayNightView.rainLight(day, 1);
        var rainyNight = DayNightView.rainLight(night, 1);
        assertTrue(rainyDay.sun() < day.sun());
        assertTrue(rainyDay.lights() > day.lights());
        assertTrue(rainyDay.sky().getBrightness() > rainyNight.sky().getBrightness());
        assertEquals(0, rainyNight.sun());
        assertEquals(1, rainyNight.lights());
    }
}
