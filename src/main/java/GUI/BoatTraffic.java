package GUI;

import javafx.geometry.Bounds;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import util.DayCycle;

import java.util.Random;

// Lo scafo si muove indipendentemente dalla scia che rimane sul mare.
final class BoatTraffic extends Canvas
{
    enum Type { YACHT, SAIL, SPEEDBOAT }
    record Trip(Type type, double start, double duration, boolean vertical, boolean left, int direction) { }
    record Pose(double x, double y, double scale, double tilt) { }

    private static final Color INK = Color.web("#14334e");
    private static final Color SAIL = Color.web("#fff9e6");
    private static final Color SHADOW = Color.web("#b6d6e5");
    private static final Color GLASS = Color.web("#27648a");
    private static final Color RED = Color.web("#ff614b");
    private static final Color FOAM = Color.web("#e1ffff");
    private static final Color GOLD = Color.web("#ffe48b");
    private final long seed;
    private final CruiseShip cruise;
    private long day = -1;
    private Trip[] trips;
    final BoatWake trail = new BoatWake();
    private Trip current;
    private Trip swallowed;
    private double screenWidth, screenHeight, cell, offsetX, offsetY;
    private Bounds shore;

    BoatTraffic(long seed) { this(seed, null); }

    BoatTraffic(long seed, CruiseShip cruise)
    {
        this.cruise = cruise;
        this.seed = seed;
        setManaged(false);
        setMouseTransparent(true);
    }

    // Rotte e orari restano gli stessi dopo un ridimensionamento o una pausa.
    static Trip[] schedule(long seed, long day)
    {
        Random random = new Random(seed + 65537 * day);
        int way = random.nextBoolean() ? 1 : -1;
        boolean left = random.nextBoolean();
        return new Trip[]{
                new Trip(Type.YACHT, 6 + random.nextDouble(4), 42, false, false, way),
                new Trip(Type.SPEEDBOAT, 60 + random.nextDouble(6), 19, true, left, -way),
                new Trip(Type.SAIL, 101 + random.nextDouble(6), 51, false, false, -way),
                new Trip(Type.SPEEDBOAT, 162 + random.nextDouble(4), 23, false, false, way),
                new Trip(Type.YACHT, 194 + random.nextDouble(3), 34, true, !left, way),
                new Trip(Type.SAIL, 233 + random.nextDouble(3), 47, false, false, way),
                new Trip(Type.SPEEDBOAT, 284 + random.nextDouble(1), 14, true, left, -way)
        };
    }

    // Si usa il tratto di mare realmente disponibile, anche dopo lo zoom.
    static Pose position(Trip trip, double w, double h, Bounds coast, double progress, double cellSize)
    {
        double channel = h - coast.getMaxY();
        if (trip.vertical) channel = trip.left ? coast.getMinX() : w - coast.getMaxX();
        // Una casella per la lunghezza dello scafo. La scia resta indipendente.
        double hullLength = trip.type == Type.SAIL ? 50 : trip.vertical ? 64 : 62;
        double scale = cellSize / hullLength;
        scale = Math.min(scale, channel / (trip.vertical ? 150 : 185));
        double length = trip.vertical ? h : w;
        double path = length + 300 * scale;
        double along = path * progress - 150 * scale;
        if (trip.direction < 0) along = length - along;

        double phase = progress * 2 * Math.PI;
        double bend = Math.min(channel * 0.09, 32 * scale);
        double drift = bend * Math.sin(phase);
        double tilt = Math.toDegrees(Math.atan2(2 * Math.PI * bend * Math.cos(phase), path));
        if (trip.vertical)
        {
            // Si avvicina al largo prima e dopo il pannello dei comandi.
            double curve = Math.min(118 * scale, channel * 0.32);
            double arc = 0.5 - 0.5 * Math.cos(phase);
            double distance = channel * 0.12 + curve * arc * arc;
            double slope = 2 * Math.PI * curve * arc * Math.sin(phase);
            double heading = Math.toDegrees(Math.atan2(slope, path));
            if (trip.left) return new Pose(distance, along, scale, -heading);
            return new Pose(w - distance, along, scale, heading);
        }
        return new Pose(along, coast.getMaxY() + channel * 0.67 + drift, scale, tilt);
    }

    private Pose course(Trip trip, double w, double h, Bounds coast, double progress, double cellSize)
    {
        Pose boat = position(trip, w, h, coast, progress, cellSize);
        return cruise == null ? boat : cruise.pass(trip, boat);
    }

    Trip passingTrip()
    {
        if (current == null || !isVisible()) return null;
        var pos = center();
        if (pos.getX() < 20 || pos.getX() > screenWidth - 20
                || pos.getY() < 16 || pos.getY() > screenHeight - 16) return null;
        return current;
    }

