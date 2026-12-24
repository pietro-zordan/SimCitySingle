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
    void orbitFollowsAllFourEdgesAtConstantDistance()
    {
        var grid = new BoundingBox(100, 100, 619, 619);
        double gap = SkylineView.ORBIT_SPACE * 0.53;
        assertEquals(grid.getMaxY() + gap, SkylineView.orbit(grid, 1, 0).y(), 1e-8);
        assertEquals(grid.getMinX() - gap, SkylineView.orbit(grid, 1, 0.25).x(), 1e-8);
        assertEquals(grid.getMinY() - gap, SkylineView.orbit(grid, 1, 0.5).y(), 1e-8);
        assertEquals(grid.getMaxX() + gap, SkylineView.orbit(grid, 1, 0.75).x(), 1e-8);
        assertEquals(SkylineView.orbit(grid, 1, 0).x(), SkylineView.orbit(grid, 1, 1).x(), 1e-8);
    }

    @Test
    void raysStayInTheReservedSpaceEvenOnCornersAndRectangularMaps()
    {
        var grid = new BoundingBox(200, 80, 650, 400);
        for (double scale : new double[]{0.55, 0.8, 1})
        {
            for (int i = 0; i <= 1000; i++)
            {
                var orbit = SkylineView.orbit(grid, scale, i / 1000.0);
                double dx = Math.max(0, Math.max(grid.getMinX() - orbit.x(), orbit.x() - grid.getMaxX()));
                double dy = Math.max(0, Math.max(grid.getMinY() - orbit.y(), orbit.y() - grid.getMaxY()));
                double distance = Math.hypot(dx, dy);
                assertEquals(SkylineView.ORBIT_SPACE * scale * 0.53, distance, 1e-7);
                assertTrue(distance > orbit.radius() * 1.55);
                assertTrue(distance + orbit.radius() * 1.55 < SkylineView.ORBIT_SPACE * scale);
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
