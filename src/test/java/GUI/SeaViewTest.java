package GUI;

import javafx.geometry.BoundingBox;
import javafx.scene.layout.Pane;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SeaViewTest
{
    @Test
    void controlsFadeDuringTheSecondHalfOfTheWarning()
    {
        assertEquals(1, SeaView.warningOpacity(0.8));
        assertEquals(0.5, SeaView.warningOpacity(1.35), 1e-8);
        assertEquals(0, SeaView.warningOpacity(SeaWarning.DURATION));
    }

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

    @Test
    void openingKeepsLastRippleCenterAfterPanelsDisappear()
    {
        Pane left = new Pane();
        Pane right = new Pane();
        left.resizeRelocate(0, 0, 320, 900);
        right.resizeRelocate(1160, 0, 240, 900);
        SeaWarning warning = new SeaWarning(left, right);
        Pane overlay = new Pane(left, right, warning);
        overlay.resizeRelocate(14, 8, 1400, 900);
        var coast = new BoundingBox(456, 144, 565, 565);
        warning.begin();
        warning.draw(1.5, coast);
        var center = warning.localToScene(100, 66);
        left.setVisible(false);
        right.setVisible(false);
        left.resize(10, 900);
        right.relocate(1360, 0);
        assertEquals(center, warning.origin(new BoundingBox(456, 137, 565, 565)));
        overlay.resize(700, 450);
        left.resize(182, 450);
        right.relocate(578, 0);
        var resized = new BoundingBox(230, 72, 300, 300);
        var moved = warning.origin(resized);
        assertTrue(overlay.sceneToLocal(moved).getY() < resized.getMinY());
        assertEquals(warning.localToScene(100, 66), moved);
    }
}
