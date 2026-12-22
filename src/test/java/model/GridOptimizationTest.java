package model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/* Verifiche di regressione per gli indici della griglia e la distruzione ottimizzata. */
class GridOptimizationTest
{
    // Gli indici devono seguire anche le modifiche dirette alle celle e mantenere l'ordine per coordinate.
    @Test
    void indexesTrackCellChangesAndKeepRowMajorOrder()
    {
        Grid grid = new Grid();
        PowerPlant last = new PowerPlant();
        PowerPlant first = new PowerPlant();
        Park park = new Park();

        grid.restoreConstruction(last, 12, 12);
        grid.restoreConstruction(park, 4, 5);
        grid.restoreConstruction(first, 1, 1);

        assertEquals(List.of(first, park, last), grid.getConstructions());
        assertEquals(List.of(first, last), grid.getAllPowerPlants());

        grid.getCell(1, 1).removeConstruction();
        assertEquals(List.of(park, last), grid.getConstructions());
        assertEquals(List.of(last), grid.getAllPowerPlants());

        grid.getCell(0, 0).placeConstruction(first);
        assertEquals(List.of(first, park, last), grid.getConstructions());
        assertEquals(List.of(first, last), grid.getAllPowerPlants());

        // Le liste pubbliche restano copie e non espongono gli indici interni.
        grid.getConstructions().clear();
        grid.getAllPowerPlants().clear();
        assertEquals(3, grid.getConstructions().size());
        assertEquals(2, grid.getAllPowerPlants().size());
    }

    // L'espansione non deve perdere le celle esistenti o alterarne l'ordine.
    @Test
    void indexesRemainValidAfterExpansion()
    {
        Grid grid = new Grid();
        for (int index = 0; index < 396; index++)
        {
            grid.restoreConstruction(new Road(), index / 20, index % 20);
        }

        Cell oldCell = grid.getCell(19, 15);
        assertTrue(grid.expandIfNeeded());
        assertSame(oldCell, grid.getCell(19, 15));
        assertEquals(396, grid.getOccupiedCellCount());

        PowerPlant plant = new PowerPlant();
        grid.restoreConstruction(plant, 29, 29);
        assertEquals(397, grid.getConstructions().size());
        assertEquals(List.of(plant), grid.getAllPowerPlants());

        grid.removeConstruction(29, 29);
        assertEquals(396, grid.getConstructions().size());
        assertTrue(grid.getAllPowerPlants().isEmpty());
    }

    // Confronta la nuova distruzione in blocco con la sequenza originale di singole distruzioni.
    @Test
    void batchedEarthquakePreservesGridAndPowerAssignments()
    {
        Grid serial = createCity();
        Grid batched = createCity();

        Cell[] line = new Cell[batched.getNumberOfColumns()];
        for (int column = 0; column < line.length; column++)
        {
            serial.destroyArea(10, column, 0);
            line[column] = batched.getCell(10, column);
        }
        batched.destroyCells(line);

        assertEquals(serial.getOccupiedCellCount(), batched.getOccupiedCellCount());
        assertEquals(serial.getEnergyConsumed(), batched.getEnergyConsumed());
        assertEquals(serial.getTotalEnergyDemand(), batched.getTotalEnergyDemand());

        for (int row = 0; row < serial.getNumberOfRows(); row++)
        {
            for (int column = 0; column < serial.getNumberOfColumns(); column++)
            {
                Construction expected = serial.getCell(row, column).getConstruction();
                Construction actual = batched.getCell(row, column).getConstruction();

                if (expected == null)
                {
                    assertNull(actual);
                }
                else
                {
                    assertNotNull(actual);
                    assertEquals(expected.getType(), actual.getType());
                    assertEquals(expected.isRoadConnected(), actual.isRoadConnected());
                    assertEquals(expected.isPowered(), actual.isPowered());
                    assertEquals(plantPosition(serial, expected.getConnectedPowerPlant()),
                            plantPosition(batched, actual.getConnectedPowerPlant()));
                }
            }
        }
        assertEquals(serial.getExplosions().size(), batched.getExplosions().size());
        for (int i = 0; i < serial.getExplosions().size(); i++)
        {
            ExplosionInfo expected = serial.getExplosions().get(i);
            ExplosionInfo actual = batched.getExplosions().get(i);
            assertEquals(expected.getRow(), actual.getRow());
            assertEquals(expected.getColumn(), actual.getColumn());
            assertEquals(expected.getRadius(), actual.getRadius());
            assertEquals(expected.isNuclear(), actual.isNuclear());
        }
    }

    // Prepara centrali sovrapposte, edifici concorrenti per l'energia e una centrale nucleare sulla linea.
    private Grid createCity()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new PowerPlant(), 9, 6);
        grid.restoreConstruction(new PowerPlant(), 10, 9);
        grid.restoreConstruction(new PowerPlant(), 9, 12);
        grid.restoreConstruction(new NuclearPlant(), 10, 17);

        for (int column = 3; column < 19; column++)
        {
            grid.restoreConstruction(new Road(), 11, column);
        }
        for (int row = 7; row <= 13; row++)
        {
            for (int column = 5; column <= 14; column++)
            {
                if (grid.getCell(row, column).isEmpty())
                {
                    if ((row + column) % 3 == 0)
                    {
                        grid.restoreConstruction(new Residential(), row, column);
                    }
                    else
                    {
                        grid.restoreConstruction(new Industrial(), row, column);
                    }
                }
            }
        }

        grid.rebuildConnectionsAfterLoad();
        return grid;
    }

    // Identifica la centrale collegata tramite le coordinate, confrontabili fra due griglie distinte.
    private int plantPosition(Grid grid, PowerPlant plant)
    {
        if (plant == null)
        {
            return -1;
        }
        for (int row = 0; row < grid.getNumberOfRows(); row++)
        {
            for (int column = 0; column < grid.getNumberOfColumns(); column++)
            {
                if (grid.getCell(row, column).getConstruction() == plant)
                {
                    return row * grid.getNumberOfColumns() + column;
                }
            }
        }
        fail("Connected power plant not found in the grid");
        return -1;
    }

    // Controlla che l'ottimizzazione del consumo non alteri l'ordine FIFO degli scollegamenti.
    @Test
    void overloadKeepsTheOriginalConnectionOrder()
    {
        Grid grid = new Grid();
        PowerPlant plant = new PowerPlant();
        grid.restoreConstruction(plant, 10, 10);
        Industrial[] buildings = new Industrial[7];

        for (int i = 0; i < buildings.length; i++)
        {
            buildings[i] = new Industrial();
            grid.restoreConstruction(buildings[i], 9, 7 + i);
        }

        grid.rebuildConnectionsAfterLoad();
        assertFalse(buildings[0].isPowered());
        for (int i = 1; i < buildings.length; i++)
        {
            assertSame(plant, buildings[i].getConnectedPowerPlant());
        }
        assertEquals(6000, grid.getPowerPlantUsedPower(plant));

        grid.destroyArea(9, 13, 0);
        assertSame(plant, buildings[0].getConnectedPowerPlant());
        assertEquals(6000, grid.getPowerPlantUsedPower(plant));
    }
}
