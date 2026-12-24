package GUI;

import javafx.geometry.BoundingBox;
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
    void sunAndMoonStayBetweenTheMapAndTheButtons()
    {
        double[][] windows = {{960, 600, 741, 209}, {1080, 720, 854, 254},
                {1400, 900, 1052, 332}, {1680, 1050, 1206, 426}};
        for (double[] size : windows)
        {
            for (double altitude : new double[]{0, 0.5, 1})
            {
                var orbit = SkylineView.orbit(size[0], size[1], size[2], size[3], altitude);
                double rays = orbit.radius() * 1.55;
                assertTrue(rays > 0);
                assertTrue(orbit.x() - rays > size[2]);
                assertTrue(orbit.x() + rays < size[0]);
                assertTrue(orbit.y() - rays > 0);
                assertTrue(orbit.y() + rays < size[3]);
            }
        }
    }
}
