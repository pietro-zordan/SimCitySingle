package model;

import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static model.Product.*;
import static org.junit.jupiter.api.Assertions.*;

class PortTradeTest
{
    private Controller reload(Controller game)
    {
        var gson = new Gson();
        return gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
    }

    private Commercial poweredShop(Product product)
    {
        var shop = new Commercial(product);
        shop.connectToPowerPlant(new PowerPlant());
        return shop;
    }

    private void addWorkers(Grid grid, int column)
    {
        var home = new Residential();
        home.restoreState(50, 1, 1, 1, 0);
        grid.restoreConstruction(home, 1, column);
    }

    @Test
    void shopsPauseProductionDuringBlackoutsAndResumeWithoutBacklog()
    {
        var grid = new Grid();
        var plant = new PowerPlant();
        grid.restoreConstruction(plant, 2, 2);
        addWorkers(grid, 2);
        grid.restoreConstruction(new Commercial(GROCERIES), 2, 3);
        grid.restoreConstruction(new Commercial(CLOTHING), 9, 9);
        var game = new Controller(grid, new StandardPolicy(), 100000, 0, 0);
        game.updateOfOneTick();
        assertEquals(0, game.stockOf(GROCERIES));
        plant.suspend();
        game.updateOfOneTick();
        assertEquals(0, game.stockOf(GROCERIES));
        plant.resume();
        game.updateOfOneTick();
        assertEquals(1, game.stockOf(GROCERIES));
        assertEquals(0, game.stockOf(CLOTHING));
    }

    @Test
    void poweredShopsKeepTheirSpecializationAndStock()
    {
        var grid = new Grid();
        grid.restoreConstruction(new PowerPlant(), 2, 2);
        addWorkers(grid, 1);
        addWorkers(grid, 2);
        grid.restoreConstruction(new Commercial(CLOTHING), 4, 1);
        grid.restoreConstruction(new Commercial(CLOTHING), 4, 2);
        grid.restoreConstruction(new Commercial(FURNITURE), 4, 3);
        var game = new Controller(grid, new StandardPolicy(), 100000, 0, 0);
        game.updateOfOneTick();
        assertEquals(0, game.stockOf(CLOTHING));
        assertEquals(0, game.stockOf(FURNITURE));
        assertEquals(0, game.stockOf(GROCERIES));
        var loaded = reload(game);
        assertEquals(CLOTHING, loaded.getCellState(4, 1).product());
        assertEquals(FURNITURE, loaded.getCellState(4, 3).product());
        loaded.updateOfOneTick();
        assertEquals(2, loaded.stockOf(CLOTHING));
        assertEquals(1, loaded.stockOf(FURNITURE));
        assertEquals(2, reload(loaded).stockOf(CLOTHING));
    }

    @Test
    void fullWarehousePausesOnlyThatProductAndKeepsLegacySurplus()
    {
        var trade = new PortTrade();
        trade.restore(new PortTrade.State(Map.of(CLOTHING, 200L, FURNITURE, 149L), List.of()));
        var clothes = poweredShop(CLOTHING);
        var furniture = poweredShop(FURNITURE);
        for (int i = 0; i < 12; i++)
        {
            trade.produce(clothes);
            trade.produce(furniture);
        }
        assertEquals(200, trade.stockOf(CLOTHING));
        assertEquals(150, trade.stockOf(FURNITURE));
        var port = new Port();
        var order = new PortTrade.Order(Map.of(CLOTHING, 100));
        port.enqueue(order);
        assertTrue(trade.deliver(port, order, new City(new Grid(), new StandardPolicy(), 0)));
        trade.produce(clothes);
        assertEquals(100, trade.stockOf(CLOTHING));
        trade.produce(clothes);
        assertEquals(101, trade.stockOf(CLOTHING));
    }

