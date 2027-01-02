package GUI;

import GUI.StreetTrips.Entrance;
import GUI.StreetTrips.Trip;
import javafx.geometry.Point2D;
import model.ConstructionType;
import model.EnergyManager.Position;
import model.Product;
import model.Road;
import model.Traffic;
import model.TrafficLights;
import model.TrafficLights.Side;
import model.TrafficLights.Lamp;
import controller.Controller;
import util.DayCycle;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

// Traffico puramente grafico.
final class StreetTraffic
{
    static final int MAX_CARS = 9;
    private static final int FREIGHT_ID = MAX_CARS + 1;
    private static final int FLOW_CARS = 40;
    private static final int LAST_MOVING = FREIGHT_ID + FLOW_CARS;
    static final int MIN_ROADS = model.FreightRoutes.MIN_ROADS;
    private static final int LOCAL_LIMIT = 12;
    private record District(List<Cell> streets, List<Trip> routes) { }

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

        Side approach()
        {
            return switch (this)
            {
                case EAST -> Side.WEST;
                case SOUTH -> Side.NORTH;
                case WEST -> Side.EAST;
                case NORTH -> Side.SOUTH;
            };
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
        final int firstTrack, track;
        final boolean compact;
        final Road.Bend bend;
        final boolean fromHorizontal;

        Lane(Cell cell, Direction in, Direction out, double step, boolean junction)
        {
            this(cell, in, out, step, junction, 5, 5, 0, 0, 32, false);
        }

        Lane(Cell cell, Direction in, Direction out, double step, boolean junction,
             double incoming, double outgoing, int firstTrack, int track, double cruise, boolean compact)
        {
            bend = null;
            fromHorizontal = false;
            this.compact = compact;
            this.firstTrack = firstTrack;
            this.track = track;
            this.cell = cell;
            target = cell.next(out);
            this.in = in;
            this.out = out;
            double half = step / 2;
            Point2D center = new Point2D(cell.column * step + 15, cell.row * step + 15);
            a = center.subtract(in.forward.multiply(half)).add(in.right.multiply(incoming));
            d = center.add(out.forward.multiply(half)).add(out.right.multiply(outgoing));

            double handle;
            if (in == out)
            {
                handle = step / 3;
                speed = junction ? 22 : cruise;
            }
            else if (out == in.opposite())
            {
                // In fondo a una strada torna indietro senza uscire dalla carreggiata.
                handle = half * 1.48;
                speed = 15;
            }
            else
            {
                double radius = half - incoming * in.right.dotProduct(out.forward);
                handle = radius * 0.552285;
                speed = curveSpeed(radius, cruise);
            }
            b = a.add(in.forward.multiply(handle));
            c = d.subtract(out.forward.multiply(handle));
        }

        // A parità di accelerazione laterale la velocità cresce con la radice del raggio.
        private static double curveSpeed(double radius, double cruise)
        {
            return Math.min(0.92 * cruise, Math.max(0.65 * cruise, Math.sqrt(48 * Math.max(1, radius))));
        }

        // La fermata è sul margine destro della carreggiata. La mezza curva
        // conserva posizione e tangente al confine con il tratto successivo.
        Lane(Lane through, boolean departure, double shift)
        {
            cell = through.cell;
            target = through.target;
            in = through.in;
            out = through.out;
            firstTrack = through.firstTrack;
            track = through.track;
            compact = through.compact;
            bend = through.bend;
            fromHorizontal = through.fromHorizontal;
            speed = Math.min(19, through.speed);
            Point2D tangent = through.tangent(0.5);
            Point2D curb = through.point(0.5).add(new Point2D(-tangent.getY(), tangent.getX()).normalize().multiply(shift));
            a = departure ? curb : through.a;
            b = departure ? curb.add(tangent.multiply(1.0 / 6)) : through.a.midpoint(through.b);
            c = departure ? through.c.midpoint(through.d) : curb.subtract(tangent.multiply(1.0 / 6));
            d = departure ? through.d : curb;
        }

        // A ciascuna cella della L spetta una frazione dello stesso arco.
        // Il raggio dipende dalla corsia fisica, non dalla cella scelta dal percorso.
        Lane(Cell cell, Direction in, Direction out, double step, Road.Bend bend,
             int track, double radius, boolean fromHorizontal, double cruise)
        {
            this.cell = cell;
            this.in = in;
            this.out = out;
            this.bend = bend;
            this.fromHorizontal = fromHorizontal;
            this.track = firstTrack = track;
            compact = false;
            target = cell.next(out);
            speed = curveSpeed(radius, cruise);
            int x = bend.x(cell.column), y = bend.y(cell.row);
            int ring = Math.max(x, y);
            int index = ring + x - y;
            double slice = Math.PI / (2 * (2 * ring + 1));
            double start = (fromHorizontal ? index : index + 1) * slice;
            double end = (fromHorizontal ? index + 1 : index) * slice;
            Point2D pivot = new Point2D(
                    (bend.column() + (bend.dx() > 0 ? bend.width() : 0)) * step - 0.5,
                    (bend.row() + (bend.dy() > 0 ? bend.width() : 0)) * step - 0.5);
            a = pivot.add(radial(start).multiply(radius));
            d = pivot.add(radial(end).multiply(radius));
            double handle = radius * 4 / 3 * Math.tan(slice / 4);
            b = a.add(heading(start).multiply(handle));
            c = d.subtract(heading(end).multiply(handle));
        }

        private Point2D radial(double angle)
        {
            return new Point2D(-bend.dx() * Math.sin(angle), -bend.dy() * Math.cos(angle));
        }

        private Point2D heading(double angle)
        {
            int sign = fromHorizontal ? 1 : -1;
            return new Point2D(-sign * bend.dx() * Math.cos(angle), sign * bend.dy() * Math.sin(angle));
        }

        // Durante un cambio di corsia il veicolo occupa entrambe le corsie.
        boolean uses(int number)
        {
            return firstTrack == number || track == number;
        }

        boolean parallel(Lane other)
        {
            if (bend != null && bend.equals(other.bend))
                return fromHorizontal != other.fromHorizontal || track != other.track;
            return in == out && other.in == out && other.out == out
                    && !uses(other.firstTrack) && !uses(other.track);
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
        CAR(7.5, 0.94), SPORT(9, 1), BUS(12, 0.76), POLICE(8, 1), BIKE(6, 0.62), FREIGHT(12, 1.08);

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
        Entrance destination;
        Product cargo;
        boolean highlighted;
        boolean starting;
        boolean atCurb() { return starting && beyond < 0; }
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
        private double enteredAt;
        double brakes;
        double pullOver;
        double steering;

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
    final Set<Cell> curbs = new HashSet<>();
    private final Map<Cell, Controller.CellState> streetStates = new HashMap<>();
    private final StreetTrips trips = new StreetTrips(roads, this::connectedTo, this::closed, cell -> bend(cell) == null);
    private final double[] rest = new double[LAST_MOVING + 1];
    private final StreetFlow flow = new StreetFlow();
    private boolean flowChanged;
    private boolean initialTraffic;
    private final Vehicle[] byId = new Vehicle[rest.length];
    private final Set<Cell> junctions = new HashSet<>();
    private double queueDelay;
    private double signalTime;
    private final Map<Cell, TrafficLights> signals = new HashMap<>();

    boolean hasSignals() { return !signals.isEmpty(); }

    // Mappa e lente usano lo stesso istante che governa i veicoli.
    void drawSignals(javafx.scene.canvas.GraphicsContext g)
    {
        signals.forEach((cell, lights) -> {
            for (Side side : lights.installed())
                SignalArt.draw(g, cell.column * step, cell.row * step, side, lights.lamp(side, signalTime));
        });
    }
    private int nextQueueId;
    private final List<List<Vehicle>> nearby = new ArrayList<>();
    private double flowDelay;
    private FireBrigadeView brigade;
    private Vehicle shuttle;
    private final List<Cell> connected = new ArrayList<>();
    private final List<Vehicle> vehicles = new ArrayList<>();
    private final List<Entrance> gates = new ArrayList<>();
    private final List<District> districts = new ArrayList<>();
    private int roadCount;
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

    void watchBrigade(FireBrigadeView brigade)
    {
        this.brigade = brigade;
        if (brigade != null) brigade.watchTraffic(this);
    }

    double fireDelay(Position to, int dr, int dc)
    {
        return 2 - level(streetStates.get(new Cell(to.row(), to.column())), dr, dc).speed;
    }

    // L'autopompa usa la stessa carreggiata degli altri mezzi, raccordandosi
    // al centro della cella solo in partenza e al punto di sosta.
    Point2D firePosition(List<Position> path, double distance)
    {
        int i = (int) Math.round(distance);
        if (i <= 0 || i >= path.size() - 1) return null;
        Position p = path.get(i), before = path.get(i - 1), after = path.get(i + 1);
        Cell cell = new Cell(p.row(), p.column());
        var state = streetStates.get(cell);
        if (state == null || state.roadSection() == null) return null;
        Cell prev = new Cell(before.row(), before.column()), next = new Cell(after.row(), after.column());
        Direction in = StreetTrips.direction(prev, cell), out = StreetTrips.direction(cell, next);
        var lane = lane(cell, in, out);
        double t = distance - i + 0.5;
        Point2D point = lane.point(t);
        if (i == 1 && t < 0.5 || i == path.size() - 2 && t > 0.5)
        {
            Point2D center = new Point2D(cell.column * step + 15, cell.row * step + 15);
            Point2D linear = center.add((t < 0.5 ? in : out).forward.multiply((t - 0.5) * step));
            double blend = Math.abs(t - 0.5) * 2;
            return point.multiply(1 - blend).add(linear.multiply(blend));
        }
        return point;
    }

    // Considera l'ingombro davanti all'autopompa. Quando l'auto si accosta
    // il corridoio si libera progressivamente, anche se la colonna è ferma.
    double firePace(List<Position> path, int i, double fraction)
    {
        Position from = path.get(i - 1), to = path.get(i);
        int dx = to.column() - from.column(), dy = to.row() - from.row();
        double x = (from.column() + fraction * dx) * step + 15;
        double y = (from.row() + fraction * dy) * step + 15;
        Point2D position = firePosition(path, i - 1 + fraction);
        if (position != null)
        {
            x = position.getX();
            y = position.getY();
        }
        // La visuale finisce alla prima curva o all'arrivo.
        int last = i;
        while (last + 1 < path.size() && last < i + 4)
        {
            var next = path.get(last + 1);
            if (next.column() - path.get(last).column() != dx || next.row() - path.get(last).row() != dy) break;
            last++;
        }
        double sight = (last - i + 1 - fraction) * step + 10;
        double pace = 1;
        for (Vehicle car : vehicles)
        {
            if (car.beyond != 0 || car.opacity < 0.1 || car.pullOver >= 1) continue;
            double rx = car.position.getX() - x, ry = car.position.getY() - y;
            double ahead = rx * dx + ry * dy;
            if (ahead <= 0 || ahead >= sight || ahead >= 4 * step || Math.abs(rx * dy - ry * dx) > 10) continue;
            double proximity = Math.min(1, (4 * step - ahead) / (4 * step - 14 - car.kind.halfLength));
            double forward = car.speed * (car.lane.out.dx * dx + car.lane.out.dy * dy);
            double slowing = 1 - Math.max(0, Math.min(0.8, forward / 100));
            pace = Math.min(pace, 1 - 0.9 * proximity * slowing * (1 - car.pullOver));
        }
        return pace;
    }

    void reset(double step, int rows, int columns)
    {
        this.step = step;
        this.rows = rows;
        this.columns = columns;
        blastCenter = null;
        gates.clear();
        districts.clear();
        roadCount = 0;
        roads.clear();
        streetStates.clear();
        flow.clear();
        initialTraffic = true;
        flowChanged = false;
        junctions.clear();
        queueDelay = 0;
        signalTime = 0;
        signals.clear();
        nextQueueId = LAST_MOVING + 1;
        nearby.clear();
        for (int i = 0; i < rows * columns; i++) nearby.add(new ArrayList<>());
        flowDelay = 0;
        deliveries.clear();
        curbs.clear();
        trips.reset();
        Arrays.fill(rest, 0);
        connected.clear();
        vehicles.clear();
        shuttle = null;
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
            if (v.id < rest.length) rest[v.id] = 4;
            else queueDelay = 4;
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
        wave.carry(x, y, angle, v.opacity, g -> StreetSprites.body(g, kind, id, 0, true, false, v.cargo));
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
        updateRoad(cell, road, null);
    }

    void updateRoad(Cell cell, boolean road, Controller.CellState state)
    {
        var before = state == null ? streetStates.remove(cell) : streetStates.put(cell, state);
        if (road && state != null && !state.lights().installed().isEmpty()) signals.put(cell, state.lights());
        else signals.remove(cell);
        if (!java.util.Objects.equals(before, state)) flowChanged = true;
        if (before != null && state != null && (before.roadKind() != state.roadKind()
                || !java.util.Objects.equals(before.roadSection(), state.roadSection()))) changed = true;
        if (road)
        {
            changed |= roads.add(cell);
        }
        else
        {
            changed |= roads.remove(cell);
            deliveries.remove(cell);
            curbs.remove(cell);
            if (chase != null && chase.uses(cell)) chase = null;
        }
    }

    private static Traffic.Level level(Controller.CellState road, int dr, int dc)
    {
        if (road == null || road.roadKind() == null) return Traffic.Level.FREE;
        return Traffic.level(road.trafficToward(dr, dc), road.roadKind().capacity);
    }

    private Traffic.Level level(Cell cell, Direction out)
    {
        return level(streetStates.get(cell), out.dy, out.dx);
    }

    boolean junction(Cell cell) { return junctions.contains(cell); }

    // La sezione larga ha un solo carico, condiviso da tutte le celle della fascia.
    double load(Cell cell) { return load(cell, null); }

    double load(Cell cell, Direction out)
    {
        var state = streetStates.get(cell);
        if (state == null || state.roadKind() == null) return 0;
        if (state.roadSection() != null && state.roadSection().index() != 0) return 0;
        int trips = out == null ? state.traffic() : state.trafficToward(out.dy, out.dx);
        return (double) trips / state.roadKind().capacity;
    }

    boolean closed(Cell cell)
    {
        return level(streetStates.get(cell), 0, 0) == Traffic.Level.BLOCKED;
    }

    // Ogni auto controlla soltanto il proprio tratto, le corsie adiacenti e
    // gli altri ingressi dell'incrocio. Il costo cresce con le auto, non con le coppie.
    private Cell reference(Cell cell)
    {
        var state = streetStates.get(cell);
        if (state == null || state.roadSection() == null) return cell;
        var section = state.roadSection();
        if (section.bend() != null)
            return new Cell(section.bend().row(), section.bend().column());
        return new Cell(section.row(), section.column());
    }

    boolean sameSection(Cell cell, Position point)
    {
        return reference(cell).equals(reference(new Cell(point.row(), point.column())));
    }

    private void index(Vehicle v)
    {
        Cell c = reference(v.lane.cell);
        int reach = tracks(v.lane.cell) > 1 ? 4 : 2;
        for (int r = Math.max(0, c.row - reach); r <= Math.min(rows - 1, c.row + reach); r++)
        {
            int range = reach - Math.abs(r - c.row);
            for (int col = Math.max(0, c.column - range); col <= Math.min(columns - 1, c.column + range); col++)
                nearby.get(r * columns + col).add(v);
        }
    }

    private List<Vehicle> neighbors(Cell cell)
    {
        Cell c = reference(cell);
        return outside(c) ? vehicles : nearby.get(c.row * columns + c.column);
    }

    private static double clearance(Kind a, Kind b)
    {
        return Math.max(17, a.halfLength + b.halfLength + 2);
    }

    private static double lateralGap(Lane a, Lane b)
    {
        return a.compact && b.compact ? 5.2 : 9;
    }

    private static boolean opposing(Lane a, Lane b)
    {
        if (a.cell.equals(b.cell)) return a.in == b.out.opposite() && a.out == b.in.opposite();
        return a.target.equals(b.cell) && b.target.equals(a.cell)
                || a.in == a.out && a.out == b.out.opposite() && b.in == b.out;
    }

    private boolean seedInLane(int id, StreetFlow.Stream stream, int index, double t, Kind kind, boolean queue, int track)
    {
        Cell cell = stream.path.get(index);
        if (junction(cell) || deliveries.contains(cell) || chase != null && chase.uses(cell)) return false;
        Direction dir = stream.trip.steps().get(index);
        if (ramp(cell, dir)) return false;
        Lane lane = lane(cell, stream.trip.steps().get(index - 1), dir, track, track);
        Point2D point = lane.point(t);
        for (Vehicle other : neighbors(cell))
        {
            if (lane.parallel(other.lane)) continue;
            if (other.starting && cell.equals(other.lane.cell)) return false;
            double gap = other.position.distance(point);
            if (opposing(lane, other.lane) && gap >= lateralGap(lane, other.lane)) continue;
            if (gap < clearance(kind, other.kind)) return false;
        }
        Vehicle v = new Vehicle(id, lane, kind);
        var steps = stream.trip.steps();
        v.remaining.addAll(steps.subList(index + 1, steps.size()));
        if (outside(stream.trip.to().building())) v.remaining.add(stream.trip.to().side());
        else v.destination = stream.trip.to();
        v.progress = t;
        v.enteredAt = signalTime;
        v.position = point;
        v.opacity = 1;
        v.speed = (queue ? crawl(cell, dir) : lane.speed * level(cell, dir).speed) * kind.speed;
        if (queue) v.brakes = 0.32;
        vehicles.add(v);
        return true;
    }

    // Solo al primo fotogramma la città può avere file già formate.
    private void seedQueues(boolean cycling)
    {
        boolean addBike = cycling && byId[MAX_CARS] == null && rest[MAX_CARS] <= 0;
        for (var stream : flow.queues)
        {
            for (var segment : stream.segments)
            {
                double rear = (stream.direction.ordinal() < 2 ? 0.5 : 2) + 3.5 * segment.track();
                boolean bikeHere = addBike && tracks(stream.path.get(segment.index())) == 1;
                double length = segment.length() * step;
                while (rear < length)
                {
                    Kind kind = bikeHere ? Kind.BIKE : fleetKind();
                    double center = rear + kind.halfLength;
                    if (center + kind.halfLength > length) break;
                    int offset = (int) (center / step);
                    int id = bikeHere ? MAX_CARS : nextQueueId;
                    if (seedInLane(id, stream, segment.index() + offset, center / step - offset, kind, true, segment.track()))
                    {
                        registerArrival(vehicles.get(vehicles.size() - 1));
                        if (bikeHere)
                        {
                            bikeHere = false;
                            addBike = false;
                        }
                    }
                    rear = center + Math.max(Kind.CAR.halfLength, kind.halfLength) + 2.5;
                }
            }
        }
    }

    private void registerArrival(Vehicle vehicle)
    {
        index(vehicle);
        if (vehicle.bike) byId[MAX_CARS] = vehicle;
        else
        {
            advanceFleet();
            nextQueueId++;
        }
    }

    // Dopo l'avvio ogni mezzo percorre l'intero tragitto. Anche dopo un incrocio
    // la fila è alimentata da chi lo attraversa, mai da un nuovo mezzo sul posto.
    private void feedQueues(boolean cycling)
    {
        for (var stream : flow.queues)
        {
            Trip trip = stream.trip;
            Entrance from = trip.from();
            Cell start = from.street();
            Direction out = trip.steps().get(0);
            boolean straight = from.side().opposite() == out && exits(start).size() == 1;
            int count = straight ? Math.min(tracks(start), tracks(stream.path.get(1))) : 1;
            for (int track = 0; track < count; track++)
            {
                boolean bike = cycling && byId[MAX_CARS] == null && rest[MAX_CARS] <= 0 && tracks(start) == 1;
                Kind kind = bike ? Kind.BIKE : fleetKind();
                if (straight)
                {
                    if (!laneOpen(start, out, track, kind)) continue;
                }
                else if (!availableForTruck(start)) continue;
                Vehicle v = depart(bike ? MAX_CARS : nextQueueId, kind, trip, track);
                registerArrival(v);
            }
        }
    }

    private boolean joinFlow(int id)
    {
        for (var stream : flow.moving.priority(vehicles))
        {
            if (stream.cars > stream.demand + 0.5) continue;
            var path = stream.path;
            if (initialTraffic)
            {
                int index = random.nextInt(1, path.size() - 1);
                int count = tracks(path.get(index));
                for (int i = 0; i < count; i++)
                {
                    int track = (stream.cars + i) % count;
                    if (!seedInLane(id, stream, index, random.nextDouble(0.25, 0.75), fleetKind(), false, track))
                        continue;
                    advanceFleet();
                    return true;
                }
            }
            Cell start = path.get(0);
            if (outside(stream.trip.from().building()))
            {
                int track = 0;
                while (track < tracks(start) && !laneOpen(start, stream.direction, track, fleetKind())) track++;
                if (track == tracks(start)) continue;
                depart(id, nextKind(), stream.trip, track);
                return true;
            }
            else if (!availableForTruck(start) || !availableForTruck(path.get(1))) continue;
            depart(id, nextKind(), stream.trip);
            return true;
        }
        return false;
    }

    // Al confine un veicolo in uscita sulla corsia opposta non impedisce un nuovo ingresso.
    private boolean laneOpen(Cell start, Direction direction, int track, Kind kind)
    {
        // Un ingresso laterale alla prima casella è un incrocio anche nell'angolo della mappa.
        if (exits(start).size() > 1) return availableForTruck(start);
        if (!serviceAccess(start) || curbs.contains(start)) return false;
        for (Vehicle other : neighbors(start))
        {
            Lane lane = other.lane;
            if (!reference(start).equals(reference(lane.cell)) || !lane.uses(track)) continue;
            if (lane.in == direction.opposite() && lane.out == direction.opposite()) continue;
            if (lane.in != direction || lane.out != direction || other.beyond < 0
                    || other.position.distance(lane.a) < clearance(kind, other.kind)) return false;
        }
        return true;
    }

    void updateBuilding(Cell cell, ConstructionType type)
    {
        updateBuilding(cell, type, null);
    }

    void updateBuilding(Cell cell, ConstructionType type, Product product)
    {
        updateBuilding(cell, type, product, 1);
    }

    void updateBuilding(Cell cell, ConstructionType type, Product product, int people)
    {
        trips.setPeople(cell, people);
        changed |= trips.updateBuilding(cell, type);
        trips.updateShop(cell, type == ConstructionType.COMMERCIAL ? product : null);
    }

    // Conta le strade collegate fra loro, senza sommare spezzoni isolati in zone diverse.
    private void rebuild()
    {
        connected.clear();
        gates.clear();
        districts.clear();
        roadCount = 0;
        junctions.clear();
        // Sul bordo anche un varco verso l'esterno è un ramo dell'incrocio.
        for (Cell street : roads)
        {
            int branches = exits(street).size();
            if (branches == 2)
                for (Direction side : DIRECTIONS) if (gateway(street, side)) branches++;
            if (branches >= 3) junctions.add(street);
        }
        var unseen = new HashSet<>(roads);
        for (Cell root : roads)
        {
            if (!unseen.remove(root)) continue;
            var streets = new ArrayList<Cell>();
            var entrances = new ArrayList<Entrance>();
            streets.add(root);
            for (int i = 0; i < streets.size(); i++)
            {
                Cell cell = streets.get(i);
                for (Direction side : DIRECTIONS)
                {
                    Cell next = cell.next(side);
                    if (connectedTo(cell, next) && unseen.remove(next)) streets.add(next);
                    else if (gateway(cell, side)) entrances.add(new Entrance(cell, side));
                }
            }
            if (streets.size() < MIN_ROADS) continue;
            if (streets.size() <= LOCAL_LIMIT)
            {
                var routes = trips.commutes(streets, entrances);
                if (routes.isEmpty()) continue;
                districts.add(new District(streets, routes));
            }
            else
            {
                connected.addAll(streets);
                gates.addAll(entrances);
            }
            roadCount += streets.size();
        }
    }

    Iterable<Cell> streets() { return roads; }

    // Le prenotazioni di un evento restano esclusive anche in mezzo al traffico.
    boolean serviceAccess(Cell cell)
    {
        return roads.contains(cell) && !deliveries.contains(cell) && (chase == null || !chase.uses(cell));
    }

    // Su un rettilineo pieno la sosta breve occupa il bordo accanto
    // all'edificio. La fila continua a scorrere sulla propria corsia.
    boolean canPullIn(Cell road, Direction fromBuilding)
    {
        if (!serviceAccess(road) || curbs.contains(road) || junction(road)) return false;
        Direction along = DIRECTIONS[(fromBuilding.ordinal() + 1) % 4];
        if (!connectedTo(road, road.next(along)) && !connectedTo(road, road.next(along.opposite()))) return false;
        return closed(road) || !availableForTruck(road);
    }

    boolean availableForTruck(Cell cell)
    {
        if (!serviceAccess(cell) || curbs.contains(cell)) return false;
        for (Vehicle other : vehicles)
            if (other.lane.cell.equals(cell) || other.lane.target.equals(cell)) return false;
        return true;
    }

    List<Direction> exits(Cell cell)
    {
        List<Direction> exits = new ArrayList<>(4);
        for (Direction direction : DIRECTIONS)
        {
            if (connectedTo(cell, cell.next(direction)))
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
    boolean gateway(Cell cell, Direction out)
    {
        return bend(cell) == null && outside(cell.next(out)) && connectedTo(cell, cell.next(out.opposite()));
    }

    // Le celle affiancate sono parti della stessa carreggiata, non incroci sullo spartitraffico.
    boolean connectedTo(Cell cell, Cell next)
    {
        if (!roads.contains(next)) return false;
        var a = streetStates.get(cell);
        var b = streetStates.get(next);
        if (a == null || b == null || a.roadKind() == null || b.roadKind() == null) return true;
        return Road.drivable(a.roadKind(), a.roadSection(),
                b.roadKind(), b.roadSection(), next.row - cell.row, next.column - cell.column);
    }

    // Ai due lati di un raccordo il veicolo passa per la stessa corsia della sezione più stretta.
    private double offset(Cell cell, Direction motion, Direction side, int track)
    {
        var state = streetStates.get(cell);
        if (state == null) return 5;
        var neighbor = streetStates.get(cell.next(side));
        if (compact(state) || compact(neighbor))
        {
            if (tracks(state) == 1 || neighbor != null && tracks(neighbor) == 1) return 5;
            return track == 0 ? 8.25 : 2.75;
        }
        if (state.roadSection() == null) return 5;
        var section = state.roadSection();
        if (!Road.faces(section, side.dy, side.dx)) return 5;
        if (neighbor != null && neighbor.roadSection() == null) return 5;
        if (neighbor != null && (neighbor.roadSection().width() < section.width()
                || neighbor.roadSection().width() == section.width() && neighbor.roadKind().capacity < state.roadKind().capacity))
        {
            section = neighbor.roadSection();
            state = neighbor;
        }
        int sign = motion.dx - motion.dy;
        int count = tracks(state);
        double fraction = 1 - (Math.min(track, count - 1) + 0.5) / count;
        double lane = CityTiles.mouth(0, section.width() - 1, state.roadKind()).lane(sign, fraction);
        return sign * (lane - section.index() * step - 15);
    }

    private boolean compact(Controller.CellState road)
    {
        return road != null && road.roadKind() == Road.Kind.FOUR_LANES;
    }

    // La corsia zero è quella di destra, anche sulle strade urbane a quattro corsie.
    private int tracks(Controller.CellState road)
    {
        if (compact(road)) return 2;
        if (road == null || road.roadSection() == null) return 1;
        return road.roadKind() == Road.Kind.EXPRESSWAY ? 2 : 3;
    }

    int tracks(Cell cell) { return tracks(streetStates.get(cell)); }

    private double cruise(Cell cell)
    {
        var state = streetStates.get(cell);
        if (state == null || state.roadKind() == null) return 32;
        return switch (state.roadKind())
        {
            case CLASSIC -> 32;
            case FOUR_LANES -> 36;
            case SIX_LANES -> 40;
            case EXPRESSWAY -> 48;
            case MOTORWAY -> 58;
        };
    }

    Lane lane(Cell cell, Direction in, Direction out)
    {
        return lane(cell, in, out, 0, 0);
    }

    private Road.Bend bend(Cell cell)
    {
        var state = streetStates.get(cell);
        return state == null || state.roadSection() == null ? null : state.roadSection().bend();
    }

    Lane lane(Cell cell, Direction in, Direction out, int from, int to)
    {
        int count = tracks(cell);
        Cell previous = cell.next(in.opposite()), next = cell.next(out);
        from = Math.min(from, (roads.contains(previous) ? Math.min(count, tracks(previous)) : count) - 1);
        to = Math.min(to, (roads.contains(next) ? Math.min(count, tracks(next)) : count) - 1);
        Road.Bend turn = bend(cell);
        if (turn != null)
        {
            // Anche i mezzi di servizio seguono l'arco fino alla fermata.
            Direction motion = connectedTo(cell, previous) ? in : out;
            boolean forward = motion.dx == -turn.dx() || motion.dy == turn.dy();
            int side = turn.dx() * turn.dy() * (forward ? 1 : -1);
            int track = from;
            double fraction = 1 - (track + 0.5) / count;
            var profile = CityTiles.mouth(0, turn.width() - 1, streetStates.get(cell).roadKind());
            return new Lane(cell, in, out, step, turn, track, profile.lane(side, fraction) + 0.5,
                    forward, cruise(cell));
        }
        return new Lane(cell, in, out, step, exits(cell).size() >= 3,
                offset(cell, in, in.opposite(), from), offset(cell, out, out, to), from, to, cruise(cell),
                compact(streetStates.get(cell)) || compact(streetStates.get(previous)) || compact(streetStates.get(next)));
    }

    // Controlla sia chi precede sia chi sopraggiunge da dietro. Le distanze
    // sono proiettate sul senso di marcia, quindi valgono anche in verticale.
    private boolean gapForChange(Vehicle v, int track, double front)
    {
        Direction d = v.lane.out;
        for (Vehicle other : neighbors(v.lane.target))
        {
            if (other == v || other.lane.out != d || !other.lane.uses(track)) continue;
            double gap = other.position.subtract(v.position).dotProduct(d.forward);
            double minimum = clearance(v.kind, other.kind) + 4;
            double back = minimum + Math.max(0, other.speed - v.speed) * 0.8;
            if (gap > -back && gap < Math.max(front, minimum)) return false;
        }
        return true;
    }

    private int chooseTrack(Vehicle v, Cell cell, Direction in, Direction out, double pace)
    {
        int count = tracks(cell);
        if (count == 1 || v.bike) return 0;
        if (in != out || bend(cell) != null || junction(cell)) return Math.min(v.lane.track, count - 1);
        int track = Math.min(v.lane.track, count - 1);
        Cell next = cell.next(out);
        if (v.lastBlock || level(cell, out) == Traffic.Level.BLOCKED || v.lane.firstTrack != v.lane.track) return track;
        boolean narrowing = tracks(next) < count || tracks(next.next(out)) < count;
        if (track > 0 && gapForChange(v, track - 1, narrowing ? 30 : 58)) return track - 1;
        if (narrowing || track + 1 >= count || !continuesStraight(v)) return track;
        double desired = cruise(cell) * v.kind.speed * pace * flowFactor(cell, out, level(cell, out));
        for (Vehicle other : neighbors(cell))
        {
            if (other == v || other.lane.out != out || !other.lane.uses(track)) continue;
            double ahead = other.position.subtract(v.position).dotProduct(out.forward);
            if (ahead <= 0 || ahead > 58 || other.speed + 1 >= desired) continue;
            if (gapForChange(v, track + 1, 45)) return track + 1;
        }
        return track;
    }

    // Al restringimento può finire una delle caselle della fascia, ma le
    // corsie fisiche confluiscono nel tratto più stretto. Usa la stessa sezione
    // e la stessa corsia, cambiando solo la cella di riferimento del raccordo.
    private Cell mergingSection(Cell cell, Direction in)
    {
        var state = streetStates.get(cell);
        if (state == null || state.roadSection() == null) return cell;
        var section = state.roadSection();
        if (section.bend() != null || !Road.faces(section, in.dy, in.dx)
                || connectedTo(cell, cell.next(in))) return cell;
        for (int i = 0; i < section.width(); i++)
        {
            Cell part = new Cell(section.row() + i * Math.abs(in.dx), section.column() + i * Math.abs(in.dy));
            var other = streetStates.get(part);
            if (other == null || !Road.sameStrip(section, other.roadSection())) continue;
            Cell next = part.next(in);
            var exit = streetStates.get(next);
            if (exit != null && (exit.roadSection() == null || exit.roadSection().width() < section.width())
                    && connectedTo(part, next)) return part;
        }
        return cell;
    }

    private boolean ramp(Cell cell, Direction d)
    {
        int n = tracks(cell);
        if (n == 1 || bend(cell) != null) return false;
        Cell before = cell.next(d.opposite()), after = mergingSection(cell, d).next(d);
        return roads.contains(before) && tracks(before) < n || roads.contains(after) && tracks(after) < n;
    }

    // Al restringimento non iniziare due spostamenti convergenti affiancati.
    // Si alternano in ordine di arrivo per non lasciare una fila ferma indefinitamente.
    private boolean waitForRamp(Vehicle v)
    {
        Lane lane = v.lane;
        if (v.lastBlock || (lane.in != lane.out && lane.bend == null) || !ramp(lane.target, lane.out)) return false;
        double remaining = v.position.distance(lane.d);
        for (Vehicle other : neighbors(lane.target))
        {
            Lane peer = other.lane;
            if (other == v || other.atCurb() || peer.out != lane.out) continue;
            if (reference(peer.cell).equals(reference(lane.target))) return true;
            if (!reference(peer.target).equals(reference(lane.target))) continue;
            // Gli archi concentrici contengono numeri diversi di celle:
            // all'uscita conta la distanza fisica, non l'istante di ingresso.
            if (lane.bend == null && other.enteredAt != v.enteredAt)
            {
                if (other.enteredAt < v.enteredAt) return true;
                continue;
            }
            double gap = other.position.distance(peer.d);
            if (gap < remaining || gap == remaining && other.id < v.id) return true;
        }
        return false;
    }

    private boolean valid(Vehicle vehicle)
    {
        Lane lane = vehicle.lane;
        Direction from = lane.in.opposite();
        if (vehicle.destination != null || vehicle == shuttle)
        {
            if (vehicle != shuttle && !trips.exists(vehicle.destination)) return false;
            if (vehicle.kind == Kind.FREIGHT && !trips.isPort(vehicle.destination)) return false;
            Cell next = lane.target;
            for (Direction turn : vehicle.remaining)
            {
                if (!connectedTo(next, next.next(turn))) return false;
                next = next.next(turn);
            }
        }
        return roads.contains(lane.cell)
                && (vehicle.beyond >= 0 || vehicle.starting || connectedTo(lane.cell, lane.cell.next(from)) || gateway(lane.cell, from))
                && (vehicle.lastBlock || connectedTo(lane.cell, lane.target) || gateway(lane.cell, lane.out));
    }

    // Conserva l'auto e la manovra già iniziata. Cambia solo i passi dopo
    // la casella corrente, senza inversioni in corsia o salti di posizione.
    private boolean keepTrip(Vehicle v)
    {
        // Se il giocatore prolunga la strada mentre l'auto sta frenando, può proseguire.
        if (v.lastBlock && !v.arrived && v.destination == null && v != shuttle
                && connectedTo(v.lane.cell, v.lane.target)) v.lastBlock = false;
        if (valid(v)) return true;
        if (blastCenter != null) return distanceFromBlast(v) <= blastRadius;
        Lane lane = v.lane;
        if (!roads.contains(lane.cell) || v.beyond <= -v.kind.halfLength || v == shuttle) return false;
        boolean freight = v.kind == Kind.FREIGHT;
        if (freight && !trips.isPort(v.destination)) return false;
        // Se l'edificio si spegne a manovra iniziata, arriva comunque al marciapiede.
        if (v.lastBlock && v.destination != null) return true;
        if (!v.lastBlock && connectedTo(lane.cell, lane.target))
        {
            var original = new HashSet<Cell>();
            Cell next = lane.target;
            for (Direction side : v.remaining)
            {
                next = next.next(side);
                original.add(next);
            }
            var route = trips.route(this, lane.target, lane.out, Set.of(lane.cell), v.destination, original);
            if (route != null && (!freight || route.exit().equals(v.destination)))
            {
                v.remaining.clear();
                var streets = route.streets();
                for (int i = 1; i < streets.size(); i++)
                    v.remaining.add(StreetTrips.direction(streets.get(i - 1), streets.get(i)));
                v.destination = route.exit();
                if (outside(v.destination.building()))
                {
                    v.remaining.add(v.destination.side());
                    v.destination = null;
                }
                return true;
            }
        }
        // Il porto riproverà la spedizione. Le auto senza alternative
        // percorrono ancora la parte rimasta integra del vecchio tragitto.
        if (freight) return false;
        v.destination = null;
        if (v.lastBlock || !connectedTo(lane.cell, lane.target))
        {
            v.lastBlock = true;
            v.remaining.clear();
            if (v.progress >= 0.5) v.arrived = true;
        }
        return true;
    }

    private Lane curb(Cell cell, Direction heading, int track, boolean departure)
    {
        Lane through = lane(cell, heading, heading, track, track);
        double shift = tracks(cell) == 1 ? 3 : 1;
        if (!departure && connectedTo(cell, through.target))
            shift = tracks(cell) == 1 ? 6 : 2;
        if (track > 0 || through.bend != null || ramp(cell, heading)) shift = 0;
        return new Lane(through, departure, shift);
    }

    // Un percorso può terminare prima dell'asfalto, per esempio davanti a una
    // coda o su un anello. Prosegue diritto, poi prova le due svolte senza inversioni.
    private Direction continuation(Cell cell, Direction in)
    {
        if (gateway(cell, in) || connectedTo(cell, cell.next(in))) return in;
        Direction right = DIRECTIONS[(in.ordinal() + 1) % 4];
        if (connectedTo(cell, cell.next(right))) return right;
        Direction left = right.opposite();
        if (connectedTo(cell, cell.next(left))) return left;
        return null;
    }

    // Sui tratti di passaggio si accosta solo davanti a un accesso sul lato
    // della propria corsia. Mai al centro di un incrocio o in sorpasso.
    private Direction finishOrContinue(Vehicle v, Cell cell, Direction in)
    {
        Direction next = continuation(cell, in);
        if (next == null) return null;
        // Se il tragitto si esaurisce all'uscita della curva, completa il rettilineo
        // fino alla prossima svolta, all'incrocio o al capolinea. La prima casa
        // sul lato destro non diventa automaticamente la meta di tutto il flusso.
        if (next == in && (v.lane.bend != null || v.lane.in != v.lane.out))
        {
            v.destination = null;
            Cell ahead = cell.next(in);
            while (!junction(ahead) && bend(ahead) == null && connectedTo(ahead, ahead.next(in)))
            {
                v.remaining.addLast(in);
                ahead = ahead.next(in);
            }
            return in;
        }
        if (next == in && !junction(cell) && bend(cell) == null && !ramp(cell, in) && v.lane.track == 0)
        {
            Direction right = DIRECTIONS[(in.ordinal() + 1) % 4];
            Entrance curb = new Entrance(cell, right);
            if (trips.serves(curb))
            {
                v.destination = curb;
                return null;
            }
        }
        v.destination = null;
        return next;
    }

    // Il termine dell'itinerario non implica che l'auto sia arrivata.
    private void enterBlock(Vehicle vehicle, double pace)
    {
        Cell cell = vehicle.lane.target;
        Direction in = vehicle.lane.out;
        Direction out = vehicle.remaining.pollFirst();
        vehicle.starting = false;
        if (out != null && !connectedTo(cell, cell.next(out)) && !gateway(cell, out))
        {
            vehicle.remaining.clear();
            vehicle.destination = null;
            out = null;
        }
        if (out == null && vehicle != shuttle && vehicle.kind != Kind.FREIGHT && !vehicle.bike)
        {
            cell = mergingSection(cell, in);
            out = finishOrContinue(vehicle, cell, in);
        }
        vehicle.lastBlock = out == null;
        if (vehicle.lastBlock) out = in;
        int track = chooseTrack(vehicle, cell, in, out, pace);
        if (vehicle.lastBlock && vehicle.destination != null)
            vehicle.lane = curb(cell, in, track, false);
        else vehicle.lane = lane(cell, in, out, vehicle.lane.track, track);
        vehicle.enteredAt = signalTime;
        vehicle.progress = 0;
    }

    // Alterna i mezzi anche nelle città piccole, senza aumentare il numero di veicoli.
    private Kind nextKind()
    {
        Kind kind = fleetKind();
        advanceFleet();
        return kind;
    }

    private void advanceFleet()
    {
        departures = (departures + 1) % FLEET.length;
    }

    // Un tentativo di ingresso fallito non fa saltare il turno di un mezzo.
    private Kind fleetKind()
    {
        Kind kind = FLEET[departures];
        if (kind == Kind.POLICE || kind == Kind.BUS)
        {
            for (Vehicle v : vehicles) if (v != shuttle && v.kind == kind) return Kind.CAR;
        }
        return kind;
    }

    // Un solo mezzo per quartiere piccolo. Parte dalla fermata a bordo strada.
    private boolean spawnLocal(int id)
    {
        int first = random.nextInt(districts.size());
        for (int i = 0; i < districts.size(); i++)
        {
            District district = districts.get((first + i) % districts.size());
            if (vehicles.stream().anyMatch(v -> district.streets.contains(v.lane.cell))) continue;
            Trip trip = trips.commute(district.routes, random);
            Entrance from = trip.from();
            if (closed(from.street()) || !availableForTruck(from.street())) continue;
            Kind kind = Kind.CAR;
            if (id == MAX_CARS) kind = Kind.BIKE;
            else if (random.nextInt(5) == 0) kind = Kind.SPORT;
            depart(id, kind, trip);
            return true;
        }
        return false;
    }

    // Un camion rappresenta la spedizione. Il modello verifica i collegamenti di tutte le merci.
    Vehicle dispatchFreight(Cell port, Set<Product> requested)
    {
        if (blastCenter != null) return null;
        for (Vehicle v : vehicles)
            if (v.kind == Kind.FREIGHT && !v.arrived && port.equals(v.destination.building())) return null;
        var shipment = trips.freight(port, requested, this::availableForTruck);
        // Se l'accesso è in coda il camion aspetta prima di immettersi.
        if (shipment == null) shipment = trips.freight(port, requested, this::serviceAccess);
        if (shipment == null) return null;
        Vehicle truck = depart(nextQueueId++, Kind.FREIGHT, shipment.trip());
        truck.cargo = shipment.product();
        return truck;
    }

    boolean driving(Vehicle truck) { return vehicles.contains(truck); }

    void cancelFreight(Vehicle truck)
    {
        if (truck != null && !truck.arrived) vehicles.remove(truck);
    }

    // La navetta usa un posto distinto dagli autobus di linea. Si ferma
    // davanti al casinò per la discesa, anche se la nave è già ripartita.
    Vehicle startShuttle(Trip trip)
    {
        shuttle = depart(nextQueueId++, Kind.BUS, trip);
        shuttle.destination = null;
        return shuttle;
    }

    boolean drivingShuttle(Vehicle v) { return v == shuttle && vehicles.contains(v); }

    void endShuttle()
    {
        vehicles.remove(shuttle);
        shuttle = null;
    }

    private Vehicle depart(int id, Kind kind, Trip trip)
    {
        return depart(id, kind, trip, 0);
    }

    private Vehicle depart(int id, Kind kind, Trip trip, int track)
    {
        Entrance from = trip.from();
        var path = new ArrayDeque<>(trip.steps());
        Direction out = path.removeFirst();
        Lane lane = outside(from.building()) ? lane(from.street(), from.side().opposite(), out, track, track)
                : curb(from.street(), out, track, true);
        Vehicle v = new Vehicle(id, lane, kind);
        v.remaining = path;
        v.enteredAt = signalTime;
        v.opacity = 1;
        v.beyond = -v.kind.halfLength - 2;
        if (outside(trip.to().building())) path.addLast(trip.to().side());
        else v.destination = trip.to();
        if (outside(from.building()))
        {
            if (closed(from.street())) v.speed = 8;
            else v.beyond -= 12;
        }
        else
        {
            v.starting = true;
            v.speed = 0;
        }
        v.position = v.starting ? lane.a : lane.a.add(lane.in.forward.multiply(v.beyond));
        vehicles.add(v);
        return v;
    }

    // Mantiene le auto lontane fra loro alla partenza. Nessun veicolo sulle strade isolate.
    private void spawn(int id)
    {
        if (!districts.isEmpty() && (connected.isEmpty() || random.nextInt(roadCount) >= connected.size())
                && spawnLocal(id)) return;
        if (connected.isEmpty()) return;
        boolean bike = id == MAX_CARS;
        boolean localTrip = !gates.isEmpty() && trips.hasBuildings() && random.nextInt(3) == 0;
        for (int attempt = 0; attempt < 16; attempt++)
        {
            Entrance gate = null;
            if (!bike && !gates.isEmpty() && (!trips.hasBuildings() || attempt < 10 && (!localTrip || attempt >= 6)))
            {
                gate = gates.get(random.nextInt(gates.size()));
            }
            Cell cell = gate == null ? connected.get(random.nextInt(connected.size())) : gate.street();
            boolean seed = initialTraffic && gates.isEmpty() && !trips.hasBuildings();
            if (gate == null && bend(cell) != null) continue;
            if (gate == null && !bike && !seed && !trips.hasAddress(cell)) continue;
            if (gate == null && attempt < 10 && !trips.hasAddress(cell)
                    && (localTrip || exits(cell).size() != 1)) continue;
            if (bike && tracks(cell) > 1) continue;
            if (closed(cell) || !serviceAccess(cell) || curbs.contains(cell)) continue;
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
                // Nei quartieri abitati usa gli ingressi reali anche per i viaggi di fondo.
                if (trips.hasAddress(cell) || gate != null)
                {
                    Cell end = cell;
                    for (Direction side : path) end = end.next(side);
                    Entrance from = gate == null ? trips.entrance(cell, path.getFirst().opposite()) : gate;
                    Entrance to = outside(end) ? new Entrance(end.next(path.getLast().opposite()), path.getLast())
                            : trips.entrance(end, path.getLast());
                    if (from != null && to != null && !from.street().equals(to.street()))
                    {
                        if (outside(end)) path.removeLast();
                        depart(id, bike ? Kind.BIKE : nextKind(), new Trip(from, to, List.copyOf(path)));
                        return;
                    }
                }
                // Senza una meta servita, si può entrare dal confine. Le bici
                // partono anche dal marciapiede destro di un tratto libero.
                if (gate == null && !bike && !seed) continue;
                Direction out = path.removeFirst();
                Direction in = gate == null ? out : gate.side().opposite();
                if (bike)
                {
                    in = DIRECTIONS[(out.ordinal() + 3) % 4];
                    if (junction(cell) || roads.contains(cell.next(in.opposite()))) continue;
                }
                Vehicle v = new Vehicle(id, lane(cell, in, out), bike ? Kind.BIKE : nextKind());
                v.remaining = path;
                v.opacity = 1;
                if (gate != null)
                {
                    v.beyond = -14 - v.kind.halfLength;
                    v.position = v.lane.a.add(v.lane.in.forward.multiply(v.beyond));
                }
                else if (bike)
                {
                    v.starting = true;
                    v.speed = 0;
                }
                else
                {
                    v.progress = 0.5;
                    v.position = v.lane.point(v.progress);
                }
                vehicles.add(v);
                return;
            }
        }
    }

    private boolean continuesStraight(Vehicle v)
    {
        return v.remaining.isEmpty() || v.remaining.peekFirst() == v.lane.out;
    }

    // Una svolta a destra non incrocia chi procede nella corsia opposta.
    private boolean keepsRight(Vehicle v)
    {
        if (continuesStraight(v)) return true;
        Direction next = v.remaining.peekFirst();
        return next == DIRECTIONS[(v.lane.out.ordinal() + 1) % 4];
    }

    // Il paraurti si ferma prima del bordo dell'incrocio. Al giallo passa
    // solo chi non ha più spazio per frenare con la decelerazione normale.
    private boolean stopsForLight(Vehicle v, TrafficLights lights)
    {
        Lamp lamp = lights.lamp(v.lane.out.approach(), signalTime);
        if (lamp == Lamp.OFF || lamp == Lamp.GREEN) return false;
        double gap = v.position.distance(v.lane.d) - v.kind.halfLength;
        if (gap < 0) return false;
        return lamp == Lamp.RED || gap >= v.speed * v.speed / (2 * 42);
    }

    // L'alternanza automatica dei vecchi incroci saturi rimane solo
    // dove non c'è una coppia attiva. Gli ingressi spenti usano le precedenze.
    private boolean waitAtJunction(Vehicle v)
    {
        Lane lane = v.lane;
        Cell crossing = lane.target;
        if (v.lastBlock || !junction(crossing)) return false;
        TrafficLights lights = signals.get(crossing);
        boolean controlled = lights != null && lights.activeCount() > 0;
        if (controlled)
        {
            if (stopsForLight(v, lights)) return true;
            // Una svolta già iniziata ha precedenza sul verde successivo.
            // Le due direzioni opposte possono passare insieme se non si tagliano la strada.
            if (!pastStopLine(v))
            {
                for (Vehicle other : neighbors(crossing))
                {
                    if (other == v || other.atCurb()) continue;
                    Lane peer = other.lane;
                    if (peer.cell.equals(crossing))
                    {
                        if (peer.in == lane.out.opposite() && peer.in == peer.out && keepsRight(v)) continue;
                        return true;
                    }
                    if (peer.target.equals(crossing) && pastStopLine(other)
                            && !(peer.out == lane.out.opposite() && keepsRight(v) && keepsRight(other)))
                        return true;
                }
            }
        }
        if (!closed(crossing) && flow.queues.isEmpty()) return false;
        if (v.position.distance(lane.d) < 7 && v.speed > 0) return false;
        if (!controlled && closed(crossing) && !junction(lane.cell))
        {
            double phase = (signalTime + 1.7 * crossing.row + 2.3 * crossing.column) % 9;
            if ((phase < 4.5) != (lane.out.dx != 0)) return true;
        }
        if (!continuesStraight(v)) return false;

        // Prima di impegnare l'incrocio serve posto oltre la sua uscita.
        // Se ci sono più incroci consecutivi, controlla il posto dopo l'ultimo.
        // Altrimenti la prima colonna può chiudere per sempre quella trasversale.
        Cell exit = crossing;
        do
        {
            for (Vehicle other : neighbors(exit))
                if (other != v && !other.atCurb() && other.lane.in == lane.out && other.lane.cell.equals(exit)) return true;
            Cell next = exit.next(lane.out);
            if (!connectedTo(exit, next)) return false;
            exit = next;
        }
        while (junction(exit));
        for (Vehicle other : neighbors(exit))
        {
            if (other == v || other.atCurb() || other.lane.in != lane.out || !other.lane.cell.equals(exit)) continue;
            if (other.position.distance(other.lane.a) < clearance(v.kind, other.kind) + 1) return true;
        }
        return false;
    }

    // Le corsie opposte possono incrociarsi. In caso di conflitto si aspetta prima di avanzare.
    private boolean blocked(Vehicle vehicle, Point2D next)
    {
        // Chi ha già superato l'uscita deve poter liberare la corsia per chi segue.
        if (vehicle.progress == 1) return false;
        Lane lane = vehicle.lane;
        double remaining = next.distance(lane.d);
        Cell target = lane.target;
        if (!vehicle.lastBlock && remaining < 15 && (deliveries.contains(target)
                || chase != null && chase.uses(target))) return true;
        if (remaining < 22 && waitForRamp(vehicle)) return true;
        if (!vehicle.lastBlock && remaining < vehicle.kind.halfLength + 0.5)
        {
            TrafficLights lights = signals.get(target);
            if (lights != null && stopsForLight(vehicle, lights)) return true;
        }
        if (remaining < 15 && !pastStopLine(vehicle) && waitAtJunction(vehicle)) return true;
        boolean giveWay = false;
        boolean straight = continuesStraight(vehicle);
        boolean curve = !straight && !junction(target);
        for (Vehicle other : neighbors(vehicle.lane.cell))
        {
            // La coda di un mezzo già uscito dalla mappa non occupa più l'incrocio.
            if (other == vehicle || other.beyond >= other.kind.halfLength) continue;
            Lane peer = other.lane;
            if (lane.parallel(peer)) continue;
            // Le due carreggiate possono avere indici di cella diversi. Per i
            // rettilinei opposti conta la distanza trasversale, non la lunghezza dei mezzi.
            if (lane.bend == null && peer.bend == null && lane.in == lane.out && peer.in == peer.out
                    && lane.out == peer.out.opposite())
            {
                double lateral = lane.out.dx == 0 ? next.getX() - other.position.getX()
                        : next.getY() - other.position.getY();
                // Una svolta a sinistra futura può ancora intersecare il senso opposto.
                if (Math.abs(lateral) >= lateralGap(lane, peer)
                        && (vehicle.starting || other.starting || keepsRight(vehicle) && keepsRight(other))) continue;
            }
            // Le curve senza incroci hanno due sensi separati anche in una successione di svolte.
            if ((!vehicle.starting || lane.in == lane.out) && (!other.starting || peer.in == peer.out)
                    && !vehicle.lastBlock && !other.lastBlock && (lane.in != lane.out || peer.in != peer.out)
                    && !junction(lane.cell) && !junction(peer.cell) && opposing(lane, peer)
                    && next.distance(other.position) >= lateralGap(lane, peer)) continue;
            // Una bici che si immette a destra interessa una sola corsia.
            if (turnsIntoOppositeLane(vehicle, other) || turnsIntoOppositeLane(other, vehicle)) continue;
            // Il mezzo parte dal bordo quando ha spazio. Chi ha già superato
            // la linea di arresto sgombera prima la casella, anche in senso opposto.
            if (vehicle.atCurb())
            {
                if (other.beyond >= 0 && next.distance(other.position) < clearance(vehicle.kind, other.kind)
                        && lane.out == peer.out) return true;
                if (lane.cell.equals(peer.cell) && (!other.atCurb() || other.id < vehicle.id))
                    return true;
                if (!other.lastBlock && lane.cell.equals(peer.target) && pastStopLine(other)) return true;
            }
            if (other.starting)
            {
                if (other.atCurb() && lane.cell.equals(peer.cell)) continue;
                if (vehicle.starting && other.beyond < 0 && vehicle.id < other.id) continue;
                if (!vehicle.lastBlock && target.equals(peer.cell) && remaining < 15
                        && (other.beyond >= 0 || !pastStopLine(vehicle))) return true;
                if (other.beyond < 0) continue;
            }
            // Ci si ferma prima dell'incrocio se un altro mezzo lo sta attraversando.
            // Una vettura in uscita sulla corsia opposta lascia libero il passaggio.
            if (!vehicle.lastBlock && remaining < 15)
            {
                if (target.equals(peer.cell))
                {
                    if (lane.out == peer.out.opposite())
                    {
                        // Una svolta attende il passaggio di chi viene incontro. I due
                        // mezzi possono avvicinarsi alla linea senza occupare l'incrocio.
                        if (remaining < 4 && (!keepsRight(vehicle) || peer.in != peer.out)
                                && other.position.distance(peer.d) > 5
                                && !(junction(lane.cell) && peer.target.equals(lane.cell)
                                && !pastStopLine(other))) return true;
                    }
                    else if (!straight || lane.out != peer.in || peer.in != peer.out) return true;
                }
                if (!other.lastBlock && target.equals(peer.target) && !(curve && !other.remaining.isEmpty())
                        && arrivesFirst(vehicle, other) && canClaim(other)
                        && !(lane.out == peer.out.opposite() && keepsRight(vehicle) && keepsRight(other)))
                    giveWay = true;
            }
            Point2D there = other.position;
            double distance = next.distance(there);
            double clearance = clearance(vehicle.kind, other.kind);
            if (distance >= clearance || distance >= vehicle.position.distance(there)) continue;
            // Un autobus è lungo ma stretto. Una vettura in uscita dal garage sulla
            // strada a fianco non deve bloccarlo con il solo ingombro longitudinale.
            if (lane.in == lane.out)
            {
                double lateral = lane.out.dx == 0 ? next.getX() - there.getX() : next.getY() - there.getY();
                if (Math.abs(lateral) > other.kind.halfLength + 8) continue;
                // Chi attende dietro la linea di arresto non deve bloccare il mezzo
                // che sta già attraversando, nemmeno se è un autobus.
                if (peer.target.equals(lane.cell) && peer.out.forward.dotProduct(lane.out.forward) == 0
                        && Math.abs(lateral) > 0.7 * other.kind.halfLength + 5) continue;
                // Anche chi ha già liberato l'incrocio può essere fermo in coda.
                // Sul fianco conta la larghezza del mezzo che attraversa, non la lunghezza.
                if (peer.in == peer.out && peer.in.forward.dotProduct(lane.out.forward) == 0
                        && Math.abs(lateral) >= other.kind.halfLength + 6
                        && (peer.cell.equals(lane.cell.next(peer.in)) || peer.cell.equals(target.next(peer.in)))) continue;
            }
            // Anche all'ingresso e all'uscita di una curva le due corsie restano distinte.
            boolean opposite = lane.cell.equals(peer.cell)
                    ? lane.in == peer.out.opposite() || lane.out == peer.in.opposite()
                    : lane.out == peer.out.opposite() && lane.target.equals(peer.cell);
            if (!opposite || distance < lateralGap(lane, peer)) return true;
        }
        return giveWay;
    }

    private boolean turnsIntoOppositeLane(Vehicle entering, Vehicle passing)
    {
        if (!entering.starting || passing.lane.in != passing.lane.out) return false;
        Lane lane = entering.lane;
        if (lane.out != DIRECTIONS[(lane.in.ordinal() + 1) % 4] || lane.out != passing.lane.out.opposite()) return false;
        return lane.cell.equals(passing.lane.cell) || lane.target.equals(passing.lane.cell)
                || lane.cell.equals(passing.lane.target) && continuesStraight(passing);
    }

    private boolean pastStopLine(Vehicle v)
    {
        return !v.lastBlock && v.position.distance(v.lane.d) < 13;
    }

    // Non si prenota il passaggio se un altro flusso sta già attraversando.
    // In particolare un'auto ferma di traverso non deve bloccare il senso opposto
    // del flusso che ha già impegnato la stessa intersezione.
    private boolean canClaim(Vehicle v)
    {
        if (v.atCurb() || waitAtJunction(v)) return false;
        Cell crossing = v.lane.target;
        if (!junction(crossing)) return true;
        for (Vehicle other : neighbors(crossing))
        {
            if (other == v || other.atCurb() || !other.lane.cell.equals(crossing)) continue;
            if (other.lane.out == v.lane.out.opposite() && keepsRight(v) && other.lane.in == other.lane.out)
                continue;
            return false;
        }
        return true;
    }

    private boolean arrivesFirst(Vehicle v, Vehicle other)
    {
        // Lo stesso ordine per tutti i rami evita che A aspetti B, B aspetti C
        // e C aspetti A. Chi è già oltre la linea deve liberare il passaggio.
        double remaining = v.position.distance(v.lane.d);
        double theirs = other.position.distance(other.lane.d);
        if (pastStopLine(v) != pastStopLine(other)) return pastStopLine(other);
        if (junction(v.lane.cell) != junction(other.lane.cell)) return junction(other.lane.cell);
        if (!pastStopLine(v))
        {
            if (remaining < 17 && theirs >= 17) return false;
            if (theirs < 17 && remaining >= 17) return true;
            if (v.enteredAt != other.enteredAt)
                return other.enteredAt < v.enteredAt;
            if (keepsRight(v) != keepsRight(other)) return keepsRight(other);
        }
        return theirs < remaining || theirs == remaining && other.id < v.id;
    }

    // Adegua la velocità al veicolo davanti prima di raggiungere la distanza minima.
    private double follow(Vehicle v, double speed)
    {
        Direction heading = v.lane.out;
        for (Vehicle other : neighbors(v.lane.cell))
        {
            if (other == v || other.atCurb() || other.lane.in != heading || v.lane.parallel(other.lane)) continue;
            if (!v.lane.cell.equals(other.lane.cell) && !v.lane.target.equals(other.lane.cell)) continue;
            double dx = other.position.getX() - v.position.getX();
            double dy = other.position.getY() - v.position.getY();
            double ahead = dx * heading.dx + dy * heading.dy;
            if (ahead <= 0 || Math.abs(dy * heading.dx - dx * heading.dy) > 6) continue;
            double clearance = level(v.lane.cell, v.lane.out) == Traffic.Level.BLOCKED ? 2 : 4;
            double gap = ahead - v.kind.halfLength - other.kind.halfLength - clearance;
            speed = Math.min(speed, Math.max(0, gap * 1.6 + other.speed * 0.6));
        }
        return speed;
    }

    // Pixel al secondo. Anche in forte sovraccarico la fila avanza a passo d'uomo.
    private double crawl(Cell cell, Direction out)
    {
        return 1.6 + 0.9 / Math.max(1.5, load(cell, out));
    }

    // A fondo fila si recupera lo spazio libero senza saltare la coda.
    // Negli ultimi metri la velocità torna gradualmente a quella della colonna.
    private double queueSpeed(Vehicle v)
    {
        Lane lane = v.lane;
        double minimum = crawl(lane.cell, lane.out);
        if (lane.in != lane.out || level(lane.target, lane.out) != Traffic.Level.BLOCKED || junction(lane.target)) return minimum;
        double room = step;
        for (Vehicle other : neighbors(lane.cell))
        {
            if (other == v || other.atCurb() || other.lane.in != lane.out || lane.parallel(other.lane)) continue;
            double dx = other.position.getX() - v.position.getX();
            double dy = other.position.getY() - v.position.getY();
            double ahead = dx * lane.out.dx + dy * lane.out.dy;
            if (ahead <= 0 || Math.abs(dy * lane.out.dx - dx * lane.out.dy) > 6) continue;
            room = Math.min(room, ahead - clearance(v.kind, other.kind) - 1);
        }
        return minimum + Math.max(0, room) * 0.30;
    }

    private double flowFactor(Cell cell, Direction out, Traffic.Level traffic)
    {
        if (traffic != Traffic.Level.JAM) return traffic.speed;
        var state = streetStates.get(cell);
        return 0.48 - 0.58 * ((double) state.trafficToward(out.dy, out.dx) / state.roadKind().capacity - 1);
    }

    private void move(Vehicle v, double dt, double pace)
    {
        Lane lane = v.lane;
        // Frena già prima della svolta. Dopo una precedenza riparte gradualmente.
        double targetSpeed = lane.speed;
        Direction nextOut = v.remaining.peekFirst();
        if (nextOut == null && !v.lastBlock && v.destination == null)
            nextOut = continuation(lane.target, lane.out);
        if (nextOut == null) nextOut = lane.out;
        if (!v.lastBlock && lane.in == lane.out && lane.bend == null
                && (nextOut != lane.out || bend(lane.target) != null))
        {
            double distance = v.position.distance(lane.d);
            if (2 * 36 * distance < targetSpeed * targetSpeed)
            {
                Lane turn = lane(lane.target, lane.out, nextOut, lane.track, lane.track);
                targetSpeed = Math.min(targetSpeed, Math.sqrt(turn.speed * turn.speed + 2 * 36 * distance));
            }
        }
        boolean parking = v.lastBlock && v.destination != null;
        if (parking) targetSpeed *= 1 - 0.55 * v.progress;
        else if (v.lastBlock) targetSpeed *= Math.max(0.25, 1 - 1.65 * v.progress);
        var traffic = level(lane.cell, lane.out);
        if (v.beyond < 0 && traffic == Traffic.Level.BLOCKED)
            targetSpeed = crawl(lane.cell, lane.out) - v.beyond * 0.75;
        if (v.beyond == 0 && v.progress < 1)
        {
            // La colonna procede lentamente. Chi ha già iniziato la svolta libera l'incrocio.
            boolean clearTurn = junction(lane.cell) || (lane.in != lane.out && (v.starting || parking));
            if (clearTurn) targetSpeed *= Math.max(0.73, traffic.speed);
            else if (traffic == Traffic.Level.BLOCKED) targetSpeed = queueSpeed(v);
            else targetSpeed *= flowFactor(lane.cell, lane.out, traffic);
            if (waitForRamp(v))
                targetSpeed = Math.min(targetSpeed, Math.max(0, v.position.distance(lane.d) - 22) * 2);
            if (waitAtJunction(v))
            {
                TrafficLights lights = signals.get(lane.target);
                double stop = lights != null && lights.activeCount() > 0 ? 15 : v.kind.halfLength + 0.5;
                targetSpeed = Math.min(targetSpeed, Math.max(0, v.position.distance(lane.d) - stop) * 2);
            }
            // Con il via libera e spazio a valle, la testa della fila deve
            // riuscire a superare la linea di arresto nella fase verde.
            else if (!v.lastBlock && traffic == Traffic.Level.BLOCKED && junction(lane.target)
                    && v.position.distance(lane.d) < 15)
                targetSpeed = Math.max(targetSpeed, 8);
            else if (!v.lastBlock && level(lane.target, nextOut) == Traffic.Level.BLOCKED && !junction(lane.target))
                targetSpeed = Math.min(targetSpeed, crawl(lane.target, nextOut) + v.position.distance(lane.d) * 0.75);
        }
        double side = 0;
        if (brigade != null && brigade.isVisible() && v.beyond == 0)
            side = brigade.clearance(lane.cell);
        double shift = Math.max(-1.7 * dt, Math.min(3.8 * dt, side - v.pullOver));
        v.pullOver += shift;
        if (dt > 0)
        {
            double turn = shift / dt * 3;
            v.steering += (turn - v.steering) * Math.min(1, dt * 10);
        }
        targetSpeed *= 1 - v.pullOver;
        targetSpeed *= pace * v.kind.speed;
        if (targetSpeed > 0 && lane.bend == null && lane.in == lane.out && v.beyond == 0 && v.progress < 1) targetSpeed = follow(v, targetSpeed);
        if (targetSpeed < v.speed - 1 || targetSpeed < 1.5) v.brakes = 0.32;
        else v.brakes = Math.max(0, v.brakes - dt);
        v.speed += Math.max(-42 * dt, Math.min(24 * dt, targetSpeed - v.speed));
        if (v.speed < 0.01 && targetSpeed < 0.01)
        {
            v.speed = 0;
            v.waiting += dt;
            return;
        }
        double distance = v.speed * dt;
        while (distance > 0.000001 && !v.arrived)
            distance = travel(v, distance, dt, pace);
    }

    // Conserva i pixel residui al confine tra due tratti. Anche sul secondo
    // tratto verifica le precedenze e lo spazio libero prima di avanzare.
    private double travel(Vehicle v, double distance, double dt, double pace)
    {
        Lane lane = v.lane;
        boolean parking = v.lastBlock && v.destination != null;
        double remaining = 0;
        double t = v.progress;
        double beyond = v.beyond;
        Point2D next;
        if (beyond < 0)
        {
            remaining = Math.max(0, beyond + distance);
            beyond = Math.min(0, beyond + distance);
            next = v.starting ? lane.a : lane.a.add(lane.in.forward.multiply(beyond));
        }
        else if (t == 1)
        {
            beyond += distance;
            next = lane.d.add(lane.out.forward.multiply(beyond));
        }
        else
        {
            double limit = v.lastBlock && !parking ? 0.5 : 1;
            double estimate = Math.min(limit, t + distance / lane.tangent(t).magnitude());
            double scale = lane.tangent((t + estimate) / 2).magnitude();
            double end = Math.min(limit, t + distance / scale);
            if (end == 1) remaining = Math.max(0, distance - (end - t) * scale);
            t = end;
            next = lane.point(t);
        }
        if (blocked(v, next))
        {
            v.brakes = 0.32;
            v.speed = 0;
            v.waiting += dt;
            return 0;
        }
        v.waiting = 0;
        v.position = next;
        v.progress = t;
        v.beyond = beyond;
        if (parking)
        {
            if (t == 1)
            {
                v.arrived = true;
                v.brakes = 0.32;
            }
        }
        else if (v.lastBlock && t == 0.5) v.arrived = true;
        else if (t == 1 && !outside(lane.target)) enterBlock(v, pace);
        return remaining;
    }

    // Le due punte seguono l'orologio del cielo, indipendentemente dal meteo e dai tick.
    static int carCount(int population, int roadCount, double seconds)
    {
        if (population <= 0 || roadCount < MIN_ROADS) return 0;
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
        // L'inseguimento non può comparire in un varco della coda o tagliare
        // la strada a chi sta già percorrendo i due tratti di avvicinamento.
        var reserved = new HashSet<>(deliveries);
        reserved.addAll(curbs);
        for (Vehicle v : vehicles)
            if (!v.remaining.isEmpty()) reserved.add(v.lane.target.next(v.remaining.peekFirst()));
        var clear = connected.stream().filter(c -> !closed(c) && !reserved.contains(c)).toList();
        chase = PoliceChase.find(clear, vehicles, step, random, this);
        if (chase != null) nextChase = seconds + random.nextDouble(210, 390);
        return chase != null;
    }

    List<Vehicle> advance(double dt, double seconds, int population, double night, double weather)
    {
        if (changed)
        {
            // Una strada appena distrutta può interrompere la corsia nell'anello successivo.
            // In quel caso il veicolo si ferma fino al passaggio dell'onda.
            vehicles.removeIf(v -> !keepTrip(v));
            rebuild();
            flowChanged = true;
            changed = false;
        }
        if (flowChanged)
        {
            flow.rebuild(this, trips, roads);
            flowChanged = false;
        }
        updateChase(dt, seconds, population);
        signalTime += dt;
        if (roadCount == 0 && vehicles.isEmpty() && flow.queues.isEmpty())
        {
            spawnDelay = 0;
            return vehicles;
        }

        int cars = carCount(population, roadCount, seconds);
        int moving = population > 0 ? flow.moving.size(FLOW_CARS) : 0;
        boolean cycling = population > 0 && roadCount >= 6 && night < 0.65 && weather < 0.4;
        spawnDelay -= dt;
        queueDelay -= dt;
        flowDelay -= dt;
        for (var list : nearby) list.clear();
        Arrays.fill(byId, null);
        for (Vehicle vehicle : vehicles)
        {
            if (vehicle.id < byId.length) byId[vehicle.id] = vehicle;
            index(vehicle);
        }
        int count = vehicles.size();
        if (population > 0 && blastCenter == null && (queueDelay <= 0 || initialTraffic))
        {
            if (initialTraffic) seedQueues(cycling);
            else feedQueues(cycling);
            queueDelay = 0.45;
        }
        for (int id = 0; id < rest.length; id++)
        {
            if (byId[id] != null) continue;
            rest[id] -= dt;
            if (rest[id] > 0 || blastCenter != null) continue;
            int before = vehicles.size();
            if (id > FREIGHT_ID && id <= FREIGHT_ID + moving && flowDelay <= 0)
            {
                boolean joined = joinFlow(id);
                if (!initialTraffic || !joined) flowDelay = joined ? 0.16 : 0.35;
            }
            else if ((id < cars || id == MAX_CARS && cycling) && spawnDelay <= 0)
            {
                spawn(id);
                if (!initialTraffic || !gates.isEmpty() || trips.hasBuildings()) spawnDelay = 0.65;
            }
            if (vehicles.size() > before) index(vehicles.get(before));
        }
        for (int i = 0; i < count; i++)
        {
            Vehicle current = vehicles.get(i);
            int id = current.id;
            boolean flowCar = id > FREIGHT_ID;
            if (blastCenter != null && !valid(current)) continue;
            // Se una demolizione blocca le nuove partenze, i mezzi in viaggio raggiungono
            // comunque l'ultimo tratto percorribile. Chi ha un ingresso termina la manovra.
            if (current == shuttle && current.arrived) continue;
            // Il calo di domanda limita le nuove partenze, non cancella le auto in viaggio.
            boolean stopCycling = current.bike && !cycling && current.destination == null && roadCount > 0;
            if (current.arrived || stopCycling)
            {
                // Una breve sosta con gli stop accesi rende visibile l'arrivo al marciapiede.
                if (current.arrived && current.brakes > 0 && current.destination != null
                        && current.kind != Kind.FREIGHT && connectedTo(current.lane.cell, current.lane.target))
                {
                    current.brakes = Math.max(0, current.brakes - dt);
                    continue;
                }
                current.opacity -= dt * 1.5;
                if (current.opacity <= 0)
                {
                    vehicles.remove(i--);
                    count--;
                    if (current.arrived && id < rest.length) rest[id] = flowCar ? 0.35 : 1.5 + random.nextDouble() * 3;
                }
            }
            else
            {
                current.opacity = Math.min(1, current.opacity + dt * 2);
                move(current, dt, 1 - weather * 0.22);
                if (current.beyond >= current.kind.halfLength + 9)
                {
                    vehicles.remove(i--);
                    count--;
                }
            }
        }
        if (population > 0 && blastCenter == null) initialTraffic = false;
        return vehicles;
    }
}
