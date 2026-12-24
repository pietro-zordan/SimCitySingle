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
        GULLS(5, 23, 18), PLANE(49, 74, 22), BOAT(105, 127, 37), METEOR(203, 273, 1.65);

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

    void draw(GraphicsContext g, double w, double h, double seconds, DayNightView.Lighting light,
              double snow, RainWeather.Frame rain)
    {
        Scene scene = sceneAt(seconds);
        if (scene == null) return;
        double clear = 1 - Math.max(snow, rain.clouds());
        double opacity = Math.min(1, Math.min(progress, 1 - progress) * 9);
        if (scene == Scene.BOAT)
        {
            opacity *= 0.6 + 0.4 * clear;
        }
        else
        {
            opacity *= clear;
        }
        if (opacity <= 0) return;

        g.save();
        g.setGlobalAlpha(opacity);
        g.setLineCap(StrokeLineCap.ROUND);
        double scale = Math.max(0.55, Math.min(1.35, Math.min(w / 1250, h / 860)));
        if (scene == Scene.METEOR)
        {
            meteor(g, w, h, scale);
        }
        else
        {
            double x = progress * (w + 180) - 90;
            if (direction < 0) x = w - x;
            double y = switch (scene)
            {
                case GULLS -> h * (0.32 - 0.17 * progress) + 10 * Math.sin(seconds);
                case PLANE -> h * (0.21 - 0.16 * progress);
                default -> h * 0.923 + 2.4 * Math.sin(seconds * 2.1);
            };
            g.translate(x, y);
            g.scale(direction * scale, scale);
            switch (scene)
            {
                case GULLS -> gulls(g, seconds);
                case PLANE -> plane(g, seconds, Math.atan2(-0.16 * h, w + 180));
                case BOAT -> boat(g, seconds, light.lights());
                default -> { }
            }
        }
        g.restore();
    }

    private void gulls(GraphicsContext g, double time)
    {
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
    }

    private void plane(GraphicsContext g, double time, double angle)
    {
        g.rotate(Math.toDegrees(angle));
        g.setLineWidth(2);
        g.setStroke(new LinearGradient(-187, 0, -10, 0, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT), new Stop(1, Color.rgb(255, 255, 255, 0.8))));
        g.strokeLine(-187, -3, -10, -1.5);
        g.strokeLine(-187, 3, -10, 1.5);
        double[] x = {4, -6, -9, -2, -9, -6};
        double[] y = {0, -10, -10, 0, 10, 10};
        g.setStroke(INK);
        g.setLineWidth(1);
        g.setFill(SHADOW);
        g.fillPolygon(x, y, 6);
        g.strokePolygon(x, y, 6);
        g.setFill(SAIL);
        g.fillRoundRect(-12, -2, 26, 4, 4, 4);
        g.strokeRoundRect(-12, -2, 26, 4, 4, 4);
        g.setFill(RED);
        g.fillPolygon(new double[]{-7, -13, -10}, new double[]{0, -6, 0}, 3);
        g.setFill(INK);
        g.fillRect(9, -1.5, 2.8, 1.6);
        if (time % 1.7 < 0.23)
        {
            g.setFill(Color.WHITE);
            g.fillOval(-9, 8, 3.5, 3.5);
        }
    }

    // La scia e il riflesso si spezzano sulle onde, lo scafo oscilla attorno alla linea di galleggiamento.
    private void boat(GraphicsContext g, double time, double lights)
    {
        double opacity = g.getGlobalAlpha();
        for (int i = 0; i < 20; i++)
        {
            double age = (time * 0.56 + i * 0.05) % 1;
            double spread = (i % 2 == 0 ? -1 : 1) * (1 + age * 10);
            g.setGlobalAlpha(opacity * (1 - age) * 0.86);
            g.setFill(FOAM);
            g.fillOval(-19 - age * 94, spread + Math.sin(i + time * 3), 9 + age * 13, 1.7);
        }
        for (int j = 0; j < 11; j++)
        {
            g.setFill(j < 3 ? INK : SAIL);
            g.setGlobalAlpha(opacity * (0.44 - 0.035 * j));
            double width = 32 - 2.4 * j;
            g.fillRect(-width / 2 + 3 * Math.sin(time * 3 + j), 4 + j * 2.1, width, 1.4);
        }
        g.setGlobalAlpha(opacity);
        g.rotate(3 * Math.sin(time * 1.85));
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
