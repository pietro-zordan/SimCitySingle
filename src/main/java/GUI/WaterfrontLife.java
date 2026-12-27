package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import util.DayCycle;

import java.util.Random;

// Piccoli passaggi dietro ai comandi. Gli intervalli sono separati e cambiano ogni giorno.
final class WaterfrontLife
{
    enum Scene
    {
        GULLS(5, 23, 18), PLANE(49, 74, 22),
        METEOR(203, (1 + DayCycle.DAWN_START - DayCycle.DAWN) * DayCycle.SECONDS - 2, 1.65);

        final double earliest;
        final double latest;
        final double duration;

        Scene(double earliest, double latest, double duration)
        {
            this.earliest = earliest;
            this.latest = latest;
            this.duration = duration;
        }
    }

    private static final Color INK = Color.web("#1a3551");
    private static final Color SAIL = Color.web("#fff7db");
    private static final Color SHADOW = Color.web("#c2d6e5");
    private static final Color RED = Color.web("#ff6a50");
    private static final Color FOAM = Color.web("#d8f6ff");
    private static final Color GOLD = Color.web("#ffe48b");
    private static final Scene[] SCENES = Scene.values();
    private final double[] starts = new double[SCENES.length];
    private final long seed;
    private long day = -1;
    private double progress;
    private int direction;
    private double startHeight;
    private double endHeight;

    WaterfrontLife(long seed)
    {
        this.seed = seed;
    }

    // Nessun timer aggiuntivo. Anche dopo una pausa si legge la posizione dall'orologio del cielo.
    Scene sceneAt(double seconds)
    {
        long today = (long) (seconds / DayCycle.SECONDS);
        if (today != day)
        {
            day = today;
            Random random = new Random(seed + day * 7919);
            for (Scene scene : SCENES)
            {
                starts[scene.ordinal()] = random.nextDouble(scene.earliest, scene.latest);
            }
            direction = random.nextBoolean() ? 1 : -1;
            double high = random.nextDouble(0.06, 0.18);
            double low = random.nextDouble(0.49, 0.64);
            boolean descending = random.nextBoolean();
            startHeight = descending ? high : low;
            endHeight = descending ? low : high;
        }
        for (Scene scene : SCENES)
        {
            double elapsed = seconds % DayCycle.SECONDS - starts[scene.ordinal()];
            if (elapsed >= 0 && elapsed < scene.duration)
            {
                progress = elapsed / scene.duration;
                return scene;
            }
        }
        return null;
    }

    void drawMeteor(GraphicsContext g, double w, double h, double clear)
    {
        if (clear <= 0) return;
        g.save();
        g.setGlobalAlpha(fade() * clear);
        g.setLineCap(StrokeLineCap.ROUND);
        double scale = Math.max(0.55, Math.min(1.35, Math.min(w / 1250, h / 860)));
        meteor(g, w, h, scale);
        g.restore();
    }

    private double fade()
    {
        return Math.min(1, Math.min(progress, 1 - progress) * 9);
    }

    record Flock(double x, double y, int direction, double opacity)
    {
        double anchorX() { return direction > 0 ? 130 : 20; }
    }

    // Lo stormo sorvola il terzo superiore della città, in entrambe le direzioni.
    Flock flock(double w, double h, double time)
    {
        double x = progress * (w + 280) - 140;
        double y = h * (0.43 - 0.20 * progress) + 10 * Math.sin(time);
        return new Flock(direction > 0 ? x : w - x, y, direction, fade());
    }

