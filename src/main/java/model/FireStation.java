package model;

import model.EnergyManager.Position;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

public final class FireStation extends Construction
{
    private static final int[][] DIRECTIONS = {{-1, 0}, {0, 1}, {1, 0}, {0, -1}};

    public FireStation()
    {
        super(0, 0, -1500);
    }

    @Override public ConstructionType getType() { return ConstructionType.FIRE_STATION; }
    @Override public int getUnlockTick() { return 120; }

    // Ricerca in ampiezza dall'incendio. La prima caserma trovata è la più vicina per strada.
    public static List<Position> route(Grid grid, Cell target, Set<Cell> burning)
    {
        var paths = routes(grid, target, burning, 1);
        return paths.isEmpty() ? List.of() : paths.get(0);
    }

    // Raccoglie le alternative in ordine di distanza, senza attraversare una caserma.
    public static List<List<Position>> routes(Grid grid, Cell target, Set<Cell> burning, int limit)
    {
        if (grid.getFireStationCount() == 0 || limit <= 0) return List.of();
        return search(grid, target, burning, limit, (cell, current) ->
                current != target && cell.getConstruction() instanceof FireStation);
    }

    // Un mezzo già in strada cerca il percorso dal punto di sosta alla nuova destinazione.
    public static List<Position> drive(Grid grid, Position from, Position to)
    {
        Cell start = grid.getCell(from.row(), from.column());
        Cell end = grid.getCell(to.row(), to.column());
        if (start == end) return List.of(from);
        var paths = search(grid, end, Set.of(), 1, (cell, current) -> cell == start);
        return paths.isEmpty() ? List.of() : paths.get(0);
    }

    private static List<List<Position>> search(Grid grid, Cell target, Set<Cell> burning, int limit,
                                         BiPredicate<Cell, Cell> origin)
    {
        var paths = new ArrayList<List<Position>>();
        Cell[][] towardFire = new Cell[grid.getNumberOfRows()][grid.getNumberOfColumns()];
        var queue = new ArrayDeque<Cell>();
        queue.add(target);
        while (!queue.isEmpty())
        {
            Cell current = queue.removeFirst();
            for (int[] d : DIRECTIONS)
            {
                int row = current.getRow() + d[0];
                int column = current.getColumn() + d[1];
                if (!grid.isInside(row, column) || towardFire[row][column] != null) continue;
                Cell next = grid.getCell(row, column);
                if (next == target || burning.contains(next)) continue;
                if (current.getConstruction() instanceof Road && next.getConstruction() instanceof Road
                        && (current.getConstruction() == next.getConstruction()
                        || !grid.roadsConnect(current.getRow(), current.getColumn(), row, column))) continue;
                if (origin.test(next, current))
                {
                    var route = new ArrayList<Position>();
                    route.add(new Position(row, column));
                    for (Cell c = current; c != null; c = towardFire[c.getRow()][c.getColumn()])
                    {
                        route.add(new Position(c.getRow(), c.getColumn()));
                    }
                    paths.add(List.copyOf(route));
                    if (paths.size() >= limit) return paths;
                    towardFire[row][column] = current;
                    continue;
                }
                if (next.getConstruction() instanceof Road)
                {
                    towardFire[row][column] = current;
                    queue.addLast(next);
                }
            }
        }
        return paths;
    }

    @Override public int getMaintenanceCost() { return 150; }
}
