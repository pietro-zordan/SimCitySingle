package Events;

import model.*;
import model.EnergyManager.Position;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

// Dati persistenti dell'evento: nessun riferimento agli oggetti della vecchia griglia.
public record EventState(EventType type, int elapsed, String direction, int row, int column,
                         boolean intercepted, double boost, List<Position> pending,
                         List<Position> involved, List<Position> queued, List<Position> usedStations)
{
    public EventState(EventType type, int elapsed, String direction, int row, int column,
                      boolean intercepted, double boost, List<Position> pending,
                      List<Position> involved, List<Position> queued)
    {
        this(type, elapsed, direction, row, column, intercepted, boost, pending, involved, queued, List.of());
    }

    public EventState(EventType type, int elapsed, String direction, int row, int column,
                      boolean intercepted, double boost, List<Position> pending, List<Position> involved)
    {
        this(type, elapsed, direction, row, column, intercepted, boost, pending, involved, List.of());
    }

    public static EventState capture(Event event, int elapsed, Grid grid)
    {
        if (event == null) return null;
        String direction = null;
        int row = -1;
        int column = -1;
        boolean intercepted = false;
        double boost = 0;
        List<Position> pending = new ArrayList<>();
        List<Position> involved = new ArrayList<>();
        List<Position> queued = new ArrayList<>();
        List<Position> usedStations = new ArrayList<>();

        if (event instanceof Earthquake earthquake)
        {
            direction = earthquake.getDirection();
            row = earthquake.getAffectedLineIndex();
        }
        else if (event instanceof Tsunami tsunami)
        {
            direction = tsunami.getDirection();
        }
        else if (event instanceof MissileAttack missile)
        {
            row = missile.getTargetRow();
            column = missile.getTargetColumn();
            intercepted = missile.isIntercepted();
        }
        else if (event instanceof HackerAttack hacker)
        {
            PowerPlant target = hacker.getSuspendedPowerPlant();
            if (target != null)
            {
                for (int r = 0; r < grid.getNumberOfRows(); r++)
                {
                    for (int c = 0; c < grid.getNumberOfColumns(); c++)
                    {
                        if (grid.getCell(r, c).getConstruction() == target)
                        {
                            row = r;
                            column = c;
                        }
                    }
                }
            }
        }
        else if (event instanceof Strike strike)
        {
            var positions = new IdentityHashMap<Commercial, Position>();
            for (int r = 0; r < grid.getNumberOfRows(); r++)
                for (int c = 0; c < grid.getNumberOfColumns(); c++)
                    if (grid.getCell(r, c).getConstruction() instanceof Commercial shop && shop.isOnStrike())
                        positions.put(shop, new Position(r, c));

            // Salva in ordine di chiusura, ignorando i negozi nel frattempo demoliti.
            for (Commercial shop : strike.closedShops())
            {
                Position position = positions.get(shop);
                if (position != null) involved.add(position);
            }
        }
        else if (event instanceof EconomicBoom boom)
        {
            boost = boom.getMoneyProductionMultiplier();
            for (int r = 0; r < grid.getNumberOfRows(); r++)
            {
                for (int c = 0; c < grid.getNumberOfColumns(); c++)
                {
                    if (boom.isBoosted(grid.getCell(r, c).getConstruction()))
                    {
                        involved.add(new Position(r, c));
                    }
                }
            }
        }
        else if (event instanceof Fire fire)
        {
            usedStations.addAll(fire.getUsedStations());
            for (Cell cell : fire.getQueuedCells()) queued.add(new Position(cell.getRow(), cell.getColumn()));
            for (Cell cell : fire.getPendingCells()) pending.add(new Position(cell.getRow(), cell.getColumn()));
            for (Cell cell : fire.getInvolvedCells()) involved.add(new Position(cell.getRow(), cell.getColumn()));
        }
        return new EventState(event.getType(), elapsed, direction, row, column, intercepted, boost, pending, involved, queued, usedStations);
    }

    private List<Cell> cells(Grid grid, List<Position> positions)
    {
        List<Cell> result = new ArrayList<>();
        if (positions != null)
        {
            for (Position position : positions)
            {
                if (grid.isInside(position.row(), position.column()))
                {
                    result.add(grid.getCell(position.row(), position.column()));
                }
            }
        }
        return result;
    }

    // Non chiama start(): ripartirebbe da zero causando danni o consumi doppi.
    public Event restore(City city, Grid grid, MissileDefense defense)
    {
        switch (type)
        {
            case ENERGY_CRISIS: return new EnergyCrisis(city, grid);
            case EARTHQUAKE:
                Earthquake earthquake = new Earthquake(city, grid);
                earthquake.restoreImpact(direction, row);
                return earthquake;
            case TSUNAMI:
                Tsunami tsunami = new Tsunami(city, grid);
                tsunami.restoreImpact(direction);
                return tsunami;
            case MISSILE_ATTACK:
                MissileAttack missile = new MissileAttack(city, grid, defense);
                missile.restoreImpact(row, column, intercepted);
                return missile;
            case HACKER_ATTACK:
                HackerAttack hacker = new HackerAttack(city, grid);
                if (grid.isInside(row, column) && grid.getCell(row, column).getConstruction() instanceof PowerPlant plant)
                {
                    hacker.restoreTarget(plant);
                }
                return hacker;
            case STRIKE:
                Strike strike = new Strike(city, grid);
                strike.restoreShops(cells(grid, involved));
                return strike;
            case ECONOMIC_BOOM:
                EconomicBoom boom = new EconomicBoom(city, grid);
                List<Construction> buildings = new ArrayList<>();
                for (Cell cell : cells(grid, involved))
                {
                    if (!cell.isEmpty()) buildings.add(cell.getConstruction());
                }
                boom.restoreBoost(boost, buildings);
                return boom;
            case FIRE:
                Fire fire = new Fire(city, grid);
                fire.restoreFire(cells(grid, pending), cells(grid, involved));
                fire.restoreSpread(elapsed, cells(grid, queued));
                fire.restoreUsedStations(usedStations);
                return fire;
            default: throw new IllegalArgumentException("Unknown saved event: " + type);
        }
    }
}
