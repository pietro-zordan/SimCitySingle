package GUI;

import Events.EventType;
import controller.Controller;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import model.ConstructionType;
import model.EnergyManager.Position;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

// Coordinate locali della griglia: mezzo, manichette e getti seguono anche lo zoom.
final class FireBrigadeView extends Canvas
{
    private static final Color INK = Color.web("#172636");
    private static final Color RED = Color.web("#ed3327");
    private static final Color GOLD = Color.web("#ffcf42");
    private static final Color GLASS = Color.web("#78c8e8");
    private static final Color STEEL = Color.web("#afc3cf");
    private static final Color WATER = Color.web("#60ceff");
    private static final Color BLUE = Color.web("#3285ff");
    private static final Color STEAM = Color.web("#ecfaff");
    private static final double SPRAY_START = 0.65;
    private static final double PUT_OUT = 3.05;

    private static final class Mission
    {
        final FireEngine engine;
        Point2D previous;
        double angle;
        double distance;
        boolean sharedStop;

        Mission(List<Position> route, double time, Controller controller)
        {
            engine = new FireEngine(route, time, controller);
        }
    }

    private final GraphicsContext g = getGraphicsContext2D();
    private final Map<Position, Mission> missions = new LinkedHashMap<>();
    private BiPredicate<Position, Position> finish = (station, target) -> false;
    private double step;
    private StreetTraffic traffic;

    void watchTraffic(StreetTraffic traffic)
    {
        this.traffic = traffic;
        for (Mission mission : missions.values()) mission.engine.watchTraffic(traffic);
    }

    FireBrigadeView()
    {
        setMouseTransparent(true);
        setVisible(false);
    }

    void reset(double width, double height, double step)
    {
        setWidth(width);
        setHeight(height);
        this.step = step;
        g.clearRect(0, 0, width, height);
        setVisible(!missions.isEmpty());
    }

    void onArrival(BiPredicate<Position, Position> finish) { this.finish = finish; }

    // Solo i veicoli sul percorso liberano il passaggio, compresi quelli in senso opposto.
    double clearance(StreetTraffic.Cell cell)
    {
        double amount = 0;
        for (Mission mission : missions.values())
        {
            var path = mission.engine.path;
            int current = (int) mission.distance;
            for (int i = Math.max(0, current - 1); i <= current + 3 && i < path.size(); i++)
            {
                Position point = path.get(i);
                if ((point.row() != cell.row() || point.column() != cell.column())
                        && (traffic == null || !traffic.sameSection(cell, point))) continue;
                double ahead = i - mission.distance;
                amount = Math.max(amount, Math.min(1, Math.min(3.5 - ahead, 2 + ahead)));
            }
        }
        return amount;
    }

    void dispatch(Controller controller, double time)
    {
        boolean fireActive = controller.getActiveEventType() == EventType.FIRE;
        var orders = new LinkedHashMap<Position, List<Position>>();
        for (var route : controller.fireRoutes()) orders.putIfAbsent(route.get(0), route);

        var iterator = missions.values().iterator();
        while (iterator.hasNext())
        {
            Mission mission = iterator.next();
            Position station = mission.engine.station;
            if (controller.getCellState(station.row(), station.column()).type() != ConstructionType.FIRE_STATION)
            {
                clear(mission);
                iterator.remove();
                continue;
            }
            mission.engine.update(controller, orders.remove(station), fireActive, time);
        }
        orders.forEach((station, route) -> missions.put(station, new Mission(route, time, controller)));

        // Se due edifici affacciano sulla stessa strada, ciascun camion accosta dal suo lato.
        var stops = new LinkedHashMap<Position, Mission>();
        for (Mission mission : missions.values())
        {
            var path = mission.engine.path;
            mission.engine.watchTraffic(traffic);
            mission.sharedStop = false;
            if (mission.engine.returning) continue;
            Mission other = stops.put(path.get(path.size() - 1), mission);
            if (other != null) other.sharedStop = mission.sharedStop = true;
        }
        setVisible(!missions.isEmpty());
    }

    private void clear(Mission m)
    {
        if (m.previous != null)
            g.clearRect(Math.floor(m.previous.getX()) - 64, Math.floor(m.previous.getY()) - 64, 130, 130);
    }

    private Point2D center(Position p)
    {
        return new Point2D(p.column() * step + GridView.CELL_SIZE / 2.0,
                p.row() * step + GridView.CELL_SIZE / 2.0);
    }

    private Point2D linear(List<Position> route, double distance)
    {
        int last = route.size() - 1;
        if (distance <= 0) return center(route.get(0));
        if (distance >= last) return center(route.get(last));
        int i = (int) distance;
        Point2D a = center(route.get(i));
        return a.add(center(route.get(i + 1)).subtract(a).multiply(distance - i));
    }

