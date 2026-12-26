package GUI;

import javafx.geometry.BoundingBox;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SeaViewTest
{
    @Test
    void manualSeaStaysOpenUntilABlockingScene()
    {
        assertFalse(SeaView.shouldClose(false, false, false));
        assertTrue(SeaView.shouldClose(true, false, false));
        assertTrue(SeaView.shouldClose(false, true, false));
        assertTrue(SeaView.shouldClose(false, false, true));
    }

    @Test
    void warningFitsBetweenPanelsAndIslandOnBothSides()
    {
        var coast = new BoundingBox(456, 144, 565, 565);
        var west = SeaWarning.area(coast, 320, 1160, 0.1, 0.8);
        var east = SeaWarning.area(coast, 320, 1160, 0.9, 0.8);
        assertTrue(west.getWidth() > 0 && east.getWidth() > 0);
        assertTrue(west.getMinX() >= 320 && west.getMaxX() <= coast.getMinX());
        assertTrue(east.getMinX() >= coast.getMaxX() && east.getMaxX() <= 1160);
        assertTrue(west.getMinY() >= coast.getMinY() && east.getMaxY() <= coast.getMaxY());
    }

    @Test
    void narrowWindowLeavesRipplesAboveTheCity()
    {
        var coast = new BoundingBox(230, 72, 300, 300);
        for (double position : new double[]{0, 0.3, 0.75, 1})
        {
            var area = SeaWarning.area(coast, 182, 578, position, 0.95);
            assertTrue(area.getWidth() > 0 && area.getHeight() > 0);
            assertTrue(area.getMinX() >= 182 && area.getMaxX() <= 578);
            assertTrue(area.getMinY() >= 0 && area.getMaxY() <= coast.getMinY());
        }
    }
}
