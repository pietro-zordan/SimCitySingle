package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import GUI.StreetTraffic.Kind;
import GUI.StreetTraffic.Lane;
import GUI.StreetTraffic.Vehicle;
import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import java.util.*;
import java.util.function.Predicate;

// Una corsa per crociera. Il tragitto e i turisti sono solo grafici.
final class CruiseShuttle
{
    private static final double CROSSING = 1.8;
    private static final double BOARD = 7, UNLOAD = 5.5;
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final Color[] SHIRTS = {Color.CORAL, Color.TURQUOISE, Color.GOLD,
            Color.DEEPSKYBLUE, Color.HOTPINK, Color.LIMEGREEN, Color.ORANGE};
    private static final Color INK = Color.web("#201534");
    private static final Color PURPLE = Color.web("#8227a4");
    private static final Color CREAM = Color.web("#fff3c9");
    private final StreetTraffic traffic;
    private final Predicate<Cell> casino;
    private final List<Lane> route = new ArrayList<>();
    private Vehicle bus;
    private Cell pier, destination;
    private double voyage = Double.NaN, start, travel, retry;
    private int released;
    private boolean dispatched;
    private StreetTrips.Trip sharedTrip;
    private boolean driving;

    boolean driving(Vehicle vehicle) { return driving && bus == vehicle; }
    boolean onRoad() { return driving; }

    CruiseShuttle(StreetTraffic traffic, Predicate<Cell> casino)
    {
        this.traffic = traffic;
        this.casino = casino;
    }

    boolean active() { return bus != null; }

    // La lente si apre quando il bus entra nell'inquadratura dell'ingresso.
    boolean arrivingAt(int row, int column)
    {
        return active() && destination.row() == row && destination.column() == column
                && Math.abs(bus.position.getX() - (column*31+15)) < 50
                && Math.abs(bus.position.getY() - (row*31+15)) < 50;
    }

    void clear()
    {
        if (driving) traffic.endShuttle();
        if (sharedTrip == null) release(route.size());
        sharedTrip = null;
        driving = false;
        route.clear();
        released = 0;
        bus = null;
    }

    private void release(int count)
    {
        while (released < count) traffic.deliveries.remove(route.get(released++).cell);
    }

    // Parte dalla strada più vicina al pontile. Cerca la prima entrata raggiungibile
    // con una visita in ampiezza, evitando camion, pattuglie e auto in transito.
    private boolean plan(Cell port, boolean shared)
    {
        var queue = new ArrayDeque<Cell>();
        var incoming = new HashMap<Cell, Direction>();
        queue.add(port);
        incoming.put(port, null);
        while (!queue.isEmpty())
        {
            Cell here = queue.removeFirst();
            for (Direction side : DIRECTIONS)
            {
                Cell next = here.next(side);
                if (!here.equals(port) && casino.test(next))
                {
                    pier = port;
                    destination = next;
                    var path = new ArrayList<Cell>();
                    while (!here.equals(port))
                    {
                        path.add(here);
                        here = here.next(incoming.get(here).opposite());
                    }
                    Collections.reverse(path);
                    if (shared || path.stream().anyMatch(traffic::closed))
                    {
                        var steps = path.stream().skip(1).map(incoming::get).toList();
                        var from = new StreetTrips.Entrance(path.get(0), incoming.get(path.get(0)).opposite());
                        var to = new StreetTrips.Entrance(path.get(path.size() - 1), side);
                        sharedTrip = new StreetTrips.Trip(from, to, steps);
                        return true;
                    }
                    Direction in = path.size() > 1 ? incoming.get(path.get(1))
                            : DIRECTIONS[(side.ordinal() + 3) % 4];
                    for (int i = 0; i < path.size(); i++)
                    {
                        Cell road = path.get(i);
                        Direction out = i + 1 == path.size() ? in : incoming.get(path.get(i+1));
                        route.add(new Lane(road, in, out, 31, false));
                        traffic.deliveries.add(road);
                        in = out;
                    }
                    return true;
                }
                if (!incoming.containsKey(next) && (here.equals(port) || traffic.connectedTo(here, next))
                        && (shared ? traffic.serviceAccess(next) : traffic.availableForTruck(next)))
                {
                    incoming.put(next, side);
                    queue.addLast(next);
                }
            }
        }
        return false;
    }

