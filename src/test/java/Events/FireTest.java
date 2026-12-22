package Events;

import model.City;
import model.Grid;
import model.NuclearPlant;
import model.Park;
import model.Construction;
import model.ConstructionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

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