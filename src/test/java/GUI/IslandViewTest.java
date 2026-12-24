package GUI;

import javafx.geometry.BoundingBox;
import util.DayCycle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IslandViewTest
{
    @Test
    void coastFollowsTheVisibleGridDuringZoomAndPan()
    {
        var window = new BoundingBox(406, 10, 660, 660);
        var fit = new BoundingBox(426, 30, 620, 620);
        assertEquals(fit, MapViewport.intersection(fit, window));

        var zoom = new BoundingBox(187, -124, 1207, 1207);
        assertEquals(window, MapViewport.intersection(zoom, window));
        var edge = new BoundingBox(415, -30, 704, 640);
        assertEquals(new BoundingBox(415, 10, 651, 600), MapViewport.intersection(edge, window));
    }

    @Test
    void zeroSizeDuringLayoutDoesNotProduceANegativeCoast()
    {
        var bounds = MapViewport.intersection(new BoundingBox(210, 80, 619, 619),
                new BoundingBox(0, 0, 0, 0));
        assertEquals(0, bounds.getWidth());
        assertEquals(0, bounds.getHeight());
    }

    @Test
    void cornersShowAQuarterOfTheDisc()
    {
        double w = 1400, h = 900, perimeter = 2 * (w + h);
        double r = SkylineView.orbit(w, h, 0).radius();
        assertEquals(new SkylineView.Orbit(0, 0, r), SkylineView.orbit(w, h, 0));
        assertEquals(new SkylineView.Orbit(w, 0, r), SkylineView.orbit(w, h, w / perimeter));
        assertEquals(new SkylineView.Orbit(w, h, r), SkylineView.orbit(w, h, 0.5));
        assertEquals(new SkylineView.Orbit(0, h, r), SkylineView.orbit(w, h, (2 * w + h) / perimeter));
        assertEquals(SkylineView.orbit(w, h, 0), SkylineView.orbit(w, h, 1));
    }

    @Test
    void orbitStaysOnTheScreenEdgeAtEveryAspectRatio()
    {
        for (double w : new double[]{720, 1400, 1920})
        {
            double h = 900;
            var last = SkylineView.orbit(w, h, 0);
            for (int i = 1; i <= 1000; i++)
            {
                var point = SkylineView.orbit(w, h, i / 1000.0);
                assertTrue(point.x() == 0 || point.x() == w || point.y() == 0 || point.y() == h);
                assertEquals(2 * (w + h) / 1000,
                        Math.abs(point.x() - last.x()) + Math.abs(point.y() - last.y()), 1e-8);
                last = point;
            }
        }
    }

    @Test
    void moonDoesNotJumpWhenTheClockWraps()
    {
        double midnight = (1 - DayCycle.DAWN) * DayCycle.SECONDS;
        double before = DayCycle.moon(midnight - 0.01).progress();
        double after = DayCycle.moon(midnight + 0.01).progress();
        assertTrue(after > before && after - before < 0.001);
        assertTrue(DayCycle.sun(80).progress() < DayCycle.sun(100).progress());
    }
}
