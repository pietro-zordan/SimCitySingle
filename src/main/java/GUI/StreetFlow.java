package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import GUI.StreetTraffic.Vehicle;
import GUI.StreetTrips.Entrance;
import GUI.StreetTrips.Trip;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Campiona i flussi del modello per senso di marcia. Un veicolo visibile
// rappresenta più viaggi, indipendentemente dal numero di abitanti.
final class StreetFlow
{
    record Segment(int index, int length, int track) { }

    static final class Stream
    {
        final Direction direction;
        final List<Cell> path;
        final Trip trip;
        final List<Segment> segments = new ArrayList<>();
        double demand;
        int cars;

        Stream(List<Cell> path, Entrance from, Entrance to)
        {
            this.path = path;
            var steps = new ArrayList<Direction>();
            for (int i = 1; i < path.size(); i++)
                steps.add(StreetTrips.direction(path.get(i - 1), path.get(i)));
            this.direction = steps.get(0);
            this.trip = new Trip(from, to, List.copyOf(steps));
        }
    }

    // Le strade scorrevoli condividono un campione di auto in viaggio.
    static final class Sample
    {
        private final List<Stream> streams = new ArrayList<>();
        private final Map<Cell, Stream[]> lanes = new HashMap<>();
        private double total;

        void clear()
        {
            streams.clear();
            lanes.clear();
            total = 0;
        }

        void add(StreetTraffic network, Stream stream)
        {
            // Conta la domanda una volta per senso di marcia. Un rettilineo
            // già coperto da un viaggio curvo non genera un secondo flusso.
            var steps = stream.trip.steps();
            for (int i = 0; i < stream.path.size(); i++)
            {
                Direction out = steps.get(Math.min(i, steps.size() - 1));
                Cell cell = stream.path.get(i);
                var directions = lanes.computeIfAbsent(cell, key -> new Stream[4]);
                if (directions[out.ordinal()] != null) continue;
                directions[out.ordinal()] = stream;
                double load = network.load(cell, out);
                double density = load > 1 ? 0.85 + (load - 1) * 2.1 : 0.55 * load * load + 0.12 * load;
                stream.demand += density * network.tracks(cell) * (network.junction(cell) ? 0.25 : 0.5);
            }
            if (stream.demand == 0) return;
            total += stream.demand;
            streams.add(stream);
        }

        int size(int limit) { return Math.min(limit, (int) total); }

        // Si rifornisce prima il senso di marcia più vuoto rispetto al carico previsto.
        List<Stream> priority(List<Vehicle> vehicles)
        {
            for (Stream stream : streams) stream.cars = 0;
            for (Vehicle v : vehicles)
            {
                if (v.bike || v.arrived) continue;
                var at = lanes.get(v.lane.cell);
                if (at == null) continue;
                var stream = at[v.lane.out.ordinal()];
                if (stream != null) stream.cars++;
            }
            streams.sort(java.util.Comparator.comparingDouble(s -> (s.cars + 0.5) / s.demand));
            return streams;
        }
    }

    final Sample moving = new Sample();
    final List<Stream> queues = new ArrayList<>();

    void clear()
    {
        moving.clear();
        queues.clear();
    }

    // Mantiene lo stesso percorso attraverso più incroci finché le strade sono collegate.
    void rebuild(StreetTraffic network, StreetTrips trips, Set<Cell> roads)
    {
        clear();
        curvedStreams(network, trips, roads);
        for (Cell first : roads)
        {
            for (Direction axis : List.of(Direction.EAST, Direction.SOUTH))
            {
                if (network.connectedTo(first, first.next(axis.opposite()))) continue;
                List<Cell> line = new ArrayList<>();
                Cell cell = first;
                while (true)
                {
                    line.add(cell);
                    if (!network.connectedTo(cell, cell.next(axis))) break;
                    cell = cell.next(axis);
                }
                if (line.size() < 3) continue;
                int start = 0;
                for (int i = 0; i < line.size(); i++)
                {
                    if (!network.closed(line.get(i))) continue;
                    register(network, trips, line.subList(start, i), axis, false);
                    start = i + 1;
                }
                register(network, trips, line.subList(start, line.size()), axis, false);
                if (start > 0) register(network, trips, line, axis, true);
            }
        }
        connectQueues(network, trips, roads);
    }

