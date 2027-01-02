package model;

import Events.EventState;
import Events.EventType;
import Events.Strike;
import Events.Event;
import Events.EnergyCrisis;
import Events.EconomicBoom;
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
        // Anche per scioperare serve personale.
        for (int i = 0; i < shops; i++)
        {
            var home = new Residential();
            home.restoreState(40, 1, 1, 1, 0);
            grid.restoreConstruction(home, 3, i);
        }
        grid.rebuildConnectionsAfterLoad();
        for (int i = 0; i < shops; i++) assertTrue(grid.getCell(0,i).getConstruction().isPowered());
        City city = new City(grid, new StandardPolicy());
        city.decreaseGlobalHappiness(city.getGlobalHappiness() - happiness);
        return city;
    }

    @Test
    void closureAndReopeningUpdateCityHappinessImmediately()
    {
        City city = town(1, -5000);
        Commercial shop = (Commercial) grid.getCell(0, 0).getConstruction();
        int before = city.getGlobalHappiness();
        int contribution = shop.getHappinessImpact();
        assertEquals(150, contribution);
        Strike strike = new Strike(city, grid);
        strike.start();
        assertTrue(shop.isOnStrike());
        assertEquals(before - contribution, city.getGlobalHappiness());
        strike.end();
        assertFalse(shop.isOnStrike());
        assertEquals(before, city.getGlobalHappiness());
    }

    // Imposta la felicità effettiva, inclusa la perdita dovuta ai negozi già chiusi.
    private void setHappiness(City city, int target)
    {
        int penalty = city.saveHappinessState().penalty() + city.getGlobalHappiness() - target;
        city.restoreHappinessState(new City.HappinessState(penalty, false));
        assertEquals(target, city.getGlobalHappiness());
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
    void strikePersistsWhileUnhappyAndPausesIncomeAndGoodsWithoutLosingPartialWork()
    {
        City city = town(1, -5000);
        Commercial shop = (Commercial) grid.getCell(0,0).getConstruction();
        shop.restoreProductionTicks(1);
        var simulation = new Simulation(city, grid) {
            @Override Event createRandomEvent() { return null; }
        };
        var strike = new Strike(city, grid);
        strike.start();
        simulation.restoreEventState(EventState.capture(strike, 0, grid));
        int budget = city.getBudget();
        for (int i = 0; i < 5; i++)
        {
            assertEquals(-1, simulation.strikeTicksRemaining());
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
        assertTrue(shop.isOnStrike());
        city.restoreHappinessState(new City.HappinessState(0, false));
        simulation.updateOfOneTick();
        assertFalse(shop.isOnStrike());
        assertNull(simulation.getActiveEventType());
        assertEquals(50, city.getGlobalEconomy());
        shop.updateOfOneTick();
        assertTrue(shop.produceUnit());
        assertTrue(shop.getEconomyGrowthRate() > 1);
    }

    @Test
    void shopsReopenGraduallyAndCloseAgainIfHappinessWorsens()
    {
        City city = town(8, -15000);
        Strike strike = new Strike(city, grid);
        strike.start();
        assertEquals(6, EventState.capture(strike, 0, grid).involved().size());

        var original = EventState.capture(strike, 0, grid).involved();
        setHappiness(city, -10000);
        strike.updateOfOneTick();
        var remaining = EventState.capture(strike, 1, grid).involved();
        assertEquals(4, remaining.size());
        assertTrue(original.containsAll(remaining));

        setHappiness(city, -5000);
        strike.updateOfOneTick();
        assertEquals(2, EventState.capture(strike, 2, grid).involved().size());
        setHappiness(city, -15000);
        strike.updateOfOneTick();
        assertEquals(6, EventState.capture(strike, 3, grid).involved().size());
        assertFalse(strike.isFinished(100));

        city.restoreHappinessState(new City.HappinessState(0, false));
        strike.updateOfOneTick();
        assertTrue(strike.isFinished(4));
        assertTrue(EventState.capture(strike, 4, grid).involved().isEmpty());
    }

    @Test
    void ordinaryEventCanStartDuringStrikeButAnotherOrdinaryEventCannot()
    {
        City city = town(2, -5000);
        Simulation simulation = new Simulation(city, grid);
        Strike strike = new Strike(city, grid);
        strike.start();
        simulation.restoreEventState(EventState.capture(strike, 0, grid));
        EnergyCrisis crisis = new EnergyCrisis(city, grid) {
            @Override public void randomProbability() { setProbability(34); }
        };
        simulation.startEvent(crisis);
        assertTrue(simulation.isStrikeActive());
        assertTrue(simulation.hasOrdinaryEvent());
        assertEquals(EventType.ENERGY_CRISIS, simulation.getActiveEventType());
        EconomicBoom boom = new EconomicBoom(city, grid) {
            @Override public void randomProbability() { setProbability(21); }
        };
        simulation.startEvent(boom);
        assertEquals(EventType.ENERGY_CRISIS, simulation.getActiveEventType());

        for (int i = 0; i < 5; i++) simulation.updateOfOneTick();
        assertTrue(simulation.isStrikeActive());
        assertFalse(simulation.hasOrdinaryEvent());
        assertEquals(EventType.STRIKE, simulation.getActiveEventType());
        assertEquals(-1, simulation.strikeTicksRemaining());
    }

    @Test
    void strikeCanStartAutomaticallyDuringAnOrdinaryEvent()
    {
        City city = town(2, -5000);
        Simulation simulation = new Simulation(city, grid) {
            @Override Strike createStrike() {
                Strike strike = org.mockito.Mockito.spy(new Strike(city, grid));
                org.mockito.Mockito.doAnswer(call -> {
                    strike.setProbability(0);
                    return null;
                }).when(strike).randomProbability();
                return strike;
            }
            @Override Event createRandomEvent() { return null; }
        };
        EnergyCrisis crisis = new EnergyCrisis(city, grid) {
            @Override public void randomProbability() { setProbability(34); }
        };
        simulation.startEvent(crisis);
        assertFalse(simulation.isStrikeActive());

        simulation.updateOfOneTick();

        assertTrue(simulation.isStrikeActive());
        assertTrue(simulation.hasOrdinaryEvent());
        assertEquals(EventType.ENERGY_CRISIS, simulation.getActiveEventType());
        assertEquals(1, simulation.saveConcurrentStrikeState().involved().size());

        for (int i = 0; i < 4; i++) simulation.updateOfOneTick();
        assertFalse(simulation.hasOrdinaryEvent());
        assertTrue(simulation.isStrikeActive());
    }

    @Test
    void savingConcurrentEventsRestoresBothAndStrikeCanEndFirst(@TempDir Path temp) throws IOException
    {
        City city = town(3, -5000);
        Controller controller = new Controller(grid, new StandardPolicy());
        controller.restoreHappinessAndTerrorState(city.saveHappinessState(), null);
        controller.restoreEventState(new EventState(EventType.STRIKE, 2, null, -1, -1, false, 0,
                List.of(), List.of(new EnergyManager.Position(0, 1))));
        controller.restoreEventState(new EventState(EventType.ENERGY_CRISIS, 1, null, -1, -1, false, 0,
                List.of(), List.of()));
        var saves = new ProgressManager();
        String path = temp.resolve("concurrent-strike.json").toString();
        saves.saveGame(controller, path);
        Controller loaded = saves.loadGame(path);
        assertTrue(loaded.isStrikeActive());
        assertTrue(loaded.hasOrdinaryEvent());
        assertEquals(EventType.ENERGY_CRISIS, loaded.getActiveEventType());
        assertEquals(-1, loaded.getCellState(0,1).strikeTicks());
        assertEquals(1, loaded.getStrikingShopCount());

        loaded.restoreHappinessAndTerrorState(new City.HappinessState(0, false), null);
        loaded.updateOfOneTick();
        assertFalse(loaded.isStrikeActive());
        assertEquals(0, loaded.getStrikingShopCount());
        assertEquals(EventType.ENERGY_CRISIS, loaded.getActiveEventType());
    }

    @Test
    void saveKeepsExactTargetsAndDemolitionReassignsClosures(@TempDir Path temp) throws IOException
    {
        City city = town(3, -5000);
        var controller = new Controller(grid, new StandardPolicy());
        controller.restoreHappinessAndTerrorState(city.saveHappinessState(), null);
        controller.restoreEventState(new EventState(EventType.STRIKE, 0, null, -1, -1, false, 0,
                List.of(), List.of(new EnergyManager.Position(0, 1))));
        var saves = new ProgressManager();
        String path = temp.resolve("strike.json").toString();
        saves.saveGame(controller, path);
        var loaded = saves.loadGame(path);
        assertEquals(EventType.STRIKE, loaded.getActiveEventType());
        assertEquals(-1, loaded.getCellState(0,1).strikeTicks());
        assertEquals(0, loaded.getCellState(0,0).strikeTicks());
        assertEquals(0, loaded.getCellState(0,2).strikeTicks());
        assertEquals(controller.getEconomy(), loaded.getEconomy());
        loaded.removeConstruction(0,1);
        assertEquals(EventType.STRIKE, loaded.getActiveEventType());
        assertEquals(1, loaded.getStrikingShopCount());
        loaded.removeConstruction(0,0);
        loaded.removeConstruction(0,2);
        assertNull(loaded.getActiveEventType());
    }

    @Test
    void savingPreservesWhichShopReopensFirst()
    {
        City city = town(4, -15000);
        var game = new Controller(grid, new StandardPolicy());
        game.restoreHappinessAndTerrorState(city.saveHappinessState(), null);
        var order = List.of(new EnergyManager.Position(0, 3), new EnergyManager.Position(0, 2),
                new EnergyManager.Position(0, 0));
        game.restoreEventState(new EventState(EventType.STRIKE, 2, null, -1, -1, false, 0,
                List.of(), order));
        // Un evento già attivo evita un nuovo sorteggio casuale al tick di riapertura.
        game.restoreEventState(new EventState(EventType.ENERGY_CRISIS, 1, null, -1, -1, false, 0,
                List.of(), List.of()));
        var loaded = game.createProgress().restoreController();
        loaded.restoreHappinessAndTerrorState(new City.HappinessState(city.saveHappinessState().penalty() - 6000, false), null);
        loaded.updateOfOneTick();
        assertEquals(2, loaded.getStrikingShopCount());
        assertEquals(0, loaded.getCellState(0, 0).strikeTicks());
        assertEquals(-1, loaded.getCellState(0, 3).strikeTicks());
    }
}
