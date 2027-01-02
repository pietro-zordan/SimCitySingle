package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.TrafficLights.Lamp;
import model.TrafficLights.Side;

// Un corpo a tre lenti sul bordo destro di ciascun ingresso.
// Il centro rimane libero per vedere auto e svolte.
final class SignalArt
{
    private static final Color FRAME = Color.web("#ffc85c");
    private static final Color CASE = Color.web("#111a28");
    private static final Color DARK = Color.web("#425267");
    private static final Color RED = Color.web("#ff443f");
    private static final Color YELLOW = Color.web("#ffdc30");
    private static final Color GREEN = Color.web("#39ff94");

    private SignalArt() { }

    static void draw(GraphicsContext g, double x, double y, Side side, Lamp lamp)
    {
        double cx = x + 15 + 12 * (side.dc + side.dr);
        double cy = y + 15 + 9 * (side.dr - side.dc);
        g.setFill(FRAME);
        g.fillRoundRect(cx - 3, cy - 6, 6, 12, 3, 3);
        g.setFill(CASE);
        g.fillRoundRect(cx - 2.4, cy - 5.4, 4.8, 10.8, 2, 2);
        lens(g, cx, cy - 3.4, RED, lamp == Lamp.RED);
        lens(g, cx, cy, YELLOW, lamp == Lamp.YELLOW);
        lens(g, cx, cy + 3.4, GREEN, lamp == Lamp.GREEN);
    }

    private static void lens(GraphicsContext g, double x, double y, Color color, boolean on)
    {
        if (on)
        {
            double alpha = g.getGlobalAlpha();
            g.setGlobalAlpha(alpha * 0.26);
            g.setFill(color);
            g.fillOval(x - 4.5, y - 4.5, 9, 9);
            g.setGlobalAlpha(alpha);
        }
        double radius = on ? 1.9 : 1.2;
        g.setFill(on ? color : DARK);
        g.fillOval(x - radius, y - radius, 2 * radius, 2 * radius);
    }
}
