package model;

import Events.Strike;
import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;

import static org.junit.jupiter.api.Assertions.*;

class WorkforceTest
{
    private final Grid grid = new Grid();
    private final PowerPlant plant = new PowerPlant();
    private final Commercial shop = new Commercial(Product.CLOTHING);
    private final Industrial factory = new Industrial();

    private Residential home(int residents, int column)
    {
        var house = new Residential();
        house.restoreState(residents, 1, 1, 1, 0);
        grid.restoreConstruction(house, 3, column);
        return house;
    }

    private City town()
    {
        grid.restoreConstruction(plant, 2, 2);
        grid.restoreConstruction(shop, 1, 2);
        grid.restoreConstruction(factory, 2, 1);
        grid.rebuildConnectionsAfterLoad();
        assertTrue(shop.isPowered());
        assertTrue(factory.isPowered());
        return new City(grid, new StandardPolicy());
    }

    @Test
    void emptyCityPaysMaintenanceButCannotProduceOrStrike()
    {
        City city = town();
        city.decreaseGlobalHappiness(10000);
        var strike = new Strike(city, grid);
        strike.setProbability(0);
        assertFalse(strike.canStart());
        int before = city.getBudget();
        var game = new Simulation(city, grid);
        for (int tick = 0; tick < 3; tick++) game.updateOfOneTick();
        assertEquals(0, city.getGlobalEconomy());
        assertEquals(0, shop.getPollutionImpact() + factory.getPollutionImpact());
        assertEquals(0, game.stockOf(Product.CLOTHING));
        assertEquals(1, factory.getEconomyGrowthRate());
        assertEquals(before - 3 * city.getMaintenance(), city.getBudget());
    }

    @Test
    void proportionalSharesApplyToIncomePollutionAndGoods()
    {
        home(50, 1);
        home(50, 2);
        home(4, 3);
        City city = town();
        factory.refreshProduction();
        shop.refreshProduction();
        city.refreshStatistics();
        assertEquals(80, factory.getWorkers());
        assertEquals(24, shop.getWorkers());
        assertEquals(136, factory.getMoneyProduction());
        assertEquals(40, shop.getMoneyProduction());
        assertEquals(176, city.getGlobalEconomy());
        assertEquals(480, factory.getPollutionImpact());
        assertEquals(120, shop.getPollutionImpact());
        var trade = new PortTrade();
        for (int i = 0; i < 5; i++) trade.produce(shop);
        assertEquals(2, trade.stockOf(Product.CLOTHING));
    }

    @Test
    void everyCitizenIsCountedExactlyOnceEvenWhenSharesAreFractional()
    {
        home(50, 1);
        home(50, 2);
        home(50, 3);
        City city = town();
        for (int population = 150; population >= 0; population--)
        {
            city.refreshStatistics();
            int staffed = shop.getWorkers() + factory.getWorkers();
            assertEquals(Math.min(population, 130), staffed);
            assertEquals(population, staffed + city.getGlobalUnemployed());
            assertEquals(130 - staffed, city.getGlobalVacantJobs());
            assertEquals(Math.max(0, population - 130), city.getGlobalUnemployed());
            assertEquals(Math.round(staffed * 30f / 130), shop.getWorkers());
            grid.removeResidents(1);
        }
    }

    @Test
    void reassignmentAfterBlackoutAndStrikeUsesNoExtraTick()
    {
        home(26, 2);
        City city = town();
        shop.setOnStrike(true);
        city.refreshStatistics();
        assertEquals(6, shop.getWorkers());
        assertEquals(20, factory.getWorkers());
        assertEquals(104, city.getGlobalVacantJobs());
        assertEquals(0, shop.getMoneyProduction());
        shop.setOnStrike(false);
        factory.disconnectFromPowerPlant();
        city.refreshStatistics();
        assertEquals(0, factory.getWorkers());
        assertEquals(26, shop.getWorkers());
        assertEquals(4, city.getGlobalVacantJobs());
        assertEquals(0, city.getGlobalUnemployed());
        factory.connectToPowerPlant(plant);
        city.refreshStatistics();
        assertEquals(20, factory.getWorkers());
        assertEquals(34, factory.getMoneyProduction());
        assertEquals(1, factory.getEconomyGrowthRate());
        assertEquals(6, shop.getWorkers());
        assertEquals(104, city.getGlobalVacantJobs());
    }

    @Test
    void currentTickUsesUpdatedPopulationAndLossOfLastHomeStopsIncomeImmediately()
    {
        home(12, 2);
        City city = town();
        city.updateOfOneTick();
        assertEquals(13, city.getGlobalPopulation());
        assertEquals(3, shop.getWorkers());
        assertEquals(10, factory.getWorkers());
        assertEquals(22, city.getGlobalEconomy());
        grid.removeResidents(13);
        city.refreshStatistics();
        assertEquals(0, city.getGlobalEconomy());
        assertFalse(shop.produceUnit());
    }

    @Test
    void losingTheLastResidentsBetweenTicksEndsTheStrikeAndUpdatesBothBadges()
    {
        home(40, 2);
        town();
        var game = new Controller(grid, new StandardPolicy());
        game.restoreHappinessAndTerrorState(new City.HappinessState(5000, false), null);
        game.restoreEventState(new Events.EventState(Events.EventType.STRIKE, 1, null, -1, -1, false, 0,
                java.util.List.of(), java.util.List.of(new EnergyManager.Position(1, 2))));
        assertTrue(game.isStrikeActive());
        assertEquals(40, game.registerCruiseWreck());
        assertFalse(game.isStrikeActive());
        assertTrue(game.getCellState(1, 2).unstaffed());
        assertTrue(game.getCellState(2, 1).unstaffed());
        assertEquals(0, game.getEconomy());
    }

    @Test
    void saveRestoresPartialWorkAndDoesNotScaleIncomeTwice()
    {
        home(50, 1);
        home(15, 2);
        town();
        var game = new Controller(grid, new StandardPolicy());
        shop.refreshProduction();
        factory.refreshProduction();
        assertFalse(shop.produceUnit());
        assertEquals(15, shop.getPartialWork());
        var gson = new Gson();
        var save = gson.fromJson(gson.toJson(game.createProgress()), Progress.class);
        var restored = save.restoreController();
        assertEquals(110, restored.getEconomy());
        assertEquals(0, restored.getUnemployed());
        assertEquals(65, restored.getVacantJobs());
        var industry = restored.getCellState(2, 1);
        assertEquals(50, industry.workers());
        assertEquals(100, industry.jobs());
        assertEquals(50, industry.staffingPercent());
        var store = restored.getCellState(1, 2);
        assertEquals(15, store.workers());
        assertEquals(30, store.jobs());
        var restoredShop = (Commercial) save.restoreGrid().getCell(1, 2).getConstruction();
        assertEquals(15, restoredShop.getPartialWork());
        restoredShop.assignWorkers(15);
        assertFalse(restoredShop.produceUnit());
        assertFalse(restoredShop.produceUnit());
        assertTrue(restoredShop.produceUnit());
    }
}