    javafx.geometry.Point2D center()
    {
        return new javafx.geometry.Point2D(getLayoutX() + offsetX, getLayoutY() + offsetY);
    }

    boolean devour(Trip trip)
    {
        if (trip == null || trip != current) return false;
        swallowed = trip;
        current = null;
        setVisible(false);
        return true;
    }

    // Tra due disegni cambiano solo le coordinate del nodo JavaFX.
    void move(double time)
    {
        if (current == null) return;
        double elapsed = time - day * DayCycle.SECONDS - current.start;
        Pose p = course(current, screenWidth, screenHeight, shore, elapsed / current.duration, cell);
        relocate(p.x - offsetX, p.y - offsetY);
    }

    void draw(double w, double h, Bounds coast, double cellSize, double time, double lights, double snow, double clouds)
    {
        long today = (long) (time / DayCycle.SECONDS);
        if (today != day)
        {
            day = today;
            trips = schedule(seed, day);
        }
        for (Trip trip : trips)
        {
            double progress = (time % DayCycle.SECONDS - trip.start) / trip.duration;
            if (trip == swallowed || progress < 0 || progress >= 1) continue;
            Pose p = course(trip, w, h, coast, progress, cellSize);
            if (p.scale <= 0) break;
            if (trip != current || w != screenWidth || h != screenHeight || !coast.equals(shore)) trail.reset();
            current = trip;
            shore = coast;
            screenWidth = w;
            screenHeight = h;
            cell = cellSize;
            setVisible(true);
            double length = Math.ceil(112 * p.scale);
            double width = Math.ceil((trip.vertical ? 164 : 104) * p.scale);
            setWidth(trip.vertical ? width : length);
            setHeight(trip.vertical ? length : width);
            double front = (trip.direction > 0 ? 64 : 48) * p.scale;
            double x = trip.vertical ? width / 2 : front;
            double y = trip.vertical ? front : 63 * p.scale;
            offsetX = x;
            offsetY = y;
            relocate(p.x - x, p.y - y);
            double stern = (trip.type == Type.SAIL ? 18 : 26) * p.scale * trip.direction;
            double power = trip.type == Type.SPEEDBOAT ? 1 : trip.type == Type.SAIL ? 0.56 : 0.78;
            trail.update(time, p.x - (trip.vertical ? 0 : stern), p.y - (trip.vertical ? stern : 0),
                    trip.vertical, p.scale, power);
            GraphicsContext g = getGraphicsContext2D();
            g.clearRect(0, 0, getWidth(), getHeight());
            g.save();
            g.translate(x, y);
            if (trip.vertical) g.rotate(90);
            if (trip.vertical && trip.direction < 0) g.rotate(180);
            g.scale(trip.vertical ? p.scale : p.scale * trip.direction, p.scale);
            g.rotate(trip.vertical ? trip.direction * p.tilt : p.tilt);
            g.setLineCap(StrokeLineCap.ROUND);
            g.setGlobalAlpha(1 - 0.25 * Math.max(snow, clouds));
            wake(g, trip, time);
            if (trip.vertical) deck(g, trip.type, lights);
            else
            {
                g.rotate(2.4 * Math.sin(time * 1.85));
                if (trip.type == Type.SAIL) sail(g, time, lights);
                else hull(g, trip.type, lights);
            }
            g.restore();
            return;
        }
        current = null;
        setVisible(false);
        trail.fade(time);
    }

    private void wake(GraphicsContext g, Trip trip, double time)
    {
        boolean fast = trip.type == Type.SPEEDBOAT;
        double opacity = g.getGlobalAlpha();
        g.setFill(FOAM);
        for (int i = 0; i < 10; i++)
        {
            double age = (time * 2 + i / 10.0) % 1;
            double spread = (i % 2 == 0 ? -1 : 1) * (2 + 5 * age);
            g.setGlobalAlpha(opacity * (1 - age) * 0.92);
            double x = (trip.type == Type.SAIL ? -18 : -24) - age * (fast ? 26 : 17);
            g.fillOval(x, spread + Math.sin(i + time * 3), 7, 2);
        }
        if (!trip.vertical)
        {
            for (int j = 0; j < 11; j++)
            {
                g.setFill(j < 3 ? INK : SAIL);
                g.setGlobalAlpha(opacity * (0.44 - 0.035 * j));
                double width = 32 - 2.4 * j;
                g.fillRect(-width / 2 + 3 * Math.sin(time * 3 + j), 4 + j * 2.1, width, 1.4);
            }
        }
        g.setGlobalAlpha(opacity);
    }

