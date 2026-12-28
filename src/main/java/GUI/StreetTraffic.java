package GUI;

import javafx.geometry.Point2D;
import util.DayCycle;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

// Traffico puramente grafico. La rete cambia soltanto quando cambia una strada.
final class StreetTraffic
{
    static final int MAX_CARS = 9;
    private record Gate(Cell cell, Direction outward) { }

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
        final Cell target;
        final Direction in;
        final Direction out;
        final Point2D a, b, c, d;
        final double speed;

        Lane(Cell cell, Direction in, Direction out, double step, boolean junction)
        {
            this.cell = cell;
            target = cell.next(out);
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

    enum Kind
    {
        CAR(7.5, 0.94), SPORT(9, 1), BUS(12, 0.76), POLICE(8, 1), BIKE(6, 0.62);

        final double halfLength;
        final double speed;

        Kind(double halfLength, double speed)
        {
            this.halfLength = halfLength;
            this.speed = speed;
        }
    }

    static final class Vehicle
    {
        final int id;
        final boolean bike;
        final Kind kind;
        private ArrayDeque<Direction> remaining = new ArrayDeque<>();
        boolean starting;
        boolean lastBlock;
        boolean arrived;
        private double speed;
        boolean pursuing;
        double skidAngle;
        Lane lane;
        Point2D position;
        double beyond;
        double progress;
        double opacity;
        double waiting;

        Vehicle(int id, Lane lane)
        {
            this(id, lane, id == MAX_CARS ? Kind.BIKE : Kind.CAR);
        }

        Vehicle(int id, Lane lane, Kind kind)
        {
            this.id = id;
            this.kind = kind;
            bike = kind == Kind.BIKE;
            this.lane = lane;
            speed = lane.speed * kind.speed;
            position = lane.a;
        }
    }

    private final Random random;
    private final Set<Cell> roads = new HashSet<>();
    final Set<Cell> deliveries = new HashSet<>();
    final StreetTrips trips = new StreetTrips(roads);
    private final double[] rest = new double[MAX_CARS + 1];
    private final List<Cell> connected = new ArrayList<>();
    private final List<Vehicle> vehicles = new ArrayList<>();
    private final List<Gate> gates = new ArrayList<>();
    private int rows;
    private int columns;
    private double step;
    private boolean changed;
    private double spawnDelay;
    private static final Kind[] FLEET = { Kind.CAR, Kind.SPORT, Kind.BUS, Kind.POLICE, Kind.CAR,
            Kind.CAR, Kind.SPORT, Kind.CAR, Kind.CAR };
    private int departures;
    private double nextChase = Double.NaN;
    private PoliceChase chase;
    private boolean chaseAllowed = true;
    private Cell blastCenter;
    private int blastRadius;

    StreetTraffic(Random random)
    {
        this.random = random;
    }

    void reset(double step, int rows, int columns)
    {
        this.step = step;
        this.rows = rows;
        this.columns = columns;
        blastCenter = null;
        gates.clear();
        roads.clear();
        deliveries.clear();
        trips.reset();
        Arrays.fill(rest, 0);
        connected.clear();
        vehicles.clear();
        departures = 0;
        chase = null;
        nextChase = Double.NaN;
        spawnDelay = 0;
    }

    // La posizione è quella della corsia corrente, anche nelle curve.
    private int distanceFromBlast(Vehicle vehicle)
    {
        Cell cell = vehicle.lane.cell;
        return Math.max(Math.abs(cell.row - blastCenter.row), Math.abs(cell.column - blastCenter.column));
    }

    List<Vehicle> hitByRing(int row, int column, int radius, int maxRadius)
    {
        blastCenter = new Cell(row, column);
        blastRadius = maxRadius;
        List<Vehicle> hit = new ArrayList<>();
        for (int i = vehicles.size() - 1; i >= 0; i--)
        {
            Vehicle vehicle = vehicles.get(i);
            if (distanceFromBlast(vehicle) == radius)
            {
                vehicles.remove(i);
                if (vehicle.opacity > 0 && vehicle.beyond == 0) hit.add(vehicle);
            }
        }
        if (chase != null)
        {
            boolean driverHit = distanceFromBlast(chase.driver) == radius;
            boolean patrolHit = distanceFromBlast(chase.patrol) == radius;
            if (driverHit && chase.driver.opacity > 0) hit.add(chase.driver);
            if (patrolHit && chase.patrol.opacity > 0) hit.add(chase.patrol);
            if (driverHit || patrolHit) chase = null;
        }
        return hit;
    }

    // Rimuove dal traffico solo i mezzi visibili toccati dall'acqua. Non possono
    // essere colpiti una seconda volta al ritorno o da un'esplosione successiva.
    void sweep(TsunamiWave wave)
    {
        for (int i = vehicles.size() - 1; i >= 0; i--)
        {
            Vehicle v = vehicles.get(i);
            if (!caught(wave, v)) continue;
            vehicles.remove(i);
            rest[v.id] = 4;
        }
        if (chase != null && chase.sweep(wave)) cancelChase();
    }

    static boolean caught(TsunamiWave wave, Vehicle v)
    {
        if (v.opacity <= 0 || v.beyond > 0) return false;
        Point2D forward = v.lane.tangent(v.progress);
        double angle = Math.toDegrees(Math.atan2(forward.getY(), forward.getX())) + v.skidAngle;
        double x = v.position.getX();
        double y = v.position.getY();
        if (!wave.touches(x, y, angle, v.kind.halfLength, v.bike ? 2 : 4.5)) return false;
        Kind kind = v.kind;
        int id = v.id;
        wave.carry(x, y, angle, v.opacity, g -> StreetSprites.body(g, kind, id, 0, true, false));
        return true;
    }

    void endBlast()
    {
        if (blastCenter == null) return;
        blastCenter = null;
        changed = true;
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
            deliveries.remove(cell);
            if (chase != null && chase.uses(cell)) chase = null;
        }
    }

