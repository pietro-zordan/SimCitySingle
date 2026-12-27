package GUI;

import audio.SoundManager;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;

// Coordinate del panorama sopra l'isola. Scie e scintille dipendono dal tempo, non dal numero di frame.
final class VictoryFireworks
{
    static final double DURATION = 11.5;
    private static final double X = 390, Y = 104;
    private static final Color GOLD = Color.web("#ffc33b");
    private static final Color ICE = Color.web("#6af8ff");
    private static final Color PEARL = Color.web("#fffbd7");
    private static final Color PINK = Color.web("#ff598a");
    private static final Color VIOLET = Color.web("#bb92ff");
    private static final Color SEA = Color.web("#062040");
    private static final int RAYS = 48;
    private static final double[] DX = new double[RAYS], DY = new double[RAYS];
    private enum Shape { RING, PEONY, WILLOW }

    static
    {
        for (int i = 0; i < RAYS; i++)
        {
            double angle = 2 * Math.PI * i / RAYS;
            DX[i] = Math.cos(angle);
            DY[i] = Math.sin(angle);
        }
    }

    private record Shell(double at, double x, double y, double radius, Color color, Shape shape,
                         double pitch, RadialGradient glow)
    {
        Shell(double at, double x, double y, double radius, Color color, Shape shape, double pitch)
        {
            this(at, x, y, radius, color, shape, pitch,
                    new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                            new Stop(0, PEARL), new Stop(0.23, color), new Stop(1, Color.TRANSPARENT)));
        }
    }

    // Bouquet azzurro, anelli doppi, salici d'oro e apertura a ventaglio su tutta la baia.
    // Una sola detonazione per gruppo di lanci ravvicinati.
    private static final Shell[] SHOW = {
            new Shell(1.05, 390, 52, 48, ICE, Shape.PEONY, 1),
            new Shell(2.15, 235, 52, 42, PINK, Shape.RING, 1.13),
            new Shell(2.38, 545, 52, 42, ICE, Shape.RING, 0),
            new Shell(3.35, 122, 59, 39, VIOLET, Shape.PEONY, 0.95),
            new Shell(3.46, 658, 59, 39, PINK, Shape.PEONY, 0),
            new Shell(3.78, 390, 58, 52, GOLD, Shape.WILLOW, 0),
            new Shell(5.18, 268, 48, 44, GOLD, Shape.WILLOW, 0.83),
            new Shell(5.35, 512, 48, 44, GOLD, Shape.WILLOW, 0),
            new Shell(6.42, 390, 57, 48, VIOLET, Shape.RING, 1.09),
            new Shell(7.50, 64, 62, 40, ICE, Shape.PEONY, 1.14),
            new Shell(7.50, 716, 62, 40, ICE, Shape.PEONY, 0),
            new Shell(7.82, 171, 53, 46, PINK, Shape.PEONY, 0),
            new Shell(7.82, 609, 53, 46, PINK, Shape.PEONY, 0),
            new Shell(8.15, 278, 52, 48, ICE, Shape.WILLOW, 0),
            new Shell(8.15, 502, 52, 48, ICE, Shape.WILLOW, 0),
            new Shell(8.62, 390, 58, 55, GOLD, Shape.WILLOW, 0.78),
            new Shell(8.96, 390, 58, 34, ICE, Shape.RING, 0)
    };

    private VictoryFireworks() { }

    static void draw(GraphicsContext g, double time, double previous, SoundManager sound)
    {
        g.save();
        g.setLineCap(StrokeLineCap.ROUND);
        for (Shell shell : SHOW)
        {
            double age = time - shell.at;
            if (age < -1 || age > 2.6) continue;
            if (age < 0) ascent(g, shell, 1 + age);
            else
            {
                if (shell.pitch > 0 && age < 0.25 && previous < shell.at)
                    sound.playFirework((shell.x - X) / 550, shell.pitch);
                burst(g, shell, age);
            }
        }
        pontoon(g);
        g.restore();
    }

    private static void pontoon(GraphicsContext g)
    {
        g.setGlobalAlpha(1);
        g.setFill(SEA);
        g.fillRoundRect(X - 23, Y + 2, 46, 9, 8, 8);
        g.fillRect(X - 15, Y - 1, 30, 5);
        g.setFill(GOLD);
        g.fillRect(X - 20, Y + 4, 40, 2);
        g.setFill(ICE);
        for (int i = -1; i <= 1; i++) g.fillRect(X + i * 10 - 2, Y, 4, 2);
        g.fillRect(X - 15, Y + 13, 30, 1);
        g.fillRect(X - 8, Y + 16, 13, 1);
    }

    // I razzi si separano dallo stesso pontone e rallentano all'apice della parabola.
    private static void ascent(GraphicsContext g, Shell shell, double t)
    {
        double arc = 20 + 0.10 * Math.abs(shell.x - X);
        for (int i = 0; i < 13; i++)
        {
            double u = t - i * 0.017;
            if (u < 0) break;
            double x = X + (shell.x - X) * u;
            double y = Y + (shell.y - Y) * u - arc * u * (1 - u);
            double size = i == 0 ? 3.6 : 2 - i * 0.08;
            g.setGlobalAlpha(1 - i / 13.0);
            g.setFill(i < 3 ? PEARL : GOLD);
            g.fillOval(x - size / 2, y - size / 2, size, size);
        }
    }

    private static void burst(GraphicsContext g, Shell s, double age)
    {
        boolean willow = s.shape == Shape.WILLOW;
        double life = willow ? 2.6 : 1.72;
        if (age >= life) return;
        double fade = Math.min(1, (life - age) / 0.92);
        double speed = willow ? 2.05 : 3.3;
        double r = s.radius * (1 - Math.exp(-speed * age));
        double fall = (willow ? 8 : 6) * age * age;
        double halo = s.radius * (0.76 + Math.min(1, age * 3));
        g.setGlobalAlpha(0.58 * Math.exp(-3.5 * age) + 0.1 * fade);
        g.setFill(s.glow);
        g.fillOval(s.x - halo, s.y - halo, halo * 2, halo * 2);
        reflection(g, s, age, fade);
        double trail = Math.max(0, age - (willow ? 1.18 : 0.44));
        double tailRadius = s.radius * (1 - Math.exp(-speed * trail));
        double tailFall = (willow ? 8 : 6) * trail * trail;
        double middle = (age + trail) / 2;
        double midRadius = s.radius * (1 - Math.exp(-speed * middle));
        double midFall = (willow ? 8 : 6) * middle * middle;
        g.setLineWidth(willow ? 1.45 : 1.25);
        g.setStroke(s.color);
        for (int i = 0; i < RAYS; i++)
        {
            double length = s.shape == Shape.RING ? 1 : 0.83 + 0.16 * Math.sin(i * 47.15 + s.x + i * i * 0.27);
            double dx = length * DX[i], dy = length * DY[i];
            double x = s.x + dx * r, y = s.y + dy * r + fall;
            double shimmer = 0.74 + 0.26 * Math.cos(i * 13 + age * 24);
            if (s.shape != Shape.RING)
            {
                double mx = s.x + dx * midRadius, my = s.y + dy * midRadius + midFall;
                g.setGlobalAlpha(0.35 * fade * shimmer);
                g.strokeLine(s.x + dx * tailRadius, s.y + dy * tailRadius + tailFall, mx, my);
                g.setGlobalAlpha(0.85 * fade * shimmer);
                g.strokeLine(mx, my, x, y);
            }
            g.setGlobalAlpha(fade * shimmer * 0.24);
            g.setFill(s.color);
            g.fillOval(x - 3.4, y - 3.4, 6.8, 6.8);
            g.setGlobalAlpha(fade * shimmer);
            if (i % 3 == 0 || willow && age > 1) g.setFill(PEARL);
            double size = s.shape == Shape.RING ? 3.6 : 3;
            g.fillOval(x - size / 2, y - size / 2, size, size);
            if (i % 2 == 0)
            {
                g.setFill(s.shape == Shape.RING ? GOLD : PEARL);
                g.fillRect(s.x + DX[i] * r * 0.46 - 1, s.y + DY[i] * r * 0.46 + fall - 1, 2, 2);
            }
            if (shimmer > 0.94 && age > 0.35)
            {
                g.fillRect(x - 3.5, y - 0.5, 7, 1);
                g.fillRect(x - 0.5, y - 3.5, 1, 7);
            }
        }
    }

    private static void reflection(GraphicsContext g, Shell s, double age, double fade)
    {
        g.setFill(s.color);
        for (int i = 0; i < 10; i++)
        {
            double width = (0.9 - i * 0.07) * s.radius;
            double offset = Math.sin(i * 11 + age * 5 + s.x);
            g.setGlobalAlpha(fade * (0.55 - 0.045 * i));
            g.fillRect(s.x + 12 * offset - width / 2, 112 + i * 3.5, width, 1.6);
        }
    }
}
