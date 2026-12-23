package Events;

/* Invasione nemica temporaneamente disattivata.

import model.*;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class EnemyInvasionTest
{
    private final Grid grid = new Grid();
    private final City city = new City(grid, new StandardPolicy());
    private final EnemyInvasion invasion = new EnemyInvasion(city, grid);

    @Test
    void startsOnEnteringTick100AndWaitsForNewTargetsWithoutReinforcements()
    {
        grid.restoreConstruction(new Residential(), 9, 9);
        Simulation simulation = new Simulation(city, grid, 99, 0);
        simulation.startEvent(invasion);
        assertFalse(simulation.isEventActive());

        simulation.updateOfOneTick();
        assertEquals(100, simulation.getCurrentTick());
        assertEquals(EventType.ENEMY_INVASION, simulation.getActiveEventType());
        assertEquals(new EnemyInvasion.Target(9, 9), simulation.getActiveInvasion().targets().get(0));
        assertTrue(grid.getCell(9, 9).isEmpty());
        assertEquals(0, city.getGlobalPopulation());

        EnemyInvasion.Plan first = simulation.getActiveInvasion();
        assertEquals(200, first.remaining());
        for (int i = 0; i < 10; i++)
        {
            simulation.updateOfOneTick();
            assertTrue(simulation.isEventActive());
            assertEquals(first.survivors(), simulation.getActiveInvasion().origins());
        }
        grid.restoreConstruction(new Commercial(), 8, 8);
        simulation.updateOfOneTick();
        assertTrue(grid.getCell(8, 8).isEmpty());
        assertEquals(200, simulation.getActiveInvasion().remaining());
    }

    @Test
    void leavesRoadsGrassAndOrdinaryCrimeAlone()
    {
        invasion.randomProbability();
        assertFalse(invasion.canStart());
        grid.restoreConstruction(new Road(), 0, 0);
        grid.restoreConstruction(new Grass(), 1, 0);
        grid.restoreConstruction(new CriminalActivity(), 0, 1);
        assertFalse(invasion.canStart());

        CriminalActivity disguised = new CriminalActivity();
        disguised.disguiseAs(ConstructionType.INDUSTRIAL);
        grid.restoreConstruction(disguised, 0, 2);
        assertTrue(invasion.canStart());
        invasion.start();
        assertTrue(grid.getCell(0, 2).isEmpty());
        assertEquals(3, grid.getConstructions().size());
    }

    @Test
    void entersFromPerimeterAndDestroysSixDistinctBuildings()
    {
        for (int i = 0; i < 10; i++)
        {
            grid.restoreConstruction(new Commercial(), 10, i);
        }
        invasion.start();
        EnemyInvasion.Plan plan = invasion.getPlan();
        assertTrue(plan.entryX() == 0 || plan.entryX() == 1 || plan.entryY() == 0 || plan.entryY() == 1);
        assertEquals(6, plan.targets().size());
        assertEquals(6, new HashSet<>(plan.targets()).size());
        assertEquals(4, grid.getConstructions().size());
        for (EnemyInvasion.Target target : plan.targets())
        {
            assertTrue(grid.getCell(target.row(), target.column()).isEmpty());
        }
        assertThrows(UnsupportedOperationException.class, () -> plan.targets().clear());
    }

    @Test
    void preservesNuclearChainReaction()
    {
        grid.restoreConstruction(new NuclearPlant(), 5, 5);
        grid.restoreConstruction(new NuclearPlant(), 5, 6);
        grid.restoreConstruction(new Road(), 5, 7);
        invasion.start();
        assertEquals(1, invasion.getPlan().targets().size());
        assertEquals(2, grid.consumeExplosions().size());
        assertEquals(2, invasion.getPlan().blasts().size());
        assertEquals(0, invasion.getPlan().remaining());
        assertTrue(invasion.isFinished(0));
        assertFalse(grid.getCell(5, 7).isEmpty());
    }

    @Test
    void basesFireFromTheFirstTurnUntilDefeat()
    {
        for (int bases = 1; bases <= 5; bases++)
        {
            Grid town = new Grid();
            City localCity = new City(town, new StandardPolicy(), 100000);
            for (int i = 0; i < bases; i++)
            {
                town.restoreConstruction(new MilitaryBase(), 1, i);
            }
            for (int i = 0; i < 20; i++)
            {
                town.restoreConstruction(new Park(), 10, i);
            }
            Simulation game = new Simulation(localCity, town, 99, 0);
            int enemies = 200;
            while (enemies > 0)
            {
                game.updateOfOneTick();
                EnemyInvasion.Plan turn = game.getInvasionTurn();
                assertEquals(enemies, turn.origins().size());
                assertEquals(Math.min(enemies, 50 * bases), turn.militaryLosses());
                enemies = Math.max(0, enemies - 50 * bases);
                assertEquals(enemies, turn.remaining());
                assertEquals(enemies > 0, game.isEventActive());
                assertEquals(bases, town.getNumberOfMilitaryBases());
            }
            assertTrue(game.getInvasionTurn().targets().isEmpty());
            assertNull(game.getActiveInvasion());
        }
    }

    @Test
    void basesBuiltOrRemovedBetweenTurnsChangeFirepower()
    {
        grid.restoreConstruction(new Park(), 10, 10);
        invasion.start();
        assertEquals(200, invasion.getPlan().remaining());

        grid.restoreConstruction(new MilitaryBase(), 3, 3);
        invasion.updateOfOneTick();
        assertEquals(150, invasion.getPlan().remaining());

        grid.removeConstruction(3, 3);
        invasion.updateOfOneTick();
        assertEquals(150, invasion.getPlan().remaining());

        grid.restoreConstruction(new MilitaryBase(), 4, 4);
        grid.restoreConstruction(new MilitaryBase(), 5, 5);
        invasion.updateOfOneTick();
        assertEquals(50, invasion.getPlan().remaining());
    }

    @Test
    void onlySurvivorsOutsideTheExplosionAdvanceNextTurn()
    {
        grid.restoreConstruction(new NuclearPlant(), 2, 2);
        grid.restoreConstruction(new Park(), 19, 19);
        grid.restoreConstruction(new MilitaryBase(), 19, 1);
        invasion.start();
        EnemyInvasion.Plan first = invasion.getPlan();
        assertEquals(50, first.militaryLosses());
        assertEquals(75, first.remaining());
        assertTrue(first.survivors().stream().noneMatch(first.blasts().get(0)::reaches));
        invasion.updateOfOneTick();
        assertEquals(first.survivors(), invasion.getPlan().origins());
        assertEquals(25, invasion.getPlan().remaining());
        assertTrue(invasion.getPlan().blasts().isEmpty());
    }
}
*/