    void drawGulls(GraphicsContext g, double time, Flock route)
    {
        g.clearRect(0, 0, g.getCanvas().getWidth(), g.getCanvas().getHeight());
        g.save();
        g.translate(route.anchorX(), 50);
        g.scale(route.direction(), 1);
        g.setLineCap(StrokeLineCap.ROUND);
        for (int i = 0; i < 5; i++)
        {
            g.save();
            double phase = time * 0.9 + i * 2.2;
            double depth = 1 - i * 0.085;
            double offset = i % 2 == 0 ? 1 : -1;
            g.translate(-i * 26 + 5 * Math.sin(phase), offset * i * 8 + 4 * Math.cos(phase));
            g.scale(depth, depth);
            double flap = 6 * Math.sin(time * 6.2 + i * 1.7) * Math.max(0, Math.sin(phase));
            g.beginPath();
            g.moveTo(-12, -3 - flap);
            g.quadraticCurveTo(-6, -8 - flap * 0.5, 0, 0);
            g.quadraticCurveTo(6, -8 - flap * 0.5, 12, -3 - flap);
            g.setLineWidth(3.2);
            g.setStroke(INK);
            g.stroke();
            g.setLineWidth(1.65);
            g.setStroke(SAIL);
            g.stroke();
            g.setFill(SAIL);
            g.fillOval(-2.2, -1.6, 6, 3.4);
            g.setFill(GOLD);
            g.fillOval(3, -1.2, 2.4, 1.4);
            g.restore();
        }
        g.restore();
    }

    record Flight(double x, double y, double angle) { }

    // La prua e le due scie usano la direzione reale della diagonale, anche da destra.
    Flight flight(double w, double h)
    {
        double margin = Math.max(220, w * 0.16);
        double dx = direction * (w + 2 * margin);
        double dy = h * (endHeight - startHeight);
        double x = direction > 0 ? -margin : w + margin;
        return new Flight(x + progress * dx, startHeight * h + progress * dy,
                Math.toDegrees(Math.atan2(dy, dx)));
    }

    void drawPlane(GraphicsContext g, boolean blink)
    {
        g.clearRect(0, 0, g.getCanvas().getWidth(), g.getCanvas().getHeight());
        g.save();
        g.translate(195, 21);
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineWidth(2);
        g.setStroke(new LinearGradient(-187, 0, -10, 0, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT), new Stop(1, Color.rgb(255, 255, 255, 0.8))));
        g.strokeLine(-187, -3, -10, -1.5);
        g.strokeLine(-187, 3, -10, 1.5);
        double[] x = {5, -6, -9, -3, -9, -6};
        double[] y = {0, -13, -13, 0, 13, 13};
        g.setFill(Color.rgb(17, 36, 61, 0.26));
        g.fillRoundRect(-13, 2, 31, 6, 6, 6);
        g.setStroke(INK);
        g.setLineWidth(1.25);
        g.setFill(SHADOW);
        g.fillPolygon(x, y, 6);
        g.strokePolygon(x, y, 6);
        g.setFill(RED);
        g.fillPolygon(new double[]{-9, -16, -13, -16, -9}, new double[]{0, -6, 0, 6, 0}, 5);
        g.setFill(SAIL);
        g.fillRoundRect(-13, -2.8, 30, 5.6, 6, 6);
        g.strokeRoundRect(-13, -2.8, 30, 5.6, 6, 6);
        g.setFill(INK);
        g.fillRoundRect(10, -2, 3.2, 4, 2, 2);
        g.setFill(RED);
        g.fillRoundRect(-14, -1.5, 6, 3, 2, 2);
        g.fillOval(-9, -14, 3, 3);
        g.setFill(Color.LIGHTGREEN);
        g.fillOval(-9, 11, 3, 3);
        if (blink)
        {
            g.setFill(Color.WHITE);
            g.fillOval(-10, 10, 4, 4);
        }
        g.restore();
    }

    private void meteor(GraphicsContext g, double w, double h, double scale)
    {
        // La scia resta nel tratto di cielo visibile sopra i pulsanti a destra.
        g.translate(w * (0.985 - progress * 0.22), h * (0.045 + progress * 0.205));
        g.rotate(Math.toDegrees(Math.atan2(0.205 * h, -0.22 * w)));
        g.scale(scale, scale);
        g.setFill(new LinearGradient(-112, 0, 0, 0, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT), new Stop(1, FOAM)));
        g.fillPolygon(new double[]{-112, 0, 0}, new double[]{0, -2, 2}, 3);
        g.setFill(Color.rgb(159, 220, 255, 0.24));
        g.fillOval(-8, -8, 16, 16);
        g.setFill(Color.WHITE);
        g.fillOval(-3, -3, 6, 6);
    }
}
