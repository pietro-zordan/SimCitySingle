package Events;

import model.*;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import static org.junit.jupiter.api.Assertions.*;

class EarthquakeTest
{
    // Crea un terremoto deterministico per verificare sempre la stessa linea.
    private Earthquake fixedEarthquake(City city, Grid grid, String direction)
    {
        return new Earthquake(city, grid)
        {
            // Restituisce la direzione fissata dal test.
            @Override
            public String getRandomDirection()
            {
                String selected;
                do
                {
                    selected = super.getRandomDirection();
                }
                while (!direction.equals(selected));
                return selected;
            }

            // Restituisce la cella iniziale fissata dal test.
            @Override
            public Cell getStartCell(Grid target)
            {
                return target.getCell(2, 3);
            }
        };
    }

    // Verifica che una scossa orizzontale distrugga soltanto la riga interessata su una griglia rettangolare.
    @Test
    void horizontalEarthquakeDestroysOnlyItsRowOnARectangularGrid()
    {
        verifyLine("horizontal", 20, 30, 2);
    }

    // Verifica che una scossa verticale colpisca l'intera colonna su una griglia più alta che larga.
    @Test
    void verticalEarthquakeDestroysItsWholeColumnOnATallGrid()
    {
        verifyLine("vertical", 30, 20, 3);
    }

    // Predispone la griglia e verifica quali costruzioni vengono distrutte dalla scossa.
    private void verifyLine(String direction, int rows, int columns, int line)
    {
        Grid grid = new Grid(rows, columns);
        City city = new City(grid, new StandardPolicy());
        for (int row = 0; row < rows; row++)
        {
            for (int column = 0; column < columns; column++)
            {
                grid.restoreConstruction(new Park(), row, column);
            }
        }
        // La scossa non deve distruggere le strade neppure nella linea colpita.
        grid.getCell(2, 3).removeConstruction();
        grid.restoreConstruction(new Road(), 2, 3);
        Earthquake earthquake = fixedEarthquake(city, grid, direction);
        earthquake.start();
        assertEquals(EventType.EARTHQUAKE, earthquake.getType());
        assertEquals(direction, earthquake.getDirection());
        assertEquals(line, earthquake.getAffectedLineIndex());
        assertEquals("vertical".equals(direction) ? rows : columns, earthquake.getEarthquakeCells(grid).length);
        for (int row = 0; row < rows; row++)
        {
            for (int column = 0; column < columns; column++)
            {
                boolean hit = "vertical".equals(direction) ? column == line : row == line;
                boolean road = row == 2 && column == 3;
                assertEquals(hit && !road, grid.getCell(row, column).isEmpty(),
                        "Unexpected destruction at " + row + "," + column);
            }
        }
    }

    // Verifica le coordinate esposte alla GUI e il funzionamento della distruzione forzata.
    @Test
    void animationCoordinatesAreExposedThroughSimulationAndForcedDestructionStillWorks()
    {
        Grid grid = new Grid(20, 30);
        City city = new City(grid, new StandardPolicy());
        Construction protectedBuilding = new Park()
        {
            // Rende la costruzione del test non rimovibile con una demolizione normale.
            @Override
            public boolean canBeRemoved() { return false; }
        };
        grid.restoreConstruction(protectedBuilding, 2, 4);
        Earthquake earthquake = fixedEarthquake(city, grid, "horizontal");
        Simulation simulation = new Simulation(city, grid, 555, 0);
        simulation.startEvent(earthquake);
        assertEquals(EventType.EARTHQUAKE, simulation.getActiveEventType());
        assertEquals("horizontal", simulation.getActiveEarthquakeDirection());
        assertEquals(2, simulation.getActiveEarthquakeLineIndex());
        assertTrue(grid.getCell(2, 4).isEmpty());
    }
}
