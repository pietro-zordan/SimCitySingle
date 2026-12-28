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
        assertEquals(Casino.REVENUE, game.getEconomy());
        Gson gson = new Gson();
        var loaded = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
        assertEquals(ConstructionType.CASINO, loaded.getCellState(4,4).type());
        assertEquals(Casino.REVENUE, loaded.getEconomy());
    }

    @Test
    void crimeIncreasesEvenInARichCityButHasACeiling()
    {
        assertEquals(0.25, CrimeManager.crimeProbability(10000, 0));
        assertEquals(0.30, CrimeManager.crimeProbability(10000, 1), 1e-9);
        assertEquals(0.40, CrimeManager.crimeProbability(10000, 9));
    }
}
