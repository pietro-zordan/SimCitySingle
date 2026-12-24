package GUI;

import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DayNightViewTest
{
    @Test
    void daylightIsClear()
    {
        assertEquals(0, DayNightView.lightingAt(9).tint().getOpacity(), 0.0001);
        assertEquals(0, DayNightView.lightingAt(9).lights(), 0.0001);
    }

    @Test
    void sunsetIsWarmAndNightTurnsOnLights()
    {
        Color sunset = DayNightView.lightingAt(17).tint();
        assertTrue(sunset.getRed() > sunset.getBlue());
        Color night = DayNightView.lightingAt(22).tint();
        assertTrue(night.getBlue() > night.getRed());
        assertEquals(1, DayNightView.lightingAt(22).lights(), 0.0001);
        assertTrue(DayNightView.lightingAt(18).lights() > 0.25);
        assertTrue(DayNightView.lightingAt(18).lights() < 1);
    }

    @Test
    void cycleRepeatsWithoutAVisibleJump()
    {
        assertEquals(DayNightView.lightingAt(0), DayNightView.lightingAt(25));
        assertEquals(DayNightView.lightingAt(7), DayNightView.lightingAt(32));
        assertEquals(DayNightView.lightingAt(24.99), DayNightView.lightingAt(0));
    }
}
