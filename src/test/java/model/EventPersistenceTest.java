package model;

import Events.*;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import static org.junit.jupiter.api.Assertions.*;

class EventPersistenceTest
{
    @Test
    void hackerTargetRestoredWithoutRepeatingStart()
    {
        Grid grid = new Grid();
        PowerPlant plant = new PowerPlant();
        grid.restoreConstruction(plant, 5, 5);
        grid.rebuildConnectionsAfterLoad();
        City city = new City(grid, new StandardPolicy());
        HackerAttack original = new HackerAttack(city, grid);
        original.restoreTarget(plant);
        EventState state = EventState.capture(original, 3, grid);
        assertEquals(3, state.elapsed());
        HackerAttack restored = (HackerAttack) state.restore(city, grid, new MissileDefense());
        assertFalse(plant.isActive());
        restored.end();
        assertTrue(plant.isActive());
    }

    @Test
    void missileRestoreDoesNotDamageBuildingsOrConsumeShield()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new PowerPlant(), 5, 5);
        City city = new City(grid, new StandardPolicy());
        MissileDefense defense = new MissileDefense();
        MissileAttack original = new MissileAttack(city, grid, defense);
        original.restoreImpact(5, 5, true);
        int hits = defense.getHitsRemaining();
        MissileAttack restored = (MissileAttack) EventState.capture(original, 0, grid).restore(city, grid, defense);
        assertTrue(restored.isIntercepted());
        assertEquals(5, restored.getTargetRow());
        assertEquals(hits, defense.getHitsRemaining());
        assertFalse(grid.getCell(5, 5).isEmpty());
    }

    @Test
    void fireRestoresPendingAndPreviouslyInvolvedCells()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new Park(), 5, 5);
        City city = new City(grid, new StandardPolicy());
        Fire original = new Fire(city, grid);
        original.restoreFire(java.util.List.of(grid.getCell(5, 5)),
                java.util.List.of(grid.getCell(5, 5), grid.getCell(5, 6)));
        Fire restored = (Fire) EventState.capture(original, 2, grid).restore(city, grid, new MissileDefense());
        assertTrue(restored.isCellOnFire(5, 5));
        assertEquals(2, restored.getInvolvedCells().size());
        assertFalse(grid.getCell(5, 5).isEmpty());
    }

    @Test
    void happinessAndTerrorHistorySurviveSave()
    {
        Grid grid = new Grid();
        City city = new City(grid, new StandardPolicy());
        city.decreaseGlobalHappiness(1200);
        Simulation simulation = new Simulation(city, grid);
        simulation.restoreTerrorState(new TerrorManager.State(7, 4, -1200, -800, -400));
        progress.Progress saved = progress.Progress.fromGame(grid, city, simulation);
        com.google.gson.Gson gson = new com.google.gson.Gson();
        controller.Controller restored = gson.fromJson(gson.toJson(saved), progress.Progress.class).restoreController();
        assertEquals(-1200, restored.getHappiness());
        var terror = gson.toJsonTree(restored.createProgress()).getAsJsonObject().getAsJsonObject("terrorState");
        assertEquals(7, terror.get("sadnessTicks").getAsInt());
        assertEquals(4, terror.get("spawnCooldown").getAsInt());
        assertEquals(-800, terror.get("two").getAsInt());
    }
}
