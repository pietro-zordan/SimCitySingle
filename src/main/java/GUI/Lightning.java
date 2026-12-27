package GUI;

import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// La scarica e il lampo di ritorno condividono esattamente lo stesso tracciato.
final class Lightning
{
    record Branch(List<Point2D> points, double width, int depth) { }
    private final Random random;
    private static final Color GLINT = Color.web("#7bbfff");
    private final List<Branch> branches = new ArrayList<>();
    private final Point2D source;
    private final Point2D target;
    private final double unit;

    Lightning(WeatherCycle.Strike strike, double w, double h)
    {
        random = new Random(strike.seed());
        unit = Math.min(w / 1400, h / 900);
        target = new Point2D(strike.x() * w, strike.y() * h);
        source = origin(strike, w, h, random);
        branch(source, target, 3.4 * unit, 0);
    }

    static Point2D origin(WeatherCycle.Strike strike, double w, double h, Random random)
    {
        // Per le prime righe la scarica entra di sbieco dal bordo alto, sopra il bersaglio.
        double nearTop = Math.max(0, 1 - strike.y() / 0.32);
        double offset = (strike.x() > 0.5 ? -1 : 1) * (random.nextDouble(0.055, 0.16) + 0.21 * nearTop);
        return new Point2D(strike.x() * w + offset * w, h * 0.012 * (1 - nearTop));
    }

    // Dapprima le deviazioni ampie, poi le spigolosità più sottili fra due nodi.
    private void split(List<Point2D> points, Point2D a, Point2D b, int steps)
    {
        if (steps == 0)
        {
            points.add(b);
            return;
        }
        Point2D delta = b.subtract(a);
        Point2D normal = new Point2D(-delta.getY(), delta.getX());
        Point2D mid = a.add(delta.multiply(random.nextDouble(0.38, 0.62)))
                .add(normal.multiply(random.nextDouble(-0.19, 0.19)));
        split(points, a, mid, steps - 1);
        split(points, mid, b, steps - 1);
    }

    private void branch(Point2D start, Point2D end, double width, int depth)
    {
        List<Point2D> points = new ArrayList<>();
        points.add(start);
        split(points, start, end, 7 - depth * 2);
        branches.add(new Branch(points, width, depth));
        if (depth == 2) return;
        int count = depth == 0 ? 8 : 2;
        for (int i = 0; i < count; i++)
        {
            double progress = 0.07 + (i + random.nextDouble()) * 0.77 / count;
            int index = (int) (progress * (points.size() - 1));
            Point2D fork = points.get(index);
            double length = start.distance(end) * random.nextDouble(0.18, 0.46) * (1 - 0.55 * progress);
            double angle = random.nextDouble(0.44, 1.29) * (i % 2 == 0 ? -1 : 1);
            if (depth > 0) angle += Math.atan2(end.getX() - start.getX(), end.getY() - start.getY());
            Point2D tip = fork.add(length * Math.sin(angle), length * Math.cos(angle));
            branch(fork, tip, width * random.nextDouble(0.35, 0.57), depth + 1);
        }
    }

    // Una sola esposizione con un breve ritorno locale e un bagliore residuo.
    static double brightness(double age)
    {
        if (age < 0 || age >= 1.1) return 0;
        double pulse = Math.exp(-age * 5.3);
        double echo = Math.exp(-Math.pow((age - 0.18) / 0.055, 2));
        return Math.min(1, pulse + 0.42 * echo);
    }

    void paint(GraphicsContext g, double w, double h)
    {
        g.clearRect(0, 0, w, h);
        g.save();
        g.setLineCap(StrokeLineCap.ROUND);
        g.setFill(Color.rgb(186, 208, 255, 0.13));
        g.fillRect(0, 0, w, h);
        glow(g, source, 370 * unit, Color.web("#eceeff", 0.94));
        glow(g, target, 190 * unit, Color.web("#99deff", 0.70));
        for (Branch b : branches)
        {
            if (b.depth == 0) stroke(g, b, 13, Color.rgb(117, 129, 255, 0.14));
            if (b.depth < 2) stroke(g, b, 5, Color.rgb(139, 173, 255, 0.42));
            stroke(g, b, 2.25, Color.rgb(187, 225, 255, 0.76));
        }
        for (Branch b : branches)
        {
            stroke(g, b, 1, Color.WHITE);
        }
        // L'alone ellittico illumina la superficie bagnata nel punto di arrivo.
        g.translate(target.getX(), target.getY());
        g.scale(1, 0.26);
        glow(g, Point2D.ZERO, 95 * unit, Color.web("#e7ffff"));
        g.restore();
    }

    // La stessa scarica, capovolta e frammentata dalle onde in una striscia di mare.
    void reflection(GraphicsContext g)
    {
        g.clearRect(0, 0, 200, 360);
        g.save();
        g.translate(100, 180);
        g.scale(1, 1.8);
        glow(g, Point2D.ZERO, 100, Color.web("#cdeeff", 0.78));
        g.restore();
        g.save();
        g.setLineCap(StrokeLineCap.ROUND);
        var spine = branches.get(0).points();
        double height = Math.max(1, target.getY() - source.getY());
        for (int i = 0; i < 70; i++)
        {
            double t = i / 70.0;
            Point2D point = spine.get((int) ((1 - t) * (spine.size() - 1)));
            double x = 100 + 50 * Math.tanh((point.getX() - target.getX()) / height);
            x += random.nextDouble(-9, 9);
            double y = 8 + 342 * t + random.nextDouble(-2, 2);
            double width = random.nextDouble(6, 25) * (0.55 + t);
            double strength = Math.sin(Math.PI * t);
            g.setGlobalAlpha(strength * 0.58);
            g.setLineWidth(4);
            g.setStroke(GLINT);
            g.strokeLine(x - width, y, x + width, y);
            g.setGlobalAlpha(strength);
            g.setLineWidth(random.nextDouble(1.3, 3.2));
            g.setStroke(Color.WHITE);
            g.strokeLine(x - width * 0.57, y, x + width * 0.57, y);
        }
        g.restore();
    }

    private void glow(GraphicsContext g, Point2D center, double radius, Color color)
    {
        double x = center.getX();
        double y = center.getY();
        g.setFill(new RadialGradient(0, 0, x, y, radius, false, CycleMethod.NO_CYCLE,
                new Stop(0, color), new Stop(0.34, Color.rgb(157, 186, 255, 0.38)),
                new Stop(1, Color.TRANSPARENT)));
        g.fillOval(x - radius, y - radius, 2 * radius, 2 * radius);
    }

    private void stroke(GraphicsContext g, Branch branch, double scale, Color color)
    {
        List<Point2D> pts = branch.points;
        g.setStroke(color);
        int chunks = 4;
        for (int i = 0; i < chunks; i++)
        {
            int from = i * (pts.size() - 1) / chunks;
            int to = (i + 1) * (pts.size() - 1) / chunks;
            double taper = branch.depth == 0 ? 0.11 : 0.23;
            g.setLineWidth(Math.max(0.35, scale * branch.width * (1 - i * taper)));
            g.beginPath();
            g.moveTo(pts.get(from).getX(), pts.get(from).getY());
            for (int j = from + 1; j <= to; j++) g.lineTo(pts.get(j).getX(), pts.get(j).getY());
            g.stroke();
        }
    }
}
