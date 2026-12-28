package model;

import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;
import static org.junit.jupiter.api.Assertions.*;

class CasinoTest
{
    @Test
    void oneCellFromTick850AndPowerRequiredForIncome()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 3, 4);
        var early = new Controller(grid, new StandardPolicy(), 300000, 849, 0);
        assertThrows(IllegalStateException.class, () -> early.placeConstruction(ConstructionType.CASINO, 4, 4));
        var game = new Controller(grid, new StandardPolicy(), 300000, 850, 0);
        int upkeep = game.getMaintenance();
        game.placeConstruction(ConstructionType.CASINO, 4, 4);
        assertEquals(50000, game.getBudget());
        assertEquals(2, grid.getOccupiedCellCount());
        assertEquals(0, game.getEconomy());
        assertEquals(upkeep + 500, game.getMaintenance());
        game.placeConstruction(ConstructionType.POWER_PLANT, 2, 4);
        assertEquals(1, grid.activeCasinos());
        assertEquals(Casino.MIN, game.getEconomy());
        grid.updateOfOneTick();
        Gson gson = new Gson();
        var loaded = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
        assertEquals(ConstructionType.CASINO, loaded.getCellState(4,4).type());
        assertEquals(grid.getCell(4,4).getConstruction().getMoneyProduction(), loaded.getEconomy());
    }

    @Test
    void revenueIsDrawnOncePerPoweredTick()
    {
        var casino = new Casino();
        var plant = new PowerPlant();
        casino.connectToPowerPlant(plant);
        for (int i = 0; i < 100; i++)
        {
            casino.updateOfOneTick();
            int amount = casino.getMoneyProduction();
            assertTrue(amount >= 500 && amount <= 2000);
            assertEquals(amount, casino.getMoneyProduction());
        }
        plant.suspend();
        casino.updateOfOneTick();
        assertEquals(0, casino.getMoneyProduction());
        assertEquals(500, casino.getMaintenanceCost());
    }
}