    // I camion impegnano solo strade libere. Evita anche le curve già prenotate da una volante.
    boolean availableForTruck(Cell cell)
    {
        if (!roads.contains(cell) || deliveries.contains(cell) || chase != null && chase.uses(cell)) return false;
        for (Vehicle other : vehicles)
            if (other.lane.cell.equals(cell) || other.lane.target.equals(cell)) return false;
        return true;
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

    private boolean outside(Cell cell)
    {
        return cell.row < 0 || cell.row >= rows || cell.column < 0 || cell.column >= columns;
    }

    // Una strada parallela al bordo non crea uscite a ogni casella.
    private boolean gateway(Cell cell, Direction out)
    {
        return outside(cell.next(out)) && roads.contains(cell.next(out.opposite()));
    }

    private Lane lane(Cell cell, Direction in, Direction out)
    {
        return new Lane(cell, in, out, step, exits(cell).size() >= 3);
    }

    private boolean valid(Vehicle vehicle)
    {
        Lane lane = vehicle.lane;
        Direction from = lane.in.opposite();
        return roads.contains(lane.cell)
                && (vehicle.starting || roads.contains(lane.cell.next(from)) || gateway(lane.cell, from))
                && (vehicle.lastBlock || roads.contains(lane.target) || gateway(lane.cell, lane.out));
    }

    // Se una strada è stata demolita, il viaggio finisce nell'ultima casella ancora percorribile.
    private void enterBlock(Vehicle vehicle)
    {
        Cell cell = vehicle.lane.target;
        Direction in = vehicle.lane.out;
        Direction out = vehicle.remaining.pollFirst();
        vehicle.starting = false;
        vehicle.lastBlock = out == null || (!roads.contains(cell.next(out)) && !gateway(cell, out));
        vehicle.lane = lane(cell, in, vehicle.lastBlock ? in : out);
        vehicle.progress = 0;
    }

    // Alterna i mezzi anche nelle città piccole, senza aumentare il numero di veicoli.
    private Kind nextKind()
    {
        Kind kind = FLEET[departures];
        departures = (departures + 1) % FLEET.length;
        if (kind == Kind.POLICE || kind == Kind.BUS)
        {
            for (Vehicle v : vehicles) if (v.kind == kind) return Kind.CAR;
        }
        return kind;
    }

    // Mantiene le auto lontane fra loro alla partenza. Nessun veicolo sulle strade isolate.
    private void spawn(int id)
    {
        boolean bike = id == MAX_CARS;
        boolean localTrip = !gates.isEmpty() && trips.hasBuildings() && random.nextInt(3) == 0;
        for (int attempt = 0; attempt < 16; attempt++)
        {
            Gate gate = null;
            if (!bike && !gates.isEmpty() && attempt < 10 && (!localTrip || attempt >= 6))
            {
                gate = gates.get(random.nextInt(gates.size()));
            }
            Cell cell = gate == null ? connected.get(random.nextInt(connected.size())) : gate.cell;
            if (gate == null && attempt < 10 && !trips.hasAddress(cell)
                    && (localTrip || exits(cell).size() != 1)) continue;
            if (deliveries.contains(cell) || chase != null && chase.uses(cell)) continue;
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
                var path = trips.plan(cell, bike, rows, columns, random);
                if (path.isEmpty()) continue;
                Direction out = path.removeFirst();
                Direction in = gate == null ? out : gate.outward.opposite();
                Vehicle v = new Vehicle(id, lane(cell, in, out), bike ? Kind.BIKE : nextKind());
                v.remaining = path;
                if (gate == null)
                {
                    v.starting = true;
                    v.speed = 0;
                    v.progress = 0.5;
                    v.position = v.lane.point(v.progress);
                }
                else
                {
                    v.beyond = -14 - v.kind.halfLength;
                    v.position = v.lane.a.add(v.lane.in.forward.multiply(v.beyond));
                    v.opacity = 1;
                }
                vehicles.add(v);
                return;
            }
        }
    }