    // Raccorda i rettilinei con una piccola curva prima di ogni svolta.
    private Point2D position(List<Position> route, double distance)
    {
        if (traffic != null)
        {
            Point2D onLane = traffic.firePosition(route, distance);
            if (onLane != null) return onLane;
        }
        int corner = (int) Math.round(distance);
        double t = (distance - corner + 0.3) / 0.6;
        if (corner <= 0 || corner >= route.size() - 1 || t <= 0 || t >= 1) return linear(route, distance);
        return linear(route, corner - 0.3).multiply((1 - t) * (1 - t))
                .add(center(route.get(corner)).multiply(2 * t * (1 - t)))
                .add(linear(route, corner + 0.3).multiply(t * t));
    }

    record Sound(double siren, boolean water) { }
    static final Sound SILENT = new Sound(0, false);

    Sound draw(double time)
    {
        if (missions.isEmpty()) return SILENT;
        double siren = 0;
        boolean water = false;
        for (Mission m : missions.values()) clear(m);
        missions.values().removeIf(m -> m.engine.returning && m.engine.parked(time) >= 0);
        setVisible(!missions.isEmpty());
        for (Mission m : missions.values())
        {
            FireEngine engine = m.engine;
            double distance = engine.distance(time);
            m.distance = distance;
            Point2D pos = position(engine.path, distance);
            Point2D forward = position(engine.path, distance + 0.02).subtract(position(engine.path, distance - 0.02));
            if (forward.magnitude() > 0) m.angle = Math.toDegrees(Math.atan2(forward.getY(), forward.getX()));
            double parked = engine.parked(time);
            if (m.sharedStop && parked > 0)
            {
                Point2D side = center(engine.target).subtract(pos).normalize();
                pos = pos.add(side.multiply(8 * Math.min(1, parked / SPRAY_START)));
            }
            m.previous = pos;
            if (engine.spraying && parked >= PUT_OUT && finish.test(engine.station, engine.target)) engine.spraying = false;

            // Un solo suono per tipo, anche se intervengono più caserme.
            boolean jet = engine.spraying && parked > SPRAY_START;
            water |= jet;
            if (engine.spraying && parked < 0)
            {
                double level = Math.min(1, Math.min((time - engine.departure) / 0.1, -parked / 0.22));
                siren = Math.max(siren, level);
            }
            g.save();
            g.translate(pos.getX(), pos.getY());
            double opacity = Math.min(1, (time - engine.departure) * 5);
            if (engine.returning) opacity = Math.min(opacity, -parked * 5);
            g.setGlobalAlpha(opacity);
            g.save();
            g.rotate(m.angle);
            truck(g, time);
            g.restore();
            if (!engine.returning && parked > 0)
                firefighters(center(engine.target).subtract(pos), parked, jet);
            g.restore();
        }
        return new Sound(siren, water);
    }

    // Durante il rientro un'autopompa può incrociare il fronte dello tsunami.
    void sweep(TsunamiWave wave, double time)
    {
        if (!isVisible()) return;
        missions.values().removeIf(m -> {
            Point2D p = m.previous;
            if (p == null || !wave.touches(p.getX(), p.getY(), m.angle, 14, 7)) return false;
            wave.carry(p.getX(), p.getY(), m.angle, 1, canvas -> truck(canvas, time));
            clear(m);
            return true;
        });
        setVisible(!missions.isEmpty());
    }

