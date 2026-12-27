package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;

// Scia di luce spezzata dalle increspature, dorata al tramonto e argentea la sera.
final class Moonlight
{
    private static final Color SILVER = Color.web("#e7faff");
    private static final Color BLUE = Color.web("#80ceff");

    private static final Color HONEY = Color.web("#ffae34");
    private static final Color GOLD = Color.web("#fff6b8");

    private Moonlight() { }

    static void draw(GraphicsContext g, double x, double y, double dx, double dy,
                     double length, double width, double strength, double time, boolean sunset)
    {
        if (strength <= 0.01 || length <= 0) return;
        Color shine = sunset ? GOLD : SILVER;
        Color glow = sunset ? HONEY : BLUE;
        g.save();
        g.translate(x, y);
        g.rotate(Math.toDegrees(Math.atan2(-dx, dy)));
        g.save();
        g.scale(width, length * 0.64);
        g.setGlobalAlpha(0.49 * strength);
        g.setFill(new RadialGradient(0, 0, 0, 0.55, 1, false, CycleMethod.NO_CYCLE,
                new Stop(0, glow), new Stop(1, Color.TRANSPARENT)));
        g.fillRect(-1, -0.45, 2, 2);
        g.restore();
        g.setLineCap(StrokeLineCap.ROUND);
        for (int i = 0; i < 68; i++)
        {
            double t = (i + 0.45 * Math.sin(time * 1.8 + i)) / 68;
            double pulse = 0.5 + 0.5 * Math.sin(i * 3.8 + time * 2.3);
            double swell = Math.sin(time * 1.4 - t * 9);
            double center = width * (0.18 * swell + (0.18 + 0.55 * t) * Math.sin(i * 2.4 + time * 0.55));
            double half = width * (0.03 + 0.24 * pulse) * (1.2 - 0.5 * t);
            double height = t * length;
            g.setStroke(i % 3 == 0 ? glow : shine);
            g.setGlobalAlpha(strength * (1 - t * t) * (0.34 + 0.65 * pulse));
            g.setLineWidth(1 + 1.8 * pulse);
            g.strokeLine(center - half, height, center + half, height + swell);
            if (i % 4 == 0 && pulse > 0.63)
            {
                double tip = width * 0.17 * (pulse - 0.63);
                g.setLineWidth(1.4);
                g.strokeLine(center, height - tip, center, height + tip);
            }
        }
        g.restore();
    }
}
