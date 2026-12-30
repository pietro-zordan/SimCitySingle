package Events;

import model.City;
import model.Grid;
import model.FireStation;
import model.NuclearPlant;
import model.Park;
import model.Construction;
import model.ConstructionType;
import model.Road;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FireTest {

    private Grid grid;
    private City city;
    private Fire fire;

    private static class TestBuilding extends Construction {
        // Crea una costruzione utilizzata per simulare la propagazione dell'incendio.
        public TestBuilding() {
            super(10, 10, 100);
        }

        // Restituisce il tipo della costruzione di prova.
        @Override
        public ConstructionType getType() {
            return ConstructionType.RESIDENTIAL;
        }
    }

    // La strada piega dopo 16 celle per provare anche i tragitti lunghi sulla mappa 20x20.
    @ParameterizedTest
    @CsvSource({"1,100", "5,100", "6,90", "10,90", "11,75", "15,75",
            "16,60", "20,60", "21,40", "30,40", "31,20"})
    void rescueChanceUsesOnlyRoadCells(int distance, int chance)
    {
        grid.restoreConstruction(new FireStation(), 1, 0);
        for (int i = 1; i <= distance; i++)
            grid.restoreConstruction(new Road(), 1 + Math.max(0, i - 16), Math.min(i, 16));
        var target = grid.getCell(1 + Math.max(0, distance - 15), Math.min(distance + 1, 16));

        for (int roll = chance - 1; roll <= Math.min(chance, 99); roll++)
        {
            if (target.isEmpty()) grid.restoreConstruction(new TestBuilding(), target.getRow(), target.getColumn());
            var dice = mock(Random.class);
            when(dice.nextInt(100)).thenReturn(roll);
            var event = new Fire(city, grid, dice);
            assertTrue(event.igniteBuilding(target));
            event.updateOfOneTick();
            assertEquals(roll >= chance, target.isEmpty());
            if (chance == 100) verifyNoInteractions(dice);
            else verify(dice).nextInt(100);
        }
    }

    @Test
    void adjacentStationStillNeedsARoad()
    {
        grid.restoreConstruction(new FireStation(), 1, 0);
        grid.restoreConstruction(new TestBuilding(), 1, 1);
        var target = grid.getCell(1, 1);
        assertTrue(fire.igniteBuilding(target));
        assertTrue(fire.routes().isEmpty());
        fire.updateOfOneTick();
        assertTrue(target.isEmpty());
    }

    @Test
    void detourCanCostTheBuildingAndNextTickDoesNotRetry()
    {
        // Due celle in linea d'aria, nove di strada a U.
        grid.restoreConstruction(new FireStation(), 2, 1);
        for (int col = 2; col <= 5; col++)
        {
            grid.restoreConstruction(new Road(), 2, col);
            grid.restoreConstruction(new Road(), 4, col);
        }
        grid.restoreConstruction(new Road(), 3, 5);
        grid.restoreConstruction(new model.CriminalActivity(), 4, 1);
        grid.restoreConstruction(new Park(), 5, 1);
        city.refreshStatistics();
        int before = city.getGlobalHappiness();
        var dice = mock(Random.class);
        when(dice.nextInt(100)).thenReturn(90, 0);
        var event = new Fire(city, grid, dice);
        var target = grid.getCell(4, 1);
        assertTrue(event.igniteBuilding(target));
        var station = event.routes().get(0).get(0);
        assertTrue(event.extinguish(target, station));
        assertTrue(target.isEmpty());
        assertEquals(before + 400, city.getGlobalHappiness());
        assertTrue(event.getUsedStations().contains(station));
        assertFalse(event.extinguish(target, station));
        event.updateOfOneTick();
        assertTrue(event.isCellOnFire(5, 1));
        verify(dice, times(2)).nextInt(100);
    }

    @Test
    void delayedEnginesIncreaseSpreadOnlyOnTheirRoute()
    {
        var dice = mock(Random.class);
        when(dice.nextInt(100)).thenReturn(54);
        for (var kind : new model.Road.Kind[]{model.Road.Kind.CLASSIC, model.Road.Kind.FOUR_LANES})
        {
            Grid town = new Grid();
            town.restoreConstruction(new FireStation(), 2, 1);
            town.restoreConstruction(new model.Road(kind), 2, 2);
            town.restoreConstruction(new model.Port(), 1, 2);
            town.restoreConstruction(new TestBuilding(), 2, 3);
            town.restoreConstruction(new Park(), 2, 4);
            var event = new Fire(new City(town, new policies.StandardPolicy()), town, dice);
            assertTrue(event.igniteBuilding(town.getCell(2, 3)));
            assertTrue(event.extinguish(town.getCell(2, 3)));
            assertEquals(kind == model.Road.Kind.CLASSIC, event.getQueuedCells().contains(town.getCell(2, 4)));
        }
    }

    // Prepara la griglia e l'evento incendio prima di ogni test.
    @BeforeEach
    void setUp() {
        grid = new Grid();
        city = new City(grid, policies.PolicyFactory.create(policies.PolicyType.STANDARD));
        fire = new Fire(city, grid);
    }

    // Verifica che un incendio non inizi senza celle incendiabili, anche quando la probabilità è soddisfatta.
    @Test
    void testCanStartFalseWithoutBurnableCellsEvenWithCorrectProbability() {
        fire.setProbability(fire.launchNumber - 1);

        assertFalse(fire.canStart());
    }

    // Verifica che l'incendio possa iniziare con celle incendiabili e probabilità soddisfatta.
    @Test
    void testCanStartTrueWithBurnableCellsAndCorrectProbability() {
        TestBuilding building = new TestBuilding();
        grid.restoreConstruction(building, 5, 5);

        fire.setProbability(fire.launchNumber - 1);

        assertTrue(fire.canStart());
    }

    // Verifica che l'incendio non inizi se la probabilità non è soddisfatta.
    @Test
    void testCanStartFalseWithWrongProbabilityEvenWithBurnableCells() {
        TestBuilding building = new TestBuilding();
        grid.restoreConstruction(building, 5, 5);

        fire.setProbability(0);

        assertFalse(fire.canStart());
    }

    // Verifica che una centrale nucleare protetta non prenda fuoco.
    @Test
    void protectedNuclearPlantCannotCatchFire() {
        NuclearPlant nuclearPlant = new NuclearPlant();
        nuclearPlant.setFireProtected(true);
        grid.restoreConstruction(nuclearPlant, 5, 5);

        fire.setProbability(fire.launchNumber - 1);

        assertFalse(fire.canStart());

        fire.burn(grid.getCell(5, 5));

        assertSame(nuclearPlant, grid.getCell(5, 5).getConstruction());
    }

    @Test
    void parkHasFourChancesToStartTheFireOnlyWithoutStations()
    {
        grid.restoreConstruction(new Park(), 5, 5);
        grid.restoreConstruction(new TestBuilding(), 5, 6);
        assertEquals(4, countParkStarts(5));
        grid.restoreConstruction(new FireStation(), 1, 1);
        assertEquals(1, countParkStarts(3));
        grid.removeConstruction(1, 1);
        assertEquals(4, countParkStarts(5));
    }

    // Prova ogni possibile estrazione una volta, senza dipendere dalla fortuna.
    private int countParkStarts(int choices)
    {
        int starts = 0;
        for (int i = 0; i < choices; i++)
        {
            Random random = mock(Random.class);
            when(random.nextInt(choices)).thenReturn(i);
            Fire event = new Fire(city, grid, random);
            event.start();
            verify(random).nextInt(choices);
            assertEquals(1, event.getPendingCells().size());
            if (event.isCellOnFire(5, 5)) starts++;
        }
        return starts;
    }

    @Test
    void spreadBurnsUnprotectedParkBelowNinetyAndRemovesItNextTick()
    {
        grid.restoreConstruction(new TestBuilding(), 5, 5);
        grid.restoreConstruction(new Park(), 5, 6);
        grid.restoreConstruction(new TestBuilding(), 5, 4);
        Random random = mock(Random.class);
        when(random.nextInt(100)).thenReturn(89);
        Fire event = new Fire(city, grid, random);
        assertTrue(event.igniteBuilding(grid.getCell(5, 5)));
        event.updateOfOneTick();
        assertTrue(event.isCellOnFire(5, 6));
        assertFalse(event.isCellOnFire(5, 4));
        event.updateOfOneTick();
        assertTrue(grid.getCell(5, 6).isEmpty());
        assertFalse(grid.getCell(5, 4).isEmpty());
    }

    @Test
    void spreadHasAnExactCutoffAndRevertsToNormalWithAStation()
    {
        grid.restoreConstruction(new Park(), 5, 5);
        Random random = mock(Random.class);
        when(random.nextInt(100)).thenReturn(90, 50, 49);
        Fire event = new Fire(city, grid, random);
        event.willItBurn(grid.getCell(5, 5));
        assertTrue(event.getQueuedCells().isEmpty());
        grid.restoreConstruction(new FireStation(), 1, 1);
        event = new Fire(city, grid, random);
        event.willItBurn(grid.getCell(5, 5));
        assertTrue(event.getQueuedCells().isEmpty());
        event = new Fire(city, grid, random);
        event.willItBurn(grid.getCell(5, 5));
        assertEquals(1, event.getQueuedCells().size());
    }

    // L'incendio elimina il bonus di felicità del parco e si esaurisce se non ci sono vicini.
    @Test
    void fireRemovesParkAndRefreshesHappiness() {
        Park park = new Park();
        grid.restoreConstruction(park, 5, 5);
        city.refreshStatistics();

        fire.start();

        assertTrue(fire.isCellOnFire(5, 5));
        assertFalse(fire.isFinished(1));

        int initialHappiness = city.getGlobalHappiness();
        fire.updateOfOneTick();

        assertTrue(grid.getCell(5, 5).isEmpty());
        assertTrue(fire.isFinished(1));
        assertEquals(initialHappiness - park.getHappinessImpact(), city.getGlobalHappiness());
    }
}