package Events;

/* Invasione nemica temporaneamente disattivata.

import model.Cell;
import model.City;
import model.Construction;
import model.CriminalActivity;
import model.ExplosionInfo;
import model.Grid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

// Una sola forza entra in città. A ogni turno avanzano soltanto i superstiti.
public class EnemyInvasion extends Event
{
    public static final int UNLOCK_TICK = 100;
    public static final int INITIAL_FORCE = 200;
    public static final int KILLS_PER_BASE = 50;
    private static final int MAX_TARGETS = 6;
    private final Grid grid;
    private final Random random = new Random();
    private Plan plan;

    public record Target(int row, int column) { }

    // Coordinate in unità di griglia, indipendenti dallo zoom e dalla dimensione in pixel.
    public record Position(double x, double y) { }

    // L'indice collega anche le esplosioni a catena alla centrale attaccata.
    public record Blast(int targetIndex, ExplosionInfo explosion)
    {
        // La griglia distrugge un quadrato. Usiamo gli stessi anelli anche per le perdite.
        public int ring(Position position)
        {
            int dx = Math.abs((int) position.x() - explosion.getColumn());
            int dy = Math.abs((int) position.y() - explosion.getRow());
            return Math.max(dx, dy);
        }

        public boolean reaches(Position position)
        {
            return ring(position) <= explosion.getRadius();
        }
    }

    // Conserva l'ordine dei soldati. I primi sono intercettati dalle basi, gli altri raggiungono i bersagli.
    public record Plan(double entryX, double entryY, boolean firstWave, List<Position> origins,
                       int militaryLosses, List<Target> targets, List<Position> destinations,
                       List<Blast> blasts, List<Position> survivors)
    {
        public Plan
        {
            origins = List.copyOf(origins);
            targets = List.copyOf(targets);
            destinations = List.copyOf(destinations);
            blasts = List.copyOf(blasts);
            survivors = List.copyOf(survivors);
        }

        public int remaining()
        {
            return survivors.size();
        }
    }

    public EnemyInvasion(City city, Grid grid)
    {
        super(-1, city, UNLOCK_TICK);
        this.grid = grid;
        launchNumber = 1; // Probabilità di prova.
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

    // Le basi difendono la città. Possono comunque essere distrutte da un'esplosione.
    private boolean isTarget(Construction building)
    {
        if (building instanceof CriminalActivity activity)
        {
            return activity.isDisguised();
        }
        return switch (building.getType())
        {
            case ROAD, GRASS, TERRORISTIC_GROUP, MILITARY_BASE -> false;
            default -> true;
        };
    }

    @Override
    public boolean canStart()
    {
        return super.canStart() && grid.getConstructions().stream().anyMatch(this::isTarget);
    }

    // Estrae il punto di ingresso una volta sola per tutta l'invasione.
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
        Position entry = new Position(x * grid.getNumberOfColumns(), y * grid.getNumberOfRows());
        advance(x, y, Collections.nCopies(INITIAL_FORCE, entry), true);
    }

    @Override
    public void updateOfOneTick()
    {
        if (plan != null && plan.remaining() > 0)
        {
            advance(plan.entryX(), plan.entryY(), plan.survivors(), false);
        }
    }

    @Override
    public boolean isFinished(int tickPassed)
    {
        return plan != null && plan.remaining() == 0;
    }

    // Conta di nuovo le basi a ogni turno, comprese quelle costruite durante l'invasione.
    private void advance(double x, double y, List<Position> origins, boolean firstWave)
    {
        int losses = Math.min(origins.size(), grid.getNumberOfMilitaryBases() * KILLS_PER_BASE);
        int attackers = origins.size() - losses;
        List<Target> hits = new ArrayList<>();
        List<Blast> blasts = new ArrayList<>();
        if (attackers > 0)
        {
            attackBuildings(x, y, Math.min(attackers, MAX_TARGETS), hits, blasts);
        }

        List<Position> destinations = new ArrayList<>();
        List<Position> survivors = new ArrayList<>();
        for (int i = 0; i < attackers; i++)
        {
            Position position;
            if (hits.isEmpty())
            {
                position = origins.get(i + losses);
            }
            else
            {
                Target target = hits.get(i * hits.size() / attackers);
                position = surround(target, i, attackers / hits.size());
            }
            destinations.add(position);
            if (blasts.stream().noneMatch(blast -> blast.reaches(position)))
            {
                survivors.add(position);
            }
        }
        plan = new Plan(x, y, firstWave, origins, losses, hits, destinations, blasts, survivors);
    }

    // I pallini si dispongono intorno all'edificio. Ai margini restano dentro la mappa.
    private Position surround(Target target, int index, int groupSize)
    {
        double angle = index * 2.39996;
        double radius = 0.48 + 0.09 * Math.sqrt(groupSize) * (1 + Math.sin(index * 1.7));
        double x = target.column() + 0.5 + radius * Math.cos(angle);
        double y = target.row() + 0.5 + radius * Math.sin(angle);
        return new Position(inside(x, grid.getNumberOfColumns()), inside(y, grid.getNumberOfRows()));
    }

    private double inside(double coordinate, int limit)
    {
        double value = Math.abs(coordinate - 0.12) + 0.12;
        return Math.min(value, 2 * (limit - 0.12) - value);
    }

    // Memorizza solo le esplosioni causate da questo attacco, comprese quelle a catena.
    private void attackBuildings(double x, double y, int count, List<Target> hits, List<Blast> blasts)
    {
        List<Cell> candidates = nearestBuildings(x * grid.getNumberOfColumns(), y * grid.getNumberOfRows());
        int previous = grid.getExplosions().size();
        for (Cell cell : candidates)
        {
            if (cell.isEmpty())
            {
                continue;
            }
            hits.add(new Target(cell.getRow(), cell.getColumn()));
            grid.destroyArea(cell.getRow(), cell.getColumn(), 0);
            List<ExplosionInfo> explosions = grid.getExplosions();
            while (previous < explosions.size())
            {
                blasts.add(new Blast(hits.size() - 1, explosions.get(previous)));
                previous++;
            }
            if (hits.size() == count)
            {
                break;
            }
        }
        if (!hits.isEmpty())
        {
            city.refreshStatistics();
        }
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
*/
