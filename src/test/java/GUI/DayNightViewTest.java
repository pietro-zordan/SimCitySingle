package GUI;

import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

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
        var dawn = DayNightView.lightingAt(PERIOD * 0.10);
        var sunset = DayNightView.lightingAt(PERIOD * 0.64);
        var night = DayNightView.lightingAt(PERIOD * 0.88);
        assertNotEquals(dawn.sky(), sunset.sky());
        assertNotEquals(sunset.panel(), night.panel());
        assertNotEquals(sunset.accent(), night.accent());
        assertTrue(sunset.tint().getRed() > sunset.tint().getBlue());
        assertTrue(night.tint().getBlue() > night.tint().getRed());
        assertEquals(1, night.lights(), 0.0001);
        assertEquals(1, night.moon(), 0.0001);
        double dusk = DayNightView.lightingAt(PERIOD * 0.71).lights();
        assertTrue(dusk > sunset.lights() && dusk < 1);
    }

    @Test
    void cycleRepeatsWithoutAVisibleJump()
    {
        assertEquals(DayNightView.lightingAt(0), DayNightView.lightingAt(PERIOD));
        assertEquals(DayNightView.lightingAt(PERIOD * 0.25), DayNightView.lightingAt(PERIOD * 1.25));
        assertEquals(DayNightView.lightingAt(PERIOD - 0.01), DayNightView.lightingAt(0));
        assertEquals(DayNightView.lightingAt(-0.1), DayNightView.lightingAt(PERIOD - 0.1));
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

    private double luminance(Color color)
    {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
    }

    private double linear(double value)
    {
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
