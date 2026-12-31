package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.*;
import java.util.*;

// La limousine riserva la corsia davanti all'ingresso come un camion del cantiere.
final class VipNight
{
    static final double DURATION = 19;
    private static final Color GOLD = Color.web("#ffd56a");
    private static final Color RUBY = Color.web("#cb1048");
    private static final Color BLACK = Color.web("#100e27");
    private static final Color GLASS = Color.web("#5497b0");
    private static final Color MINT = Color.web("#63fffa");
    private final Set<Cell> venues = new LinkedHashSet<>();
    private final StreetTraffic traffic;
    private final List<Cell> lane = new ArrayList<>();
    private Cell host;
    private Direction side;
    private double start;
    private int approach, departure;
    private boolean curb;

    private Set<Cell> reservations() { return curb ? traffic.curbs : traffic.deliveries; }

    VipNight(StreetTraffic traffic) { this.traffic = traffic; }

    void reset() { finish(); venues.clear(); }
    boolean ready() { return !venues.isEmpty(); }
    boolean hosts(Cell cell) { return venues.contains(cell); }

    void update(Cell cell, boolean powered)
    {
        if (powered) venues.add(cell);
        else if (venues.remove(cell) && cell.equals(host)) finish();
    }

    boolean active() { return host != null; }

    boolean at(int row, int column)
    {
        return host != null && host.row() == row && host.column() == column;
    }

    void finish()
    {
        reservations().removeAll(lane);
        lane.clear();
        host = null;
    }

    boolean launch(double now)
    {
        if (host != null) return false;
        for (Cell venue : venues)
            for (Direction d : Direction.values())
            {
                Cell door = venue.next(d);
                curb = traffic.canPullIn(door, d);
                if (!curb && !traffic.availableForTruck(door)) continue;
                host = venue;
                side = d;
                start = now;
                lane.add(door);
                Direction ahead = Direction.values()[(d.ordinal() + 3) % 4];
                approach = curb ? 0 : reserve(door, ahead.opposite());
                departure = curb ? 0 : reserve(door, ahead);
                reservations().addAll(lane);
                return true;
            }
        return false;
    }

    private int reserve(Cell road, Direction direction)
    {
        int n = 0;
        while (n < 3 && traffic.availableForTruck(road.next(direction)))
        {
            road = road.next(direction);
            lane.add(road);
            n++;
        }
        return n;
    }

    private static double ease(double t)
    {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    void advance(double now)
    {
        if (host != null && (now-start >= DURATION || !reservations().containsAll(lane))) finish();
    }

    void draw(GraphicsContext g, double now)
    {
        if (host == null) return;
        double t = now - start;
        g.save();
        g.translate(host.column() * 31 + 15, host.row() * 31 + 15);
        double fade = ease(t) * ease(DURATION - t);
        for (int sign : new int[]{-1, 1})
        {
            g.save();
            g.translate(sign * 11, -9);
            g.rotate(sign * (19 + 26 * Math.sin(t * 1.65)));
            g.setGlobalAlpha(0.52 * fade);
            g.setFill(new LinearGradient(0, 0, 0, -89, false, CycleMethod.NO_CYCLE,
                    new Stop(0, sign == 1 ? MINT : GOLD), new Stop(1, Color.TRANSPARENT)));
            g.fillPolygon(new double[]{-1, -14, 14, 1}, new double[]{0, -89, -89, 0}, 4);
            g.restore();
        }
        g.rotate(side.ordinal() * 90 - 90);
        double carpet = ease((t - 1) / 2) * ease((17 - t) / 2);
        g.setGlobalAlpha(fade);
        double length = (curb ? 4 : 11) * carpet;
        g.setFill(GOLD);
        g.fillRect(-6, 12, 12, length);
        g.setFill(RUBY);
        g.fillRect(-5, 12, 10, length);
        for (int sign : new int[]{-1, 1})
            for (int i = 0; i < 3; i++)
            {
                double y = 12 + i * length / 2;
                g.setFill(GOLD);
                g.fillOval(sign * 6 - 1, y - 1, 2, 2);
                if (carpet < 0.8) continue;
                g.setFill(BLACK);
                g.fillOval(sign * 9 - 2, y - 2, 4, 4);
                g.setFill(Color.BISQUE);
                g.fillOval(sign * 9 - 1, y - 1.6, 2, 2);
                if (t > 4 && t < 14 && Math.sin(t * (6 + i) + sign * i * 4) > 0.94)
                {
                    g.setFill(Color.WHITE);
                    g.fillRect(sign * 8 - 3, y - 0.6, 6, 1.2);
                    g.fillRect(sign * 8 - 0.6, y - 3, 1.2, 6);
                }
            }
        double x = -31 * approach * (1 - ease(t / 4)) + 31 * departure * ease((t - 15) / 4);
        g.save();
        if (curb)
        {
            g.translate(5 * (1 - ease(t / 4) - ease((t - 15) / 4)), 18.5);
            g.scale(-0.67, 0.67);
        }
        else g.translate(x, 29);
        g.setFill(GOLD);
        g.fillRoundRect(-14, -5, 28, 10, 5, 5);
        g.setFill(BLACK);
        g.fillRoundRect(-13.5, -4.5, 27, 9, 4, 4);
        g.setFill(GLASS);
        for (int i = -8; i <= 8; i += 4)
        {
            g.fillRect(i - 1, -3.5, 3, 1);
            g.fillRect(i - 1, 2.5, 3, 1);
        }
        g.fillRect(6, -3, 2.5, 6);
        g.setFill(Color.WHITE);
        g.fillRect(12, -3, 2, 2);
        g.fillRect(12, 1, 2, 2);
        g.setFill(Color.RED);
        g.fillRect(-14, -3, 2, 2);
        g.fillRect(-14, 1, 2, 2);
        g.restore();
        for (int i = 0; i < 3; i++)
        {
            double u = (t - 4.1 - i * 2.6) / 3.4;
            if (u <= 0 || u >= 1) continue;
            double y = 10 + (1 - u) * (curb ? 6 : 13);
            double px = 0.65 * Math.sin(u * 23);
            g.setFill(i == 1 ? GOLD : BLACK);
            g.fillOval(px - 2, y - 2, 4, 5);
            g.setFill(Color.BISQUE);
            g.fillOval(px - 1.4, y - 2, 2.8, 2.8);
        }
        g.restore();
    }
}
