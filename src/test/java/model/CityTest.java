package model;

import Events.EconomicBoom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import policies.Policy;
import policies.PolicyType;

import static org.junit.jupiter.api.Assertions.*;

class CityTest {

    private Grid grid;
    private Policy defaultPolicy;
    private City city;

    private static class DummyPolicy implements Policy {
        private final int cost;
        private final int economyBonus;

        // Crea una politica di prova per isolare il comportamento della città.
        public DummyPolicy(int cost, int economyBonus) {
            this.cost = cost;
            this.economyBonus = economyBonus;
        }

        // Restituisce il valore di inquinamento secondo la politica di prova.
        @Override
        public int modifyPollution(int pollution) {
            return pollution;
        }

        // Restituisce il valore economico secondo la politica di prova.
        @Override
        public int modifyEconomy(int economy) {
            return economy + economyBonus;
        }

        // Calcola il costo di piazzamento secondo la politica di prova.
        @Override
        public int calculatePlacementCost(Construction construction) {
            return cost; // Restituisce il costo configurato (es. -500)
        }

        // Restituisce il tipo della politica di prova.
        @Override
        public PolicyType getType() {
            return null;
        }

        // Restituisce il nome della politica di prova.
        @Override
        public String getName() {
            return "";
        }
    }

    // Inizializza la città e la griglia prima di ciascun test.
    @BeforeEach
    void setUp() {
        grid = new Grid();
        defaultPolicy = new DummyPolicy(-500, 0);
        city = new City(grid, defaultPolicy, 2500);
    }

    // Verifica i costruttori della città e il bilancio iniziale.
    @Test
    void testConstructorsAndInitialBudget() {

        City customCity = new City(grid, defaultPolicy, 3000);
        assertEquals(3000, customCity.getBudget());
        assertEquals(defaultPolicy, customCity.getCurrentPolicy());

        City defaultCity = new City(grid, defaultPolicy);
        assertEquals(2500, defaultCity.getBudget());

        assertThrows(IllegalArgumentException.class, () -> new City(null, defaultPolicy, 1000));
        assertThrows(IllegalArgumentException.class, () -> new City(grid, null, 1000));
        City indebtedCity = new City(grid, defaultPolicy, -10);
        assertEquals(-10, indebtedCity.getBudget());
    }

    // Verifica l'aggiornamento positivo e negativo del bilancio.
    @Test
    void testUpdateBudgetPositiveAndNegative() {

        city.updateBudget(500);
        assertEquals(3000, city.getBudget());

        city.updateBudget(-1000);
        assertEquals(2000, city.getBudget());
    }