    // Le corsie opposte possono incrociarsi. In caso di conflitto si aspetta prima di avanzare.
    private boolean blocked(Vehicle vehicle, Point2D next)
    {
        Lane lane = vehicle.lane;
        double remaining = next.distance(lane.d);
        Cell target = lane.target;
        if (!vehicle.lastBlock && remaining < 15 && (deliveries.contains(target)
                || chase != null && chase.uses(target))) return true;
        boolean giveWay = false;
        boolean passing = false;
        for (Vehicle other : vehicles)
        {
            // La coda di un mezzo già uscito dalla mappa non occupa più l'incrocio.
            if (other == vehicle || other.beyond >= other.kind.halfLength) continue;
            Lane peer = other.lane;
            // Ci si ferma prima dell'incrocio se un altro mezzo lo sta attraversando.
            // Una vettura in uscita sulla corsia opposta lascia libero il passaggio.
            if (!vehicle.lastBlock && remaining < 15)
            {
                if (target.equals(peer.cell))
                {
                    if (lane.out != peer.out.opposite()) return true;
                    if (remaining < 4 && other.position.distance(peer.d) > 10) return true;
                    passing = true;
                }
                if (!other.lastBlock && target.equals(peer.target) && arrivesFirst(vehicle, other)) giveWay = true;
            }
            Point2D there = other.position;
            double distance = next.distance(there);
            double clearance = Math.max(17, vehicle.kind.halfLength + other.kind.halfLength + 2);
            if (distance >= clearance || distance >= vehicle.position.distance(there)) continue;
            // Anche all'ingresso e all'uscita di una curva le due corsie restano distinte.
            boolean opposite = lane.cell.equals(peer.cell)
                    ? lane.in == peer.out.opposite() || lane.out == peer.in.opposite()
                    : lane.out == peer.out.opposite() && lane.target.equals(peer.cell);
            if (!opposite || distance < 9) return true;
        }
        // Prima si libera il passaggio a chi viene incontro, poi si applica la precedenza.
        return giveWay && !passing;
    }

    private boolean arrivesFirst(Vehicle v, Vehicle other)
    {
        double remaining = v.position.distance(v.lane.d);
        double theirs = other.position.distance(other.lane.d);
        // Dopo il passaggio della volante, chi è già in attesa riparte prima dei nuovi arrivi.
        if (remaining >= 15 && theirs >= 15 && Math.abs(v.waiting - other.waiting) > 1)
            return other.waiting > v.waiting;
        return theirs < remaining || theirs == remaining && other.id < v.id;
    }

    // La coda dietro la volante non è un ingorgo. Sospende il timeout anche per chi attende dietro un altro mezzo.
    private boolean waitingForPolice(Vehicle vehicle)
    {
        if (chase == null) return false;
        Cell next = vehicle.lane.target;
        // Limite al numero di mezzi per non seguire all'infinito una coda circolare.
        for (int i = 0; i < vehicles.size(); i++)
        {
            if (chase.uses(next)) return true;
            Vehicle ahead = null;
            for (Vehicle other : vehicles)
            {
                if (other.waiting > 0 && other.lane.cell.equals(next))
                {
                    ahead = other;
                    break;
                }
            }
            if (ahead == null) return false;
            next = ahead.lane.target;
        }
        return false;
    }

    // Il Canvas taglia gradualmente fari, carrozzeria e riflessi al confine della città.
    private void move(Vehicle v, double dt, double pace)
    {
        Lane lane = v.lane;
        // Frena già prima della svolta. Dopo una precedenza riparte gradualmente.
        double targetSpeed = lane.speed;
        if (!v.remaining.isEmpty() && v.remaining.peekFirst() != lane.out && v.progress > 0.6)
            targetSpeed = Math.min(targetSpeed, 19);
        if (v.lastBlock) targetSpeed *= Math.max(0.25, 1 - 1.65 * v.progress);
        targetSpeed *= pace * v.kind.speed;
        v.speed += Math.max(-42 * dt, Math.min(24 * dt, targetSpeed - v.speed));
        double distance = v.speed * dt;
        double t = v.progress;
        double beyond = v.beyond;
        Point2D next;
        if (beyond < 0)
        {
            beyond = Math.min(0, beyond + distance);
            next = lane.a.add(lane.in.forward.multiply(beyond));
        }
        else if (t == 1)
        {
            beyond += distance;
            next = lane.d.add(lane.out.forward.multiply(beyond));
        }
        else
        {
            // Rallenta in prossimità della destinazione e si ferma al centro del tratto finale.
            t = Math.min(v.lastBlock ? 0.5 : 1, t + distance / lane.tangent(t).magnitude());
            next = lane.point(t);
        }
        if (blocked(v, next))
        {
            v.speed = 0;
            if (waitingForPolice(v)) v.waiting = Math.max(v.waiting, dt);
            else v.waiting += dt;
            return;
        }
        v.waiting = 0;
        v.position = next;
        v.progress = t;
        v.beyond = beyond;
        if (v.lastBlock && t == 0.5) v.arrived = true;
        else if (t == 1 && !outside(lane.target)) enterBlock(v);
    }