    // Una svolta a un incrocio a T può collegare due tratti senza accessi
    // intermedi. Cerca una porta reale per lato senza ripassare sulle stesse celle.
    private void connectQueues(StreetTraffic network, StreetTrips trips, Set<Cell> roads)
    {
        var served = new HashSet<Cell>();
        for (Stream stream : queues) served.addAll(stream.path);
        for (Cell cell : roads)
        {
            if (served.contains(cell) || !network.closed(cell) || network.load(cell) == 0) continue;
            var sides = network.exits(cell);
            if (sides.size() < 2) continue;
            var excluded = new HashSet<Cell>();
            excluded.add(cell);
            StreetTrips.Route first = null;
            for (Direction side : sides)
            {
                Cell next = cell.next(side);
                if (excluded.contains(next)) continue;
                var route = trips.route(network, next, side, excluded, null, Set.of());
                if (route == null) continue;
                if (first == null)
                {
                    first = route;
                    excluded.addAll(first.streets());
                    continue;
                }
                if (route.exit().building().equals(first.exit().building())) continue;
                var path = new ArrayList<>(first.streets());
                Collections.reverse(path);
                path.add(cell);
                path.addAll(route.streets());
                served.addAll(path);
                collect(network, new Stream(List.copyOf(path), first.exit(), route.exit()), true);
                Collections.reverse(path);
                collect(network, new Stream(path, route.exit(), first.exit()), true);
                break;
            }
        }
    }

    // Segue le due uscite di un tornante fino al primo incrocio o al capolinea.
    // Una strada a zig-zag rimane un solo viaggio, anche con rettilinei di due celle.
    private void curvedStreams(StreetTraffic network, StreetTrips trips, Set<Cell> roads)
    {
        var visited = new java.util.HashSet<Cell>();
        for (Cell origin : roads)
        {
            if (visited.contains(origin) || network.junction(origin)) continue;
            var sides = network.exits(origin);
            if (sides.size() != 2 || sides.get(0) == sides.get(1).opposite()) continue;
            var path = new ArrayList<Cell>();
            path.add(origin);
            visited.add(origin);
            for (Direction side : sides)
            {
                Collections.reverse(path);
                Cell current = origin;
                Direction heading = side;
                while (true)
                {
                    current = current.next(heading);
                    if (network.junction(current)) break;
                    if (!visited.add(current)) break;
                    path.add(current);
                    var exits = network.exits(current);
                    if (exits.size() != 2) break;
                    heading = exits.get(0) == heading.opposite() ? exits.get(1) : exits.get(0);
                }
            }
            if (path.size() < 3) continue;
            boolean queue = path.stream().anyMatch(network::closed);
            Direction first = StreetTrips.direction(path.get(0), path.get(1));
            Direction last = StreetTrips.direction(path.get(path.size() - 1), path.get(path.size() - 2));
            Entrance from = access(network, trips, path, first.opposite());
            Collections.reverse(path);
            Entrance to = access(network, trips, path, last.opposite());
            if (from == null || to == null) continue;
            int lo = path.indexOf(to.street()), hi = path.indexOf(from.street());
            if (hi - lo < 2) continue;
            path = new ArrayList<>(path.subList(lo, hi + 1));
            collect(network, new Stream(List.copyOf(path), to, from), queue);
            Collections.reverse(path);
            collect(network, new Stream(path, from, to), queue);
        }
    }

    private void register(StreetTraffic network, StreetTrips trips, List<Cell> line, Direction axis, boolean queue)
    {
        if (line.size() < 3) return;
        var path = new ArrayList<>(line);
        Entrance start = access(network, trips, path, axis.opposite());
        Collections.reverse(path);
        Entrance end = access(network, trips, path, axis);
        if (start == null || end == null) return;
        int low = path.indexOf(end.street()), high = path.indexOf(start.street());
        if (high - low < 2) return;
        path = new ArrayList<>(path.subList(low, high + 1));
        collect(network, new Stream(List.copyOf(path), end, start), queue);
        Collections.reverse(path);
        collect(network, new Stream(path, start, end), queue);
    }

    private Entrance access(StreetTraffic network, StreetTrips trips, List<Cell> line, Direction side)
    {
        Cell end = line.get(0);
        if (network.gateway(end, side)) return new Entrance(end, side);
        for (Cell street : line)
        {
            var entrance = trips.entrance(street, side);
            if (entrance != null) return entrance;
        }
        return null;
    }

    private void collect(StreetTraffic network, Stream stream, boolean queue)
    {
        if (!queue)
        {
            moving.add(network, stream);
            return;
        }

        // Distribuisce la fila su tutta la distanza fra i due incroci. Le due
        // direzioni hanno lo stesso spazio disponibile, indipendentemente dal resto della città.
        for (int track = 0; track < 3; track++)
        {
            int first = 1;
            for (int i = first; i < stream.path.size(); i++)
            {
                Cell cell = stream.path.get(i);
                if (i < stream.path.size() - 1 && !network.junction(cell) && network.tracks(cell) > track
                        && network.load(cell, stream.trip.steps().get(i)) > 1.5) continue;
                if (i > first) stream.segments.add(new Segment(first, i - first, track));
                first = i + 1;
            }
        }
        // Sui soli incroci si entra dalle estremità, senza creare auto al centro.
        if (!stream.segments.isEmpty() || stream.path.stream().anyMatch(c -> network.junction(c)
                && network.closed(c) && network.load(c) > 0)) queues.add(stream);
    }
}
