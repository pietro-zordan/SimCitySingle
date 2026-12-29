package model;

import Events.Earthquake;
import Events.Fire;
import controller.Controller;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class StadiumSafetyTest
{
    private final Grid grid = new Grid();
    private final Stadium stadium = new Stadium();

    @Test void onlyOneSiteUntilDemolitionEvenAfterLoading()
    {
        for (int c = 4; c <= 11; c++) grid.placeConstruction(new Road(), 3, c);
        Controller game = new Controller(grid, new StandardPolicy(), 500000, 900, 0);
        game.placeConstruction(ConstructionType.STADIUM, 5, 5);
        assertFalse(game.canPlaceStadium(5, 10));
        assertThrows(IllegalStateException.class, () -> game.placeConstruction(ConstructionType.STADIUM, 5, 10));
        assertEquals(350000, game.getBudget());
        Controller loaded = game.createProgress().restoreController();
        assertFalse(loaded.canPlaceStadium(5, 10));
        loaded.removeConstruction(4, 6);
        assertTrue(loaded.canPlaceStadium(5, 10));
        loaded.placeConstruction(ConstructionType.STADIUM, 5, 10);
        assertEquals(200000, loaded.getBudget());
    }

    @Test void nineSectionsResistIgnitionLightningAndRestoredFire()
    {
        grid.restoreConstruction(stadium, 5, 5);
        Fire fire = new Fire(new City(grid, new StandardPolicy()), grid);
        for (int work : new int[]{0,5})
        {
            stadium.restoreWork(work);
            for (int r = 4; r <= 6; r++)
                for (int c = 4; c <= 6; c++)
                {
                    Cell cell = grid.getCell(r,c);
                    assertFalse(Fire.isLightningTarget(cell));
                    assertFalse(fire.igniteBuilding(cell));
                    fire.restoreFire(List.of(cell), List.of(cell));
                    fire.restoreSpread(1, List.of(cell));
                    assertFalse(fire.isCellOnFire(r,c));
                    assertTrue(fire.getQueuedCells().isEmpty());
                    fire.burn(cell);
                    assertSame(stadium, cell.getConstruction());
                }
        }
    }

    @Test void quakeSpareAllSectionsButMissilesCanStillDestroyThem()
    {
        grid.restoreConstruction(stadium, 5, 5);
        City city = new City(grid, new StandardPolicy());
        for (int work : new int[]{0,5})
        {
            stadium.restoreWork(work);
            for (String line : List.of("horizontal", "vertical"))
            {
                grid.restoreConstruction(new Park(), 5, 2);
                grid.restoreConstruction(new Park(), 2, 5);
                Earthquake quake = new Earthquake(city, grid) {
                    @Override public Cell getStartCell(Grid g) { return g.getCell(5, 5); }
                };
                quake.restoreImpact(line,5);
                quake.getDestruction();
                assertEquals(10,grid.getOccupiedCellCount());
                grid.removeConstruction(5,2);
                grid.removeConstruction(2,5);
                assertSame(stadium, grid.stadiumCenter().getConstruction());
            }
        }
        grid.destroyArea(4,6,1);
        assertEquals(0,grid.getOccupiedCellCount());
    }

    @Test void targetedMissileNeedsACompletedStadiumAndLeavesTheShieldIntact()
    {
        Controller game = new Controller(grid, new StandardPolicy(), 500000, 900, 0);
        game.restoreMissileDefenseState(true,3);
        assertFalse(game.triggerStadiumMissile());
        grid.restoreConstruction(stadium, 5, 5);
        assertFalse(game.triggerStadiumMissile());
        assertEquals(0, game.matchCalendar().friendlies());
        stadium.restoreWork(Stadium.BUILD_TICKS);
        game.matchCalendar().update(20, true);
        double next = game.matchCalendar().firstKickoff();
        assertTrue(game.triggerStadiumMissile());
        assertTrue(game.matchCalendar().friendlyActive());
        assertEquals(next, game.matchCalendar().firstKickoff());
        assertEquals(Events.EventType.MISSILE_ATTACK, game.getActiveEventType());
        assertEquals(5, game.getActiveMissileTargetRow());
        assertEquals(5, game.getActiveMissileTargetColumn());
        assertFalse(game.isActiveMissileIntercepted());
        assertEquals(3, game.getMissileDefenseHitsRemaining());
        assertEquals(0, grid.getOccupiedCellCount());
        assertFalse(game.triggerStadiumMissile());
    }

    @Test void targetedMissileKeepsTheOfficialMatchAlreadyInProgress()
    {
        grid.restoreConstruction(stadium, 5, 5);
        stadium.restoreWork(Stadium.BUILD_TICKS);
        Controller game = new Controller(grid, new StandardPolicy(), 500000, 900, 0);
        var calendar = game.matchCalendar();
        calendar.update(20,true);
        calendar.update(calendar.firstKickoff()+10,true);
        var match = calendar.game();
        assertTrue(game.triggerStadiumMissile());
        assertSame(match, calendar.game());
        assertEquals(10, calendar.matchTime());
        assertEquals(0, calendar.friendlies());
    }
}
