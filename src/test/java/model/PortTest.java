package model;

import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;

import static model.ConstructionType.PORT;
import static org.junit.jupiter.api.Assertions.*;

class PortTest
{
    private Controller game(int tick, int budget)
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 0, 5);
        return new Controller(grid, new StandardPolicy(), budget, tick, 0);
    }

    @Test
    void costs75000FromTick400OnlyOnCoastWithRoad()
    {
        Controller early = game(399, 90000);
        assertFalse(early.isConstructionUnlocked(PORT));
        assertThrows(IllegalStateException.class, () -> early.placeConstruction(PORT, 0, 6));
        Controller poor = game(400, 74999);
        assertThrows(IllegalStateException.class, () -> poor.placeConstruction(PORT, 0, 6));
        Controller game = game(400, 90000);
        assertTrue(game.isConstructionUnlocked(PORT));
        assertThrows(IllegalStateException.class, () -> game.placeConstruction(PORT, 1, 5));
        assertThrows(IllegalStateException.class, () -> game.placeConstruction(PORT, 0, 10));
        assertEquals(90000, game.getBudget());
        assertEquals(PORT, game.placeConstruction(PORT, 0, 6).type());
        assertEquals(15000, game.getBudget());
        Gson gson = new Gson();
        Controller loaded = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
        assertEquals(PORT, loaded.getCellState(0, 6).type());
        assertEquals(15000, loaded.getBudget());
        loaded.removeConstruction(0, 6);
        assertTrue(loaded.getCellState(0, 6).empty());
    }

    @Test
    void fourShoresAndCornersAllowPortsWithoutExtraIncome()
    {
        for (int[] pos : new int[][]{{0,0},{0,10},{10,19},{19,19},{19,3},{12,0}})
        {
            Grid grid = new Grid();
            int row = pos[0], col = pos[1];
            grid.placeConstruction(new Road(), row, col == 0 ? 1 : col - 1);
            Port port = new Port();
            grid.placeConstruction(port, row, col);
            assertSame(port, grid.getCell(row, col).getConstruction());
            port.updateOfOneTick();
            assertEquals(0, port.getMoneyProduction());
            assertEquals(250, port.getMaintenanceCost());
        }
    }

    @Test
    void expansionKeepsEachPortOnTheCoastAndPreservesOccupancy()
    {
        Grid grid = new Grid();
        for (int row = 0; row < 20; row++)
        {
            for (int col = 0; col < 20; col++)
            {
                if (row == 19 || col == 19) grid.restoreConstruction(new Port(), row, col);
                else grid.restoreConstruction(new Road(), row, col);
            }
        }
        assertTrue(grid.expandIfNeeded());
        assertEquals(400, grid.getOccupiedCellCount());
        assertEquals(39, grid.getConstructions().stream().filter(c -> c instanceof Port).count());
        for (int n = 1; n < 19; n++)
        {
            assertTrue(grid.getCell(n, 19).isEmpty());
            assertTrue(grid.getCell(19, n).isEmpty());
            assertInstanceOf(Port.class, grid.getCell(n, 29).getConstruction());
            assertInstanceOf(Port.class, grid.getCell(29, n).getConstruction());
        }
        assertInstanceOf(Port.class, grid.getCell(29, 29).getConstruction());
    }

    @Test
    void automaticExpansionPreservesTheQueueAndInsuranceEvenAcrossASave()
    {
        Grid grid = new Grid();
        for (int i = 0; i < 395; i++)
            grid.restoreConstruction(i == 389 || i == 19 || i == 380 || i == 4 || i == 60
                    ? new Port() : new Road(), i / 20, i % 20);
        Controller game = new Controller(grid, new StandardPolicy(), 100000, 900, 0);
        Port south = (Port) grid.getCell(19, 9).getConstruction();
        south.setTsunamiInsured(true);
        var first = game.approachPort(19, 9);
        var second = game.approachPort(19, 9);
        south.markPaid();

        assertEquals(PORT, game.placeConstruction(PORT, 19, 15).type());
        assertEquals(25000, game.getBudget());
        assertEquals(396, grid.getOccupiedCellCount());
        assertTrue(grid.getCell(19, 9).isEmpty());
        assertTrue(grid.getCell(19, 15).isEmpty());
        assertSame(south, grid.getCell(29, 9).getConstruction());
        assertSame(first, game.cargoAt(29, 9).first());
        assertSame(second, game.cargoAt(29, 9).waiting());
        assertTrue(game.cargoAt(29, 9).paid());
        assertTrue(south.isTsunamiInsured());
        assertEquals(2, south.saveArrivalTicks().size());
        for (int[] pos : new int[][]{{0,29}, {29,0}, {0,4}, {3,0}, {29,15}})
            assertEquals(PORT, game.getCellState(pos[0], pos[1]).type());

        var gson = new Gson();
        var loaded = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
        assertEquals(30, loaded.getNumberOfRows());
        assertEquals(south.cargo(), loaded.cargoAt(29, 9));
        loaded.leavePort(29, 9, loaded.cargoAt(29, 9).first());
        assertEquals(second, loaded.cargoAt(29, 9).first());
    }

    @Test
    void oldFullSaveAndReconstructionMovePortsOnlyAfterRestoringTheCity()
    {
        Grid grid = new Grid();
        for (int i = 0; i < 396; i++) grid.restoreConstruction(new Road(), i / 20, i % 20);
        var game = new Controller(grid, new StandardPolicy(), 100000, 900, 0);
        game.restoreTsunamiReconstruction(java.util.List.of(new ReconstructionEntry(new Port(), 19, 19)), "DOWN");
        var restored = game.createProgress().restoreGrid();
        assertEquals(20, restored.getNumberOfRows());
        var city = new City(restored, new StandardPolicy(), 100000);
        var insurance = new InsuranceManager(city, restored);
        Port pier = new Port();
        insurance.restorePendingReconstruction(java.util.List.of(new ReconstructionEntry(pier, 19, 19)), "DOWN");
        assertFalse(restored.expandIfNeeded());
        insurance.updateReconstruction();
        assertSame(pier, restored.getCell(29, 29).getConstruction());
        assertTrue(restored.getCell(19, 19).isEmpty());

        grid.restoreConstruction(new Port(), 19, 19);
        var full = new Controller(grid, new StandardPolicy(), 100000, 900, 0);
        var expanded = full.createProgress().restoreController();
        assertEquals(30, expanded.getNumberOfRows());
        assertEquals(PORT, expanded.getCellState(29,29).type());
    }
}