    // Di fianco si distinguono i due ponti dello yacht e il parabrezza del motoscafo.
    private void hull(GraphicsContext g, Type type, double lights)
    {
        boolean yacht = type == Type.YACHT;
        g.setLineWidth(2);
        g.setStroke(INK);
        g.setFill(yacht ? SAIL : RED);
        g.beginPath();
        g.moveTo(-29, -11);
        g.quadraticCurveTo(10, -9, 33, -16);
        g.quadraticCurveTo(26, -3, 18, 0);
        g.lineTo(-24, 0);
        g.closePath();
        g.fill();
        g.stroke();
        g.setStroke(yacht ? GLASS : SAIL);
        g.strokeLine(-24, -4, 19, -6);
        g.setStroke(INK);
        g.setFill(GLASS.interpolate(GOLD, lights));
        g.fillPolygon(new double[]{-15, -7, 6, 17}, new double[]{-11, -21, -21, -12}, 4);
        g.strokePolygon(new double[]{-15, -7, 6, 17}, new double[]{-11, -21, -21, -12}, 4);
        g.setStroke(SAIL);
        g.strokeLine(0, -21, 3, -12);
        g.strokeLine(-23, -11, 17, -12);
        if (yacht)
        {
            g.setStroke(INK);
            g.strokeLine(-4, -23, -4, -34);
            g.setFill(SAIL);
            g.fillRoundRect(-13, -26, 22, 6, 5, 5);
            g.strokeRoundRect(-13, -26, 22, 6, 5, 5);
            g.setFill(RED);
            g.fillPolygon(new double[]{-5, -15, -5}, new double[]{-34, -32, -29}, 3);
            g.setFill(lights > 0.4 ? GOLD : INK);
            for (int i = 0; i < 4; i++) g.fillOval(-16 + i * 7, -9, 3, 3);
        }
        g.setFill(FOAM);
        g.fillOval(-30, -1, 53, 2.4);
    }

    // Sui lati si vede la coperta dall'alto con prua, cabina e luci di via.
    static void deck(GraphicsContext g, Type type, double lights)
    {
        boolean yacht = type == Type.YACHT;
        g.setLineWidth(2);
        g.setStroke(INK);
        g.setFill(yacht ? SAIL : RED);
        g.beginPath();
        g.moveTo(-27, -10);
        g.quadraticCurveTo(17, -15, 33, 0);
        g.quadraticCurveTo(17, 15, -27, 10);
        g.closePath();
        g.fill();
        g.stroke();
        g.setFill(GLASS.interpolate(GOLD, lights * 0.83));
        g.fillRoundRect(-20, -8, 32, 16, 9, 9);
        g.setFill(SAIL);
        if (yacht) g.fillRoundRect(-13, -6, 18, 12, 4, 4);
        else g.fillRoundRect(-12, -6, 6, 12, 4, 4);
        g.fillRect(13, -1, 12, 2);
        g.setFill(INK);
        g.fillRoundRect(-31, -5, 8, 10, 3, 3);
        if (lights > 0.2)
        {
            g.setFill(Color.LIGHTGREEN);
            g.fillOval(4, 7, 4, 4);
            g.setFill(RED);
            g.fillOval(4, -11, 4, 4);
        }
    }

    private void sail(GraphicsContext g, double time, double lights)
    {
        g.setFill(INK);
        g.fillPolygon(new double[]{-24, 26, 15, -17}, new double[]{-9, -11, 1, 1}, 4);
        g.setFill(RED);
        g.fillPolygon(new double[]{-20, 20, 16, -16}, new double[]{-5, -6, -2, -2}, 4);
        g.setFill(SAIL);
        g.fillRoundRect(-21, -11, 44, 3, 2, 2);
        g.setFill(INK);
        g.fillRect(-3, -49, 1.8, 39);
        g.setFill(SAIL);
        g.beginPath();
        g.moveTo(-5, -46);
        g.quadraticCurveTo(-11, -25, -22, -14);
        g.lineTo(-5, -14);
        g.closePath();
        g.fill();
        g.setFill(SHADOW);
        g.fillPolygon(new double[]{1, 1, 20}, new double[]{-42, -14, -15}, 3);
        g.setFill(RED);
        g.fillPolygon(new double[]{-2, -14, -2}, new double[]{-49, -47 + Math.sin(time * 6), -44}, 3);
        g.setFill(FOAM);
        g.fillOval(-20, -1, 37, 2.5);
        if (lights > 0.15)
        {
            g.setFill(GOLD);
            g.fillOval(-4, -51, 4, 4);
        }
    }

}
