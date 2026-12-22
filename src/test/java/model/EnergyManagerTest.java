package model;

import org.junit.jupiter.api.Test;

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

        assertEquals(24000, grid.getMaxEnergyServed());
    }

    // Verifica che una centrale nucleare estenda la capacità della rete.
    @Test
    void nuclearPlantExtendsGridCapacity()
    {
        Grid grid = new Grid();

        assertEquals(24000, grid.getMaxEnergyServed());

        grid.restoreConstruction(new NuclearPlant(), 10, 10);

        assertEquals(34000, grid.getMaxEnergyServed());
    }

    // Verifica che il limite della rete impedisca un nuovo consumatore.
    @Test
    void gridCapacityBlocksAnotherConsumer()
    {
        Grid grid = new Grid();

        for (int i = 0; i < 24; i++)
        {
            int row = i / 20;
            int column = i % 20;
            grid.restoreConstruction(new Industrial(), row, column);
        }

        assertEquals(24000, grid.getTotalEnergyDemand());
        assertFalse(grid.canSupportConstruction(new Residential()));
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

    // Verifica che la centrale nucleare diventi disponibile prima della saturazione della rete.
    @Test
    void nuclearPlantAppearsBeforeTheGridIsCompletelyFull()
    {
        Grid grid = new Grid();

        for (int i = 0; i < 23; i++)
        {
            grid.restoreConstruction(new Industrial(), i / 20, i % 20);
        }

        assertEquals(23000, grid.getTotalEnergyDemand());
        assertFalse(grid.shouldShowNuclearPlant());

        grid.restoreConstruction(new Residential(), 2, 10);

        assertEquals(23100, grid.getTotalEnergyDemand());
        assertTrue(grid.shouldShowNuclearPlant());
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
}
