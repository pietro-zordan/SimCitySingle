package Events;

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
    void startsOnEnteringTick100AndEndsOneTickLater()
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

        simulation.updateOfOneTick();
        assertFalse(simulation.isEventActive());
        assertNull(simulation.getActiveInvasion());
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
        assertFalse(grid.getCell(5, 7).isEmpty());
    }
}
