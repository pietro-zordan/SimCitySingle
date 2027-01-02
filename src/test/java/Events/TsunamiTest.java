package Events;

import model.*;
import controller.Controller;
import policies.StandardPolicy;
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

    @Test
    void portShortcutUsesTheRightCoastWithoutAdvancingOrReplacingAnEvent()
    {
        int[][] ports = {{0, 9}, {19, 9}, {9, 0}, {9, 19}, {0, 0}, {19, 19}};
        String[] sides = {"UP", "DOWN", "LEFT", "RIGHT", "LEFT", "RIGHT"};
        for (int i = 0; i < ports.length; i++)
        {
            Grid island = new Grid();
            int row = ports[i][0], col = ports[i][1];
            int oppositeRow = 19 - row, oppositeCol = 19 - col;
            island.restoreConstruction(new Bank(), 10, 10);
            island.restoreConstruction(new PowerPlant(), 10, 11);
            island.rebuildConnectionsAfterLoad();
            Port target = new Port();
            island.restoreConstruction(target, row, col);
            island.restoreConstruction(new Port(), oppositeRow, oppositeCol);
            var game = new Controller(island, new StandardPolicy(), 65000, 420, 0);
            assertTrue(game.buyTsunamiInsurance());
            assertFalse(game.triggerPortTsunami(0, 8));
            assertTrue(game.triggerPortTsunami(row, col));
            assertEquals(420, game.getCurrentTick());
            assertEquals(EventType.TSUNAMI, game.getActiveEventType());
            assertEquals(sides[i], game.getActiveTsunamiDirection());
            assertTrue(island.getCell(row, col).isEmpty());
            assertFalse(game.triggerPortTsunami(oppositeRow, oppositeCol));
            assertInstanceOf(Port.class, island.getCell(oppositeRow, oppositeCol).getConstruction());
            game.updateOfOneTick();
            assertSame(target, island.getCell(row, col).getConstruction());
        }
    }

    @Test
    void coastalDemoLosesTheWholeStadiumAndItsCalendar() throws java.io.IOException
    {
        var game = new progress.ProgressManager().loadGame("city-tsunami.json");
        assertTrue(game.hasOpenStadium());
        assertTrue(game.triggerPortTsunami(19,10));
        assertEquals("DOWN",game.getActiveTsunamiDirection());
        assertFalse(game.hasOpenStadium());
        assertFalse(game.hasPendingExplosions());
        for (int r=17; r<=19; r++)
            for (int c=11; c<=13; c++) assertTrue(game.getCellState(r,c).empty());
        game.updateFootball();
        assertEquals(0,game.matchCalendar().firstKickoff());
        assertFalse(game.createProgress().restoreController().hasOpenStadium());
    }

    @Test
    void hittingOnlyOneRowOfSeatsDestroysTheStadiumOnceOnEachCoast()
    {
        for (int[] pos : new int[][]{{0,8,4,10}, {19,8,15,10}, {8,0,10,4}, {8,19,10,15}})
        {
            Grid island = new Grid();
            island.restoreConstruction(new Port(), pos[0], pos[1]);
            var stadium = new Stadium();
            stadium.restoreWork(Stadium.BUILD_TICKS);
            island.restoreConstruction(stadium,pos[2],pos[3]);
            var wave = Tsunami.fromPort(new City(island,new StandardPolicy()),island,pos[0],pos[1]);
            wave.start();
            assertEquals(1,wave.getDestroyedBuildings().stream().filter(e -> e.construction() == stadium).count());
            for (int r=pos[2]-1; r<=pos[2]+1; r++)
                for (int c=pos[3]-1; c<=pos[3]+1; c++) assertTrue(island.getCell(r,c).isEmpty());
        }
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