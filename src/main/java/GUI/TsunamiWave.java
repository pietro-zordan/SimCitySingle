package GUI;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javafx.geometry.Bounds;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.transform.Affine;

// Una stessa onda disegnata in due strisce. In mare scorre sotto gli scafi,
// a terra copre gli edifici ma lascia in primo piano le eventuali esplosioni.
final class TsunamiWave
{
    private static final double STEP = GridView.CELL_SIZE + 1;
    private static final double OFFSHORE = 140;
    private static final double MARGIN = 40;
    private static final double RETURN = 1.65;
    final Canvas land = strip();
    final Canvas sea = strip();
    private final Rectangle crop = new Rectangle();
    private final Affine tide = new Affine();
    private MapViewport viewport;
    private boolean horizontal, reverse;
    private int lines, depth;
    private double span, length;
    private Color deep, blue, cyan, mint, foam;
    private LinearGradient water;
    private final List<WaveDrift> debris = new ArrayList<>();
    private double phase;
    private double contactPhase;

    private static Canvas strip()
    {
        Canvas canvas = new Canvas();
        canvas.setManaged(false);
        canvas.setMouseTransparent(true);
        canvas.setVisible(false);
        return canvas;
    }

    void follow(MapViewport viewport)
    {
        this.viewport = viewport;
        sea.setClip(crop);
        sea.getTransforms().setAll(tide);
    }

    boolean horizontal() { return horizontal; }
    int line(int step) { return reverse ? lines - 1 - step : step; }
    double durationMillis() { return 500 * (1 + depth + RETURN); }

