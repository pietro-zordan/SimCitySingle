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
        paint(g, seconds, intensity);
    }

    void paint(GraphicsContext g, double seconds, double intensity)
    {
        double w = getWidth(), h = getHeight();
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
            double flutter = 5 * Math.sin(seconds * 1.5 + f.phase);
            double y = (f.y * (h + 24) + seconds * (38 + d * 89) + flutter + 5) % (h + 24) - 12;
            g.setGlobalAlpha(intensity * (0.32 + d * 0.63));
            if (d > 0.965 && !onMap)
            {
                // Solo i cristalli vicini hanno rami visibili. Sulla città restano fiocchi piccoli.
                double angle = seconds * (0.35 + 0.08 * f.phase) + f.phase;
                crystal(g, x, y, radius * (d > 0.985 ? 2.45 : 1.7), angle, d > 0.985);
                radius *= 0.45;
            }
            g.fillOval(x - radius, y - radius, radius * 2, radius * 2);
        }
        g.setGlobalAlpha(1);
    }

    private void crystal(GraphicsContext g, double x, double y, double radius, double angle, boolean branched)
    {
        g.beginPath();
        for (int arm = 0; arm < 6; arm++)
        {
            double dx = radius * Math.cos(angle);
            double dy = radius * Math.sin(angle);
            g.moveTo(x, y);
            g.lineTo(x + dx, y + dy);
            if (branched)
            {
                g.moveTo(x + 0.8 * dx - 0.28 * dy, y + 0.8 * dy + 0.28 * dx);
                g.lineTo(x + 0.53 * dx, y + 0.53 * dy);
                g.lineTo(x + 0.8 * dx + 0.28 * dy, y + 0.8 * dy - 0.28 * dx);
            }
            angle += Math.PI / 3;
        }
        g.stroke();
    }
}