    void update(double now, Cell port, double docking)
    {
        if (sharedTrip != null)
        {
            updateShared(now, port);
            return;
        }
        if (port == null || Double.isNaN(docking) || now < docking || now >= docking + CruiseShip.AFTER_DOCKING)
        {
            if (active()) clear();
            return;
        }
        if (voyage != docking)
        {
            clear();
            voyage = docking;
            retry = voyage;
            dispatched = false;
        }
        if (!dispatched && now >= retry && now < voyage + CruiseShip.STAY - BOARD)
        {
            retry = now + 0.5;
            if (!plan(port, false) && !plan(port, true)) return;
            dispatched = true;
            start = now;
            if (sharedTrip != null)
            {
                // Imbarco sul piazzale del porto, senza occupare la coda.
                var from = sharedTrip.from();
                Direction in = from.side().opposite();
                bus = new Vehicle(0, traffic.lane(from.street(), in, in), Kind.BUS);
                bus.position = bus.lane.a.subtract(in.forward.multiply(14));
                bus.waiting = 1;
                travel = Double.POSITIVE_INFINITY;
                return;
            }
            double remaining = voyage + CruiseShip.AFTER_DOCKING - now - BOARD - UNLOAD - 0.5;
            travel = Math.min(remaining, 1 + (route.size() - 1) * 0.83);
            bus = new Vehicle(0, route.get(0), Kind.BUS);
        }
        if (!active()) return;
        double age = now - start;
        if (!port.equals(pier) || !casino.test(destination) || age >= BOARD + travel + UNLOAD)
        {
            clear();
            return;
        }
        for (int i = released; i < route.size(); i++)
            if (!traffic.deliveries.contains(route.get(i).cell))
            {
                clear();
                return;
            }
        // Accelerazione e frenata alle fermate, velocità costante nel tratto centrale.
        double t = Math.max(0, Math.min(1, (age - BOARD) / travel));
        double progress = t < 0.2 ? t * t / 0.32 : t > 0.8 ? 1 - (1-t)*(1-t) / 0.32 : (t - 0.1) / 0.8;
        double position = 0.5 + (route.size() - 1) * progress;
        int index = (int) position;
        release(index - 1);
        bus.lane = route.get(index);
        bus.progress = position - index;
        bus.position = bus.lane.point(bus.progress);
        bus.waiting = t == 0 || t == 1 ? 1 : 0;
        bus.opacity = Math.min(1, Math.min(age, BOARD + travel + UNLOAD - age) * 2);
    }

    private void updateShared(double now, Cell port)
    {
        double age = now - start;
        if (!casino.test(destination) || !driving && !pier.equals(port))
        {
            clear();
            return;
        }
        if (!driving)
        {
            bus.opacity = Math.min(1, age * 2);
            if (age < BOARD) return;
            var cell = sharedTrip.from().street();
            if (!traffic.serviceAccess(cell)) { clear(); return; }
            for (Direction step : sharedTrip.steps())
            {
                Cell next = cell.next(step);
                if (!traffic.connectedTo(cell, next)) { clear(); return; }
                cell = next;
            }
            if (sharedTrip.steps().isEmpty())
            {
                // Il porto e il casinò si affacciano sulla stessa fermata.
                travel = 0;
                if (age >= BOARD + UNLOAD) clear();
                return;
            }
            bus = traffic.startShuttle(sharedTrip);
            driving = true;
        }
        if (!traffic.drivingShuttle(bus)) { clear(); return; }
        if (!bus.arrived) return;
        if (Double.isInfinite(travel)) travel = age - BOARD;
        bus.waiting = 1;
        bus.opacity = Math.min(1, (BOARD + travel + UNLOAD - age) * 2);
        if (bus.opacity <= 0) clear();
    }

    void draw(GraphicsContext g, double now, double lights, double wet, double fog)
    {
        if (!active()) return;
        double age = now - start;
        StreetSprites.draw(g, bus, now, lights, wet, fog, false);
        Point2D tangent = bus.lane.tangent(bus.progress).normalize();
        g.save();
        g.setGlobalAlpha(bus.opacity);
        g.translate(bus.position.getX(), bus.position.getY());
        g.rotate(Math.toDegrees(Math.atan2(tangent.getY(), tangent.getX())));
        g.scale(0.7, 0.7);
        // Livrea viola e oro, luci di sosta e lucernario panoramico.
        g.setFill(PURPLE);
        g.fillRoundRect(-11, -3, 18, 6, 2, 2);
        g.setFill(Color.GOLD);
        g.fillRect(-10, -2.7, 16, 0.8);
        g.fillRect(-10, 2, 16, 0.7);
        g.setFill(Color.LIGHTCYAN);
        for (int i=0; i<4; i++) g.fillRect(-8+i*3.5, -1.3, 2.7, 2.6);
        if (bus.waiting > 0 && Math.sin(now * 9) > 0)
        {
            g.setFill(Color.ORANGE);
            for (int sign : new int[]{-1, 1}) g.fillOval(-12, sign*3-1, 2.5, 2.5);
        }
        g.restore();
        if (age < BOARD) guests(g, pier, tangent, age, true);
        else if (age > BOARD + travel) guests(g, destination, tangent, age - BOARD - travel, false);
    }

