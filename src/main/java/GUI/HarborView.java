package GUI;

import javafx.geometry.Bounds;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

import java.util.TreeMap;

// I pontili sono fissi sulla costa. Un solo piccolo canvas mobile segue la nave in servizio.
final class HarborView extends Pane
{
    enum Side { NORTH, EAST, SOUTH, WEST }

    // Coordinate lungo la costa e distanza dalla terra, espresse in pixel.
    record Berth(Side side, double x, double y, double unit)
    {
        double heading() { return side.ordinal() * 90; }

        double before(double w, double h)
        {
            return switch (side)
            {
                case NORTH -> x;
                case EAST -> y;
                case SOUTH -> w - x;
                case WEST -> h - y;
            };
        }

        double after(double w, double h)
        {
            return (side == Side.NORTH || side == Side.SOUTH ? w : h) - before(w, h);
        }
    }

    record Motion(double along, double offshore, double angle, double wake, boolean moored) { }

    private static final Color WOOD = Color.web("#b46c3c");
    private static final Color OAK = Color.web("#edb578");
    private static final Color ROPE = Color.web("#fff1bd");
    private static final Color INK = Color.web("#15364b");
    private static final Color RED = Color.web("#eb593c");
    private static final Color[] CONTAINERS = {RED, Color.web("#ffd16b"), Color.web("#40b7ac")};
    private static final double VISIT = 28;
    private final TreeMap<Integer, Pier> piers = new TreeMap<>();
    private BoatWake trail = new BoatWake();
    private BoatWake fading = new BoatWake();
    private double seaWidth, seaHeight;
    private final Canvas ship = new Canvas();
    private Pier destination;
    private int previous = -1;
    private int visit;
    private int vessel;
    private double started;
    private double width, height, step;

    HarborView()
    {
        setManaged(false);
        setMouseTransparent(true);
        ship.setManaged(false);
        ship.setVisible(false);
        getChildren().addAll(fading, trail, ship);
    }

    boolean hasPorts() { return !piers.isEmpty(); }

    void reset(double width, double height, double step)
    {
        this.width = width;
        this.height = height;
        this.step = step;
        piers.clear();
        destination = null;
        previous = -1;
        visit = 0;
        ship.setVisible(false);
        trail.reset();
        fading.reset();
        getChildren().setAll(fading, trail, ship);
    }

    void updateCell(int row, int col, boolean port)
    {
        int id = row * (int) Math.round(width / step) + col;
        if (port)
        {
            if (piers.containsKey(id)) return;
            Pier pier = new Pier(row, col);
            piers.put(id, pier);
            getChildren().add(0, pier);
        }
        else
        {
            Pier removed = piers.remove(id);
            if (removed == null) return;
            getChildren().remove(removed);
            if (destination == removed)
            {
                destination = null;
                trail.reset();
                ship.setVisible(false);
            }
            if (piers.isEmpty())
            {
                visit = 0;
                fading.reset();
            }
        }
    }

    // La costa vera deve essere visibile. Gli spigoli usano un solo pontile, rivolto di lato.
    static Berth berth(int row, int col, double width, double height, double step,
                       Bounds grid, Bounds view, double screenHeight)
    {
        double scale = grid.getWidth() / width;
        double unit = GridView.CELL_SIZE * scale;
        double x = grid.getMinX() + (col * step + GridView.CELL_SIZE / 2.0) * scale;
        double y = grid.getMinY() + (row * step + GridView.CELL_SIZE / 2.0) * scale;
        if (!view.contains(x, y)) return null;
        if (col == 0 && Math.abs(grid.getMinX() - view.getMinX()) < 0.1)
            return new Berth(Side.WEST, grid.getMinX(), y, unit);
        if (col == Math.round(width / step) - 1 && Math.abs(grid.getMaxX() - view.getMaxX()) < 0.1)
            return new Berth(Side.EAST, grid.getMaxX(), y, unit);
        if (row == 0 && Math.abs(grid.getMinY() - view.getMinY()) < 0.1)
            return new Berth(Side.NORTH, x, grid.getMinY(), Math.min(unit, grid.getMinY() * 0.94));
        if (row == Math.round(height / step) - 1 && Math.abs(grid.getMaxY() - view.getMaxY()) < 0.1)
            return new Berth(Side.SOUTH, x, grid.getMaxY(), Math.min(unit, (screenHeight - grid.getMaxY()) * 0.94));
        return null;
    }