    @Test
    void mixedOrderTakesNothingUntilEveryItemIsAvailable()
    {
        var trade = new PortTrade();
        var city = new City(new Grid(), new StandardPolicy(), 1500);
        var dock = new Port();
        var first = new PortTrade.Order(Map.of(CLOTHING, 20, FURNITURE, 30));
        var next = new PortTrade.Order(Map.of(CLOTHING, 30));
        dock.enqueue(first);
        dock.enqueue(next);
        trade.restore(new PortTrade.State(Map.of(CLOTHING, 20L, FURNITURE, 20L), List.of()));
        assertFalse(trade.deliver(dock, first, city));
        assertFalse(trade.deliver(dock, next, city));
        assertEquals(20, trade.stockOf(CLOTHING));
        assertEquals(20, trade.stockOf(FURNITURE));
        assertEquals(1500, city.getBudget());
        var furniture = poweredShop(FURNITURE);
        for (int i = 0; i < 20; i++) trade.produce(furniture);
        assertTrue(trade.deliver(dock, first, city));
        assertFalse(trade.deliver(dock, first, city));
        assertEquals(0, trade.stockOf(CLOTHING));
        assertEquals(0, trade.stockOf(FURNITURE));
        assertEquals(5500, city.getBudget());
        dock.depart(first);
        assertSame(next, dock.cargo().first());
        assertNull(dock.cargo().waiting());
        assertFalse(dock.cargo().paid());
    }

    @Test
    void eachPierHasTwoSlotsAndItsOwnThreeArrivalsInAnyTwelveTicks()
    {
        var trade = new PortTrade();
        var a = new Port();
        var b = new Port();
        for (int i = 0; i < 3; i++)
        {
            var first = trade.approach(a, 400);
            var second = trade.approach(b, 401);
            assertNotNull(first);
            assertNotNull(second);
            a.depart(first);
            b.depart(second);
        }
        assertNull(trade.approach(a, 411));
        assertNull(trade.approach(b, 412));
        assertNotNull(trade.approach(a, 412));
        assertNotNull(trade.approach(b, 413));
    }

    @Test
    void allThreeCanArriveTogetherAndLeavingDoesNotResetTheWindow()
    {
        var trade = new PortTrade();
        var dock = new Port();
        for (int i = 0; i < 3; i++)
        {
            var order = trade.approach(dock, 420);
            assertNotNull(order);
            dock.depart(order);
        }
        for (int tick = 420; tick < 432; tick++) assertNull(trade.approach(dock, tick));
        assertNotNull(trade.approach(dock, 432));
    }

    // Stock sufficiente, tutti i prodotti raggiungibili, nessun ritardo da traffico.
    private void connectShops(Grid grid)
    {
        for (int c = 1; c <= 14; c++)
            grid.restoreConstruction(new Road(Road.Kind.SIX_LANES, Road.Axis.HORIZONTAL), 1, c);
        grid.restoreConstruction(new PowerPlant(), 3, 8);
        var home = new Residential();
        home.restoreState(50, 1, 1, 1, 0);
        grid.restoreConstruction(home, 3, 7);
        grid.restoreConstruction(new Commercial(CLOTHING), 0, 7);
        grid.restoreConstruction(new Commercial(GROCERIES), 0, 8);
        grid.restoreConstruction(new Commercial(FURNITURE), 0, 9);
        grid.rebuildConnectionsAfterLoad();
    }

    @Test
    void disconnectedProductPreventsTheWholeSaleUntilTheRoadIsRestored()
    {
        var grid = new Grid();
        var port = new Port();
        grid.restoreConstruction(port, 0, 1);
        connectShops(grid);
        var order = new PortTrade.Order(Map.of(CLOTHING, 10, FURNITURE, 20));
        port.enqueue(order);
        var game = new Controller(grid, new StandardPolicy(), 100000, 420, 0);
        game.restoreTrade(new PortTrade.State(Map.of(CLOTHING, 50L, FURNITURE, 40L), List.of()));
        assertTrue(game.freightProducts(0, 1).containsAll(order.items().keySet()));
        assertTrue(grid.destroyRoad(1, 8));
        assertEquals(Set.of(CLOTHING), game.freightProducts(0, 1));
        assertFalse(game.deliverCargo(0, 1, order));
        assertFalse(port.cargo().paid());
        assertEquals(100000, game.getBudget());
        assertEquals(50, game.stockOf(CLOTHING));
        assertEquals(40, game.stockOf(FURNITURE));
        grid.restoreConstruction(new Road(Road.Kind.SIX_LANES, Road.Axis.HORIZONTAL), 1, 8);
        assertTrue(game.deliverCargo(0, 1, order));
        assertEquals(102500, game.getBudget());
        assertEquals(40, game.stockOf(CLOTHING));
        assertEquals(20, game.stockOf(FURNITURE));
        assertFalse(game.deliverCargo(0, 1, order));
    }

