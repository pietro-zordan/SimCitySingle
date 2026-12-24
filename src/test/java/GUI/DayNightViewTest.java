package GUI;

import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DayNightViewTest
{
    @Test
    void daylightIsClear()
    {
        assertEquals(0, DayNightView.lightingAt(108).tint().getOpacity(), 0.0001);
        assertEquals(0, DayNightView.lightingAt(108).lights(), 0.0001);
    }

    @Test
    void sunsetIsWarmAndNightTurnsOnLights()
    {
        Color sunset = DayNightView.lightingAt(204).tint();
        assertTrue(sunset.getRed() > sunset.getBlue());
        Color night = DayNightView.lightingAt(264).tint();
        assertTrue(night.getBlue() > night.getRed());
        assertEquals(1, DayNightView.lightingAt(264).lights(), 0.0001);
        assertTrue(DayNightView.lightingAt(216).lights() > 0.25);
        assertTrue(DayNightView.lightingAt(216).lights() < 1);
    }

    @Test
    void cycleRepeatsWithoutAVisibleJump()
    {
        assertEquals(300.0, DayNightView.CYCLE_SECONDS, 0.0001);
        assertEquals(DayNightView.lightingAt(0), DayNightView.lightingAt(300));
        assertEquals(DayNightView.lightingAt(84), DayNightView.lightingAt(384));
        assertEquals(DayNightView.lightingAt(299.99), DayNightView.lightingAt(0));
    }
}
