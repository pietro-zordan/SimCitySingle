package model;

import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EnergyManagerTest
{
    // Verifica che un consumatore vicino venga collegato dopo il ripristino della rete.
    @Test
    void nearbyConsumerIsConnectedAfterRebuild()
    {
        Grid grid = new Grid();

        PowerPlant powerPlant = new PowerPlant();

        Residential residential = new Residential();

        grid.restoreConstruction(powerPlant, 10, 10);

        grid.restoreConstruction(residential, 10, 11);

        grid.rebuildConnectionsAfterLoad();

        assertTrue(residential.isPowerPlantConnected());

        assertSame(powerPlant, residential.getConnectedPowerPlant());
    }

    // Verifica che un consumatore fuori dall'area della centrale non venga collegato.
    @Test
    void consumerOutsideAreaIsNotConnected()
    {
        Grid grid = new Grid();

        PowerPlant powerPlant = new PowerPlant();

        Residential residential = new Residential();

        grid.restoreConstruction(powerPlant, 10, 10);

        grid.restoreConstruction(residential, 14, 10);

        grid.rebuildConnectionsAfterLoad();

        assertFalse(residential.isPowerPlantConnected());
    }

    // Verifica il rispetto della capacità energetica della centrale.
    @Test
    void powerPlantCapacityIsRespected()
    {
        Grid grid = new Grid();

        PowerPlant powerPlant = new PowerPlant();

        grid.restoreConstruction(powerPlant, 10, 10);

        List<Industrial> industrials = createIndustrials(grid, 7);

        grid.rebuildConnectionsAfterLoad();

        int connectedConstructions = 0;

        for (Industrial industrial : industrials)
        {
            if (industrial.isPowerPlantConnected())
            {
                connectedConstructions++;
            }
        }

        assertEquals(6, connectedConstructions);

        assertEquals(6000, grid.getPowerPlantUsedPower(powerPlant));

        assertEquals(7000, grid.getTotalEnergyDemand());
    }

    // Verifica il limite massimo di energia servibile restituito dalla griglia.
    @Test
    void maxEnergyServedIsAvailableFromGrid()
    {
        Grid grid = new Grid();

        assertEquals(10000, grid.getMaxEnergyServed());
    }

    // Verifica che una centrale nucleare estenda la capacità della rete.
    @Test
    void nuclearPlantExtendsGridCapacity()
    {
        Grid grid = new Grid();

        assertEquals(10000, grid.getMaxEnergyServed());

        grid.restoreConstruction(new NuclearPlant(), 10, 10);

        assertEquals(20000, grid.getMaxEnergyServed());
    }

    // Verifica che il limite della rete impedisca un nuovo consumatore.
    @Test
    void gridCapacityBlocksAnotherConsumer()
    {
        Grid grid = new Grid();

        createIndustrials(grid, 10);

        assertEquals(10000, grid.getTotalEnergyDemand());
        assertFalse(grid.canSupportConstruction(new Residential()));
        assertFalse(grid.canSupportConstruction(new NuclearPlant()));
        grid.requestEnergyExpansion(new Residential());
        assertTrue(grid.canSupportConstruction(new NuclearPlant()));
    }

    // Verifica che la centrale nucleare possa estendere la rete anche con domanda oltre il limite.
    @Test
    void nuclearPlantCanExtendGridEvenIfDemandIsAlreadyOverTheLimit()
    {
        Grid grid = new Grid();

        for (int i = 0; i < 25; i++)
        {
            grid.restoreConstruction(new Industrial(), i / 20, i % 20);
        }

        assertEquals(25000, grid.getTotalEnergyDemand());
        assertTrue(grid.canSupportConstruction(new NuclearPlant()));
    }

    // Una nuova costruzione che non entra nella capacità residua rende disponibile una sola espansione.
    @Test
    void blockedConsumerRequestsOneExpansionBeforeGridIsFull()
    {
        Grid grid = new Grid();
        createIndustrials(grid, 9);
        grid.restoreConstruction(new Residential(), 2, 10);
        assertEquals(9100, grid.getTotalEnergyDemand());
        assertFalse(grid.shouldShowNuclearPlant());

        grid.requestEnergyExpansion(new Industrial());
        assertTrue(grid.shouldShowNuclearPlant());
        grid.restoreConstruction(new NuclearPlant(), 2, 11);
        assertEquals(20000, grid.getMaxEnergyServed());
        assertFalse(grid.shouldShowNuclearPlant());
        assertFalse(grid.canSupportConstruction(new NuclearPlant()));
    }

    // Il giocatore deve poter colmare un deficit di 20000 con due centrali, senza acquistarne una terza.
    @Test
    void twoNuclearPlantsCoverThirtyThousandDemandWithoutAllowingAThird()
    {
        Grid grid = new Grid();
        createIndustrials(grid, 30);
        grid.placeConstruction(new Road(), 5, 5);
        City city = new City(grid, new policies.StandardPolicy(), 10000);

        assertEquals(30000, grid.getTotalEnergyDemand());
        assertEquals(10000, grid.getMaxEnergyServed());
        assertTrue(grid.shouldShowNuclearPlant());
        city.placeConstruction(new NuclearPlant(), 4, 5);
        assertEquals(20000, grid.getMaxEnergyServed());
        assertTrue(grid.shouldShowNuclearPlant());
        city.placeConstruction(new NuclearPlant(), 5, 4);
        assertEquals(30000, grid.getMaxEnergyServed());
        assertFalse(grid.shouldShowNuclearPlant());
        int budget = city.getBudget();
        assertThrows(IllegalStateException.class, () -> city.placeConstruction(new NuclearPlant(), 5, 6));
        assertEquals(budget, city.getBudget());
        assertTrue(grid.getCell(5, 6).isEmpty());

        // Una nuova richiesta effettiva può sbloccare la successiva espansione.
        assertThrows(IllegalStateException.class, () -> city.placeConstruction(new Residential(), 5, 6));
        assertTrue(grid.shouldShowNuclearPlant());
    }

    @Test
    void deficitRepairDoesNotAllowExtraNuclearPlantWhenSmallCapacityRemains()
    {
        Grid grid = new Grid();
        createIndustrials(grid, 29);
        for (int i = 0; i < 5; i++) grid.restoreConstruction(new Residential(), 2, i);
        assertEquals(29500, grid.getTotalEnergyDemand());
        grid.restoreConstruction(new NuclearPlant(), 3, 0);
        assertTrue(grid.shouldShowNuclearPlant());
        grid.restoreConstruction(new NuclearPlant(), 3, 1);
        assertEquals(30000, grid.getMaxEnergyServed());
        assertFalse(grid.canSupportConstruction(new NuclearPlant()));
    }

    // Crea le industrie necessarie per le verifiche di capacità della rete.
    private List<Industrial> createIndustrials(Grid grid, int number)
    {
        List<Industrial> industrials = new ArrayList<>();

        for (int row = 7; row <= 13 && industrials.size() < number; row++)
        {
            for (int column = 7; column <= 13 && industrials.size() < number; column++)
            {
                if (grid.getCell(row, column).isEmpty())
                {
                    Industrial industrial = new Industrial();

                    grid.restoreConstruction(industrial, row, column);

                    industrials.add(industrial);
                }
            }
        }

        return industrials;
    }

    @Test
    void pendingGridExpansionSurvivesSavingAndExpiresAfterOnePlant()
    {
        Grid grid = new Grid();
        createIndustrials(grid, 10);
        grid.requestEnergyExpansion(new Residential());
        var game = new Controller(grid, new StandardPolicy());
        assertTrue(game.shouldShowNuclearPlant());
        var gson = new Gson();
        Grid loaded = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreGrid();
        assertTrue(loaded.shouldShowNuclearPlant());
        loaded.restoreConstruction(new NuclearPlant(), 1, 1);
        assertFalse(loaded.shouldShowNuclearPlant());
    }
}