    // Le due punte seguono l'orologio del cielo, indipendentemente dal meteo e dai tick.
    static int carCount(int population, int roadCount, double seconds)
    {
        if (population <= 0 || roadCount < 2) return 0;
        double time = DayCycle.fraction(seconds, DayCycle.SECONDS);
        boolean night = time >= 0.705 || time < 0.07;
        boolean rush = time >= 0.13 && time < 0.27 || time >= 0.50 && time < 0.64;
        int cars = night ? 1 + Math.min(2, population / 1000) : 1 + Math.min(6, population / 350);
        if (rush && population >= 150) cars += population >= 700 ? 2 : 1;
        return Math.min(cars, 1 + roadCount / 6);
    }

    PoliceChase chase() { return chase; }

    void allowChase(boolean allowed)
    {
        chaseAllowed = allowed;
        if (!allowed) cancelChase();
    }

    private void cancelChase()
    {
        chase = null;
        nextChase = Double.NaN;
    }

    // Il tempo è quello delle animazioni. I tick e il numero di fotogrammi non cambiano la frequenza.
    private void updateChase(double dt, double seconds, int population)
    {
        if (!chaseAllowed || population <= 0 || connected.size() < PoliceChase.MIN_ROADS)
        {
            cancelChase();
            return;
        }
        if (chase != null)
        {
            if (!chase.advance(dt)) chase = null;
            return;
        }
        if (Double.isNaN(nextChase)) nextChase = seconds + random.nextDouble(180, 330);
        if (seconds < nextChase || blastCenter != null) return;
        if (!launchChase(seconds)) nextChase = seconds + random.nextDouble(8, 16);
    }

    boolean launchChase(double seconds)
    {
        if (!chaseAllowed || chase != null || blastCenter != null) return false;
        var clear = deliveries.isEmpty() ? connected : connected.stream().filter(c -> !deliveries.contains(c)).toList();
        chase = PoliceChase.find(clear, vehicles, step, random);
        if (chase != null) nextChase = seconds + random.nextDouble(210, 390);
        return chase != null;
    }

    List<Vehicle> advance(double dt, double seconds, int population, double night, double weather)
    {
        if (changed)
        {
            // Una strada appena distrutta può interrompere la corsia nell'anello successivo.
            // In quel caso il veicolo si ferma fino al passaggio dell'onda.
            vehicles.removeIf(v -> !valid(v) && (blastCenter == null || distanceFromBlast(v) > blastRadius));
            connected.clear();
            gates.clear();
            for (Cell cell : roads)
            {
                if (exits(cell).isEmpty()) continue;
                connected.add(cell);
                for (Direction direction : DIRECTIONS)
                {
                    if (gateway(cell, direction)) gates.add(new Gate(cell, direction));
                }
            }
            changed = false;
        }
        updateChase(dt, seconds, population);
        if (connected.isEmpty())
        {
            spawnDelay = 0;
            return vehicles;
        }

        int cars = carCount(population, connected.size(), seconds);
        boolean cycling = population > 0 && connected.size() >= 6 && night < 0.65 && weather < 0.4;
        spawnDelay -= dt;
        for (int id = 0; id <= MAX_CARS; id++)
        {
            boolean wanted = id < cars || id == MAX_CARS && cycling;
            Vehicle current = null;
            for (Vehicle v : vehicles)
            {
                if (v.id == id) current = v;
            }
            if (current == null)
            {
                rest[id] -= dt;
                if (wanted && rest[id] <= 0 && spawnDelay <= 0 && blastCenter == null)
                {
                    spawn(id);
                    spawnDelay = 0.65;
                }
                continue;
            }
            if (blastCenter != null && !valid(current)) continue;
            if (current.arrived || !wanted || current.waiting > 8)
            {
                current.opacity -= dt * 1.5;
                if (current.opacity <= 0)
                {
                    vehicles.remove(current);
                    if (current.arrived) rest[id] = 1.5 + random.nextDouble() * 3;
                }
            }
            else
            {
                current.opacity = Math.min(1, current.opacity + dt * 2);
                move(current, dt, 1 - weather * 0.22);
                if (current.beyond >= current.kind.halfLength + 9) vehicles.remove(current);
            }
        }
        return vehicles;
    }
}
