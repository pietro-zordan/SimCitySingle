package model;

import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CrimeManagerTest
{
    // Verifica che il piazzamento della criminalità aggiorni le statistiche cittadine.
    @Test
    void placingCriminalActivityRefreshesCityStatistics()
    {
        Grid grid = new Grid();
        City city = new City(grid, new StandardPolicy());

        grid.placeConstruction(new Road(), 10, 10);
        grid.placeConstruction(new PowerPlant(), 9, 10);

        Random random = mock(Random.class);
        when(random.nextDouble()).thenReturn(0.30);
        CrimeManager crimeManager = new CrimeManager(city, grid, random);

        boolean created = crimeManager.placeCriminalActivity(50);

        assertTrue(created);
        assertFalse(crimeManager.wasLastActivityDisguised());
        assertEquals(-300, city.getGlobalEconomy());
        assertEquals(-400, city.getGlobalHappiness());
    }

    // Anche con un'estrazione che prima attivava la copertura, tutte le attività sono visibili.
    @Test
    void disguisesAreTemporarilyDisabledForNewActivities()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 10, 10);
        grid.placeConstruction(new PowerPlant(), 9, 10);
        City city = new City(grid, new StandardPolicy());
        Random random = mock(Random.class);
        when(random.nextDouble()).thenReturn(0.01);
        when(random.nextBoolean()).thenReturn(true);
        CrimeManager crimeManager = new CrimeManager(city, grid, random);

        assertTrue(crimeManager.placeCriminalActivity(50));
        assertFalse(crimeManager.wasLastActivityDisguised());
        assertEquals(-300, city.getGlobalEconomy());
        assertEquals(-400, city.getGlobalHappiness());
        assertEquals(200, grid.getTotalEnergyDemand());

        assertTrue(crimeManager.placeCriminalActivity(51));
        assertFalse(crimeManager.wasLastActivityDisguised());
        assertEquals(-600, city.getGlobalEconomy());
        assertEquals(2, countCriminalActivities(grid));
    }

    // Anche le attività già camuffate in un salvataggio tornano individuabili dalla polizia.
    @Test
    void policeCanRemovePreviouslyDisguisedActivities()
    {
        Grid grid = createGridWithPoweredPoliceStation();
        CriminalActivity hidden = new CriminalActivity();
        hidden.disguiseAs(ConstructionType.INDUSTRIAL);
        hidden.setCreationTick(97);
        grid.restoreConstruction(hidden, 10, 10);
        CrimeManager manager = new CrimeManager(new City(grid, new StandardPolicy()), grid);

        assertFalse(hidden.isDisguised());
        assertEquals(ConstructionType.INDUSTRIAL, hidden.getDisguise());
        assertEquals(-300, hidden.getMoneyProduction());
        assertEquals(0, manager.tryToDestroyCriminalActivities(99));
        assertEquals(1, manager.tryToDestroyCriminalActivities(100));
        assertEquals(1, manager.getRemovedCriminalActivities());
        assertTrue(grid.getCell(10, 10).isEmpty());
    }

    // A parità di economia, posizione ed estrazione, il primo tick valido è il 50.
    @Test
    void criminalActivityUnlocksAtTick50()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 10, 10);
        grid.placeConstruction(new PowerPlant(), 9, 10);
        City city = mock(City.class);
        when(city.getGlobalEconomy()).thenReturn(1000);
        Random random = mock(Random.class);
        when(random.nextDouble()).thenReturn(0.01);
        CrimeManager crimeManager = new CrimeManager(city, grid, random);

        assertFalse(crimeManager.placeCriminalActivity(49));
        assertFalse(crimeManager.tryToCreateCriminalActivity(49));
        assertEquals(0, countCriminalActivities(grid));
        assertTrue(crimeManager.tryToCreateCriminalActivity(50));
        assertEquals(1, countCriminalActivities(grid));
    }

    // Verifica che un calo improvviso della felicità non generi direttamente criminalità.
    @Test
    void suddenHappinessDropDoesNotCreateCriminalActivity()
    {
        Grid grid = new Grid();
        City city = new City(grid, new StandardPolicy());

        grid.placeConstruction(new Road(), 10, 10);

        CrimeManager crimeManager = new CrimeManager(city, grid);

        city.decreaseGlobalHappiness(1200);

        assertFalse(crimeManager.tryToCreateCriminalActivity(50));
        assertEquals(0, countCriminalActivities(grid));
    }

    // Verifica che la criminalità non occupi l'ultima cella edificabile.
    @Test
    void criminalActivityDoesNotUseLastBuildableCell()
    {
        Grid grid = new Grid();
        City city = new City(grid, new StandardPolicy());

        grid.restoreConstruction(new Road(), 10, 10);
        grid.restoreConstruction(new Park(), 9, 10);
        grid.restoreConstruction(new Park(), 11, 10);
        grid.restoreConstruction(new Park(), 10, 9);

        CrimeManager crimeManager = new CrimeManager(city, grid);

        assertEquals(1, grid.getBuildableCells().size());
        assertFalse(crimeManager.placeCriminalActivity(50));
        assertTrue(grid.getCell(10, 11).isEmpty());
    }


    // Verifica che la polizia rimuova un gruppo terroristico soltanto dopo cinque tick.
    @Test
    void policeRemovesTerroristicGroupOnlyAfterFiveTicks()
    {
        Grid grid = createGridWithPoweredPoliceStation();

        TerroristicGroup terroristicGroup = new TerroristicGroup();
        grid.restoreConstruction(terroristicGroup, 10, 10);

        City city = new City(grid, new StandardPolicy());
        CrimeManager crimeManager = new CrimeManager(city, grid);

        for (int i = 0; i < 4; i++)
        {
            terroristicGroup.updateOfOneTick();
        }

        assertEquals(0, crimeManager.tryToDestroyCriminalActivities(4));
        assertFalse(grid.getCell(10, 10).isEmpty());

        terroristicGroup.updateOfOneTick();

        assertEquals(1, crimeManager.tryToDestroyCriminalActivities(5));
        assertEquals(0, crimeManager.getRemovedCriminalActivities());
        assertEquals(1, crimeManager.getRemovedTerroristicGroups());
        assertTrue(grid.getCell(10, 10).isEmpty());
    }

    // Verifica che una singola stazione di polizia rimuova al massimo una minaccia.
    @Test
    void onePoliceStationRemovesOnlyOneThreat()
    {
        Grid grid = createGridWithPoweredPoliceStation();

        CriminalActivity criminalActivity = new CriminalActivity();

        criminalActivity.setCreationTick(0);

        grid.restoreConstruction(criminalActivity, 10, 10);
        TerroristicGroup terroristicGroup = new TerroristicGroup();
        terroristicGroup.setLifetimeTicks(5);
        grid.restoreConstruction(terroristicGroup, 10, 11);

        City city = new City(grid, new StandardPolicy());

        CrimeManager crimeManager = new CrimeManager(city, grid);

        assertEquals(1, crimeManager.tryToDestroyCriminalActivities(15));

        // Nello stesso tick la stazione è in cooldown:
        // non può rimuovere anche l'altra minaccia.
        assertEquals(0, crimeManager.tryToDestroyCriminalActivities(15));
        assertEquals(1, countThreats(grid));
    }

    // Verifica l'intervallo di quindici tick tra due rimozioni della polizia.
    @Test
    void policeWaitsFifteenTicksBetweenRemovals()
    {
        Grid grid = createGridWithPoweredPoliceStation();

        CriminalActivity first = new CriminalActivity();
        first.setCreationTick(50);
        CriminalActivity second = new CriminalActivity();
        second.setCreationTick(50);
        grid.restoreConstruction(first, 10, 10);
        grid.restoreConstruction(second, 10, 11);

        CrimeManager crimeManager = new CrimeManager(new City(grid, new StandardPolicy()), grid);

        assertEquals(1, crimeManager.tryToDestroyCriminalActivities(60));
        assertEquals(0, crimeManager.tryToDestroyCriminalActivities(74));
        assertEquals(1, countThreats(grid));
        assertEquals(1, crimeManager.tryToDestroyCriminalActivities(75));
        assertEquals(0, countThreats(grid));
    }

    // Prepara una griglia con una stazione di polizia alimentata.
    private Grid createGridWithPoweredPoliceStation()
    {
        Grid grid = new Grid();

        grid.restoreConstruction(new PowerPlant(), 5, 5);
        grid.restoreConstruction(new PoliceStation(), 5, 6);

        grid.rebuildConnectionsAfterLoad();

        return grid;
    }

    // Conta le attività criminali presenti nella griglia di prova.
    private int countCriminalActivities(Grid grid)
    {
        int count = 0;

        for (Construction construction : grid.getConstructions())
        {
            if (construction instanceof CriminalActivity)
            {
                count++;
            }
        }

        return count;
    }

    // Conta le minacce presenti nella griglia di prova.
    private int countThreats(Grid grid)
    {
        int count = 0;

        for (Construction construction : grid.getConstructions())
        {
            if (construction instanceof CriminalActivity || construction instanceof TerroristicGroup)
            {
                count++;
            }
        }

        return count;
    }
}
