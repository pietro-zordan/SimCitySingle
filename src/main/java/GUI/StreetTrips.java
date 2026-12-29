package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import model.ConstructionType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

// Ogni viaggio ha una meta. La ricerca si fa alla partenza, mai a ogni fotogramma.
final class StreetTrips
{
    private final Map<Cell, ConstructionType> buildings = new HashMap<>();
    private final Set<Cell> roads;
    private static final Direction[] DIRECTIONS = Direction.values();

    StreetTrips(Set<Cell> roads)
    {
        this.roads = roads;
    }

    void reset() { buildings.clear(); }

    boolean updateBuilding(Cell cell, ConstructionType type)
    {
        if (type == null || type == ConstructionType.GRASS) return buildings.remove(cell) != null;
        return buildings.put(cell, type) != type;
    }

    record Entrance(Cell street, Direction side)
    {
        Cell building() { return street.next(side); }
    }

    record Trip(Entrance from, Entrance to, List<Direction> steps) { }

    // Sulle reti piccole prepariamo i tragitti di andata e ritorno solo quando cambia la mappa.
    List<Trip> commutes(List<Cell> streets, List<Entrance> gates)
    {
        var homes = new ArrayList<Entrance>();
        var destinations = new ArrayList<Entrance>();
        for (Cell street : streets)
        {
            for (Direction side : DIRECTIONS)
            {
                ConstructionType type = buildings.get(street.next(side));
                if (type == null || type == ConstructionType.CRIMINAL_ACTIVITY
                        || type == ConstructionType.TERRORISTIC_GROUP) continue;
                var entrance = new Entrance(street, side);
                if (type == ConstructionType.RESIDENTIAL) homes.add(entrance);
                else destinations.add(entrance);
            }
        }
        var routes = new ArrayList<Trip>();
        connect(homes, destinations, routes);
        connect(destinations, homes, routes);
        // Senza edifici si può solo attraversare la città fra due uscite reali.
        if (routes.isEmpty()) connect(gates, gates, routes);
        return routes;
    }

    private void connect(List<Entrance> starts, List<Entrance> ends, List<Trip> routes)
    {
        if (ends.isEmpty()) return;
        for (Entrance from : starts)
        {
            var incoming = search(from.street, null);
            for (Entrance to : ends)
            {
                var steps = path(from.street, to.street, incoming);
                if (steps.size() < 2) continue;
                routes.add(new Trip(from, to, List.copyOf(steps)));
            }
        }
    }

    boolean exists(Entrance entrance) { return buildings.containsKey(entrance.building()); }

    boolean hasBuildings() { return !buildings.isEmpty(); }

    boolean hasAddress(Cell street)
    {
        for (Direction side : DIRECTIONS)
            if (buildings.containsKey(street.next(side))) return true;
        return false;
    }

    // L'ordine di visita conserva la distanza crescente anche nella scelta delle mete.
    private Map<Cell, Direction> search(Cell start, List<Cell> ends)
    {
        var queue = new ArrayDeque<Cell>();
        var incoming = new LinkedHashMap<Cell, Direction>();
        queue.add(start);
        incoming.put(start, null);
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
            if (ends != null && connections == 1 && !cell.equals(start)) ends.add(cell);
        }
        return incoming;
    }

    // Raggiunge un edificio o un'altra uscita. In assenza di entrambi sceglie un capo
    // della strada o, su un circuito chiuso, il punto più distante dalla partenza.
    ArrayDeque<Direction> plan(Cell start, boolean cycling, int rows, int columns, Random random)
    {
        var addresses = new ArrayList<Cell>();
        var exits = new ArrayList<Cell>();
        var ends = new ArrayList<Cell>();
        var incoming = search(start, ends);
        Cell farthest = start;
        for (var entry : incoming.entrySet())
        {
            Cell cell = entry.getKey();
            Direction in = entry.getValue();
            if (cell.equals(start)) continue;
            farthest = cell;
            Cell forward = cell.next(in);
            if (!cycling && (forward.row() < 0 || forward.column() < 0
                    || forward.row() >= rows || forward.column() >= columns))
                exits.add(cell);
            // Evita viaggi di una sola casella se ci sono mete più distanti.
            if (hasAddress(cell) && Math.abs(cell.row() - start.row()) + Math.abs(cell.column() - start.column()) >= 3)
                addresses.add(cell);
        }

        Cell destination = farthest;
        boolean leaving = !exits.isEmpty() && (addresses.isEmpty() || random.nextInt(3) == 0);
        if (leaving) destination = choose(exits, random);
        else if (!addresses.isEmpty()) destination = choose(addresses, random);
        else if (!ends.isEmpty()) destination = choose(ends, random);

        var path = path(start, destination, incoming);
        if (leaving) path.addLast(incoming.get(destination));
        return path;
    }

    private ArrayDeque<Direction> path(Cell start, Cell destination, Map<Cell, Direction> incoming)
    {
        var path = new ArrayDeque<Direction>();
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
