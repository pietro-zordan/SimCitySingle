package GUI;

import javafx.geometry.Point2D;
import util.DayCycle;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

// Traffico puramente grafico. La rete cambia soltanto quando cambia una strada.
final class StreetTraffic
{
    record Cell(int row, int column)
    {
        Cell next(Direction d)
        {
            return new Cell(row + d.dy, column + d.dx);
        }
    }

    enum Direction
    {
        EAST(1, 0), SOUTH(0, 1), WEST(-1, 0), NORTH(0, -1);

        final int dx;
        final int dy;
        final Point2D forward;
        final Point2D right;

        Direction(int dx, int dy)
        {
            this.dx = dx;
            this.dy = dy;
            forward = new Point2D(dx, dy);
            right = new Point2D(-dy, dx);
        }

        Direction opposite()
        {
            return DIRECTIONS[(ordinal() + 2) % 4];
        }
    }

    private static final Direction[] DIRECTIONS = Direction.values();

    // Una curva per casella. Ai bordi posizione e direzione coincidono con la corsia successiva.
    static final class Lane
    {
        final Cell cell;
        final Direction in;
        final Direction out;
        final Point2D a, b, c, d;
        final double speed;

        Lane(Cell cell, Direction in, Direction out, double step, boolean junction)
        {
            this.cell = cell;
            this.in = in;
            this.out = out;
            double half = step / 2;
            Point2D center = new Point2D(cell.column * step + 15, cell.row * step + 15);
            a = center.subtract(in.forward.multiply(half)).add(in.right.multiply(5));
            d = center.add(out.forward.multiply(half)).add(out.right.multiply(5));

            double handle;
            if (in == out)
            {
                handle = step / 3;
                speed = junction ? 22 : 32;
            }
            else if (out == in.opposite())
            {
                // In fondo a una strada torna indietro senza uscire dalla carreggiata.
                handle = half * 1.48;
                speed = 15;
            }
            else
            {
                double radius = half - 5 * in.right.dotProduct(out.forward);
                handle = radius * 0.552285;
                speed = 19;
            }
            b = a.add(in.forward.multiply(handle));
            c = d.subtract(out.forward.multiply(handle));
        }

        Point2D point(double t)
        {
            double u = 1 - t;
            return a.multiply(u * u * u).add(b.multiply(3 * u * u * t))
                    .add(c.multiply(3 * u * t * t)).add(d.multiply(t * t * t));
        }

        Point2D tangent(double t)
        {
            double u = 1 - t;
            return b.subtract(a).multiply(3 * u * u).add(c.subtract(b).multiply(6 * u * t))
                    .add(d.subtract(c).multiply(3 * t * t));
        }
    }

    static final class Vehicle
    {
        final int id;
        final boolean bike;
        Lane lane;
        double progress;
        double opacity;
        double waiting;

        Vehicle(int id, Lane lane)
        {
            this.id = id;
            bike = id == 3;
            this.lane = lane;
        }
    }

    private final Random random;
    private final Set<Cell> roads = new HashSet<>();
    private final List<Cell> connected = new ArrayList<>();
    private final List<Vehicle> vehicles = new ArrayList<>();
    private double step;
    private boolean changed;
    private double spawnDelay;

    StreetTraffic(Random random)
    {
        this.random = random;
    }

    void reset(double step)
    {
        this.step = step;
        roads.clear();
        connected.clear();
        vehicles.clear();
        spawnDelay = 0;
    }

    void updateRoad(Cell cell, boolean road)
    {
        if (road)
        {
            changed |= roads.add(cell);
        }
        else
        {
            changed |= roads.remove(cell);
        }
    }

    private List<Direction> exits(Cell cell)
    {
        List<Direction> exits = new ArrayList<>(4);
        for (Direction direction : DIRECTIONS)
        {
            if (roads.contains(cell.next(direction)))
            {
                exits.add(direction);
            }
        }
        return exits;
    }

    private Lane route(Cell cell, Direction in)
    {
        List<Direction> options = exits(cell);
        boolean junction = options.size() >= 3;
        if (options.size() > 1)
        {
            options.remove(in.opposite());
        }
        Direction out = options.get(random.nextInt(options.size()));
        return new Lane(cell, in, out, step, junction);
    }

