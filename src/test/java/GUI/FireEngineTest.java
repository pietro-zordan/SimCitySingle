package GUI;

import Events.EventState;
import Events.EventType;
import controller.Controller;
import model.EnergyManager.Position;
import model.FireStation;
import model.Grid;
import model.Residential;
import model.Road;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FireEngineTest
{
    private final Position first = new Position(4, 6);
    private final Position second = new Position(4, 7);

    private Controller city()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new FireStation(), 2, 2);
        for (int col = 2; col <= 7; col++) grid.restoreConstruction(new Road(), 3, col);
        grid.restoreConstruction(new Residential(), 4, 6);
        grid.restoreConstruction(new Residential(), 4, 7);
        var game = new Controller(grid, new StandardPolicy(), 5000, 120, 0);
        // Il secondo edificio ha già preso fuoco, ma le fiamme compariranno al prossimo tick.
        game.restoreEventState(new EventState(EventType.FIRE, 1, null, 0, 0, false, 0,
                List.of(first), List.of(first, second), List.of(second)));
        return game;
    }

    @Test
    void twoStationsPutOutTwoFlamesWithoutAnotherTick()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new FireStation(), 2, 2);
        grid.restoreConstruction(new FireStation(), 2, 7);
        for (int col = 2; col <= 7; col++) grid.restoreConstruction(new Road(), 3, col);
        grid.restoreConstruction(new Residential(), 4, 6);
        grid.restoreConstruction(new Residential(), 4, 7);
        var game = new Controller(grid, new StandardPolicy(), 5000, 120, 0);
        game.restoreEventState(new EventState(EventType.FIRE, 1, null, 0, 0, false, 0,
                List.of(first, second), List.of(first, second), List.of()));
        var brigade = new FireBrigadeView();
        brigade.reset(619, 619, 31);
        brigade.onArrival((station, p) -> game.extinguish(p.row(), p.column(), station));
        brigade.dispatch(game, 0);
        assertTrue(brigade.draw(3.2).water());
        brigade.draw(9);
        assertFalse(game.hasFlames());
        assertEquals(120, game.getCurrentTick());
        brigade.dispatch(game, 9);
        brigade.draw(20);
        assertFalse(brigade.isVisible());
    }

    @Test
    void rainDoesNotInterruptTheHoseOrSendTheTruckHome()
    {
        var game = city();
        var brigade = new FireBrigadeView();
        brigade.reset(619, 619, 31);
        brigade.dispatch(game, 0);
        assertTrue(brigade.draw(3).water());

        game.setRaining(true);
        assertEquals(EventType.FIRE, game.getActiveEventType());
        assertTrue(game.hasFlames());
        assertEquals(1, game.fireRoutes().size());
        brigade.dispatch(game, 3);
        assertTrue(brigade.draw(3.1).water());
        assertTrue(game.extinguish(4, 6));
        assertFalse(game.getCellState(4, 6).empty());
        assertEquals(120, game.getCurrentTick());
    }

    @Test
    void rainDoesNotRemoveEmbersBeforeTheNextTick()
    {
        var game = city();
        assertTrue(game.extinguish(4, 6));
        assertFalse(game.hasFlames());
        game.setRaining(true);
        assertEquals(EventType.FIRE, game.getActiveEventType());
        var restored = game.createProgress().restoreController();
        restored.setRaining(true);
        restored.updateOfOneTick();
        assertTrue(restored.getCellState(4, 7).onFire());
    }

    @Test
    void waitsForEmbersAndDrivesOneBlockToTheNextFire()
    {
        var game = city();
        var engine = new FireEngine(game.fireRoutes().get(0), 0);
        assertTrue(game.extinguish(4, 6));
        assertTrue(game.fireRoutes().isEmpty());
        assertEquals(EventType.FIRE, game.getActiveEventType());
        engine.update(game, null, true, 6);
        assertFalse(engine.spraying);
        assertFalse(engine.returning);
        assertEquals(new Position(3, 6), engine.path.get((int) engine.distance(120)));

        game.updateOfOneTick();
        engine.update(game, game.fireRoutes().get(0), true, 120);
        assertEquals(List.of(new Position(3, 6), new Position(3, 7)), engine.path);
        assertEquals(second, engine.target);
        assertTrue(engine.spraying);
        assertTrue(game.extinguish(4, 7));
        assertNull(game.getActiveEventType());
        engine.update(game, null, false, 125);
        assertTrue(engine.returning);
        assertEquals(new Position(3, 7), engine.path.get(0));
        assertEquals(engine.station, engine.path.get(engine.path.size() - 1));
        assertTrue(engine.parked(125) < 0);
        assertTrue(engine.parked(135) > 0);
    }

    @Test
    void fastTicksAndRepeatedRefreshesDoNotRestartTheTrip()
    {
        var game = city();
        var engine = new FireEngine(game.fireRoutes().get(0), 0);
        double before = engine.distance(1);
        assertTrue(before > 1 && before < 5);
        var previousBlock = engine.path.get((int) before);
        game.updateOfOneTick();
        engine.update(game, game.fireRoutes().get(0), true, 1);
        assertEquals(previousBlock, engine.path.get(0));
        assertEquals(before - Math.floor(before), engine.distance(1), 0.0001);
        double progress = engine.distance(1.3);
        engine.update(game, game.fireRoutes().get(0), true, 1.3);
        assertEquals(progress, engine.distance(1.3));
        game.updateOfOneTick();
        engine.update(game, null, false, 1.3);
        assertTrue(engine.returning);
        assertEquals(engine.station, engine.path.get(engine.path.size() - 1));
        double onWayHome = engine.distance(1.6);
        engine.update(game, null, false, 1.6);
        assertEquals(onWayHome, engine.distance(1.6));
    }

    @Test
    void sirenAndHoseFollowTheAnimationAndStaySilentWhileWaitingAndReturning()
    {
        var game = city();
        var brigade = new FireBrigadeView();
        brigade.reset(619, 619, 31);
        brigade.onArrival((station, p) -> game.extinguish(p.row(), p.column(), station));
        brigade.dispatch(game, 0);

        // Cinque celle di viaggio, poi 0,65 secondi per preparare le manichette.
        assertEquals(new FireBrigadeView.Sound(1, false), brigade.draw(1));
        assertEquals(FireBrigadeView.SILENT, brigade.draw(2.3));
        assertEquals(new FireBrigadeView.Sound(0, true), brigade.draw(3));
        assertEquals(FireBrigadeView.SILENT, brigade.draw(6));
        brigade.dispatch(game, 6);
        assertEquals(FireBrigadeView.SILENT, brigade.draw(90));

        game.updateOfOneTick();
        brigade.dispatch(game, 90);
        assertEquals(new FireBrigadeView.Sound(0, true), brigade.draw(92));
        assertEquals(FireBrigadeView.SILENT, brigade.draw(95));
        brigade.dispatch(game, 95);
        assertEquals(FireBrigadeView.SILENT, brigade.draw(96));
        assertTrue(brigade.isVisible());
        assertEquals(FireBrigadeView.SILENT, brigade.draw(100));
        assertFalse(brigade.isVisible());
    }
}