    void draw(double w, double h, Bounds grid, Bounds view, double time, double lights, double snow)
    {
        if (piers.isEmpty()) return;
        if (w != seaWidth || h != seaHeight)
        {
            trail.reset();
            fading.reset();
        }
        fading.fade(time);
        seaWidth = w;
        seaHeight = h;
        for (Pier pier : piers.values())
        {
            Berth dock = berth(pier.row, pier.col, width, height, step, grid, view, h);
            pier.dock = dock;
            pier.setVisible(dock != null && dock.unit > 0);
            if (pier.isVisible()) pier.paint(lights, snow);
        }
        if (destination == null || !destination.isVisible() || time - started >= VISIT)
        {
            if (destination != null && time - started >= VISIT)
            {
                visit++;
                // La scia in uscita si esaurisce mentre la nuova nave entra dall'altro lato.
                BoatWake next = fading;
                fading = trail;
                fading.fade(time);
                trail = next;
            }
            destination = null;
            trail.reset();
            ship.setVisible(false);
            // Alterna gli scali visibili senza spostare la nave se si aggiunge un altro porto.
            for (int i = 0; i < piers.size(); i++)
            {
                Integer id = piers.higherKey(previous);
                previous = id == null ? piers.firstKey() : id;
                if (!piers.get(previous).isVisible()) continue;
                destination = piers.get(previous);
                // Anche con un numero pari di scali, ogni porto riceve sia merci che diportisti.
                vessel = visit + (piers.size() % 2 == 0 ? visit / piers.size() : 0);
                started = time;
                break;
            }
        }
        if (destination == null) return;
        Berth dock = destination.dock;
        Motion motion = motion(dock, w, h, time - started);
        drawShip(dock, motion, time, lights);
    }

    // L'ultimo tratto è parallelo al molo. La velocità scende a zero e la scia si esaurisce.
    static Motion motion(Berth dock, double w, double h, double elapsed)
    {
        double u = Math.max(0, Math.max((10 - elapsed) / 10, (elapsed - 18) / 10));
        boolean arrival = elapsed < 10;
        double distance = (arrival ? dock.before(w, h) : dock.after(w, h)) + 2 * dock.unit;
        double along = distance * u * u * (arrival ? -1 : 1);
        double t = Math.min(1, Math.abs(along) / (6 * dock.unit));
        double bend = 0.62;
        if (dock.side == Side.NORTH) bend = Math.max(0, Math.min(bend, dock.y / dock.unit - 1.16));
        double lateral = bend * t * t * (3 - 2 * t);
        double angle = Math.toDegrees(Math.atan(bend * t * (1 - t))) * (arrival ? 1 : -1);
        return new Motion(along, (0.82 + lateral) * dock.unit, angle, Math.min(1, u * 2.5), u == 0);
    }

    private static final class Pier extends Canvas
    {
        final int row, col;
        Berth dock;
        int lastLight = -1, lastSnow = -1;
        double lastUnit;

        Pier(int row, int col)
        {
            this.row = row;
            this.col = col;
            setManaged(false);
        }

        void paint(double lights, double snow)
        {
            double extent = Math.ceil(1.48 * dock.unit);
            relocate(dock.x - extent / 2, dock.y - extent / 2);
            setRotate(dock.heading());
            int night = (int) Math.round(lights * 8);
            int frost = (int) Math.round(snow * 6);
            if (lastUnit == dock.unit && lastLight == night && lastSnow == frost) return;
            lastLight = night;
            lastSnow = frost;
            lastUnit = dock.unit;
            setWidth(extent);
            setHeight(extent);
            GraphicsContext g = getGraphicsContext2D();
            g.clearRect(0, 0, extent, extent);
            g.save();
            g.translate(extent / 2, extent / 2);
            g.scale(dock.unit / 30, dock.unit / 30);
            g.setFill(Color.rgb(1, 41, 68, 0.35));
            g.fillRoundRect(-10, -14, 23, 8, 3, 3);
            g.setFill(INK);
            g.fillRect(-5, -12, 10, 13);
            g.fillRoundRect(-11, -16, 22, 7, 2, 2);
            Color plank = OAK.interpolate(INK, 0.38 * lights).interpolate(Color.WHITE, 0.75 * snow);
            for (int i = 0; i < 4; i++)
            {
                g.setFill(i % 2 == 0 ? plank : plank.interpolate(WOOD, 0.24));
                g.fillRect(-4, -10 + i * 2.7, 8, 2.35);
            }
            for (int i = 0; i < 7; i++)
            {
                g.setFill(i % 2 == 0 ? plank : plank.interpolate(WOOD, 0.24));
                g.fillRect(-10 + 2.9 * i, -15, 2.55, 5);
            }
            for (int sign : new int[]{-1, 1})
            {
                g.setFill(INK);
                g.fillOval(sign * 9 - 2, -17, 4, 4);
                g.fillOval(sign * 4 - 1.5, -5, 3, 3);
                g.setFill(ROPE);
                g.fillOval(sign * 4 - 0.8, -4.5, 1.6, 1.6);
                if (lights > 0)
                {
                    g.setFill(Color.rgb(255, 211, 118, 0.24 * lights));
                    g.fillOval(sign * 9 - 5, -20, 10, 10);
                }
                g.setFill(Color.web("#ffbe4a").interpolate(Color.WHITE, lights));
                g.fillOval(sign * 9 - 1.1, -16.3, 2.2, 2.2);
            }
            g.restore();
        }
    }

    void moveShip(double time)
    {
        if (destination == null || !ship.isVisible()) return;
        Berth dock = destination.dock;
        positionShip(dock, motion(dock, seaWidth, seaHeight, time - started));
    }

