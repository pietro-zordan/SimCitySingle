package GUI;

import model.Road;
import controller.Controller;
import model.Grid;
import policies.StandardPolicy;
import java.util.Random;
import static GUI.StreetTraffic.Direction.*;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoadToolsTest
{
    @Test
    void animatedCarsStayOnTheirSideOfTheMotorwayAndJoinTheRamp()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new Road(Road.Kind.EXPRESSWAY, Road.Axis.HORIZONTAL), 1, 1);
        grid.restoreConstruction(new Road(Road.Kind.MOTORWAY, Road.Axis.HORIZONTAL), 1, 2);
        grid.restoreConstruction(new Road(Road.Kind.MOTORWAY, Road.Axis.HORIZONTAL), 1, 3);
        grid.restoreConstruction(new Road(), 0, 2);
        Controller game = new Controller(grid, new StandardPolicy());
        StreetTraffic traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        for (int row = 0; row <= 3; row++)
            for (int col = 1; col <= 3; col++)
            {
                var state = game.getCellState(row, col);
                if (!state.empty()) traffic.updateRoad(new StreetTraffic.Cell(row, col), true, state);
            }
        var ramp = new StreetTraffic.Cell(1, 1);
        var start = new StreetTraffic.Cell(1, 2);
        var end = new StreetTraffic.Cell(1, 3);
        assertFalse(traffic.connectedTo(start, start.next(NORTH)));
        assertFalse(traffic.connectedTo(start, start.next(SOUTH)));
        assertTrue(traffic.connectedTo(start, end));
        assertEquals(traffic.lane(ramp, EAST, EAST).d, traffic.lane(start, EAST, EAST).a);
        assertEquals(traffic.lane(start, EAST, EAST).d, traffic.lane(end, EAST, EAST).a);
        double median = 31 + 46;
        assertTrue(traffic.lane(start, EAST, EAST).d.getY() > median + 5);
        assertTrue(traffic.lane(end, WEST, WEST).d.getY() < median - 5);
    }

    @Test
    void congestionThresholdsFollowCapacity()
    {
        for (Road.Kind kind : Road.Kind.values())
        {
            int limit = kind.capacity * 60 / 100;
            assertEquals(RoadTools.GREEN, RoadTools.color(limit, kind.capacity));
            assertEquals(RoadTools.YELLOW, RoadTools.color(limit + 1, kind.capacity));
            assertEquals(RoadTools.YELLOW, RoadTools.color(kind.capacity * 85 / 100, kind.capacity));
            assertEquals(RoadTools.AMBER, RoadTools.color(kind.capacity * 85 / 100 + 1, kind.capacity));
            assertEquals(RoadTools.RED, RoadTools.color(kind.capacity * 3 / 2, kind.capacity));
            assertEquals(RoadTools.BLOCKED, RoadTools.color(kind.capacity * 3 / 2 + 1, kind.capacity));
            assertEquals(RoadTools.AMBER, RoadTools.color(kind.capacity, kind.capacity));
            assertEquals(RoadTools.RED, RoadTools.color(kind.capacity + 1, kind.capacity));
        }
    }
}