    void begin(String direction, int depth, double width, double height, double night)
    {
        debris.clear();
        phase = 0;
        this.depth = depth;
        horizontal = "UP".equals(direction) || "DOWN".equals(direction);
        reverse = "DOWN".equals(direction) || "RIGHT".equals(direction);
        span = horizontal ? width : height;
        length = horizontal ? height : width;
        lines = (int) Math.round(length / STEP);
        deep = Color.web("#005a9e").interpolate(Color.web("#081e49"), night);
        blue = Color.web("#008dce").interpolate(Color.web("#13518e"), night);
        cyan = Color.web("#00d1e5").interpolate(Color.web("#0088bc"), night);
        mint = Color.web("#63f3eb").interpolate(Color.web("#30ceda"), night);
        foam = Color.web("#f4ffff").interpolate(Color.web("#b6edff"), night);
        water = new LinearGradient(0, -OFFSHORE, 0, depth * STEP, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT), new Stop(0.35, blue.deriveColor(0, 1, 1, 0.6)),
                new Stop(0.58, deep.deriveColor(0, 1, 1, 0.86)), new Stop(1, blue));
        land.setWidth(span);
        land.setHeight(depth * STEP);
        land.getTransforms().setAll(horizontal
                ? new Affine(1, 0, 0, 0, reverse ? -1 : 1, reverse ? length : 0)
                : new Affine(0, reverse ? -1 : 1, reverse ? length : 0, 1, 0, 0));
        sea.setWidth(span + 2 * MARGIN);
        sea.setHeight(OFFSHORE + land.getHeight() + 8);
        land.setVisible(true);
    }

    // Lo zero è la battigia. Non inventare una costa se lo zoom ha tagliato il bordo.
    private void alignSea()
    {
        if (viewport == null) return;
        Bounds grid = viewport.fullIsland(sea.getParent());
        Bounds view = viewport.visibleIsland(sea.getParent(), grid);
        double scale = (horizontal ? grid.getWidth() : grid.getHeight()) / span;
        double edge = edge(grid);
        boolean visible = scale > 0 && view.getWidth() > 0 && view.getHeight() > 0
                && Math.abs(edge - edge(view)) < 0.1;
        sea.setVisible(visible);
        if (!visible) return;
        double start = horizontal ? grid.getMinX() : grid.getMinY();
        double from = ((horizontal ? view.getMinX() : view.getMinY()) - start) / scale;
        double to = ((horizontal ? view.getMaxX() : view.getMaxY()) - start) / scale;
        crop.setX(from < 0.1 ? 0 : from + MARGIN);
        crop.setWidth((to > span - 0.1 ? sea.getWidth() : to + MARGIN) - crop.getX());
        crop.setHeight(sea.getHeight());
        double across = start - MARGIN * scale;
        double inward = reverse ? -scale : scale;
        double origin = edge - OFFSHORE * inward;
        if (horizontal) tide.setToTransform(scale, 0, across, 0, inward, origin);
        else tide.setToTransform(0, inward, origin, scale, 0, across);
    }

    private double edge(Bounds bounds)
    {
        if (horizontal) return reverse ? bounds.getMaxY() : bounds.getMinY();
        return reverse ? bounds.getMaxX() : bounds.getMinX();
    }

    // Una fase dura mezzo secondo. Alla prima l'onda tocca gli scafi, poi avanza di una fila per fase.
    double front(double phase)
    {
        if (phase <= 1) return -0.82 - 2.64 * (1 - phase);
        if (phase <= 2)
        {
            double u = phase - 1;
            return -0.82 + u * (2.64 - 0.82 * u);
        }
        if (phase <= depth) return phase - 1;
        if (phase <= depth + 1)
        {
            double u = phase - depth;
            return depth - 1 + u + u * u * (1 - u);
        }
        double u = (phase - depth - 1) / RETURN;
        return depth - (depth + 1.8) * u * u * (3 - 2 * u);
    }

    double draw(double fraction, DayNightView day)
    {
        advance(fraction);
        if (day.getCityLife().isVisible())
        {
            var city = day.getCityLife();
            city.traffic.sweep(this);
            city.site.sweep(this, day.seconds());
            day.brigade().sweep(this, day.seconds());
        }
        double y = front(phase) * STEP;
        double back = Math.max(0, (phase - depth - 1) / RETURN);
        double alpha = Math.min(1, Math.min(phase * 2.6, (1 - back) * 3.2));
        alignSea();
        if (sea.isVisible()) paint(sea, y, phase, back, alpha);
        paint(land, y, phase, back, alpha);
        return phase;
    }

    void advance(double fraction)
    {
        double previous = phase;
        phase = fraction * (1 + depth + RETURN);
        // Se un frame salta l'inversione controlla comunque la massima estensione.
        contactPhase = previous < depth + 1 && phase > depth + 1 ? depth + 1 : phase;
    }

    private double reach(double y)
    {
        return Math.min(1, 0.34 + Math.abs(y - depth * STEP) / STEP);
    }

    // Confronta muso, fiancate e coda con la stessa cresta che viene disegnata.
    boolean touches(double x, double y, double heading, double halfLength, double halfWidth)
    {
        double along = horizontal ? x : y;
        double inside = horizontal ? y : x;
        if (reverse) inside = length - inside;
        if (inside < 0 || along < 0 || along > span) return false;
        double front = front(contactPhase) * STEP;
        if (front < -12 || inside > front + 18 + halfLength + halfWidth) return false;
        double angle = Math.toRadians(heading);
        double dx = horizontal ? Math.cos(angle) : Math.sin(angle);
        double dy = horizontal ? Math.sin(angle) : Math.cos(angle);
        double reach = reach(front);
        double back = Math.max(0, (contactPhase - depth - 1) / RETURN);
        double lip = 1 - Math.min(0.6, back * 1.8);
        for (int i = -1; i <= 1; i++)
        {
            for (int side = -1; side <= 1; side += 2)
            {
                double a = along + i * halfLength * dx - side * halfWidth * dy;
                double b = inside + (reverse ? -1 : 1) * (i * halfLength * dy + side * halfWidth * dx);
                if (b < 0 || b >= depth * STEP || a < 0 || a > span) continue;
                double rim = front - 3 * (1 - reach) + offset(a, contactPhase, reach);
                if (b <= rim + 4.5 * lip) return true;
            }
        }
        return false;
    }

    void carry(double x, double y, double angle, double opacity, Consumer<GraphicsContext> sprite)
    {
        double inside = horizontal ? y : x;
        debris.add(new WaveDrift(horizontal ? x : y, reverse ? length - inside : inside,
                angle, contactPhase, opacity, sprite));
    }

    int driftingCount() { return debris.size(); }

    void clear()
    {
        debris.clear();
        land.setVisible(false);
        sea.setVisible(false);
    }

    private void paint(Canvas canvas, double y, double t, double back, double alpha)
    {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
        if (canvas == land && y < -26 && debris.isEmpty()) return;
        g.save();
        if (canvas == sea) g.translate(MARGIN, OFFSHORE);
        g.setLineCap(StrokeLineCap.ROUND);
        double swell = 1 - Math.min(1, back * 3);
        double lip = 0.4 + 0.6 * swell;
        double reach = reach(y);
        y -= 3 * (1 - reach);
        // Il bordo è irregolare durante la corsa, poi si appiattisce sulle ultime case.
        g.setGlobalAlpha(alpha * (0.94 - back * 0.52));
        profile(g, y, t, reach);
        g.bezierCurveTo(span + 38, y - 28, span + 15, y - 62, span + 21, y - 91);
        g.lineTo(span - 4, -OFFSHORE);
        g.lineTo(4, -OFFSHORE);
        g.lineTo(-21, y - 91);
        g.bezierCurveTo(-15, y - 62, -38, y - 28, -24, y + offset(-24, t, reach));
        g.closePath();
        g.setFill(water);
        g.fill();
        g.save();
        g.clip();
        // La parete dell'onda ha le stesse fasce della costa, con un dorso più scuro.
        band(g, y - 22 * lip, t, reach, 49 * lip, deep, 0.86 * alpha);
        band(g, y - 18 * lip, t, reach, 36 * lip, blue, alpha);
        band(g, y - 10 * lip, t, reach, 23 * lip, cyan, alpha);
        band(g, y - 4 * lip, t, reach, 13 * lip, mint, alpha);
        currents(g, y, t, back, alpha);
        for (int i = 0; i < span / 50; i++)
        {
            double x = 20 + i * 49 + 7 * Math.cos(t * 2.8 + i);
            double ridge = y + offset(x, t, reach) - 25 - 8 * Math.cos(t * 3 + i * 5);
            g.setGlobalAlpha(alpha * (0.58 + 0.32 * Math.sin(i + t * 5)));
            g.setStroke(foam);
            g.setLineWidth(1.7);
            g.beginPath();
            g.moveTo(x - 9, ridge);
            g.quadraticCurveTo(x - 4, ridge + 5, x, ridge);
            g.quadraticCurveTo(x + 4, ridge + 5, x + 9, ridge);
            g.stroke();
        }
        g.restore();

        // Schiuma a festoni, bolle e gocce che ricadono nell'acqua.
        for (int i = -2; i * 10 < span + 22; i++)
        {
            double x = i * 10 + 3 * Math.sin(i * 3.8 + t * 2.4);
            double rim = y + offset(x, t, reach);
            double r = (7 + 1.7 * Math.sin(i * 2.4 - t * 3)) * lip;
            g.setGlobalAlpha(alpha);
            g.setFill(foam);
            g.fillOval(x - r * 1.25, rim - r, 2.5 * r, 1.65 * r);
            g.setFill(mint);
            g.fillOval(x - r, rim - 1.5 * r, 2 * r, 1.3 * r);
            double age = t * 1.4 + i * 0.618;
            age -= Math.floor(age);
            double jump = 4 * age * (1 - age);
            double drift = age * 10 * Math.sin(i * 2.1);
            double rise = jump * (11 + 6 * Math.cos(i * 3.6)) * swell;
            double size = (1.1 + jump * 1.6) * lip;
            g.setFill(foam);
            g.fillOval(x + drift - size, rim + rise, 2 * size, 2 * size);
            g.fillOval(x - 4, rim - r * (1.5 + jump), size, size);
        }
        for (WaveDrift vehicle : debris)
            vehicle.draw(g, t, depth + 1, depth * STEP, depth + 1 + RETURN, horizontal, reverse, foam, mint);
        g.restore();
    }

    private double offset(double x, double t, double reach)
    {
        double side = Math.max(0, Math.max(-x, x - span));
        return reach * (5.4 * Math.sin(x * 0.041 + t * 1.9) + 3.1 * Math.cos(x * 0.105 - t * 2.1))
                - side * side * 0.025;
    }

    private void profile(GraphicsContext g, double y, double t, double reach)
    {
        g.beginPath();
        g.moveTo(-24, y + offset(-24, t, reach));
        for (double x = -19; x < span + 24; x += 5)
            g.lineTo(x, y + offset(x, t, reach));
        g.lineTo(span + 24, y + offset(span + 24, t, reach));
    }

    private void band(GraphicsContext g, double y, double t, double reach, double width, Color color, double alpha)
    {
        profile(g, y, t, reach);
        g.setGlobalAlpha(alpha);
        g.setStroke(color);
        g.setLineWidth(width);
        g.stroke();
    }

    private void currents(GraphicsContext g, double y, double t, double back, double alpha)
    {
        // Le scie seguono la corrente e tornano al largo durante il riflusso.
        for (int i = 0; i < span / 6; i++)
        {
            double x = (i * 73.47) % span;
            double v = i * 0.38197 + 0.43 * Math.sin(i * 5.79) + t * 0.095;
            v -= Math.floor(v);
            double py = y - 11 - v * (y + OFFSHORE);
            double dx = 2.5 * Math.cos(i * 7.1 + t);
            double len = 4 + 10 * Math.abs(Math.sin(i * 8.3));
            g.setGlobalAlpha(alpha * (0.18 + 0.54 * (1 - v)));
            g.setStroke(i % 3 == 0 ? foam : mint);
            g.setLineWidth(i % 4 == 0 ? 2 : 1.2);
            if (i % 3 == 0) g.strokeLine(x, py, x + len, py);
            else g.strokeLine(x, py, x + dx, py - len * (1 + back));
        }
    }
}