    private void positionShip(Berth dock, Motion motion)
    {
        double angle = Math.toRadians(dock.heading());
        double x = dock.x + motion.along * Math.cos(angle) + motion.offshore * Math.sin(angle);
        double y = dock.y + motion.along * Math.sin(angle) - motion.offshore * Math.cos(angle);
        ship.relocate(x - ship.getWidth() / 2, y - ship.getHeight() / 2);
    }

    // Lo scafo si orienta lungo la traiettoria, con cime tese solo durante la sosta.
    private void drawShip(Berth dock, Motion motion, double time, double lights)
    {
        double scale = dock.unit / 30;
        double size = Math.ceil(94 * scale);
        ship.setWidth(size);
        ship.setHeight(size);
        positionShip(dock, motion);
        double heading = Math.toRadians(dock.heading());
        double sternX = ship.getLayoutX() + size / 2 - 16 * scale * Math.cos(heading);
        double sternY = ship.getLayoutY() + size / 2 - 16 * scale * Math.sin(heading);
        boolean vertical = dock.side == Side.EAST || dock.side == Side.WEST;
        trail.update(time, sternX, sternY, vertical, scale * 0.74, motion.wake);
        ship.setRotate(dock.heading());
        ship.setVisible(true);
        GraphicsContext g = ship.getGraphicsContext2D();
        g.clearRect(0, 0, size, size);
        g.save();
        g.translate(size / 2, size / 2);
        g.scale(scale, scale);
        g.setLineCap(StrokeLineCap.ROUND);
        double bob = 0.45 * Math.sin(2.2 * time);
        if (motion.moored)
        {
            g.setStroke(INK);
            g.setLineWidth(1.6);
            for (int i : new int[]{-1, 1}) g.strokeLine(i * 9, 9.6, i * 12, 4 + bob);
            g.setStroke(ROPE);
            g.setLineWidth(0.8);
            for (int i : new int[]{-1, 1}) g.strokeLine(i * 9, 9.6, i * 12, 4 + bob);
        }
        g.translate(0, bob);
        g.rotate(motion.angle);
        g.setFill(Color.rgb(3, 45, 70, 0.37));
        g.fillOval(-18, -5, 37, 14);
        g.setLineWidth(1.3);
        g.setStroke(Color.rgb(229, 255, 255, 0.55 * motion.wake));
        for (int i = 0; i < 8; i++)
        {
            double age = (time * 1.8 + i / 8.0) % 1;
            double offset = (i % 2 == 0 ? -1 : 1) * (3 + age * 8);
            g.strokeLine(-12 - 18 * age, offset, -16 - 18 * age, offset * 1.12);
        }
        if (vessel % 2 == 0) cargo(g, lights);
        else
        {
            g.scale(0.48, 0.48);
            BoatTraffic.deck(g, vessel % 6 == 3 ? BoatTraffic.Type.SPEEDBOAT : BoatTraffic.Type.YACHT, lights);
            if (vessel % 6 == 5)
            {
                g.setFill(Color.web("#ffedc9"));
                g.fillPolygon(new double[]{-19, 9, 3}, new double[]{-12, 0, 9}, 3);
                g.setStroke(INK);
                g.setLineWidth(1.7);
                g.strokeLine(-19, -12, 9, 0);
                g.setFill(RED);
                g.fillOval(3, -3, 5, 5);
            }
        }
        g.restore();
    }

    // Portacontainer vista dall'alto con plancia a poppa, boccaporti e luci di via.
    private void cargo(GraphicsContext g, double lights)
    {
        g.setFill(INK);
        g.beginPath();
        g.moveTo(-19, -7);
        g.lineTo(11, -7);
        g.quadraticCurveTo(18, -6, 22, 0);
        g.quadraticCurveTo(18, 6, 11, 7);
        g.lineTo(-19, 7);
        g.closePath();
        g.fill();
        g.setFill(RED);
        g.fillRoundRect(-18, -6, 31, 12, 3, 3);
        g.setFill(Color.web("#486578"));
        g.fillRect(-16, -5, 28, 10);
        g.setFill(Color.WHITE);
        g.fillRoundRect(-16, -5, 6, 10, 2, 2);
        g.setFill(INK.interpolate(ROPE, lights));
        g.fillRect(-13, -4, 2, 8);
        for (int i = 0; i < 3; i++)
        {
            for (int j = 0; j < 2; j++)
            {
                g.setFill(CONTAINERS[(i + 2 * j) % 3]);
                g.fillRect(-9 + i * 7, -4.5 + j * 5, 6, 4);
                g.setFill(Color.rgb(255, 255, 255, 0.55));
                g.fillRect(-9 + i * 7, -4.5 + j * 5, 6, 0.9);
            }
        }
        g.setFill(ROPE);
        g.fillOval(15, -1.3, 2.6, 2.6);
        g.setFill(Color.LIGHTGREEN);
        g.fillOval(10, 5, 2, 2);
        g.setFill(RED);
        g.fillOval(10, -7, 2, 2);
    }
}
