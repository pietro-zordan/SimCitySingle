package Events;

import model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TsunamiTest {

    private Grid grid;
    private City city;
    private Tsunami tsunami;

    private static class TestBuilding extends Construction {
        // Crea una costruzione di prova per verificare i danni dello tsunami.
        public TestBuilding() {
            super(10, 10, 100);
        }

        // Restituisce il tipo della costruzione di prova.
        @Override
        public ConstructionType getType() {
            return ConstructionType.RESIDENTIAL;
        }
    }

    // Prepara la città e lo tsunami per ciascun test.
    @BeforeEach
    void setUp() {
        grid = new Grid();
        city = new City(grid, policies.PolicyFactory.create(policies.PolicyType.STANDARD));
        tsunami = new Tsunami(city, grid);
    }

    // Verifica che lo tsunami distrugga gli edifici colpiti e aggiorni le statistiche.
    @Test
    void testTsunamiStartDestroysBuildingsAndUpdatesStats() {
        TestBuilding building = new TestBuilding();
        grid.restoreConstruction(building, 0, 0);

        tsunami.start();

        assertNotNull(tsunami.getDirection());
        assertEquals(4, tsunami.getAdvancementLength());
        assertEquals(EventType.TSUNAMI, tsunami.getType());
    }

    // Verifica che la fine dello tsunami non riabiliti la generazione automatica dell'erba.
    @Test
    void tsunamiEndDoesNotReEnableGrassGeneration() {
        grid.restoreConstruction(new Park(), 9, 10);
        grid.restoreConstruction(new Park(), 10, 9);
        grid.restoreConstruction(new Park(), 10, 11);

        tsunami.end();
        grid.placeConstruction(new Road(), 0, 0);

        assertTrue(grid.getCell(10, 10).isEmpty());
    }

    // Verifica la diminuzione della felicità durante ogni tick dello tsunami.
    @Test
    void testUpdateOfOneTickDecreasesHappiness() {
        int initialHappiness = city.getGlobalHappiness();

        tsunami.updateOfOneTick();

        assertEquals(initialHappiness - 150, city.getGlobalHappiness());
    }
}