package Events;

import model.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* Rappresenta uno tsunami che arriva da un lato casuale della griglia.
   Distrugge gli edifici nelle quattro righe o colonne vicine al lato scelto,
   senza rimuovere strade ed erba. */
public class Tsunami extends Event{

    public static final int ADVANCEMENT_LENGTH = 4;
    private final static int TICK_DURATION=3;
    private final static int HAPPINESS_DECREASE=150;
    private final Grid grid;
    private String direction;
    private String portSide;
    private final List<ReconstructionEntry> destroyedBuildings = new ArrayList<>();

    // Crea uno tsunami della durata di tre tick e imposta la sua probabilità di avvio.
    public Tsunami(City city, Grid grid)
    {
        super(TICK_DURATION, city, 0);
        this.grid = grid;
        launchNumber = 24; //24
    }

    // Agli angoli il pontile sporge verso est o ovest, come nel disegno del porto.
    public static Tsunami fromPort(City city, Grid grid, int row, int column)
    {
        if (!grid.isInside(row, column) || !(grid.getCell(row, column).getConstruction() instanceof Port))
            return null;
        Tsunami wave = new Tsunami(city, grid);
        if (column == 0) wave.portSide = "LEFT";
        else if (column == grid.getNumberOfColumns() - 1) wave.portSide = "RIGHT";
        else if (row == 0) wave.portSide = "UP";
        else if (row == grid.getNumberOfRows() - 1) wave.portSide = "DOWN";
        else return null;
        return wave;
    }

    // Solo lo tsunami naturale estrae a sorte il lato colpito.
    public void getBuildingsToDestroy(Grid grid)
    {
        destroyedBuildings.clear();

        direction = portSide;
        if (direction == null)
        {
            String[] directions = {"UP", "DOWN", "LEFT", "RIGHT"};
            direction = directions[new Random().nextInt(directions.length)];
        }

        // Attraversa le righe o le colonne vicine al lato scelto.
        switch (direction)
        {
            case "UP"->
            {
                for(int i=0; i<ADVANCEMENT_LENGTH; i++)
                    for(int j=0; j< grid.getNumberOfColumns(); j++)
                    {
                        destroyBuildingIfNeeded(grid, i, j);
                    }
            }
            case "DOWN"->
            {
                for(int i= grid.getNumberOfRows()-1; i >= grid.getNumberOfRows() - ADVANCEMENT_LENGTH; i--)
                    for(int j=0; j< grid.getNumberOfColumns(); j++)
                    {
                        destroyBuildingIfNeeded(grid, i, j);
                    }
            }
            case "LEFT"->
            {
                for(int i=0; i< grid.getNumberOfRows(); i++)
                    for(int j=0; j<ADVANCEMENT_LENGTH; j++)
                    {
                        destroyBuildingIfNeeded(grid, i, j);
                    }
            }
            case "RIGHT"->
            {
                for (int i = 0; i < grid.getNumberOfRows(); i++)
                    for(int j= grid.getNumberOfColumns()-1; j >= grid.getNumberOfColumns() - ADVANCEMENT_LENGTH; j--)
                    {
                        destroyBuildingIfNeeded(grid, i, j);
                    }
            }
        }
    }

    // La griglia registra sia i danni diretti dell'onda sia quelli delle esplosioni provocate.
    private void destroyBuildingIfNeeded(Grid targetGrid, int row, int column)
    {
        Cell cell = targetGrid.getCell(row, column);

        Construction construction = cell.getConstruction();

        if (construction != null && !(construction instanceof Road) && !(construction instanceof Grass))
        {
            targetGrid.removeConstruction(row, column, destroyedBuildings);
        }
    }

    // Restituisce una copia dell'elenco dei danni da passare al gestore dell'assicurazione.
    public List<ReconstructionEntry> getDestroyedBuildings()
    {
        return new ArrayList<>(destroyedBuildings);
    }

    // Distrugge gli edifici colpiti e aggiorna subito le statistiche della città.
    @Override
    public void start()
    {
        grid.setGrassGenerationSuspended(true);

        getBuildingsToDestroy(grid);
        city.refreshStatistics();
    }

    // Mantiene sospesa la generazione automatica dell'erba al termine dello tsunami.
    @Override
    public void end()
    {
        // La generazione automatica dell'erba è disattivata globalmente anche dopo lo tsunami.
        grid.setGrassGenerationSuspended(true);
    }

    // Riduce la felicità della città a ogni tick dello tsunami.
    @Override
    public void updateOfOneTick()
    {
        city.decreaseGlobalHappiness(HAPPINESS_DECREASE);
    }

    public void restoreImpact(String direction)
    {
        this.direction = direction;
    }

    // Restituisce il lato da cui arriva lo tsunami.
    public String getDirection()
    {
        return direction;
    }

    // Restituisce il numero di righe o colonne colpite dallo tsunami.
    public int getAdvancementLength()
    {
        return ADVANCEMENT_LENGTH;
    }

    // Identifica l'evento come tsunami.
    @Override
    public EventType getType()
    {
        return EventType.TSUNAMI;
    }
}