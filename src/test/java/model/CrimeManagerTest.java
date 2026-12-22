package model;

import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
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

        Random random = mock(Random.class);
        when(random.nextDouble()).thenReturn(0.30);
        CrimeManager crimeManager = new CrimeManager(city, grid, random);

        boolean created = crimeManager.placeCriminalActivity(20);

        assertTrue(created);
        assertFalse(crimeManager.wasLastActivityDisguised());
        assertEquals(-300, city.getGlobalEconomy());
        assertEquals(-400, city.getGlobalHappiness());
    }

    // Il camuffamento vale solo per la nuova attività e non nasconde gli avvisi dei turni successivi.
    @Test
    void disguisedActivityProducesNothingAndDoesNotHideTheNextOrdinaryCrime()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 10, 10);
        City city = new City(grid, new StandardPolicy());
        Random random = mock(Random.class);
        when(random.nextDouble()).thenReturn(0.29, 0.80);
        when(random.nextBoolean()).thenReturn(true);
        CrimeManager crimeManager = new CrimeManager(city, grid, random);

        assertTrue(crimeManager.placeCriminalActivity(20));
        assertTrue(crimeManager.wasLastActivityDisguised());
        assertEquals(0, city.getGlobalEconomy());
        assertEquals(-400, city.getGlobalHappiness());
        assertEquals(200, grid.getTotalEnergyDemand());

        assertTrue(crimeManager.placeCriminalActivity(21));
        assertFalse(crimeManager.wasLastActivityDisguised());
        assertEquals(-300, city.getGlobalEconomy());
        assertEquals(2, countCriminalActivities(grid));
    }

    // Anche dopo molti turni la polizia ignora il riciclaggio e resta disponibile per altri bersagli.
    @Test
    void policeIgnoresDisguisedActivitiesWithoutUsingItsCooldown()
    {
        Grid grid = createGridWithPoweredPoliceStation();
        CriminalActivity hidden = new CriminalActivity();
        hidden.disguiseAs(ConstructionType.INDUSTRIAL);
        grid.restoreConstruction(hidden, 10, 10);
        CrimeManager manager = new CrimeManager(new City(grid, new StandardPolicy()), grid);

        assertFalse(manager.destroyCriminalActivity(100));
        assertEquals(0, manager.tryToDestroyCriminalActivities(100));
        CriminalActivity ordinary = new CriminalActivity();
        ordinary.setCreationTick(98);
        grid.restoreConstruction(ordinary, 10, 11);
        assertEquals(1, manager.tryToDestroyCriminalActivities(101));
        assertEquals(1, manager.getRemovedCriminalActivities());
        assertTrue(grid.getCell(10, 11).isEmpty());
        assertSame(hidden, grid.getCell(10, 10).getConstruction());
    }

    // Verifica che la criminalità non compaia prima del tick 20.
    @Test
    void criminalActivityCannotAppearBeforeTick20()
    {
        Grid grid = new Grid();
        City city = new City(grid, new StandardPolicy());

        grid.placeConstruction(new Road(), 10, 10);

        CrimeManager crimeManager = new CrimeManager(city, grid);

        assertFalse(crimeManager.placeCriminalActivity(19));

        assertEquals(0, countCriminalActivities(grid));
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

        assertFalse(crimeManager.tryToCreateCriminalActivity(20));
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
        assertFalse(crimeManager.placeCriminalActivity(20));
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
