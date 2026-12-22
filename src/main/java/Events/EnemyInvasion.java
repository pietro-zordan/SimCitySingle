package Events;

import model.Cell;
import model.City;
import model.Grid;
import model.Construction;
import model.CriminalActivity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

// Gli invasori entrano da un solo punto del perimetro e attaccano gli edifici più vicini.
public class EnemyInvasion extends Event
{
    public static final int UNLOCK_TICK = 100;
    private static final int MAX_TARGETS = 6;
    private final Grid grid;
    private final Random random = new Random();
    private Plan plan;

    public record Target(int row, int column) { }

    // L'ingresso è espresso come frazione della larghezza e dell'altezza della mappa.
    public record Plan(double entryX, double entryY, List<Target> targets)
    {
        public Plan
        {
            targets = List.copyOf(targets);
        }
    }

    public EnemyInvasion(City city, Grid grid)
    {
        super(1, city, UNLOCK_TICK);
        this.grid = grid;
        launchNumber = 1; // Per il test parte a ogni turno libero con almeno un bersaglio.
    }

    @Override
    public EventType getType()
    {
        return EventType.ENEMY_INVASION;
    }

    public Plan getPlan()
    {
        return plan;
    }

    // Un'attività camuffata viene trattata come un normale edificio anche durante l'assalto.
    private boolean isTarget(Construction building)
    {
        if (building instanceof CriminalActivity activity)
        {
            return activity.isDisguised();
        }
        return switch (building.getType())
        {
            case ROAD, GRASS, TERRORISTIC_GROUP -> false;
            default -> true;
        };
    }

    @Override
    public boolean canStart()
    {
        return super.canStart() && grid.getConstructions().stream().anyMatch(this::isTarget);
    }

    // Una coordinata cade sempre sul bordo. Se anche l'altra è 0 o 1 si parte da un angolo.
    @Override
    public void start()
    {
        double x = random.nextInt(2);
        double y = random.nextInt(2);
        if (random.nextBoolean())
        {
            if (random.nextBoolean())
            {
                x = random.nextDouble();
            }
            else
            {
                y = random.nextDouble();
            }
        }

        List<Cell> candidates = nearestBuildings(x * grid.getNumberOfColumns(), y * grid.getNumberOfRows());
        List<Target> hits = new ArrayList<>();
        for (Cell cell : candidates)
        {
            // Un'esplosione precedente potrebbe aver già distrutto questo edificio.
            if (cell.isEmpty())
            {
                continue;
            }
            hits.add(new Target(cell.getRow(), cell.getColumn()));
            grid.destroyArea(cell.getRow(), cell.getColumn(), 0);
            if (hits.size() == MAX_TARGETS)
            {
                break;
            }
        }
        plan = new Plan(x, y, hits);
        city.refreshStatistics();
    }

    // Ordina i bersagli per distanza dal punto d'ingresso, misurata al centro della cella.
    private List<Cell> nearestBuildings(double x, double y)
    {
        List<Cell> buildings = new ArrayList<>();
        for (int row = 0; row < grid.getNumberOfRows(); row++)
        {
            for (int column = 0; column < grid.getNumberOfColumns(); column++)
            {
                Cell cell = grid.getCell(row, column);
                if (!cell.isEmpty() && isTarget(cell.getConstruction()))
                {
                    buildings.add(cell);
                }
            }
        }
        buildings.sort(Comparator.comparingDouble(cell ->
                Math.hypot(cell.getColumn() + 0.5 - x, cell.getRow() + 0.5 - y)));
        // Distribuisce gli assalti su più isolati prima di colpire due edifici adiacenti.
        List<Cell> spaced = new ArrayList<>();
        for (Cell cell : buildings)
        {
            boolean nearby = spaced.stream().anyMatch(other ->
                    Math.hypot(cell.getRow() - other.getRow(), cell.getColumn() - other.getColumn()) < 2.5);
            if (!nearby)
            {
                spaced.add(cell);
                if (spaced.size() == MAX_TARGETS)
                {
                    break;
                }
            }
        }
        buildings.removeAll(spaced);
        spaced.addAll(buildings);
        return spaced;
    }
}