    // Ponte retrattile fra il fianco della nave e la banchina. Gli assi locali
    // della nave seguono il molo su tutti e quattro i lati dell'isola.
    void gangway(GraphicsContext g, double now, double dockY)
    {
        if (!active()) return;
        double age = now - start;
        if (age < 0 || age > BOARD) return;
        double extended = Math.min(1, Math.min(age, BOARD - age) / 0.4);
        double x = -24, y = 35, dockX = 0;
        double endX = x + (dockX-x)*extended, endY = y + (dockY-y)*extended;
        g.save();
        g.translate(230,81);
        g.setGlobalAlpha(1);
        g.setStroke(INK);
        g.setLineWidth(13);
        g.strokeLine(x,y,endX,endY);
        g.setStroke(CREAM);
        g.setLineWidth(10);
        g.strokeLine(x,y,endX,endY);
        g.setStroke(Color.PERU);
        g.setLineWidth(7);
        g.strokeLine(x,y,endX,endY);
        for (int i=0; i<SHIRTS.length; i++)
        {
            double u = (age - 0.45 - i*0.39)/CROSSING;
            if (u < 0 || u >= 1) continue;
            double px = x + (dockX-x)*u;
            double py = y + (dockY-y)*u + Math.sin(u*22)*0.7;
            g.setFill(INK);
            g.fillOval(px-5,py-5,10,10);
            g.setFill(SHIRTS[i]);
            g.fillOval(px-4,py-4,8,8);
            g.setFill(CREAM);
            g.fillOval(px-2,py-2,4,4);
        }
        g.restore();
    }

    // I passeggeri attraversano il marciapiede in piccoli gruppi con cappelli e trolley.
    private void guests(GraphicsContext g, Cell building, Point2D tangent, double time, boolean boarding)
    {
        Point2D entrance = new Point2D(building.column()*31+15, building.row()*31+15);
        if (boarding)
        {
            double edgeX = g.getCanvas().getWidth()-entrance.getX();
            double edgeY = g.getCanvas().getHeight()-entrance.getY();
            if (pier.column() == 0) entrance = entrance.add(-15,0);
            else if (edgeX <= 16) entrance = entrance.add(edgeX,0);
            else if (pier.row() == 0) entrance = entrance.add(0,-15);
            else entrance = entrance.add(0,edgeY);
            time -= CROSSING;
        }
        Point2D normal = new Point2D(-tangent.getY(), tangent.getX());
        double side = Math.signum(entrance.subtract(bus.position).dotProduct(normal));
        Point2D door = bus.position.add(tangent.multiply(5)).add(normal.multiply(5*side));
        Point2D walk = entrance.subtract(door).normalize();
        Point2D cross = new Point2D(-walk.getY(), walk.getX());
        g.save();
        for (int i=0; i<SHIRTS.length; i++)
        {
            double t = (time - 0.45 - i * 0.39) / 2.1;
            if (t <= 0 || t >= 1) continue;
            double u = boarding ? 1 - t : t;
            double offset = ((i%3 - 1)*5 + Math.sin(t*23)*0.45) * Math.sin(u*Math.PI);
            Point2D p = door.add(entrance.subtract(door).multiply(u)).add(cross.multiply(offset));
            g.setGlobalAlpha(Math.min(1, Math.min(t, 1-t)*7));
            double x = p.getX(), y = p.getY();
            g.setFill(INK);
            g.fillOval(x-2.8,y-2.5,5.6,5.6);
            double stride = 0.85*Math.sin(t*24);
            for (int sign = -1; sign <= 1; sign += 2)
            {
                double handX = x + sign * (cross.getX()*2.5 + walk.getX()*stride);
                double handY = y + sign * (cross.getY()*2.5 + walk.getY()*stride);
                g.setFill(Color.BISQUE);
                g.fillOval(handX-0.65,handY-0.65,1.3,1.3);
            }
            g.setFill(SHIRTS[i]);
            g.fillOval(x-2.3,y-2.3,4.6,4.6);
            g.setFill(i%2==0 ? CREAM : Color.BISQUE);
            g.fillOval(x-1.4,y-1.6,2.8,2.8);
            if (i%2 == 0)
            {
                Point2D bag = p.add(walk.multiply(boarding ? 3 : -3)).add(cross.multiply(2));
                g.setFill(INK);
                g.fillRoundRect(bag.getX()-1.6,bag.getY()-1.3,3.2,2.6,1,1);
                g.setFill(Color.GOLD);
                g.fillRect(bag.getX()-1,bag.getY()-0.7,2,1.4);
            }
        }
        g.restore();
    }
}