    private static void truck(GraphicsContext g, double t)
    {
        g.setFill(Color.rgb(4, 17, 36, 0.38));
        g.fillRoundRect(-13, -5, 28, 15, 5, 5);
        g.setFill(INK);
        for (int x : new int[]{-10, 6})
        {
            g.fillRoundRect(x, -8, 5, 16, 3, 3);
        }
        g.fillRoundRect(-14, -7, 28, 14, 4, 4);
        g.setFill(RED);
        g.fillRoundRect(-13, -6, 26, 12, 3, 3);
        g.setFill(Color.WHITE);
        g.fillRect(-12, -5, 23, 1.5);
        g.fillRect(-12, 3.5, 23, 1.5);
        g.setFill(INK);
        g.fillRect(-12, -3.5, 14, 7);
        g.fillRoundRect(7, -5, 4, 10, 2, 2);
        g.setFill(GLASS);
        g.fillRect(8, -4, 2, 7);
        g.setFill(STEEL);
        g.fillRect(12, -2.5, 2, 5);
        g.fillRect(-12, -3, 14, 1);
        g.fillRect(-12, 2, 14, 1);
        for (int i = -11; i < 2; i += 3) g.fillRect(i, -2, 1, 4);
        g.setFill(GOLD);
        g.fillRect(11, -5, 2, 2);
        g.fillRect(11, 3, 2, 2);
        g.setFill(INK);
        g.fillRect(3, -6, 3.5, 12);
        for (int side : new int[]{-1, 1})
        {
            double y = side * 3.5;
            boolean bright = side * Math.sin(t * 14) > 0;
            g.setFill(bright ? Color.WHITE : BLUE);
            g.fillRoundRect(3.4, y - 1.9, 2.7, 3.8, 2, 2);
            if (bright)
            {
                g.setFill(new RadialGradient(0, 0, 5, y, 13, false, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web("#c6fbff")), new Stop(0.26, Color.web("#3bbdff", 0.87)),
                        new Stop(1, Color.TRANSPARENT)));
                g.fillOval(-8, y - 13, 26, 26);
            }
        }
    }

    private void firefighters(Point2D target, double t, boolean spraying)
    {
        Point2D direction = target.normalize();
        Point2D across = new Point2D(-direction.getY(), direction.getX());
        g.setLineCap(StrokeLineCap.ROUND);
        for (int sign : new int[]{-1, 1})
        {
            double walk = Math.min(1, t / SPRAY_START);
            Point2D p = direction.multiply(4 + walk * 8).add(across.multiply(sign * (3 + 10 * walk)));
            g.setStroke(GOLD);
            g.setLineWidth(1.25);
            g.beginPath();
            g.moveTo(0, 0);
            g.quadraticCurveTo(across.getX() * sign * 16, across.getY() * sign * 16, p.getX(), p.getY());
            g.stroke();
            Point2D nozzle = firefighter(p, target, walk, t);
            if (spraying) spray(nozzle, target, sign, t);
        }
        if (spraying)
        {
            for (int i = 0; i < 9; i++)
            {
                double age = (t * 1.16 + i * 0.11) % 1;
                double r = (2 + 5 * age) * Math.min(1, t - SPRAY_START);
                g.setFill(Color.rgb(227, 247, 255, 0.5 * (1 - age)));
                g.fillOval(target.getX() + 8 * Math.sin(i * 5 + t) - r, target.getY() - age * 23 - r, 2 * r, 2 * r);
            }
        }
    }

    // Casco con visiera, giacca catarifrangente e lancia orientata verso le fiamme.
    private Point2D firefighter(Point2D p, Point2D target, double walk, double time)
    {
        g.save();
        g.translate(p.getX(), p.getY());
        double stride = walk < 1 ? 1.4 * Math.sin(time * 21) : 0;
        g.setFill(Color.rgb(4, 17, 36, 0.45));
        g.fillOval(-5, 3, 10, 4);
        g.setFill(INK);
        g.fillRoundRect(-3.4, 2 + stride, 3, 4, 1, 1);
        g.fillRoundRect(0.4, 2 - stride, 3, 4, 1, 1);
        g.fillRoundRect(-4, -2, 8, 6, 3, 3);
        g.setFill(GOLD);
        g.fillRect(-3.7, 1.4, 7.4, 1.3);
        g.setFill(INK);
        g.fillOval(-4.3, -7, 8.6, 7.8);
        g.setFill(GOLD);
        g.fillOval(-3.6, -6.5, 7.2, 6);
        g.fillRoundRect(-4.6, -4.5, 9.2, 1.8, 1.5, 1.5);
        g.setFill(Color.WHITE);
        g.fillRect(-1.5, -6, 2.5, 1);
        double side = Math.signum(target.getX() - p.getX());
        g.setFill(INK);
        g.fillRoundRect(-2.2 + side, -3.2, 4.4, 2.3, 1.5, 1.5);
        g.setFill(GLASS);
        g.fillRect(-1.3 + side, -3, 2, 0.8);
        Point2D aim = target.subtract(p).normalize();
        Point2D nozzle = aim.multiply(7);
        g.setStroke(INK);
        g.setLineWidth(3.2);
        g.strokeLine(0, 0, nozzle.getX(), nozzle.getY());
        g.setStroke(STEEL);
        g.setLineWidth(1.6);
        g.strokeLine(aim.getX() * 3, aim.getY() * 3, nozzle.getX(), nozzle.getY());
        g.restore();
        return p.add(nozzle);
    }

    private void spray(Point2D from, Point2D target, int side, double time)
    {
        Point2D to = target.add(5 * Math.sin(time * 4 + side), 4 * Math.cos(time * 5 + side));
        Point2D control = from.midpoint(to).add(side * 5, -13);
        g.beginPath();
        g.moveTo(from.getX(), from.getY());
        g.quadraticCurveTo(control.getX(), control.getY(), to.getX(), to.getY());
        g.setStroke(WATER);
        g.setLineWidth(2.6);
        g.stroke();
        g.setStroke(STEAM);
        g.setLineWidth(1.1);
        g.stroke();
        g.setFill(STEAM);
        for (int i = 0; i < 8; i++)
        {
            double a = (time * 2.7 + i / 8.0) % 1;
            double x = to.getX() + a * 11 * Math.sin(i * 2.3);
            double y = to.getY() - 22 * a + 28 * a * a;
            g.fillOval(x, y, 1.7, 1.7);
        }
    }
}
