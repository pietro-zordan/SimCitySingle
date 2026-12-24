package GUI;

import javafx.geometry.BoundingBox;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoastFrameTest
{
    @Test
    void roadsRemoveOnlyTheirPartOfTheFrameAndDemolitionRestoresIt()
    {
        var frame = new CoastFrame();
        var grid = new BoundingBox(100, 100, 92, 92);
        frame.reset(92, 92, 31);
        frame.update(grid, grid);
        assertEquals(8, frame.getElements().size());
        frame.setRoad(1, 0, true);
        frame.update(grid, grid);
        assertEquals(10, frame.getElements().size());
        frame.setRoad(1, 0, false);
        frame.update(grid, grid);
        assertEquals(8, frame.getElements().size());
    }

    @Test
    void zoomDoesNotMistakeTheViewportForTheShore()
    {
        var frame = new CoastFrame();
        var grid = new BoundingBox(30, 30, 184, 184);
        frame.reset(92, 92, 31);
        for (int i = 0; i < 3; i++)
        {
            frame.setRoad(i, 0, true);
            frame.setRoad(i, 2, true);
            frame.setRoad(0, i, true);
            frame.setRoad(2, i, true);
        }
        frame.update(grid, grid);
        assertEquals(0, frame.getElements().size());
        frame.update(grid, new BoundingBox(50, 50, 100, 100));
        assertEquals(8, frame.getElements().size());
    }
}
