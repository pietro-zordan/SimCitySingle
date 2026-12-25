package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

import java.util.ArrayDeque;

// La schiuma resta dove è passata la poppa. Si aggiorna solo una striscia di mare.
final class BoatWake extends Canvas
{
    private static final double LIFE = 2.8;
    private static final Color FOAM = Color.web("#dcffff");
    private record Trace(double x, double y, double time, double power) { }
    private final ArrayDeque<Trace> trail = new ArrayDeque<>();
    private double lastFrame = -1;
    private double scale;
    private boolean vertical;

    BoatWake()
    {
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
    }

    void reset()
    {
        trail.clear();
        lastFrame = -1;
        setVisible(false);
    }

    void fade(double time)
    {
        if (!trail.isEmpty()) update(time, 0, 0, vertical, scale, 0);
    }

    void update(double time, double x, double y, boolean vertical, double scale, double power)
    {
        if (this.vertical != vertical)
        {
            setWidth(0);
            setHeight(0);
            reset();
        }
        if (time < lastFrame || this.scale != scale) reset();
        if (time - lastFrame < 0.065) return;
        lastFrame = time;
        this.vertical = vertical;
        this.scale = scale;
        while (!trail.isEmpty() && time - trail.getFirst().time >= LIFE) trail.removeFirst();
        Trace last = trail.peekLast();
        if (power > 0)
        {
            // Evita una linea attraverso la città se si sposta la finestra o cambia il porto.
            if (last != null && (time - last.time > 0.35 || Math.hypot(x - last.x, y - last.y) > 60))
                trail.clear();
            trail.addLast(new Trace(x, y, time, power));
        }
        setVisible(trail.size() >= 2);
        if (!isVisible()) return;

        double pad = Math.ceil(28 * scale + 4);
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (Trace p : trail)
        {
            minX = Math.min(minX, p.x);
            minY = Math.min(minY, p.y);
            maxX = Math.max(maxX, p.x);
            maxY = Math.max(maxY, p.y);
        }
        double left = Math.floor(minX - pad), top = Math.floor(minY - pad);
        // Riusa la superficie anche durante le accelerazioni.
        if (getWidth() < maxX + pad - left) setWidth(64 * Math.ceil((maxX + pad - left) / 64));
        if (getHeight() < maxY + pad - top) setHeight(64 * Math.ceil((maxY + pad - top) / 64));
        relocate(left, top);
        var g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        g.save();
        g.translate(-left, -top);
        g.setLineCap(StrokeLineCap.ROUND);
        g.setStroke(FOAM);
        Trace previous = trail.getFirst();
        double oldSpread = 0;
        for (Trace p : trail)
        {
            double age = (time - p.time) / LIFE;
            double ripple = Math.sin(17 * p.time + time * 2);
            double spread = scale * (3 + 17 * Math.sqrt(age) + ripple);
            if (p != previous)
            {
                double alpha = p.power * (1 - age) * (1 - age);
                g.setGlobalAlpha(0.13 * alpha);
                g.setLineWidth(spread * 1.5);
                g.strokeLine(previous.x, previous.y, p.x, p.y);
                g.setGlobalAlpha(alpha * (0.62 + 0.26 * ripple));
                g.setLineWidth(Math.max(0.9, scale * (2.5 - age)));
                for (int sign = -1; sign <= 1; sign += 2)
                {
                    int dx = vertical ? sign : 0;
                    int dy = vertical ? 0 : sign;
                    g.strokeLine(previous.x + dx * oldSpread, previous.y + dy * oldSpread,
                            p.x + dx * spread, p.y + dy * spread);
                }
            }
            previous = p;
            oldSpread = spread;
        }
        g.restore();
    }
}
