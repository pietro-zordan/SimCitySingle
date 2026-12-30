package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import model.ConstructionType;
import model.Product;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.BiPredicate;

// Ogni viaggio ha una meta. La ricerca si fa alla partenza, mai a ogni fotogramma.
final class StreetTrips
{
    private final Map<Cell, ConstructionType> buildings = new HashMap<>();
    private final Map<Cell, Product> shops = new HashMap<>();
    private final Set<Cell> roads;
    private static final Direction[] DIRECTIONS = Direction.values();

    private final BiPredicate<Cell, Cell> connected;
    private final Predicate<Cell> closed;

    StreetTrips(Set<Cell> roads)
    {
        this(roads, (a, b) -> true, cell -> false);
    }

    StreetTrips(Set<Cell> roads, BiPredicate<Cell, Cell> connected)
    {
        this(roads, connected, cell -> false);
    }

    StreetTrips(Set<Cell> roads, BiPredicate<Cell, Cell> connected, Predicate<Cell> closed)
    {
        this.roads = roads;
        this.connected = connected;
        this.closed = closed;
    }

    void reset()
    {
        buildings.clear();
        shops.clear();
    }

    void updateShop(Cell cell, Product product)
    {
        if (product == null) shops.remove(cell);
        else shops.put(cell, product);
    }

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

    // Preferisce gli accessi in asse e le svolte a destra, senza tagliare la corsia opposta.
    Entrance entrance(Cell street, Direction side)
    {
        for (int offset : new int[]{0, 1, 3})
        {
            var entrance = new Entrance(street, DIRECTIONS[(side.ordinal() + offset) % 4]);
            ConstructionType type = buildings.get(entrance.building());
            if (type != null && model.Traffic.DEMAND.containsKey(type)) return entrance;
        }
        return null;
    }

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

    record Shipment(Trip trip, Product product) { }

    // Dal porto cerchiamo il negozio alimentato e raggiungibile più vicino per la merce richiesta.
    Shipment freight(Cell port, Set<Product> requested, Predicate<Cell> free)
    {
        if (buildings.get(port) != ConstructionType.PORT || shops.isEmpty()) return null;
        Shipment best = null;
        for (Direction side : DIRECTIONS)
        {
            Cell gate = port.next(side);
            if (!roads.contains(gate)) continue;
            var incoming = search(gate, null);
            if (incoming.size() < StreetTraffic.MIN_ROADS) continue;
            for (Cell street : incoming.keySet())
            {
                if (street.equals(gate)) continue;
                for (Direction door : DIRECTIONS)
                {
                    Product product = shops.get(street.next(door));
                    if (product == null || !requested.contains(product) || !free.test(street)) continue;
                    var route = path(gate, street, incoming);
                    if (best != null && route.size() >= best.trip.steps.size()) continue;
                    var steps = new ArrayList<Direction>();
                    while (!route.isEmpty()) steps.add(route.removeLast().opposite());
                    var trip = new Trip(new Entrance(street, door), new Entrance(gate, side.opposite()), steps);
                    best = new Shipment(trip, product);
                }
            }
        }
        return best;
    }

    boolean exists(Entrance entrance) { return buildings.containsKey(entrance.building()); }
    boolean isPort(Entrance entrance) { return buildings.get(entrance.building()) == ConstructionType.PORT; }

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
                if (!roads.contains(next) || !connected.test(cell, next)) continue;
                // Le nuove partenze ordinarie possono aggirare un blocco. Le consegne
                // e i tragitti locali mantengono la loro destinazione originale.
                if (ends != null && closed.test(next)) continue;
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
