package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import GUI.StreetTraffic.Vehicle;
import GUI.StreetTrips.Entrance;
import GUI.StreetTrips.Trip;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Campiona i flussi del modello per senso di marcia. Un veicolo visibile
// rappresenta più viaggi, indipendentemente dal numero di abitanti.
final class StreetFlow
{
    record Stop(int index, double progress) { }

    static final class Stream
    {
        final Direction direction;
        final List<Cell> path;
        final Trip trip;
        final List<Stop> stops = new ArrayList<>();
        double demand;
        int cars;

        Stream(Direction direction, List<Cell> path, Entrance from, Entrance to)
        {
            this.direction = direction;
            this.path = path;
            this.trip = new Trip(from, to, Collections.nCopies(path.size() - 1, direction));
        }
    }

    // Le file ferme non devono esaurire i veicoli disponibili sulle strade ancora libere.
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

        void add(Stream stream)
        {
            if (stream.demand == 0) return;
            total += stream.demand;
            streams.add(stream);
            if (stream.stops.isEmpty())
            {
                for (Cell cell : stream.path) index(cell, stream);
            }
            else
            {
                for (Stop stop : stream.stops) index(stream.path.get(stop.index), stream);
            }
        }

        private void index(Cell cell, Stream stream)
        {
            lanes.computeIfAbsent(cell, key -> new Stream[4])[stream.direction.ordinal()] = stream;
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
    final Sample stopped = new Sample();

    void clear()
    {
        moving.clear();
        stopped.clear();
    }

    // Mantiene lo stesso percorso attraverso più incroci finché le strade sono collegate.
    void rebuild(StreetTraffic network, StreetTrips trips, Set<Cell> roads)
    {
        clear();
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
        collect(network, new Stream(axis.opposite(), List.copyOf(path), end, start), queue);
        Collections.reverse(path);
        collect(network, new Stream(axis, path, start, end), queue);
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
            for (Cell cell : stream.path)
            {
                double load = network.load(cell);
                double density = load > 1 ? 0.85 + (load - 1) * 2.1 : 0.55 * load * load + 0.12 * load;
                stream.demand += density * (network.junction(cell) ? 0.25 : 0.5);
            }
            moving.add(stream);
            return;
        }

        // Dalla testa della coda si risale lungo la corsia. Dentro l'incrocio non si sosta.
        Stream line = null;
        double offset = 0;
        for (int i = stream.path.size() - 2; i >= 1; i--)
        {
            Cell cell = stream.path.get(i);
            Cell next = stream.path.get(i + 1);
            if (network.junction(cell) || network.load(cell) == 0 ||
                    !network.closed(cell) && !(network.junction(next) && network.closed(next)))
            {
                if (line != null) stopped.add(line);
                line = null;
                continue;
            }
            if (line == null)
            {
                line = new Stream(stream.direction, stream.path, stream.trip.from(), stream.trip.to());
                offset = 0.27 + stream.direction.ordinal() * 0.035;
            }
            while (offset < 1)
            {
                line.stops.add(new Stop(i, 1 - offset));
                // Se la mappa è satura, concentra il campione nei tratti più sovraccarichi.
                line.demand += Math.min(1.7, Math.sqrt(network.load(cell) / 1.5));
                offset += 0.59 + Math.floorMod(cell.hashCode() + line.stops.size(), 7) * 0.009;
            }
            offset -= 1;
        }
        if (line != null) stopped.add(line);
    }
}
