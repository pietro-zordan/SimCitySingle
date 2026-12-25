package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;

// Increspature d'argento in una fascia che si allarga allontanandosi dalla luna.
final class Moonlight
{
    private static final Color SILVER = Color.web("#e7faff");
    private static final Color BLUE = Color.web("#80ceff");

    private Moonlight() { }

    static void draw(GraphicsContext g, double x, double y, double dx, double dy,
                     double length, double width, double strength, double time)
    {
        if (strength <= 0.01 || length <= 0) return;
        g.save();
        g.translate(x, y);
        g.rotate(Math.toDegrees(Math.atan2(-dx, dy)));
        g.save();
        g.scale(width, length * 0.64);
        g.setGlobalAlpha(0.34 * strength);
        g.setFill(new RadialGradient(0, 0, 0, 0.55, 1, false, CycleMethod.NO_CYCLE,
                new Stop(0, BLUE), new Stop(1, Color.TRANSPARENT)));
        g.fillRect(-1, -0.45, 2, 2);
        g.restore();
        g.setLineCap(StrokeLineCap.ROUND);
        for (int i = 0; i < 38; i++)
        {
            double t = (i + 0.45 * Math.sin(time * 1.8 + i)) / 38;
            double pulse = 0.5 + 0.5 * Math.sin(i * 3.8 + time * 2.3);
            double swell = Math.sin(time * 1.4 - t * 9);
            double center = width * (0.18 * swell + (0.18 + 0.55 * t) * Math.sin(i * 2.4 + time * 0.55));
            double half = width * (0.06 + 0.22 * pulse) * (1.2 - 0.5 * t);
            double height = t * length;
            g.setStroke(i % 3 == 0 ? BLUE : SILVER);
            g.setGlobalAlpha(strength * (1 - t) * (0.32 + 0.64 * pulse));
            g.setLineWidth(1 + 1.8 * pulse);
            g.strokeLine(center - half, height, center + half, height + swell);
        }
        g.restore();
    }
}
