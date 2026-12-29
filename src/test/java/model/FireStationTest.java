package model;

import Events.EventState;
import Events.Fire;
import com.google.gson.Gson;
import controller.Controller;
import model.EnergyManager.Position;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FireStationTest
{
    private Grid street()
    {
        var grid = new Grid();
        for (int col = 2; col <= 7; col++) grid.restoreConstruction(new Road(), 3, col);
        return grid;
    }

    @Test
    void trucksKeepTheirOwnTargetWhenTheNearestStationIsShared()
    {
        Grid grid = street();
        grid.restoreConstruction(new FireStation(), 2, 2);
        grid.restoreConstruction(new FireStation(), 2, 7);
        grid.restoreConstruction(new Residential(), 4, 3);
        grid.restoreConstruction(new Residential(), 4, 4);
        var fire = new Fire(new City(grid, new StandardPolicy()), grid);
        fire.igniteBuilding(grid.getCell(4, 3));
        fire.igniteBuilding(grid.getCell(4, 4));
        var routes = fire.routes();
        assertEquals(2, routes.size());
        assertEquals(new Position(2, 2), routes.get(0).get(0));
        assertEquals(new Position(2, 7), routes.get(1).get(0));
        assertEquals(routes, fire.routes());
        assertTrue(fire.extinguish(grid.getCell(4, 3)));
        assertEquals(List.of(routes.get(1)), fire.routes());
    }

    @Test
    void aBuildingWithOnlyOneAccessGetsTheStationItNeeds()
    {
        Grid grid = new Grid();
        // La caserma centrale serve due strade separate. Solo la strada a destra ha un'alternativa.
        grid.restoreConstruction(new FireStation(), 3, 3);
        grid.restoreConstruction(new Road(), 3, 2);
        grid.restoreConstruction(new Road(), 3, 4);
        grid.restoreConstruction(new Road(), 3, 5);
        grid.restoreConstruction(new FireStation(), 3, 6);
        grid.restoreConstruction(new Residential(), 4, 4);
        grid.restoreConstruction(new Residential(), 4, 2);
        var fire = new Fire(new City(grid, new StandardPolicy()), grid);
        fire.igniteBuilding(grid.getCell(4, 4));
        fire.igniteBuilding(grid.getCell(4, 2));
        var routes = fire.routes();
        assertEquals(2, routes.size());
        assertTrue(routes.contains(List.of(new Position(3, 3), new Position(3, 2), new Position(4, 2))));
        grid.removeConstruction(3, 6);
        assertEquals(1, fire.routes().size());
    }

    @Test
    void costsExactly1500AndUnlocksAt120()
    {
        var early = new Controller(street(), new StandardPolicy(), 2000, 119, 0);
        assertThrows(IllegalStateException.class, () -> early.placeConstruction(ConstructionType.FIRE_STATION, 2, 2));
        var game = new Controller(street(), new StandardPolicy(), 2000, 120, 0);
        assertThrows(IllegalStateException.class, () -> game.placeConstruction(ConstructionType.FIRE_STATION, 9, 8));
        game.placeConstruction(ConstructionType.FIRE_STATION, 2, 2);
        assertEquals(500, game.getBudget());
        assertThrows(IllegalStateException.class, () -> game.placeConstruction(ConstructionType.FIRE_STATION, 2, 3));
        assertEquals(ConstructionType.FIRE_STATION, game.getCellState(2, 2).type());
    }

    @Test
    void percentageFallsPerWaveAndStationAndSurvivesSaving()
    {
        Grid grid = street();
        var city = new City(grid, new StandardPolicy());
        var fire = new Fire(city, grid);
        for (int stations = 0; stations <= 3; stations++)
        {
            if (stations > 0) grid.restoreConstruction(new FireStation(), 2, stations + 1);
            for (int wave = 0; wave < 8; wave++)
            {
                var state = EventState.capture(fire, wave, grid);
                var restored = (Fire) state.restore(city, grid, new MissileDefense());
                assertEquals(Math.max(0, 50 - 10 * wave * stations), restored.spreadPercent());
            }
        }
    }

    @Test
    void twoFireFrontsGiveTheSameBuildingOnlyOneRoll()
    {
        var grid = street();
        grid.restoreConstruction(new FireStation(), 2, 2);
        grid.restoreConstruction(new FireStation(), 2, 7);
        for (int col = 4; col <= 6; col++) grid.restoreConstruction(new Residential(), 4, col);
        var fire = new Fire(new City(grid, new StandardPolicy()), grid);
        var middle = grid.getCell(4, 5);
        fire.igniteBuilding(grid.getCell(4, 4));
        fire.igniteBuilding(grid.getCell(4, 6));
        fire.restoreSpread(5, List.of());
        assertTrue(fire.extinguish(grid.getCell(4, 4)));
        assertTrue(fire.getInvolvedCells().contains(middle));
        assertTrue(fire.extinguish(grid.getCell(4, 6)));
        assertEquals(3, fire.getInvolvedCells().size());
        assertTrue(fire.getQueuedCells().isEmpty());
    }

    @Test
    void oneStationSavesOnlyOneBuildingRegardlessOfAnimationOrReload()
    {
        for (boolean animate : new boolean[]{true, false})
        {
            var grid = street();
            grid.restoreConstruction(new FireStation(), 2, 2);
            grid.restoreConstruction(new Residential(), 4, 3);
            grid.restoreConstruction(new Residential(), 4, 5);
            var city = new City(grid, new StandardPolicy());
            var fire = new Fire(city, grid);
            var first = grid.getCell(4, 3);
            var second = grid.getCell(4, 5);
            fire.igniteBuilding(first);
            fire.igniteBuilding(second);
            assertEquals(1, fire.routes().size());
            if (animate)
            {
                assertTrue(fire.extinguish(first, new Position(2, 2)));
                assertTrue(fire.routes().isEmpty());
                assertFalse(fire.extinguish(second));
                var gson = new Gson();
                var saved = gson.fromJson(gson.toJson(EventState.capture(fire, 0, grid)), EventState.class);
                fire = (Fire) saved.restore(city, grid, new MissileDefense());
                assertFalse(fire.extinguish(second));
            }
            fire.updateOfOneTick();
            assertFalse(first.isEmpty());
            assertTrue(second.isEmpty());
            assertTrue(fire.getUsedStations().isEmpty());
        }
    }

    @Test
    void twoStationsSaveTwoBuildingsAndOnlyTheirOwnAssignedTargets()
    {
        var grid = street();
        grid.restoreConstruction(new FireStation(), 2, 2);
        grid.restoreConstruction(new FireStation(), 2, 7);
        grid.restoreConstruction(new Residential(), 4, 3);
        grid.restoreConstruction(new Residential(), 4, 6);
        var fire = new Fire(new City(grid, new StandardPolicy()), grid);
        var first = grid.getCell(4, 3);
        var second = grid.getCell(4, 6);
        fire.igniteBuilding(first);
        fire.igniteBuilding(second);
        assertFalse(fire.extinguish(first, new Position(2, 7)));
        assertTrue(fire.extinguish(first, new Position(2, 2)));
        fire.updateOfOneTick();
        assertFalse(first.isEmpty());
        assertFalse(second.isEmpty());
    }

    @Test
    void closestReachableStationSavesTheBuildingEvenIfThePlayerSkipsTheAnimation()
    {
        for (boolean skip : new boolean[]{true, false})
        {
            var grid = street();
            grid.restoreConstruction(new FireStation(), 2, 2);
            grid.restoreConstruction(new FireStation(), 2, 7);
            grid.restoreConstruction(new Residential(), 4, 6);
            var game = new Controller(grid, new StandardPolicy(), 5000, 120, 0);
            assertTrue(game.igniteFromLightning(4, 6));
            assertEquals(120, game.getCurrentTick());
            assertFalse(game.igniteFromLightning(2, 2));
            assertEquals(List.of(new Position(2, 7), new Position(3, 7), new Position(3, 6),
                    new Position(4, 6)), game.fireRoutes().get(0));
            if (skip) game.updateOfOneTick();
            else assertTrue(game.extinguish(4, 6));
            assertFalse(game.hasFlames());
            assertFalse(game.getCellState(4, 6).empty());
            assertNull(game.getActiveEventType());
        }
    }

    @Test
    void unconnectedStationCannotDriveAcrossEmptyLand()
    {
        var grid = street();
        grid.restoreConstruction(new FireStation(), 10, 10);
        grid.restoreConstruction(new Residential(), 4, 6);
        var game = new Controller(grid, new StandardPolicy(), 5000, 120, 0);
        assertTrue(game.igniteFromLightning(4, 6));
        assertTrue(game.fireRoutes().isEmpty());
        assertFalse(game.extinguish(4, 6));
        game.updateOfOneTick();
        assertTrue(game.getCellState(4, 6).empty());
    }

    @Test
    void manualLightningTargetsOnlyBurnableBuildings()
    {
        var grid = street();
        var plant = new NuclearPlant();
        plant.setFireProtected(true);
        grid.restoreConstruction(plant, 2, 2);
        grid.restoreConstruction(new Park(), 2, 3);
        grid.restoreConstruction(new Grass(), 2, 4);
        grid.restoreConstruction(new Residential(), 2, 5);
        grid.restoreConstruction(new CriminalActivity(), 2, 6);
        grid.restoreConstruction(new TerroristicGroup(), 2, 7);
        var game = new Controller(grid, new StandardPolicy(), 5000, 120, 0);
        for (int row = 0; row < 20; row++)
        {
            for (int col = 0; col < 20; col++)
            {
                assertEquals(row == 2 && col == 5, game.isLightningTarget(row, col));
            }
        }
        assertTrue(game.igniteFromLightning(2, 5));
        assertTrue(game.getCellState(2, 5).onFire());
    }

    @Test
    void lightningCanStartAFireInTheRainOnlyOnEligibleCells()
    {
        Grid grid = street();
        grid.restoreConstruction(new FireStation(), 2, 2);
        grid.restoreConstruction(new Park(), 2, 3);
        var plant = new NuclearPlant();
        plant.setFireProtected(true);
        grid.restoreConstruction(plant, 2, 4);
        grid.restoreConstruction(new Residential(), 4, 6);
        var game = new Controller(grid, new StandardPolicy(), 5000, 120, 0);
        game.setRaining(true);
        assertFalse(game.igniteFromLightning(3, 2)); // strada
        assertFalse(game.igniteFromLightning(2, 3)); // parco
        assertFalse(game.igniteFromLightning(2, 4)); // centrale protetta
        assertFalse(game.igniteFromLightning(8, 8)); // cella vuota
        assertTrue(game.igniteFromLightning(4, 6));
        game.setRaining(false);
        game.setRaining(true);
        assertTrue(game.getCellState(4, 6).onFire());
        assertEquals(1, game.fireRoutes().size());
        assertEquals(120, game.getCurrentTick());
        assertTrue(game.extinguish(4, 6));
        assertFalse(game.hasFlames());
    }

    @Test
    void lightningRespectsProtectionAndSavedInterventions()
    {
        var grid = street();
        grid.restoreConstruction(new FireStation(), 2, 2);
        var nuclear = new NuclearPlant();
        nuclear.setFireProtected(true);
        grid.restoreConstruction(nuclear, 2, 4);
        grid.restoreConstruction(new Residential(), 4, 6);
        var game = new Controller(grid, new StandardPolicy(), 5000, 120, 0);
        assertFalse(game.igniteFromLightning(2, 4));
        assertFalse(game.igniteFromLightning(3, 4));
        assertFalse(game.igniteFromLightning(9, 9));
        assertTrue(game.igniteFromLightning(4, 6));
        var gson = new Gson();
        var loaded = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
        assertEquals(game.fireRoutes(), loaded.fireRoutes());
        assertTrue(loaded.extinguish(4, 6));
    }

    @Test
    void queuedEmbersSurviveSavingAndAppearOnlyOnNextTick()
    {
        var grid = street();
        grid.restoreConstruction(new FireStation(), 2, 2);
        grid.restoreConstruction(new Residential(), 4, 6);
        var city = new City(grid, new StandardPolicy());
        var fire = new Fire(city, grid);
        var cell = grid.getCell(4, 6);
        fire.restoreFire(List.of(), List.of(cell));
        fire.restoreSpread(2, List.of(cell));
        var gson = new Gson();
        var persisted = gson.fromJson(gson.toJson(EventState.capture(fire, 2, grid)), EventState.class);
        var loaded = (Fire) persisted.restore(city, grid, new MissileDefense());
        assertFalse(loaded.isCellOnFire(4, 6));
        assertEquals(30, loaded.spreadPercent());
        assertFalse(loaded.isFinished(2));
        loaded.updateOfOneTick();
        assertTrue(loaded.isCellOnFire(4, 6));
        assertEquals(20, loaded.spreadPercent());
    }

    @Test
    void demolitionCancelsDispatchAndPreventsBurningAReplacement()
    {
        var grid = street();
        grid.restoreConstruction(new PowerPlant(), 2, 4);
        grid.restoreConstruction(new ConstructionCompany(), 2, 5);
        grid.rebuildConnectionsAfterLoad();
        grid.restoreConstruction(new FireStation(), 2, 2);
        grid.restoreConstruction(new Residential(), 4, 6);
        var game = new Controller(grid, new StandardPolicy(), 5000, 120, 0);
        assertTrue(game.igniteFromLightning(4, 6));
        game.removeConstructionByPlayer(4, 6);
        game.placeConstruction(ConstructionType.RESIDENTIAL, 4, 6);
        assertFalse(game.getCellState(4, 6).onFire());
        assertTrue(game.fireRoutes().isEmpty());
        assertFalse(game.extinguish(4, 6));
    }
}
