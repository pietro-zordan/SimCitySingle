package model;

import controller.Controller;
import model.EnergyManager.Position;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import java.util.List;

import static model.Road.Axis.*;
import static model.Road.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class RoadBendTest
{
    @Test
    void separateStrokesJoinOnlyWhenTheWholeCornerIsPresent()
    {
        Grid grid = new Grid();
        Controller game = new Controller(grid, new StandardPolicy(), 100000, 0, 0);
        for (int c = 8; c <= 18; c++) game.placeRoad(SIX_LANES, 3, c, HORIZONTAL);
        for (int r = 5; r <= 7; r++) game.placeRoad(SIX_LANES, r, 6, VERTICAL);
        Position a = new Position(3, 18), b = new Position(7, 6);
        game.placeRoad(SIX_LANES, 3, 7, HORIZONTAL);
        assertFalse(grid.roadsConnect(4, 7, 5, 7));
        assertTrue(FireStation.drive(grid, a, b).isEmpty());
        game.placeRoad(SIX_LANES, 3, 6, HORIZONTAL);
        assertTrue(grid.roadsConnect(4, 7, 5, 7));
        assertFalse(FireStation.drive(grid, a, b).isEmpty());
        assertFalse(FireStation.drive(grid, b, a).isEmpty());
        Controller loaded = game.createProgress().restoreController();
        assertEquals(new Road.Bend(3, 6, 2, 1, 1), loaded.getCellState(4, 7).roadSection().bend());
        assertEquals(game.getBudget(), loaded.getBudget());
        assertFalse(loaded.fireEnginePath(a, b).isEmpty());
        assertTrue(loaded.destroyRoad(3, 6));
        assertNull(loaded.getCellState(4, 7).roadSection().bend());
        assertTrue(loaded.fireEnginePath(a, b).isEmpty());
    }

    @Test
    void theBendSharesOneTrafficLoadAndDoesNotConnectUnrelatedRoads()
    {
        for (Road.Kind kind : List.of(SIX_LANES, EXPRESSWAY, MOTORWAY))
        {
            Grid grid = new Grid();
            int w = kind.width();
            for (int r = 3; r <= 12; r++) grid.restoreConstruction(new Road(kind, VERTICAL), r, 4);
            for (int c = 4 + w; c <= 15; c++) grid.restoreConstruction(new Road(kind, HORIZONTAL), 3, c);
            grid.restoreConstruction(new Residential(), 3, 16);
            grid.restoreConstruction(new Park(), 13, 4);
            grid.rebuildConnectionsAfterLoad();
            int load = grid.trafficAt(3, 12);
            assertTrue(load > 0);
            for (int r = 3; r < 3 + w; r++)
                for (int c = 4; c < 4 + w; c++) assertEquals(load, grid.trafficAt(r, c));
            grid.restoreConstruction(new Road(kind, HORIZONTAL), 3, 3);
            grid.rebuildConnectionsAfterLoad();
            assertNull(((Road) grid.getCell(3, 4).getConstruction()).bend());
            assertFalse(grid.roadsConnect(3, 3, 3, 4));
            assertEquals(0, grid.trafficAt(3, 12));
        }
    }
}
