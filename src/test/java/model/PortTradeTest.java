package model;

import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;

import java.util.List;
import java.util.Map;

import static model.Product.*;
import static org.junit.jupiter.api.Assertions.*;

class PortTradeTest
{
    private Controller reload(Controller game)
    {
        var gson = new Gson();
        return gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
    }

    @Test
    void shopsProduceEveryTickAndKeepTheirSpecializationAndStock()
    {
        var grid = new Grid();
        grid.restoreConstruction(new Commercial(CLOTHING), 4, 1);
        grid.restoreConstruction(new Commercial(CLOTHING), 4, 2);
        grid.restoreConstruction(new Commercial(FURNITURE), 4, 3);
        var game = new Controller(grid, new StandardPolicy(), 100000, 0, 0);
        game.updateOfOneTick();
        assertEquals(20, game.stockOf(CLOTHING));
        assertEquals(10, game.stockOf(FURNITURE));
        assertEquals(0, game.stockOf(GROCERIES));
        var loaded = reload(game);
        assertEquals(CLOTHING, loaded.getCellState(4, 1).product());
        assertEquals(FURNITURE, loaded.getCellState(4, 3).product());
        assertEquals(20, loaded.stockOf(CLOTHING));
    }

    @Test
    void mixedOrderTakesNothingUntilEveryItemIsAvailable()
    {
        var trade = new PortTrade();
        var city = new City(new Grid(), new StandardPolicy(), 1500);
        var dock = new Port();
        var first = new PortTrade.Order(Map.of(CLOTHING, 10, FURNITURE, 30));
        var next = new PortTrade.Order(Map.of(CLOTHING, 10));
        dock.enqueue(first);
        dock.enqueue(next);
        trade.produce(new Commercial(CLOTHING));
        for (int i = 0; i < 2; i++) trade.produce(new Commercial(FURNITURE));
        assertFalse(trade.deliver(dock, first, city));
        assertFalse(trade.deliver(dock, next, city));
        assertEquals(10, trade.stockOf(CLOTHING));
        assertEquals(20, trade.stockOf(FURNITURE));
        assertEquals(1500, city.getBudget());
        trade.produce(new Commercial(FURNITURE));
        assertTrue(trade.deliver(dock, first, city));
        assertFalse(trade.deliver(dock, first, city));
        assertEquals(0, trade.stockOf(CLOTHING));
        assertEquals(0, trade.stockOf(FURNITURE));
        assertEquals(2000, city.getBudget());
        dock.depart(first);
        assertSame(next, dock.cargo().first());
        assertNull(dock.cargo().waiting());
        assertFalse(dock.cargo().paid());
    }

    @Test
    void eachPierHasTwoSlotsAndAllShareThreeArrivalsInAnyThreeTicks()
    {
        var trade = new PortTrade();
        var a = new Port();
        var b = new Port();
        assertNotNull(trade.approach(a, 400));
        assertNotNull(trade.approach(a, 400));
        assertNull(trade.approach(a, 400));
        assertNotNull(trade.approach(b, 401));
        assertNull(trade.approach(b, 402));
        assertNotNull(trade.approach(b, 403));
    }

    @Test
    void saveCannotResetTheQuotaOrPayTheSameShipTwice()
    {
        var grid = new Grid();
        grid.restoreConstruction(new Port(), 0, 1);
        grid.restoreConstruction(new Port(), 0, 5);
        var game = new Controller(grid, new StandardPolicy(), 100000, 420, 0);
        game.restoreTrade(new PortTrade.State(Map.of(CLOTHING, 120L, FURNITURE, 120L, GROCERIES, 120L), List.of()));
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
        assertNull(loaded.approachPort(0, 5));
        assertEquals(100500, loaded.getBudget());
        loaded.leavePort(0, 1, ships.first());
        assertTrue(loaded.deliverCargo(0, 1, ships.waiting()));
        assertEquals(101000, loaded.getBudget());
    }

    @Test
    void neighboringPortsCannotSellTheSameStock()
    {
        var grid = new Grid();
        for (int col = 13; col <= 14; col++)
        {
            var port = new Port();
            port.enqueue(new PortTrade.Order(Map.of(CLOTHING, 10, FURNITURE, 30)));
            port.enqueue(new PortTrade.Order(Map.of(FURNITURE, 30)));
            grid.restoreConstruction(port, 0, col);
        }
        var game = new Controller(grid, new StandardPolicy(), 100000, 480, 0);
        game.restoreTrade(new PortTrade.State(Map.of(CLOTHING, 90L, FURNITURE, 50L), List.of()));
        assertTrue(game.deliverCargo(0, 13, game.cargoAt(0, 13).first()));
        assertFalse(game.deliverCargo(0, 14, game.cargoAt(0, 14).first()));
        assertEquals(20, game.stockOf(FURNITURE));
        assertEquals(80, game.stockOf(CLOTHING));
        assertEquals(100500, game.getBudget());
    }
}
