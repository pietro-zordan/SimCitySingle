package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import model.ConstructionType;
import model.Product;
import model.FreightRoutes;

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
    private final Map<Cell, Integer> people = new HashMap<>();
    private final Map<Cell, Product> shops = new HashMap<>();
    private final Set<Cell> roads;
    private static final Direction[] DIRECTIONS = Direction.values();

    private final BiPredicate<Cell, Cell> connected;
    private final Predicate<Cell> closed;
    private final Predicate<Cell> parkingAllowed;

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
        this(roads, connected, closed, cell -> true);
    }

    StreetTrips(Set<Cell> roads, BiPredicate<Cell, Cell> connected, Predicate<Cell> closed, Predicate<Cell> parkingAllowed)
    {
        this.parkingAllowed = parkingAllowed;
        this.roads = roads;
        this.connected = connected;
        this.closed = closed;
    }

    void reset()
    {
        buildings.clear();
        people.clear();
        shops.clear();
    }

    void setPeople(Cell cell, int count)
    {
        if (count <= 0) people.remove(cell);
        else people.put(cell, count);
    }

    // Le frequenze cambiano con gli abitanti e gli addetti, anche a parità di rete.
    Trip commute(List<Trip> routes, Random random)
    {
        int total = 0;
        for (Trip trip : routes) total += weight(trip);
        int draw = random.nextInt(total);
        for (Trip trip : routes)
        {
            draw -= weight(trip);
            if (draw < 0) return trip;
        }
        throw new IllegalStateException("Percorso assente");
    }

    private int weight(Trip trip)
    {
        return people.getOrDefault(trip.from.building(), 1) * people.getOrDefault(trip.to.building(), 1);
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

    record Route(List<Cell> streets, Entrance exit) { }

    // Cerca un accesso percorribile in avanti, anche oltre curve e incroci.
    // Se possibile conserva la destinazione del viaggio interrotto.
    Route route(StreetTraffic network, Cell start, Direction heading, Set<Cell> excluded, Entrance preferred, Set<Cell> original)
    {
        boolean keepDestination = preferred != null && exists(preferred);
        var incoming = search(start, null, excluded, original, (cell, in) -> {
            if (keepDestination) return preferred.street.equals(cell);
            return exitAt(network, cell, in == null ? heading : in) != null;
        });
        Entrance exit = null;
        if (keepDestination && incoming.containsKey(preferred.street)) exit = preferred;
        else
        {
            for (var entry : incoming.entrySet())
            {
                Direction in = entry.getValue() == null ? heading : entry.getValue();
                exit = exitAt(network, entry.getKey(), in);
                if (exit != null) break;
            }
        }
        if (exit == null) return null;
        var streets = new ArrayList<Cell>();
        Cell cell = exit.street;
        while (!cell.equals(start))
        {
            streets.add(cell);
            cell = cell.next(incoming.get(cell).opposite());
        }
        streets.add(start);
        java.util.Collections.reverse(streets);
        return new Route(streets, exit);
    }

    private Entrance exitAt(StreetTraffic network, Cell cell, Direction in)
    {
        if (network.gateway(cell, in)) return new Entrance(cell, in);
        return entrance(cell, in);
    }

    // Preferisce gli accessi in asse e le svolte a destra, senza tagliare la corsia opposta.
    Entrance entrance(Cell street, Direction side)
    {
        if (!parkingAllowed.test(street)) return null;
        for (int offset : new int[]{0, 1, 3})
        {
            var entrance = new Entrance(street, DIRECTIONS[(side.ordinal() + offset) % 4]);
            if (serves(entrance)) return entrance;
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
            if (!parkingAllowed.test(street)) continue;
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
        var routes = FreightRoutes.find(port, StreetTrips::neighbors, roads::contains, connected, shops::get, free);
        if (!routes.keySet().containsAll(requested)) return null;
        Shipment best = null;
        for (var entry : routes.entrySet())
        {
            if (!requested.contains(entry.getKey())) continue;
            var route = entry.getValue();
            int last = route.size() - 2;
            if (best != null && last - 1 >= best.trip.steps.size()) continue;
            var from = new Entrance(route.get(1), direction(route.get(1), route.get(0)));
            var to = new Entrance(route.get(last), direction(route.get(last), port));
            var steps = new ArrayList<Direction>();
            for (int i = 1; i < last; i++) steps.add(direction(route.get(i), route.get(i + 1)));
            best = new Shipment(new Trip(from, to, steps), entry.getKey());
        }
        return best;
    }

    private static List<Cell> neighbors(Cell cell)
    {
        var neighbors = new ArrayList<Cell>(4);
        for (Direction side : DIRECTIONS) neighbors.add(cell.next(side));
        return neighbors;
    }

    static Direction direction(Cell from, Cell to)
    {
        for (Direction side : DIRECTIONS)
            if (from.next(side).equals(to)) return side;
        throw new IllegalArgumentException("Celle non adiacenti");
    }

    boolean serves(Entrance entrance)
    {
        ConstructionType type = buildings.get(entrance.building());
        return type != null && model.Traffic.DEMAND.containsKey(type);
    }

    boolean exists(Entrance entrance) { return buildings.containsKey(entrance.building()); }
    boolean isPort(Entrance entrance) { return buildings.get(entrance.building()) == ConstructionType.PORT; }

    boolean hasBuildings() { return !buildings.isEmpty(); }

    boolean hasAddress(Cell street)
    {
        if (!parkingAllowed.test(street)) return false;
        for (Direction side : DIRECTIONS)
            if (buildings.containsKey(street.next(side))) return true;
        return false;
    }

    // L'ordine di visita conserva la distanza crescente anche nella scelta delle mete.
    private Map<Cell, Direction> search(Cell start, List<Cell> ends)
    {
        return search(start, ends, Set.of(), Set.of(), null);
    }

    private Map<Cell, Direction> search(Cell start, List<Cell> ends, Set<Cell> excluded,
                                        Set<Cell> original, BiPredicate<Cell, Direction> reached)
    {
        var queue = new ArrayDeque<Cell>();
        var incoming = new LinkedHashMap<Cell, Direction>();
        queue.add(start);
        incoming.put(start, null);
        while (!queue.isEmpty())
        {
            Cell cell = queue.removeFirst();
            Direction in = incoming.get(cell);
            if (reached != null && reached.test(cell, in)) break;
            int connections = 0;
            // A parità di lunghezza prova prima il rettilineo.
            int first = in == null ? 0 : in.ordinal();
            // A parità di distanza limita la deviazione alla parte interrotta.
            int passes = original.isEmpty() ? 1 : 2;
            for (int pass = 0; pass < passes; pass++)
            {
                boolean preferOriginal = pass == 0;
                for (int i = 0; i < DIRECTIONS.length; i++)
                {
                    Direction out = DIRECTIONS[(first + i) % DIRECTIONS.length];
                    Cell next = cell.next(out);
                    if (!original.isEmpty() && original.contains(next) != preferOriginal) continue;
                    if (!roads.contains(next) || excluded.contains(next) || !connected.test(cell, next)) continue;
                    // Le nuove partenze ordinarie possono aggirare un blocco. Le consegne
                    // e i tragitti locali mantengono la loro destinazione originale.
                    // Una coda rallenta la strada, ma non la trasforma in un vicolo cieco.
                    connections++;
                    if (ends != null && closed.test(next)) continue;
                    if (incoming.containsKey(next)) continue;
                    incoming.put(next, out);
                    queue.addLast(next);
                }
            }
            if (ends != null && connections == 1 && !cell.equals(start)) ends.add(cell);
        }
        return incoming;
    }

    // Raggiunge un edificio o un'altra uscita. In assenza di entrambi sceglie un capo
    // della strada. Su un circuito chiuso il punto più lontano è solo una tappa.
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
            if (!cycling && parkingAllowed.test(cell) && (forward.row() < 0 || forward.column() < 0
                    || forward.row() >= rows || forward.column() >= columns))
                exits.add(cell);
            // Evita viaggi di una sola casella se ci sono mete più distanti.
            if (hasAddress(cell) && Math.abs(cell.row() - start.row()) + Math.abs(cell.column() - start.column()) >= 3)
                addresses.add(cell);
        }

        Cell destination = farthest;
        boolean leaving = !exits.isEmpty() && (addresses.isEmpty() || random.nextInt(3) == 0);
        if (leaving) destination = choose(exits, random);
        else if (!addresses.isEmpty())
        {
            int total = 0;
            for (Cell street : addresses)
            {
                int weight = 0;
                for (Direction side : DIRECTIONS) weight += people.getOrDefault(street.next(side), 0);
                weight = Math.max(1, weight);
                total += weight;
                if (random.nextInt(total) < weight) destination = street;
            }
        }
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
