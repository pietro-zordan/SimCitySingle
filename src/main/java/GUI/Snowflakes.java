package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.Random;

// Un solo Canvas per piano. Nessun nodo o timer individuale per i fiocchi.
final class Snowflakes extends Canvas
{
    private record Flake(double x, double y, double depth, double phase) { }
    private final Flake[] flakes;
    private final boolean onMap;

    Snowflakes(boolean onMap)
    {
        this.onMap = onMap;
        setMouseTransparent(true);
        setManaged(false);
        setVisible(false);
        Random random = new Random();
        flakes = new Flake[onMap ? 300 : 1800];
        for (int i = 0; i < flakes.length; i++)
        {
            flakes[i] = new Flake(random.nextDouble(), random.nextDouble(),
                    random.nextDouble(), random.nextDouble() * 2 * Math.PI);
        }
    }

    void draw(double seconds, double intensity)
    {
        double w = getWidth();
        double h = getHeight();
        setVisible(intensity > 0 && w > 0 && h > 0);
        if (!isVisible())
        {
            return;
        }
        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        g.setFill(Color.WHITE);
        g.setStroke(Color.WHITE);
        g.setLineWidth(1.3);
        double wind = 14 * seconds + 36 * Math.sin(seconds * 0.54);
        int count = Math.min(flakes.length, (int) (w * h / (onMap ? 2900 : 1050)));
        for (int i = 0; i < count; i++)
        {
            Flake f = flakes[i];
            double d = f.depth;
            double radius = 0.8 + d * d * (onMap ? 1.6 : 2.7);
            double sway = Math.sin(seconds * (1.1 + d) + f.phase) * (5 + d * 11);
            double x = (f.x * (w + 24) + (0.45 + d) * wind + sway + 80) % (w + 24) - 12;
            double y = (f.y * (h + 24) + seconds * (38 + d * 89)) % (h + 24) - 12;
            g.setGlobalAlpha(intensity * (0.42 + d * 0.56));
            if (d > 0.955 && !onMap)
            {
                // Alcuni cristalli vicini ruotano lentamente con le raffiche.
                double angle = seconds * 0.56 + f.phase;
                for (int arm = 0; arm < 3; arm++)
                {
                    double dx = 1.9 * radius * Math.cos(angle);
                    double dy = 1.9 * radius * Math.sin(angle);
                    g.strokeLine(x - dx, y - dy, x + dx, y + dy);
                    angle += Math.PI / 3;
                }
                radius *= 0.55;
            }
            g.fillOval(x - radius, y - radius, radius * 2, radius * 2);
        }
        g.setGlobalAlpha(1);
    }
}
