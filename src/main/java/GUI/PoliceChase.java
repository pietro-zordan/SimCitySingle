package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import GUI.StreetTraffic.Kind;
import GUI.StreetTraffic.Lane;
import GUI.StreetTraffic.Vehicle;
import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

// Evento solo grafico. La pattuglia percorre le stesse curve dell'auto in fuga, con un breve ritardo.
final class PoliceChase
{
    static final int MIN_ROADS = 7;
    private static final int MAX_ROADS = 15;
    private static final double DELAY = 0.72;
    private static final double BRAKING = 0.48;
    private static final double CAPTURE_CHANCE = 0.60;
    private static final Color RUBBER = Color.web("#132333");
    private record Skid(Point2D center, Point2D side, double time) { }

    final Vehicle driver;
    final Vehicle patrol;
    private final List<Lane> path;
    private final Set<Cell> reserved = new HashSet<>();
    private final ArrayDeque<Skid> tracks = new ArrayDeque<>();
    private final double duration;
    private boolean capture;
    private boolean driverLost;
    private boolean patrolLost;
    private double elapsed;
    private int released;

    // Cerca un tratto continuo senza auto né incroci già impegnati.
    static PoliceChase find(List<Cell> connected, List<Vehicle> traffic, double step, Random random)
    {
        return find(connected, traffic, step, random, null);
    }

    static PoliceChase find(List<Cell> connected, List<Vehicle> traffic, double step, Random random, StreetTraffic streets)
    {
        var free = new HashSet<>(connected);
        for (Vehicle other : traffic)
        {
            free.remove(other.lane.cell);
            free.remove(other.lane.target);
        }
        if (free.size() < MIN_ROADS) return null;
        var trips = streets == null ? new StreetTrips(free) : new StreetTrips(free, streets::connectedTo);
        var starts = new ArrayList<>(free);
        List<Lane> best = List.of();
        for (int attempt = 0; attempt < 5 && best.size() < MAX_ROADS; attempt++)
        {
            Cell cell = starts.get(random.nextInt(starts.size()));
            // Solo strade interne, senza indirizzi intermedi o uscite verso il mare.
            var route = trips.plan(cell, true, 0, 0, random);
            if (route.size() + 1 < MIN_ROADS || route.size() + 1 <= best.size()) continue;
            var lanes = new ArrayList<Lane>();
            Direction in = route.getFirst();
            while (!route.isEmpty() && lanes.size() < MAX_ROADS - 1)
            {
                Direction out = route.removeFirst();
                lanes.add(streets == null ? new Lane(cell, in, out, step, false) : streets.lane(cell, in, out));
                cell = cell.next(out);
                in = out;
            }
            lanes.add(streets == null ? new Lane(cell, in, in, step, false) : streets.lane(cell, in, in));
            best = lanes;
        }
        return best.isEmpty() ? null : new PoliceChase(best, random.nextDouble() < CAPTURE_CHANCE);
    }

    private PoliceChase(List<Lane> path, boolean capture)
    {
        this.path = path;
        this.capture = capture;
        for (Lane lane : path) reserved.add(lane.cell);
        driver = new Vehicle(1, path.get(0), Kind.SPORT);
        patrol = new Vehicle(3, path.get(0), Kind.POLICE);
        duration = (path.size() - 1) / 2.65;
    }

    boolean uses(Cell cell) { return reserved.contains(cell); }

    // L'altra auto può proseguire ed essere raggiunta più tardi. Nessun arresto dopo l'impatto.
    boolean sweep(TsunamiWave wave)
    {
        driverLost |= StreetTraffic.caught(wave, driver);
        patrolLost |= StreetTraffic.caught(wave, patrol);
        if (driverLost || patrolLost)
        {
            capture = false;
            patrol.pursuing = false;
            if (driverLost) driver.opacity = 0;
            if (patrolLost) patrol.opacity = 0;
        }
        return driverLost && patrolLost;
    }