    @Test
    void stockAloneCannotSupplyAnIsolatedPortOrReplaceAnInactiveShop()
    {
        var grid = new Grid();
        var port = new Port();
        grid.restoreConstruction(port, 0, 1);
        var order = new PortTrade.Order(Map.of(CLOTHING, 30));
        port.enqueue(order);
        var game = new Controller(grid, new StandardPolicy(), 100000, 420, 0);
        game.restoreTrade(new PortTrade.State(Map.of(CLOTHING, 50L), List.of()));
        assertFalse(game.deliverCargo(0, 1, order));
        connectShops(grid);
        var shop = (Commercial) grid.getCell(0, 7).getConstruction();
        shop.setOnStrike(true);
        assertFalse(game.deliverCargo(0, 1, order));
        shop.setOnStrike(false);
        shop.assignWorkers(0);
        assertFalse(game.deliverCargo(0, 1, order));
        shop.assignWorkers(1);
        var plant = (PowerPlant) grid.getCell(3, 8).getConstruction();
        plant.suspend();
        assertFalse(game.deliverCargo(0, 1, order));
        plant.resume();
        assertTrue(game.igniteFromLightning(0, 7));
        assertFalse(game.deliverCargo(0, 1, order));
        assertEquals(100000, game.getBudget());
        assertEquals(50, game.stockOf(CLOTHING));
    }

    @Test
    void truckCannotCutAcrossTheMedianOrUseAnIsolatedStretch()
    {
        var grid = new Grid();
        grid.restoreConstruction(new Port(), 0, 1);
        connectShops(grid);
        grid.restoreConstruction(poweredShop(FURNITURE), 3, 4);
        grid.removeConstruction(0, 9);
        var game = new Controller(grid, new StandardPolicy(), 100000, 420, 0);
        assertEquals(Set.of(CLOTHING, GROCERIES), game.freightProducts(0, 1));
        grid.restoreConstruction(poweredShop(CLOTHING), 0, 3);
        assertTrue(grid.destroyRoad(1, 4));
        assertTrue(game.freightProducts(0, 1).isEmpty());
    }

    @Test
    void saveCannotResetTheQuotaOrPayTheSameShipTwice()
    {
        var grid = new Grid();
        grid.restoreConstruction(new Port(), 0, 1);
        grid.restoreConstruction(new Port(), 0, 5);
        connectShops(grid);
        var game = new Controller(grid, new StandardPolicy(), 100000, 420, 0);
        game.restoreTrade(new PortTrade.State(Map.of(CLOTHING, 200L, FURNITURE, 200L, GROCERIES, 200L), List.of()));
        var first = game.approachPort(0, 1);
        var next = game.approachPort(0, 1);
        assertNotNull(game.approachPort(0, 5));
        assertTrue(game.deliverCargo(0, 1, first));
        var loaded = reload(game);
        var ships = loaded.cargoAt(0, 1);
        assertEquals(next, ships.waiting());
        assertEquals(first, ships.first());
        assertTrue(ships.paid());
        assertFalse(loaded.deliverCargo(0, 1, ships.first()));
        assertNotNull(loaded.approachPort(0, 5));
        assertNull(loaded.approachPort(0, 1));
        assertEquals(100000 + first.reward(), loaded.getBudget());
        loaded.leavePort(0, 1, ships.first());
        assertTrue(loaded.deliverCargo(0, 1, ships.waiting()));
        assertEquals(100000 + first.reward() + next.reward(), loaded.getBudget());
        var third = loaded.approachPort(0, 1);
        assertNotNull(third);
        loaded.leavePort(0, 1, ships.waiting());
        loaded.leavePort(0, 1, third);
        assertNull(reload(loaded).approachPort(0, 1));
    }

    @Test
    void neighboringPortsCannotSellTheSameStock()
    {
        var grid = new Grid();
        for (int col = 13; col <= 14; col++)
        {
            var port = new Port();
            port.enqueue(new PortTrade.Order(Map.of(CLOTHING, 20, FURNITURE, 30)));
            port.enqueue(new PortTrade.Order(Map.of(FURNITURE, 30)));
            grid.restoreConstruction(port, 0, col);
        }
        connectShops(grid);
        var game = new Controller(grid, new StandardPolicy(), 100000, 480, 0);
        game.restoreTrade(new PortTrade.State(Map.of(CLOTHING, 90L, FURNITURE, 50L), List.of()));
        assertTrue(game.deliverCargo(0, 13, game.cargoAt(0, 13).first()));
        assertFalse(game.deliverCargo(0, 14, game.cargoAt(0, 14).first()));
        assertEquals(20, game.stockOf(FURNITURE));
        assertEquals(70, game.stockOf(CLOTHING));
        assertEquals(104000, game.getBudget());
    }