    // Verifica l'errore prodotto quando il bilancio non consente l'operazione.
    @Test
    void testUpdateBudgetInsufficientThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> city.updateBudget(-3000));

        assertEquals(2500, city.getBudget());
    }

    // Verifica la diminuzione della felicità complessiva.
    @Test
    void testDecreaseGlobalHappiness() {
        assertEquals(0, city.getGlobalHappiness());
        city.decreaseGlobalHappiness(15);
        assertEquals(-15, city.getGlobalHappiness());
    }

    @Test
    void happinessCountsBuildingsAndPenaltiesWithoutNeighborhoodBonuses() {
        for (int col = 0; col < 4; col++) grid.restoreConstruction(new Road(), 1, col);
        grid.restoreConstruction(new PowerPlant(), 2, 0);
        var home = new Residential();
        home.restoreState(30, 1, 1, 1, 0);
        grid.restoreConstruction(home, 0, 0);
        grid.restoreConstruction(new Commercial(), 0, 1);
        grid.restoreConstruction(new PoliceStation(), 0, 2);
        grid.restoreConstruction(new FireStation(), 0, 3);
        grid.restoreConstruction(new Park(), 2, 1);
        grid.rebuildConnectionsAfterLoad();
        city.refreshStatistics();
        assertEquals(350, city.getGlobalHappiness()); // Parco +200, negozio alimentato +150.

        city.decreaseGlobalHappiness(500);
        EconomicBoom boom = new EconomicBoom(city, grid);
        boom.start();
        city.refreshStatistics();
        assertEquals(-150, city.getGlobalHappiness());
        boom.end();
        city.refreshStatistics();
        assertEquals(-150, city.getGlobalHappiness());
    }

    @Test
    void savedCityKeepsHappinessAfterReload() throws java.io.IOException {
        var game = new progress.ProgressManager().loadGame("city-tsunami.json");
        assertEquals(game.getHappiness(), game.createProgress().restoreController().getHappiness());
    }

    // Verifica l'assegnazione di una politica valida e il rifiuto di una politica nulla.
    @Test
    void testSetPolicyValidAndNull() {
        assertEquals(defaultPolicy, city.getCurrentPolicy());

        Policy newPolicy = new DummyPolicy(-200, 50);
        city.setPolicy(newPolicy);
        assertEquals(newPolicy, city.getCurrentPolicy());

        city.setPolicy(null);
        assertEquals(newPolicy, city.getCurrentPolicy());
    }

    // Verifica che ogni tick aggiunga il valore economico una sola volta.
    @Test
    void testUpdateOfOneTickAddsEconomyOnce() {
        int initialBudget = city.getBudget();
        int initialEconomy = city.getGlobalEconomy();

        city.updateOfOneTick();

        assertEquals(initialBudget + initialEconomy, city.getBudget());
    }

    // Verifica che il numero di disoccupati non diventi negativo.
    @Test
    void unemploymentNeverBecomesNegative()
    {
        Grid employmentGrid = new Grid();

        employmentGrid.restoreConstruction(new Residential(), 5, 5);

        Industrial industry = new Industrial();
        employmentGrid.restoreConstruction(industry, 5, 6);
        PowerPlant plant = new PowerPlant();
        industry.connectToPowerPlant(plant);

        City employmentCity = new City(employmentGrid, defaultPolicy, 2500);

        assertEquals(0, employmentCity.getGlobalUnemployed());
        plant.suspend();
        employmentCity.refreshStatistics();
        assertEquals(10, employmentCity.getGlobalUnemployed());
        plant.resume();
        employmentCity.refreshStatistics();
        assertEquals(0, employmentCity.getGlobalUnemployed());
    }

    // Verifica che il piazzamento fallisca quando la capacità della rete è esaurita.
    @Test
    void placementFailsWhenGridCapacityIsFull()
    {
        Grid capacityGrid = new Grid();

        for (int i = 0; i < 24; i++)
        {
            int row = i / 20;
            int column = i % 20;
            capacityGrid.restoreConstruction(new Industrial(), row, column);
        }

        City capacityCity = new City(capacityGrid, defaultPolicy, 10000);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> capacityCity.placeConstruction(new Residential(), 5, 5));

        assertEquals("You need to expand the grid capacity before placing more constructions", exception.getMessage());
    }

    // Verifica il rifiuto di una costruzione nulla o di un acquisto con fondi insufficienti.
    @Test
    void testPlaceConstructionNullOrInsufficientBudget()
    {
        assertThrows(IllegalArgumentException.class, () -> city.placeConstruction(null, 0, 0));

        City poorCity = new City(grid, new DummyPolicy(-500, 0), 10);

        Construction residential = new Residential();

        assertThrows(IllegalStateException.class, () -> poorCity.placeConstruction(residential, 0, 0));

        assertEquals(10, poorCity.getBudget());
    }

    @Test
    void severePenaltiesNeverTurnIntoPositiveHappiness()
    {
        var factory = new Industrial();
        factory.connectToPowerPlant(new PowerPlant());
        grid.restoreConstruction(factory, 1, 5);
        grid.restoreConstruction(new Residential(), 1, 6);
        city.refreshStatistics();
        city.decreaseGlobalHappiness(Integer.MAX_VALUE);
        assertEquals(Integer.MIN_VALUE, city.getGlobalHappiness());
        city.decreaseGlobalHappiness(1000);
        city.refreshStatistics();
        assertEquals(Integer.MIN_VALUE, city.getGlobalHappiness());
        assertEquals(Integer.MAX_VALUE, city.saveHappinessState().penalty());
    }
}