    // Rilascia le caselle appena superate dalla pattuglia, così il traffico riparte dietro di lei.
    boolean advance(double dt)
    {
        if (dt <= 0) return true;
        elapsed += dt;
        double afterStop = elapsed - duration - DELAY;
        double end = capture ? ArrestScene.DURATION : 0;
        if (afterStop >= end)
        {
            patrol.pursuing = false;
            driver.opacity = patrol.opacity = 0;
            reserved.clear();
            return false;
        }
        double lead = Math.min(duration, elapsed);
        double behind = Math.max(0, Math.min(elapsed - DELAY, duration));
        if (!driverLost) place(driver, lead);
        if (!patrolLost) place(patrol, behind);

        // Se scappa, la sportiva svanisce in velocità prima che la volante raggiunga l'ultima cella.
        double fade = Math.min(1, (end - afterStop) / 0.45);
        driver.opacity = Math.min(fade, elapsed / 0.18);
        if (!capture) driver.opacity = Math.min(driver.opacity, Math.max(0, (duration - elapsed) / 0.32));
        patrol.opacity = Math.min(fade, behind / 0.16);
        if (driverLost) driver.opacity = 0;
        if (patrolLost) patrol.opacity = 0;
        patrol.pursuing = !driverLost && patrol.opacity > 0 && afterStop < 0;
        // Sul posto servono le ultime due caselle per entrambe le auto e gli agenti.
        int clear = Math.min(path.size() - 2, (int) (progress(behind) - 0.5));
        while (released < clear) reserved.remove(path.get(released++).cell);
        while (!tracks.isEmpty() && elapsed - tracks.getFirst().time > 0.52) tracks.removeFirst();
        return true;
    }

    // Scatti di accelerazione e frenate, senza mai invertire la direzione.
    private double progress(double t)
    {
        return 0.5 + 2.65 * t + 0.11 * Math.sin(2 * Math.PI * t / duration * Math.ceil(duration));
    }

    private void place(Vehicle vehicle, double t)
    {
        double distance = progress(t);
        double brake = 0;
        if (capture && t > duration - BRAKING)
        {
            // Le due auto frenano in successione e si allineano sul rettilineo finale.
            double u = 1 - (duration - t) / BRAKING;
            brake = u + u * u * (1 - u);
            double start = progress(duration - BRAKING);
            double stop = path.size() - 1 + (vehicle == driver ? 0.66 : 0);
            distance = start + (stop - start) * brake;
        }
        int index = (int) distance;
        Lane lane = path.get(index);
        vehicle.lane = lane;
        vehicle.progress = distance - index;
        vehicle.position = lane.point(vehicle.progress);
        if (brake > 0) vehicle.position = vehicle.position.subtract(lane.out.right.multiply(2.5 * brake));
        if (vehicle != driver) return;

        Point2D forward = lane.tangent(vehicle.progress).normalize();
        Point2D side = new Point2D(-forward.getY(), forward.getX());
        // L'auto taglia la mezzeria e controsterza, la volante tiene la sua corsia.
        double phase = t * 5.6 + 0.65 * Math.sin(3.2 * t);
        double swing = Math.min(1, Math.min(t, duration - t) * 3);
        double offset = swing * (5.8 * Math.sin(phase) - 3.2);
        vehicle.position = vehicle.position.add(side.multiply(offset));
        vehicle.skidAngle = swing * (18 * Math.cos(phase) + 7 * Math.sin(phase * 2));
        if (t < duration && (Math.abs(vehicle.skidAngle) > 9 || lane.in != lane.out))
            tracks.addLast(new Skid(vehicle.position.subtract(forward.multiply(6)), side, elapsed));
    }

    void draw(GraphicsContext g, double seconds, double lights, double wet, double fog)
    {
        g.save();
        g.setStroke(RUBBER);
        g.setLineWidth(1.35);
        Skid previous = null;
        for (Skid mark : tracks)
        {
            double age = elapsed - mark.time;
            g.setGlobalAlpha(0.7 * (1 - age / 0.52));
            if (previous != null && mark.time - previous.time < 0.12)
            {
                for (int side = -3; side <= 3; side += 6)
                {
                    Point2D a = previous.center.add(previous.side.multiply(side));
                    Point2D b = mark.center.add(mark.side.multiply(side));
                    g.strokeLine(a.getX(), a.getY(), b.getX(), b.getY());
                }
            }
            g.setFill(Color.WHITE);
            g.setGlobalAlpha(0.28 * (1 - age / 0.52));
            double r = 1.5 + age * 7;
            g.fillOval(mark.center.getX() - r, mark.center.getY() - r - age * 9, 2 * r, 2 * r);
            previous = mark;
        }
        g.restore();
        if (driver.opacity > 0) StreetSprites.draw(g, driver, seconds, lights, wet, fog);
        if (patrol.opacity > 0) StreetSprites.draw(g, patrol, seconds, lights, wet, fog);
        double afterStop = elapsed - duration - DELAY;
        if (capture && afterStop >= 0)
            ArrestScene.draw(g, patrol, driver, afterStop);
    }
}