    @Test
    void eatenShipNeverPaysAndStillConsumesItsArrivalQuota()
    {
        var grid = new Grid();
        grid.restoreConstruction(new Port(), 0, 1);
        grid.restoreConstruction(new Port(), 0, 5);
        connectShops(grid);
        var game = new Controller(grid, new StandardPolicy(), 100000, 420, 0);
        game.restoreTrade(new PortTrade.State(Map.of(CLOTHING, 200L, FURNITURE, 200L, GROCERIES, 200L), List.of()));
        var first = game.approachPort(0, 1);
        var waiting = game.approachPort(0, 1);
        assertNotNull(game.approachPort(0, 5));
        assertTrue(game.cancelCargo(0, 1, first));
        assertFalse(game.deliverCargo(0, 1, first));
        assertSame(waiting, game.cargoAt(0, 1).first());
        assertEquals(100000, game.getBudget());
        assertEquals(200, game.stockOf(CLOTHING));
        var third = game.approachPort(0, 1);
        assertNotNull(third);
        assertTrue(game.cancelCargo(0, 1, third));
        assertNull(game.approachPort(0, 1));
        assertTrue(game.deliverCargo(0, 1, waiting));
        assertFalse(game.cancelCargo(0, 1, waiting));
        assertEquals(100000 + waiting.reward(), game.getBudget());
    }

    @Test
    void cancellingWaitingShipPreservesPaidFirstShip()
    {
        var port = new Port();
        var first = new PortTrade.Order(Map.of(CLOTHING, 30));
        var waiting = new PortTrade.Order(Map.of(CLOTHING, 30));
        port.enqueue(first);
        port.enqueue(waiting);
        port.markPaid();
        assertTrue(port.cancelUnpaid(waiting));
        assertSame(first, port.cargo().first());
        assertTrue(port.cargo().paid());
        assertNull(port.cargo().waiting());
        assertFalse(port.cancelUnpaid(first));
    }

    @Test
    void rewardDependsOnTotalRegardlessOfMix()
    {
        checkPayment(Map.of(CLOTHING, 30), 2500);
        checkPayment(Map.of(CLOTHING, 10, FURNITURE, 20), 2500);
        checkPayment(Map.of(GROCERIES, 50), 4000);
        checkPayment(Map.of(CLOTHING, 10, GROCERIES, 10, FURNITURE, 30), 4000);
        checkPayment(Map.of(FURNITURE, 100), 7500);
        checkPayment(Map.of(CLOTHING, 20, GROCERIES, 50, FURNITURE, 30), 7500);
    }

    private void checkPayment(Map<Product, Integer> items, int expected)
    {
        var trade = new PortTrade();
        var city = new City(new Grid(), new StandardPolicy(), 1500);
        var dock = new Port();
        var order = new PortTrade.Order(items);
        dock.enqueue(order);
        items.forEach((product, quantity) ->
        {
            var shop = poweredShop(product);
            for (int i = 0; i < quantity * Commercial.TICKS_PER_UNIT; i++) trade.produce(shop);
        });
        assertEquals(items, order.items());
        assertTrue(trade.deliver(dock, order, city));
        assertFalse(trade.deliver(dock, order, city));
        assertEquals(1500 + expected, city.getBudget());
        for (Product product : Product.values()) assertEquals(0, trade.stockOf(product));
    }

    @Test
    void randomOrdersUseOnlySupportedTotals()
    {
        var trade = new PortTrade();
        var dock = new Port();
        for (int tick = 400; tick < 1200; tick += 4)
        {
            var order = trade.approach(dock, tick);
            assertTrue(List.of(30, 50, 100).contains(order.total()));
            assertTrue(order.items().values().stream().allMatch(n -> n > 0 && n % 10 == 0));
            dock.depart(order);
        }
    }

    @Test
    void oldMixedOrdersCanStillBeLoaded()
    {
        String json = "{\"items\":{\"CLOTHING\":10,\"FURNITURE\":30}}";
        var order = new Gson().fromJson(json, PortTrade.Order.class);
        assertEquals(50, order.total());
        assertEquals(4000, order.reward());
        assertEquals(2, order.items().size());
    }
}
