package model;

import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;
import static org.junit.jupiter.api.Assertions.*;
import static model.ConstructionType.STADIUM;

class StadiumTest
{
    private Grid plot()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 3, 4);
        return grid;
    }

    @Test
    void checksTickPriceAndWholeSiteBeforeCharging()
    {
        Grid grid = plot();
        Controller early = new Controller(grid, new StandardPolicy(), 150000, 649, 0);
        assertThrows(IllegalStateException.class, () -> early.placeConstruction(STADIUM, 5, 5));
        Controller poor = new Controller(grid, new StandardPolicy(), 149999, 650, 0);
        assertThrows(IllegalStateException.class, () -> poor.placeConstruction(STADIUM, 5, 5));
        Controller game = new Controller(grid, new StandardPolicy(), 160000, 650, 0);
        assertThrows(IllegalStateException.class, () -> game.placeConstruction(STADIUM, 7, 5));
        assertThrows(IllegalStateException.class, () -> game.placeConstruction(STADIUM, 4, 5));
        grid.reserveCellForReconstruction(6, 6);
        assertThrows(IllegalStateException.class, () -> game.placeConstruction(STADIUM, 5, 5));
        assertEquals(1, grid.getOccupiedCellCount());
        assertEquals(160000, game.getBudget());
        grid.releaseCellFromReconstruction(6, 6);
        game.placeConstruction(STADIUM, 5, 5);
        assertEquals(10000, game.getBudget());
        assertEquals(10, grid.getOccupiedCellCount());
        assertEquals(2, grid.getConstructions().size());
        grid.placeConstruction(new PowerPlant(), 2, 4);
        grid.placeConstruction(new ConstructionCompany(), 3, 5);
        game.removeConstructionByPlayer(4, 6);
        assertEquals(3, grid.getOccupiedCellCount());
    }

    @Test
    void opensAndEarnsOnceOnFifthTickThenEdgeImpactRemovesAll()
    {
        Grid grid = plot();
        City city = new City(grid, new StandardPolicy(), 200000);
        Stadium stadium = new Stadium();
        city.placeConstruction(stadium, 5, 5);
        for (int i = 0; i < 5; i++)
        {
            assertEquals(i, stadium.work());
            assertEquals(0, city.getGlobalHappiness());
            assertEquals(0, city.getGlobalPollution());
            assertEquals(0, city.getGlobalEconomy());
            city.updateOfOneTick();
        }
        assertEquals(50140, city.getBudget());
        assertEquals(3000, city.getGlobalHappiness());
        assertEquals(Stadium.POLLUTION + 10, city.getGlobalPollution()); // accesso unico al 120%
        city.updateOfOneTick();
        assertEquals(150, city.getGlobalEconomy());
        grid.destroyArea(7, 7, 1);
        assertEquals(1, grid.getOccupiedCellCount());
        city.updateOfOneTick();
        assertEquals(0, city.getGlobalEconomy());
    }

    @Test
    void saveRestoresOneSharedBuildingAndItsWork()
    {
        Grid grid = plot();
        Controller game = new Controller(grid, new StandardPolicy(), 200000, 650, 0);
        game.placeConstruction(STADIUM, 5, 5);
        grid.updateOfOneTick();
        grid.updateOfOneTick();
        Gson gson = new Gson();
        var loaded = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
        for (int r = 4; r <= 6; r++)
            for (int c = 4; c <= 6; c++)
                assertEquals(new Stadium.Section(r - 4, c - 4, 2), loaded.getCellState(r, c).stadium());
        loaded.removeConstruction(6, 4);
        assertTrue(loaded.getCellState(4, 6).empty());
        assertEquals(50000, loaded.getBudget());
    }
}
