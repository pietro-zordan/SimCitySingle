package GUI;

import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import util.DayCycle;

import static org.junit.jupiter.api.Assertions.*;

class DayNightViewTest
{
    private static final double PERIOD = DayNightView.CYCLE_SECONDS;

    @Test
    void daylightIsClear()
    {
        var day = DayNightView.lightingAt(0.35 * PERIOD);
        assertEquals(0, day.tint().getOpacity(), 0.0001);
        assertEquals(0, day.lights(), 0.0001);
        assertEquals(1, day.sun(), 0.0001);
        assertEquals(0, day.moon(), 0.0001);
    }

    @Test
    void skyAndControlsFollowTheSunAndWindowsLightUpAtDusk()
    {
        var dawn = DayNightView.lightingAt(0);
        var sunset = DayNightView.lightingAt(PERIOD * 0.54);
        var night = DayNightView.lightingAt(PERIOD * 0.78);
        assertNotEquals(dawn.sky(), sunset.sky());
        assertNotEquals(sunset.panel(), night.panel());
        assertNotEquals(sunset.accent(), night.accent());
        assertTrue(sunset.tint().getRed() > sunset.tint().getBlue());
        assertTrue(night.tint().getBlue() > night.tint().getRed());
        assertEquals(1, night.lights(), 0.0001);
        assertEquals(1, night.moon(), 0.0001);
        double dusk = DayNightView.lightingAt(PERIOD * 0.61).lights();
        assertTrue(dusk > sunset.lights() && dusk < 1);
    }

    @Test
    void cycleRepeatsWithoutAVisibleJump()
    {
        assertEquals(DayNightView.lightingAt(0), DayNightView.lightingAt(PERIOD));
        assertEquals(DayNightView.lightingAt(PERIOD * 0.25), DayNightView.lightingAt(PERIOD * 1.25));
        assertEquals(DayNightView.lightingAt(0).lights(),
                DayNightView.lightingAt(PERIOD - 0.01).lights(), 0.00001);
        assertEquals(DayNightView.lightingAt(-0.1), DayNightView.lightingAt(PERIOD - 0.1));
    }

    @Test
    void celestialBodiesFollowOneArcAndRepeatEveryFiveMinutes()
    {
        assertEquals(300, PERIOD);
        assertEquals(1, DayCycle.sun(0).visibility(), 1e-9);
        assertEquals(0, DayCycle.moon(0).visibility());
        assertEquals(1, DayCycle.blend(0, PERIOD).weight(DayCycle.Phase.DAWN));
        assertEquals(0, DayCycle.sun(240).visibility());
        assertTrue(DayCycle.sun(0).height() < DayCycle.sun(45).height());
        assertTrue(DayCycle.sun(45).height() < DayCycle.sun(82.5).height());
        assertTrue(DayCycle.sun(82.5).height() > DayCycle.sun(120).height());
        assertTrue(DayCycle.sun(120).height() > DayCycle.sun(162).height());
        assertEquals(0, DayCycle.moon(100).visibility());
        assertTrue(DayCycle.moon(220).height() < DayCycle.moon(240).height());
        assertTrue(DayCycle.moon(240).height() > DayCycle.moon(270).height());
        for (int i = 0; i < 300; i++)
        {
            assertEquals(DayCycle.sun(i).height(), DayCycle.sun(i + 300).height(), 1e-9);
            assertEquals(DayCycle.moon(i).height(), DayCycle.moon(i + 300).height(), 1e-9);
            assertEquals(DayCycle.sun(i).visibility(), DayCycle.sun(i + 300).visibility(), 1e-9);
            assertEquals(DayCycle.moon(i).visibility(), DayCycle.moon(i + 300).visibility(), 1e-9);
            assertEquals(0, DayCycle.sun(i).visibility() * DayCycle.moon(i).visibility(), 1e-9);
        }
    }

    @Test
    void snowKeepsTheTimeOfDayAndWindowLighting()
    {
        var day = DayNightView.lightingAt(100);
        var night = DayNightView.lightingAt(260);
        var snowDay = DayNightView.winterLight(day, 1);
        var snowNight = DayNightView.winterLight(night, 1);
        assertEquals(day.lights(), snowDay.lights());
        assertEquals(night.lights(), snowNight.lights());
        assertTrue(snowDay.sun() > 0);
        assertEquals(0, snowDay.moon());
        assertEquals(0, snowNight.sun());
        assertTrue(snowNight.moon() > 0);
    }

    @Test
    void panelTextAndActionButtonKeepHighContrastThroughoutTheCycle()
    {
        for (int i = 0; i <= 300; i++)
        {
            var frame = DayNightView.lightingAt(PERIOD * i / 300);
            double panel = luminance(frame.panel());
            double accent = luminance(frame.accent());
            assertTrue((luminance(Color.web("#f5faff")) + 0.05) / (panel + 0.05) >= 4.5);
            assertTrue((accent + 0.05) / (panel + 0.05) >= 4.5);
            assertTrue((accent + 0.05) / (luminance(Color.web("#10233b")) + 0.05) >= 4.5);
        }
    }

    @Test
    void dawnTakesThirtySecondsToPeakAndFortyFiveToReachDaylight()
    {
        assertEquals(0, DayCycle.blend(270, PERIOD).weight(DayCycle.Phase.DAWN), 1e-9);
        assertEquals(0.5, DayCycle.blend(285, PERIOD).weight(DayCycle.Phase.DAWN), 1e-9);
        assertEquals(1, DayCycle.blend(300, PERIOD).weight(DayCycle.Phase.DAWN), 1e-9);
        assertEquals(0.5, DayCycle.blend(322.5, PERIOD).weight(DayCycle.Phase.DAWN), 1e-9);
        assertEquals(0, DayCycle.blend(345, PERIOD).weight(DayCycle.Phase.DAWN), 1e-9);
        double previous = 1;
        for (int time = 270; time <= 345; time++)
        {
            double lights = DayNightView.lightingAt(time).lights();
            assertTrue(lights <= previous && previous - lights < 0.03);
            previous = lights;
        }
        assertEquals(0, previous, 1e-9);
    }

    @Test
    void sunriseClearsTheLeftPanelAndJoinsTheDayOrbit()
    {
        double start = DayCycle.sun(0).progress();
        var previous = SkylineView.sunrise(1400, 900, start);
        assertTrue(previous.x() - previous.radius() > 310);
        for (int i = 1; i <= 450; i++)
        {
            var sun = SkylineView.sunrise(1400, 900, DayCycle.sun(i / 10.0).progress());
            assertTrue(sun.x() >= previous.x() && sun.x() - previous.x() < 3);
            assertTrue(sun.y() + sun.radius() < 145);
            previous = sun;
        }
        assertEquals(SkylineView.orbit(1400, 900, DayCycle.sun(45).progress() - start), previous);
    }

    @Test
    void asphaltStaysCoolThroughSunsetNightAndDawn()
    {
        for (int time = 120; time <= 345; time++)
        {
            Color tint = DayNightView.lightingAt(time).tint();
            Color road = CityTiles.STREET.interpolate(tint, tint.getOpacity());
            assertTrue(road.getBlue() > road.getGreen() && road.getGreen() > road.getRed(),
                    "Asphalt at " + time);
        }
    }

    private double luminance(Color color)
    {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
    }

    private double linear(double value)
    {
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
