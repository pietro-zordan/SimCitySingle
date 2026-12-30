package model;

import Events.EventState;
import Events.EventType;
import Events.Strike;
import controller.Controller;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import policies.StandardPolicy;
import progress.ProgressManager;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StrikeTest
{
    private final Grid grid = new Grid();

    private City town(int shops, int happiness)
    {
        grid.restoreConstruction(new PowerPlant(), 2, 0);
        if (shops > 4) grid.restoreConstruction(new PowerPlant(), 2, 5);
        for (int i = 0; i < shops; i++)
        {
            grid.restoreConstruction(new Road(), 1, i);
            grid.restoreConstruction(new Commercial(Product.CLOTHING), 0, i);
        }
        grid.rebuildConnectionsAfterLoad();
        for (int i = 0; i < shops; i++) assertTrue(grid.getCell(0,i).getConstruction().isPowered());
        City city = new City(grid, new StandardPolicy());
        city.decreaseGlobalHappiness(city.getGlobalHappiness() - happiness);
        return city;
    }

    @Test
    void chanceAndClosuresIncreaseWithUnhappiness()
    {
        City city = town(8, 0);
        var strike = new Strike(city, grid);
        strike.setProbability(0);
        assertFalse(strike.canStart());
        int[] thresholds = {5000, 10000, 25000};
        int[] closed = {2, 4, 7};
        for (int i = 0; i < thresholds.length; i++)
        {
            city.decreaseGlobalHappiness(i == 2 ? 30000 : 5000);
            strike.setProbability(thresholds[i]);
            assertFalse(strike.canStart());
            strike.setProbability(thresholds[i] - 1);
            assertTrue(strike.canStart());
            strike.start();
            assertEquals(closed[i], EventState.capture(strike, 0, grid).involved().size());
            strike.end();
        }
    }

    @Test
    void onlyPoweredShopsCanGoOnStrike()
    {
        City city = town(2, -5000);
        var strike = new Strike(city, grid);
        Commercial first = (Commercial) grid.getCell(0,0).getConstruction();
        Commercial other = (Commercial) grid.getCell(0,1).getConstruction();
        other.disconnectFromPowerPlant();
        strike.start();
        assertTrue(first.isOnStrike());
        assertFalse(other.isOnStrike());
        strike.end();
        first.disconnectFromPowerPlant();
        assertFalse(strike.canStart());
    }

    @Test
    void threeTicksPauseIncomeGrowthAndGoodsWithoutLosingPartialWork()
    {
        City city = town(1, -5000);
        Commercial shop = (Commercial) grid.getCell(0,0).getConstruction();
        shop.restoreProductionTicks(1);
        var simulation = new Simulation(city, grid);
        var strike = new Strike(city, grid);
        strike.start();
        simulation.restoreEventState(EventState.capture(strike, 0, grid));
        int budget = city.getBudget();
        for (int i = 3; i > 0; i--)
        {
            assertEquals(i, simulation.strikeTicksRemaining());
            assertEquals(0, city.getGlobalEconomy());
            assertTrue(shop.isPowered());
            assertEquals(0, shop.getPollutionImpact());
            simulation.updateOfOneTick();
            budget -= city.getMaintenance();
            assertEquals(budget, city.getBudget());
            assertEquals(1, shop.getProductionTicks());
            assertEquals(0, simulation.stockOf(Product.CLOTHING));
            assertEquals(1.0, shop.getEconomyGrowthRate());
        }
        assertFalse(shop.isOnStrike());
        assertNull(simulation.getActiveEventType());
        assertEquals(50, city.getGlobalEconomy());
        shop.updateOfOneTick();
        assertTrue(shop.produceUnit());
        assertTrue(shop.getEconomyGrowthRate() > 1);
    }

    @Test
    void saveKeepsExactTargetsAndTimeAndDemolitionEndsLastClosure(@TempDir Path temp) throws IOException
    {
        town(3, -5000);
        var controller = new Controller(grid, new StandardPolicy());
        controller.restoreEventState(new EventState(EventType.STRIKE, 0, null, -1, -1, false, 0,
                List.of(), List.of(new EnergyManager.Position(0, 1))));
        controller.updateOfOneTick();
        var saves = new ProgressManager();
        String path = temp.resolve("strike.json").toString();
        saves.saveGame(controller, path);
        var loaded = saves.loadGame(path);
        assertEquals(EventType.STRIKE, loaded.getActiveEventType());
        assertEquals(2, loaded.getCellState(0,1).strikeTicks());
        assertEquals(0, loaded.getCellState(0,0).strikeTicks());
        assertEquals(0, loaded.getCellState(0,2).strikeTicks());
        assertEquals(controller.getEconomy(), loaded.getEconomy());
        loaded.updateOfOneTick();
        assertEquals(1, loaded.getCellState(0,1).strikeTicks());
        loaded.removeConstruction(0,1);
        assertNull(loaded.getActiveEventType());
    }
}
