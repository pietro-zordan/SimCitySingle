package GUI;

import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

// Effetti locali sul canvas della città. Le coordinate seguono la griglia anche con lo zoom.
final class CityDetails
{
    enum Kind
    {
        LEAF(4.6), DUST(0.85), SMOKE(4.5), SCORCH(14);
        final double lifetime;
        Kind(double lifetime) { this.lifetime = lifetime; }
    }

    private record Effect(Kind kind, double x, double y, double start, double phase) { }
    private final ArrayList<Effect> effects = new ArrayList<>();
    private final Map<StreetTraffic.Cell, Point2D> parks = new HashMap<>();
    private final Random random = new Random();
    private double nextLeaf;
    private static final Color EARTH = Color.web("#c69a68");
    private static final Color DUST = Color.web("#f5deaf");
    private static final Color SMOKE = Color.web("#81919e");
    private static final Color ASH = Color.web("#362a2b");
    private static final Color LEAF = Color.web("#b6db4d");

    void clearParks() { parks.clear(); }

    void updatePark(StreetTraffic.Cell cell, double x, double y, boolean park)
    {
        if (park) parks.put(cell, new Point2D(x, y));
        else parks.remove(cell);
    }

    void add(Kind kind, double x, double y, double time)
    {
        if (effects.size() >= 64) effects.remove(0);
        effects.add(new Effect(kind, x, y, time, random.nextDouble(2 * Math.PI)));
    }

    // Al massimo una foglia in volo alla volta, scelta fra gli alberi ancora presenti.
    boolean update(double time, double snow)
    {
        if (!effects.isEmpty()) effects.removeIf(e -> time - e.start >= e.kind.lifetime);
        if (time >= nextLeaf)
        {
            nextLeaf = time + random.nextDouble(7, 16);
            if (!parks.isEmpty() && snow < 0.3)
            {
                int index = random.nextInt(parks.size());
                for (Point2D park : parks.values())
                {
                    if (index-- != 0) continue;
                    boolean left = random.nextBoolean();
                    add(Kind.LEAF, park.getX() + (left ? 9 : 20), park.getY() + (left ? 13 : 9), time);
                    break;
                }
            }
        }
        return !effects.isEmpty();
    }

    void draw(GraphicsContext g, double time, double dry, double darkness)
    {
        for (Effect e : effects)
        {
            double t = (time - e.start) / e.kind.lifetime;
            g.save();
            g.translate(e.x, e.y);
            switch (e.kind)
            {
                case LEAF -> leaf(g, t, e, dry, darkness);
                case DUST -> dust(g, t, e.phase, darkness);
                case SMOKE -> smoke(g, t, e.phase);
                case SCORCH -> scorch(g, t, e.phase);
            }
            g.restore();
        }
    }

    private void leaf(GraphicsContext g, double t, Effect e, double dry, double darkness)
    {
        double flutter = Math.sin(e.phase + 17 * t);
        double direction = e.x > g.getCanvas().getWidth() / 2 ? -1 : 1;
        double x = direction * (64 * t + 5 * flutter);
        double y = (e.y > g.getCanvas().getHeight() - 50 ? -41 : 41) * t + 6 * Math.sin(12 * t);
        g.setGlobalAlpha(Math.min(1, (1 - t) * 5) * (1 - 0.38 * darkness));
        g.setFill(Color.rgb(25, 30, 25, 0.3));
        g.fillOval(x - 3, y + 9 * (1 - t), 6, 2);
        g.translate(x, y);
        g.rotate(30 + 54 * flutter + 220 * t);
        g.scale(1, 0.5 + 0.5 * Math.abs(Math.cos(t * 15)));
        g.setFill(LEAF.interpolate(Color.ORANGE, 0.25 + 0.75 * dry));
        g.beginPath();
        g.moveTo(-4, 0);
        g.quadraticCurveTo(0, -5, 4, 0);
        g.quadraticCurveTo(0, 5, -4, 0);
        g.fill();
        g.setStroke(Color.DARKOLIVEGREEN);
        g.setLineWidth(0.85);
        g.strokeLine(-5, 0, 2, 0);
    }

    private void dust(GraphicsContext g, double t, double phase, double darkness)
    {
        double fade = Math.min(1, 12 * t) * (1 - t) * (1 - 0.4 * darkness);
        for (int i = 0; i < 10; i++)
        {
            double angle = phase + i * Math.PI / 5;
            double distance = 7 + (10 + i % 4) * Math.sqrt(t);
            double x = Math.cos(angle) * distance;
            double y = 5 + Math.sin(angle) * distance * 0.7 - 11 * t;
            double r = 2 + i % 3 + 4 * t;
            g.setGlobalAlpha(0.7 * fade);
            g.setFill(i % 2 == 0 ? DUST : EARTH);
            g.fillOval(x - r, y - r, 2 * r, 1.65 * r);
            g.fillRect(x * 1.25, y - 10 * Math.sin(t * Math.PI), 1.8, 1.8);
        }
    }

    private void smoke(GraphicsContext g, double t, double phase)
    {
        for (int i = 0; i < 12; i++)
        {
            double age = (t - i * 0.048) / 0.47;
            if (age < 0 || age > 1) continue;
            double x = 10 * age + 5 * Math.sin(phase + age * 5 + i * 2.4);
            double y = -5 - 38 * age;
            double r = 3 + 6 * age;
            g.setGlobalAlpha(0.7 * (1 - age) * (1 - t));
            g.setFill(i % 2 == 0 ? SMOKE : Color.LIGHTGRAY);
            g.fillOval(x - r, y - r, 2 * r, 1.8 * r);
        }
    }

    private void scorch(GraphicsContext g, double t, double phase)
    {
        double fade = Math.min(1, 2 * (1 - t));
        g.setFill(ASH);
        g.setGlobalAlpha(0.18 * fade);
        for (int r = 11; r >= 3; r -= 3) g.fillOval(-r, -r * 0.7, r * 2, r * 1.4);
        g.setStroke(ASH);
        g.setLineWidth(1.3);
        g.setGlobalAlpha(0.78 * fade);
        g.rotate(Math.toDegrees(phase));
        for (int i = 0; i < 6; i++)
        {
            g.rotate(52 + i * 3);
            g.beginPath();
            g.moveTo(0, 0);
            g.lineTo(5, 1);
            g.lineTo(6, -1);
            g.lineTo(9 + i % 4, 0);
            g.stroke();
        }
        g.setGlobalAlpha(0.95 * Math.max(0, 1 - t * 9));
        g.setFill(Color.ORANGE);
        g.fillOval(-2, -1.5, 4, 3);
    }
}
