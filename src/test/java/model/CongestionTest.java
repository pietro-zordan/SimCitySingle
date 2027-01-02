package model;

import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CongestionTest
{
    private final Grid grid = new Grid();
    private final PowerPlant plant = new PowerPlant();

    private Residential home(int row, int column)
    {
        Residential home = new Residential();
        home.restoreState(50, 1, 1, 1, 0);
        home.connectToPowerPlant(plant);
        grid.restoreConstruction(home, row, column);
        return home;
    }

    private Industrial factory(int row, int column)
    {
        Industrial factory = new Industrial();
        factory.connectToPowerPlant(plant);
        factory.refreshProduction();
        grid.restoreConstruction(factory, row, column);
        return factory;
    }

    @Test
    void queueLengthUsesCapacityAndStopsAtEightSections()
    {
        int[] loads = { 60, 61, 85, 86, 100, 101, 150, 151, 200, 201, 500 };
        int[] ranges = { 0, 1, 1, 2, 2, 4, 4, 6, 6, 8, 8 };
        for (int i = 0; i < loads.length; i++)
        {
            assertEquals(ranges[i], RoadQueues.reach(loads[i], 100));
            assertEquals(ranges[i], RoadQueues.reach(loads[i] * 8, 800));
        }
    }

    @Test
    void approachesSlowDownInOneDirectionWithoutCreatingTrips()
    {
        for (int c = 1; c <= 16; c++) grid.restoreConstruction(new Road(), 5, c);
        grid.restoreConstruction(new Port(), 4, 8);
        assertEquals(150, grid.trafficAt(5, 8));
        for (int d = 1; d <= 5; d++)
        {
            int pressure = d == 5 ? 0 : 150 - 18 * d;
            assertEquals(0, grid.trafficAt(5, 8 - d));
            assertEquals(new RoadQueues(0, pressure, 0, 0), grid.queuesAt(5, 8 - d));
            assertEquals(new RoadQueues(0, 0, 0, pressure), grid.queuesAt(5, 8 + d));
        }
        var a = new EnergyManager.Position(5, 6);
        var b = new EnergyManager.Position(5, 7);
        assertEquals(Traffic.Level.JAM, grid.routeTraffic(List.of(a, b)));
        assertEquals(Traffic.Level.FREE, grid.routeTraffic(List.of(b, a)));
        grid.setTrafficEnabled(false);
        assertEquals(RoadQueues.NONE, grid.queuesAt(5, 6));
        grid.setTrafficEnabled(true);
        assertEquals(114, grid.queuesAt(5, 6).east());
        grid.removeConstruction(4, 8);
        assertEquals(RoadQueues.NONE, grid.queuesAt(5, 6));
    }

    @Test
    void aQueueFollowsBendsAndWeakensAfterAJunction()
    {
        for (int c = 5; c <= 8; c++) grid.restoreConstruction(new Road(), 5, c);
        grid.restoreConstruction(new Road(), 6, 5);
        grid.restoreConstruction(new Port(), 4, 8);
        assertEquals(78, grid.queuesAt(6, 5).north());
        assertEquals(96, grid.queuesAt(5, 5).east());
        grid.restoreConstruction(new Road(), 4, 5);
        assertEquals(69, grid.queuesAt(6, 5).north());
        assertEquals(69, grid.queuesAt(4, 5).south());
        assertEquals(96, grid.queuesAt(5, 5).east());
        grid.restoreConstruction(new Road(), 7, 5);
        assertEquals(RoadQueues.NONE, grid.queuesAt(7, 5));
        grid.restoreConstruction(new Road(), 7, 8);
        assertEquals(RoadQueues.NONE, grid.queuesAt(7, 8));
    }

    @Test
    void aWiderRoadAbsorbsTheQueueAndOverlappingQueuesDoNotAddUp()
    {
        for (int c = 1; c <= 18; c++)
            grid.restoreConstruction(new Road(c == 9 ? Road.Kind.FOUR_LANES : Road.Kind.CLASSIC), 5, c);
        grid.restoreConstruction(new Port(), 4, 8);
        assertEquals(RoadQueues.NONE, grid.queuesAt(5, 9));
        assertEquals(RoadQueues.NONE, grid.queuesAt(5, 10));
        grid.restoreConstruction(new Port(), 6, 8);
        assertEquals(220, grid.queuesAt(5, 7).east());
        grid.restoreConstruction(new Port(), 4, 6);
        assertEquals(new RoadQueues(0, 220, 0, 132), grid.queuesAt(5, 7));
        assertEquals(220, grid.queuesAt(5, 7).peak());
    }

    @Test
    void longQueueCountsOnlyOnceAndOtherDistrictIsUnaffected()
    {
        for (int col = 1; col <= 5; col++) grid.restoreConstruction(new Road(), 2, col);
        var house = home(1, 1);
        home(3, 1);
        var industrial = factory(1, 5);
        grid.restoreConstruction(new Road(), 9, 9);
        var other = factory(9, 10);
        // Il secondo quartiere ha abbastanza residenti per la sua fabbrica.
        home(8, 8);
        home(10, 10);
        City city = new City(grid, new StandardPolicy());
        assertEquals(110, grid.trafficAt(2, 3));
        assertEquals(25, grid.trafficImpact(industrial).loss());
        assertEquals(0, grid.trafficImpact(other).loss());
        assertEquals(50, grid.trafficImpact(house).unhappiness());
        assertEquals(-500, city.getGlobalHappiness());
        assertEquals(1250, city.getGlobalPollution());
        assertEquals(298, city.getGlobalEconomy());
        int before = city.getBudget();
        city.updateOfOneTick();
        assertEquals(before + 298 - city.getMaintenance(), city.getBudget());
        assertEquals(170, industrial.getMoneyProduction());
        for (int col = 1; col <= 5; col++) city.placeConstruction(new Road(Road.Kind.FOUR_LANES), 2, col);
        assertEquals(340, city.getGlobalEconomy());
        assertEquals(-400, city.getGlobalHappiness());
        assertEquals(1200, city.getGlobalPollution());
    }

    @Test
    void parallelRoutesChargeOnlyTheirShareOfTrips()
    {
        // Due percorsi da 160 viaggi totali, ripartiti 1:2,5. Solo il primo si blocca aggiungendo un porto.
        grid.restoreConstruction(new Road(Road.Kind.SIX_LANES), 2, 2);
        grid.restoreConstruction(new Road(), 2, 3);
        grid.restoreConstruction(new Road(Road.Kind.FOUR_LANES), 3, 2);
        grid.restoreConstruction(new Road(Road.Kind.SIX_LANES), 3, 3);
        home(1, 2);
        home(2, 1);
        var industry = factory(4, 3);
        factory(3, 4);
        assertEquals(46, grid.trafficAt(2, 3));
        assertEquals(114, grid.trafficAt(3, 2));
        assertEquals(0, grid.trafficImpact(industry).loss());
        grid.restoreConstruction(new Port(), 1, 3);
        assertTrue(grid.trafficAt(2, 3) > 150); // Il porto attira anche i residenti.
        assertEquals(14, grid.trafficImpact(industry).loss());
    }

    @Test
    void closuresBlackoutsAndReopeningRecalculateWithoutAdvancingTime()
    {
        grid.restoreConstruction(new Road(), 2, 2);
        var shop = new Commercial();
        shop.connectToPowerPlant(plant);
        grid.restoreConstruction(shop, 2, 3);
        var house = home(1, 2);
        City city = new City(grid, new StandardPolicy());
        assertEquals(50, grid.trafficAt(2, 2));
        shop.setOnStrike(true);
        city.refreshStatistics();
        assertEquals(30, grid.trafficAt(2, 2));
        house.decreasePopulationBy(40);
        city.refreshStatistics();
        assertEquals(6, grid.trafficAt(2, 2));
        shop.setOnStrike(false);
        plant.suspend();
        city.refreshStatistics();
        assertEquals(7, grid.trafficAt(2, 2));
        plant.resume();
        city.refreshStatistics();
        assertEquals(10, shop.getWorkers());
        assertEquals(13, grid.trafficAt(2, 2)); // 6 dai residenti e 7 dal negozio a un terzo.
    }

    @Test
    void matchTrafficIsTemporaryAndDoesNotBookAnExtraTick()
    {
        var stadium = new Stadium();
        stadium.restoreWork(Stadium.BUILD_TICKS);
        grid.restoreConstruction(stadium, 4, 4);
        grid.restoreConstruction(new Road(Road.Kind.FOUR_LANES), 2, 4);
        var game = new Controller(grid, new StandardPolicy());
        int money = game.getBudget();
        assertEquals(120, game.getCellState(2, 4).traffic());
        assertTrue(game.matchCalendar().startFriendly(true));
        game.syncMatchTraffic();
        assertEquals(360, game.getCellState(2, 4).traffic());
        assertEquals(360, game.createProgress().restoreController().getCellState(2, 4).traffic());
        game.matchCalendar().skipMatch();
        game.syncMatchTraffic();
        assertEquals(120, game.getCellState(2, 4).traffic());
        assertEquals(money, game.getBudget());
    }

    @Test
    void freightDelayIsSavedAndNeverChargesTwice()
    {
        grid.restoreConstruction(new Port(), 0, 3);
        grid.restoreConstruction(new Road(), 1, 3);
        var game = new Controller(grid, new StandardPolicy(), 100000, 420, 0);
        game.restoreTrade(new PortTrade.State(Map.of(Product.CLOTHING, 150L, Product.FURNITURE, 150L,
                Product.GROCERIES, 150L), List.of()));
        var order = game.approachPort(0, 3);
        assertFalse(game.deliverCargo(0, 3, order));
        assertEquals(421, game.cargoAt(0, 3).readyTick());
        var waiting = game.approachPort(0, 3);
        assertTrue(game.cancelCargo(0, 3, waiting));
        var gson = new Gson();
        var loaded = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
        var first = loaded.cargoAt(0, 3).first();
        assertEquals(421, loaded.cargoAt(0, 3).readyTick());
        assertFalse(loaded.deliverCargo(0, 3, first));
        assertEquals(100000, loaded.getBudget());
        var port = new Port();
        port.restoreCargo(loaded.cargoAt(0, 3));
        assertTrue(port.readyForDelivery(first, 421, 1));
        assertTrue(port.readyForDelivery(first, 422, 1));
        port.markPaid();
        assertFalse(port.readyForDelivery(first, 422, 1));
    }

    @Test
    void directTrafficQueriesSeeChangesBetweenTicks()
    {
        grid.restoreConstruction(new Road(), 2, 2);
        grid.restoreConstruction(plant, 4, 2);
        var shop = new Commercial();
        shop.connectToPowerPlant(plant);
        grid.restoreConstruction(shop, 2, 3);
        var house = home(1, 2);
        assertEquals(50, grid.trafficAt(2, 2));
        shop.setOnStrike(true);
        assertEquals(30, grid.trafficAt(2, 2));
        house.decreasePopulationBy(40);
        assertEquals(6, grid.trafficAt(2, 2));
        plant.suspend();
        assertEquals(2, grid.trafficAt(2, 2));
        plant.resume();
        shop.setOnStrike(false);
        assertEquals(26, grid.trafficAt(2, 2));
    }
}
