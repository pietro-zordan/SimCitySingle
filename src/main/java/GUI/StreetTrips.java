package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

// Ogni viaggio ha una meta. La ricerca si fa alla partenza, mai a ogni fotogramma.
final class StreetTrips
{
    private final Set<Cell> buildings = new HashSet<>();
    private final Set<Cell> roads;
    private static final Direction[] DIRECTIONS = Direction.values();

    StreetTrips(Set<Cell> roads)
    {
        this.roads = roads;
    }

    void reset() { buildings.clear(); }

    void updateBuilding(Cell cell, boolean present)
    {
        if (present) buildings.add(cell);
        else buildings.remove(cell);
    }

    boolean hasBuildings() { return !buildings.isEmpty(); }

    boolean hasAddress(Cell street)
    {
        for (Direction side : DIRECTIONS)
            if (buildings.contains(street.next(side))) return true;
        return false;
    }

    // Raggiunge un edificio o un'altra uscita. In assenza di entrambi sceglie un capo
    // della strada o, su un circuito chiuso, il punto più distante dalla partenza.
    ArrayDeque<Direction> plan(Cell start, boolean cycling, int rows, int columns, Random random)
    {
        var queue = new ArrayDeque<Cell>();
        var incoming = new HashMap<Cell, Direction>();
        var addresses = new ArrayList<Cell>();
        var exits = new ArrayList<Cell>();
        var ends = new ArrayList<Cell>();
        queue.add(start);
        incoming.put(start, null);
        Cell farthest = start;
        while (!queue.isEmpty())
        {
            Cell cell = queue.removeFirst();
            Direction in = incoming.get(cell);
            int connections = 0;
            // A parità di lunghezza prova prima il rettilineo.
            int first = in == null ? 0 : in.ordinal();
            for (int i = 0; i < DIRECTIONS.length; i++)
            {
                Direction out = DIRECTIONS[(first + i) % DIRECTIONS.length];
                Cell next = cell.next(out);
                if (!roads.contains(next)) continue;
                connections++;
                if (incoming.containsKey(next)) continue;
                incoming.put(next, out);
                queue.addLast(next);
            }
            if (cell.equals(start)) continue;
            farthest = cell;
            Cell forward = cell.next(in);
            if (!cycling && (forward.row() < 0 || forward.column() < 0
                    || forward.row() >= rows || forward.column() >= columns))
                exits.add(cell);
            else if (connections == 1) ends.add(cell);
            // Evita viaggi di una sola casella se ci sono mete più distanti.
            if (hasAddress(cell) && Math.abs(cell.row() - start.row()) + Math.abs(cell.column() - start.column()) >= 3)
                addresses.add(cell);
        }

        Cell destination = farthest;
        boolean leaving = !exits.isEmpty() && (addresses.isEmpty() || random.nextInt(3) == 0);
        if (leaving) destination = choose(exits, random);
        else if (!addresses.isEmpty()) destination = choose(addresses, random);
        else if (!ends.isEmpty()) destination = choose(ends, random);

        var path = new ArrayDeque<Direction>();
        if (leaving) path.add(incoming.get(destination));
        while (!destination.equals(start))
        {
            Direction step = incoming.get(destination);
            path.addFirst(step);
            destination = destination.next(step.opposite());
        }
        return path;
    }

    // La visita in ampiezza ha già ordinato le mete per distanza.
    private Cell choose(List<Cell> options, Random random)
    {
        int near = options.size() / 3;
        return options.get(near + random.nextInt(options.size() - near));
    }
}