    private boolean valid(Lane lane)
    {
        return roads.contains(lane.cell) && roads.contains(lane.cell.next(lane.in.opposite()))
                && roads.contains(lane.cell.next(lane.out));
    }

    // Mantiene le auto lontane fra loro alla partenza. Nessun veicolo sulle strade isolate.
    private void spawn(int id)
    {
        for (int attempt = 0; attempt < 8; attempt++)
        {
            Cell cell = connected.get(random.nextInt(connected.size()));
            boolean free = true;
            for (Vehicle other : vehicles)
            {
                Cell nearby = other.lane.cell;
                if (Math.abs(cell.row - nearby.row) + Math.abs(cell.column - nearby.column) <= 2)
                {
                    free = false;
                    break;
                }
            }
            if (free)
            {
                List<Direction> directions = exits(cell);
                Direction from = directions.get(random.nextInt(directions.size()));
                vehicles.add(new Vehicle(id, route(cell, from.opposite())));
                return;
            }
        }
    }

    // Le corsie opposte possono incrociarsi. In caso di conflitto si aspetta prima di avanzare.
    private boolean blocked(Vehicle vehicle, Point2D next)
    {
        Point2D here = vehicle.lane.point(vehicle.progress);
        for (Vehicle other : vehicles)
        {
            if (other == vehicle) continue;
            Point2D there = other.lane.point(other.progress);
            double distance = next.distance(there);
            boolean opposite = vehicle.lane.in == other.lane.in.opposite()
                    && vehicle.lane.in == vehicle.lane.out && other.lane.in == other.lane.out;
            if (distance < (opposite ? 9 : 17) && distance < here.distance(there))
            {
                return true;
            }
        }
        return false;
    }

    private void move(Vehicle v, double dt, double pace)
    {
        Lane lane = v.lane;
        double speed = lane.speed * pace;
        if (v.bike) speed *= 0.62;
        double t = Math.min(1, v.progress + speed * dt / lane.tangent(v.progress).magnitude());
        if (blocked(v, lane.point(t)))
        {
            v.waiting += dt;
            return;
        }
        v.waiting = 0;
        v.progress = t;
        if (t == 1)
        {
            v.lane = route(lane.cell.next(lane.out), lane.out);
            v.progress = 0;
        }
    }

    // Le due punte seguono l'orologio del cielo, indipendentemente dal meteo e dai tick.
    static int carCount(int population, int roadCount, double seconds)
    {
        if (population <= 0 || roadCount < 2) return 0;
        double time = DayCycle.fraction(seconds, DayCycle.SECONDS);
        if (time >= 0.705 || time < 0.07) return 1;

        boolean rush = time >= 0.13 && time < 0.27 || time >= 0.50 && time < 0.64;
        int cars = 1 + Math.min(1, population / 600);
        if (rush && population >= 150) cars++;
        return Math.min(cars, 1 + roadCount / 9);
    }

    List<Vehicle> advance(double dt, double seconds, int population, double night, double weather)
    {
        if (changed)
        {
            vehicles.removeIf(v -> !valid(v.lane));
            connected.clear();
            for (Cell cell : roads)
            {
                if (!exits(cell).isEmpty()) connected.add(cell);
            }
            changed = false;
        }
        if (connected.isEmpty()) return vehicles;

        int cars = carCount(population, connected.size(), seconds);
        boolean cycling = population > 0 && connected.size() >= 6 && night < 0.65 && weather < 0.4;
        spawnDelay -= dt;
        for (int id = 0; id < 4; id++)
        {
            boolean wanted = id < cars || id == 3 && cycling;
            Vehicle current = null;
            for (Vehicle v : vehicles)
            {
                if (v.id == id) current = v;
            }
            if (current == null)
            {
                if (wanted && spawnDelay <= 0)
                {
                    spawn(id);
                    spawnDelay = 1.4;
                }
                continue;
            }
            if (!wanted || current.waiting > 2.5)
            {
                current.opacity -= dt * 1.5;
                if (current.opacity <= 0) vehicles.remove(current);
            }
            else
            {
                current.opacity = Math.min(1, current.opacity + dt * 2);
                move(current, dt, 1 - weather * 0.22);
            }
        }
        return vehicles;
    }
}
