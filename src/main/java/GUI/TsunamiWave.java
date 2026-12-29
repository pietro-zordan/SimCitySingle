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
import javafx.scene.paint.Paint;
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
    private static final double MARGIN = 70;
    private static final double RETURN = 2.05;
    final Canvas land = strip();
    final Canvas sea = strip();
    private final Rectangle crop = new Rectangle();
    private final Affine tide = new Affine();
    private MapViewport viewport;
    private boolean horizontal, reverse;
    private int lines, depth;
    private double span, length;
    private Color mint, foam;
    private LinearGradient water;
    private Paint trough, face, crest, curl;
    private final List<WaveDrift> debris = new ArrayList<>();
    private double phase;
    private double contactPhase;
    private long previousFrame;
    private double elapsedMillis;
    private double frameBudget;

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
        previousFrame = -1;
        elapsedMillis = 0;
        frameBudget = 42;
        this.depth = depth;
        horizontal = "UP".equals(direction) || "DOWN".equals(direction);
        reverse = "DOWN".equals(direction) || "RIGHT".equals(direction);
        span = horizontal ? width : height;
        length = horizontal ? height : width;
        lines = (int) Math.round(length / STEP);
        Color deep = Color.web("#005a9e").interpolate(Color.web("#081e49"), night);
        Color blue = Color.web("#008dce").interpolate(Color.web("#13518e"), night);
        Color cyan = Color.web("#00d1e5").interpolate(Color.web("#0088bc"), night);
        mint = Color.web("#63f3eb").interpolate(Color.web("#30ceda"), night);
        foam = Color.web("#f4ffff").interpolate(Color.web("#b6edff"), night);
        trough = feather(deep);
        face = feather(blue);
        crest = feather(cyan);
        curl = feather(mint);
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

    // Lo spessore dell'onda sfuma nel mare aperto su entrambi i lati dell'isola.
    private LinearGradient feather(Color color)
    {
        double f = MARGIN / (span + 2 * MARGIN);
        Color clear = color.deriveColor(0, 1, 1, 0);
        return new LinearGradient(-MARGIN, 0, span + MARGIN, 0, false, CycleMethod.NO_CYCLE,
                new Stop(0, clear), new Stop(f, color), new Stop(1 - f, color), new Stop(1, clear));
    }

    private static double smooth(double u)
    {
        u = Math.max(0, Math.min(1, u));
        return u * u * (3 - 2 * u);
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
        // Il riflusso parte da fermo. Nessun cambio istantaneo di velocità alla cresta.
        double u = (phase - depth - 1) / RETURN;
        return depth - (depth + 1.8) * smooth(u);
    }

    // Un impulso in ritardo non deve fare saltare la cresta di una fila intera.
    // Scafi, edifici e detriti seguono tutti lo stesso tempo visivo.
    double frameFraction(long now)
    {
        if (previousFrame >= 0)
        {
            double delta = Math.max(0, now - previousFrame) / 1_000_000.0;
            elapsedMillis += Math.min(frameBudget, delta);
            // Se il rendering è costantemente lento, segui la frequenza effettiva.
            // Un singolo ritardo invece incide solo sul fotogramma corrente.
            frameBudget += 0.25 * (Math.max(42, Math.min(90, delta * 1.25)) - frameBudget);
        }
        previousFrame = now;
        return Math.min(1, elapsedMillis / durationMillis());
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
        double alpha = smooth(phase * 2.25) * smooth((1 - back) * 2.55);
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
        return 0.34 + 0.66 * smooth((depth * STEP - y) / STEP);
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
        double lip = 1 - 0.6 * smooth(back * 2.4);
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
        if (canvas == land && y < -36 && debris.isEmpty()) return;
        g.save();
        if (canvas == sea) g.translate(MARGIN, OFFSHORE);
        g.setLineCap(StrokeLineCap.ROUND);
        double swell = 1 - smooth(back * 2.4);
        double lip = 0.4 + 0.6 * swell;
        double reach = reach(y);
        y -= 3 * (1 - reach);
        // Sagoma unica dal largo alla città. Il dorso non si restringe con la distanza.
        g.save();
        profile(g, y, t, reach);
        g.lineTo(span + MARGIN, -OFFSHORE);
        g.lineTo(-MARGIN, -OFFSHORE);
        g.closePath();
        g.clip();
        double body = alpha * (0.94 - smooth(back) * 0.52);
        g.setGlobalAlpha(body);
        g.setFill(water);
        g.fillRect(0, -OFFSHORE, span, OFFSHORE + depth * STEP + 10);
        if (canvas == sea)
        {
            // Le strisce sono adiacenti e sfumano solo fuori dalla griglia.
            for (int d = 0; d < MARGIN; d += 2)
            {
                g.setGlobalAlpha(body * smooth(1 - (d + 1) / MARGIN));
                g.fillRect(-d - 2, -OFFSHORE, 2, sea.getHeight());
                g.fillRect(span + d, -OFFSHORE, 2, sea.getHeight());
            }
        }
        // La parete dell'onda ha le stesse fasce della costa, con un dorso più scuro.
        band(g, y - 22 * lip, t, reach, 49 * lip, trough, 0.86 * alpha);
        band(g, y - 18 * lip, t, reach, 36 * lip, face, alpha);
        band(g, y - 10 * lip, t, reach, 23 * lip, crest, alpha);
        band(g, y - 4 * lip, t, reach, 13 * lip, curl, alpha);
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
        for (int i = -6; i * 10 < span + 62; i++)
        {
            double x = i * 10 + 3 * Math.sin(i * 3.8 + t * 2.4);
            double rim = y + offset(x, t, reach);
            double edge = smooth(1 - Math.max(0, Math.max(-x, x - span)) / MARGIN);
            double r = (7 + 1.7 * Math.sin(i * 2.4 - t * 3)) * lip * (0.6 + 0.4 * edge);
            g.setGlobalAlpha(alpha * edge);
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
            g.setGlobalAlpha(alpha * edge * jump);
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
                - 31 * smooth(side / MARGIN);
    }

    private void profile(GraphicsContext g, double y, double t, double reach)
    {
        g.beginPath();
        g.moveTo(-MARGIN, y + offset(-MARGIN, t, reach));
        for (double x = 5 - MARGIN; x < span + MARGIN; x += 5)
            g.lineTo(x, y + offset(x, t, reach));
        g.lineTo(span + MARGIN, y + offset(span + MARGIN, t, reach));
    }

    private void band(GraphicsContext g, double y, double t, double reach, double width, Paint color, double alpha)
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
            g.setGlobalAlpha(alpha * smooth(v * 9) * smooth((1 - v) * 6) * (0.18 + 0.54 * (1 - v)));
            g.setStroke(i % 3 == 0 ? foam : mint);
            g.setLineWidth(i % 4 == 0 ? 2 : 1.2);
            if (i % 3 == 0) g.strokeLine(x, py, x + len, py);
            else g.strokeLine(x, py, x + dx, py - len * (1 + back));
        }
    }
}
