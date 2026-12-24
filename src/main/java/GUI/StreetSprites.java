package GUI;

import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

// Sagome viste dall'alto, ruotate lungo la tangente della strada.
final class StreetSprites
{
    private static final Color INK = Color.web("#142338");
    private static final Color GLASS = Color.web("#235073");
    private static final Color SHINE = Color.web("#b6edff");
    private static final Color LAMP = Color.web("#fff3b7");
    private static final Color TAIL = Color.web("#ff4635");
    private static final Color[] PAINT = {Color.web("#ff6048"), Color.web("#ffca3b"), Color.web("#27dbd4"),
            Color.web("#f5f8ff"), Color.web("#69adff"), Color.web("#b185f9"),
            Color.web("#99de47"), Color.web("#ff9340"), Color.web("#ff7cb2")};
    private static final LinearGradient BEAM = new LinearGradient(6, 0, 21, 0, false, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#ffeda0", 0.75)), new Stop(1, Color.TRANSPARENT));

    private StreetSprites() { }

    static void draw(GraphicsContext g, StreetTraffic.Vehicle v, double time, double lights, double wet)
    {
        Point2D point = v.position;
        Point2D direction = v.lane.tangent(v.progress);
        g.save();
        g.translate(point.getX(), point.getY());
        g.rotate(Math.toDegrees(Math.atan2(direction.getY(), direction.getX())));
        g.setGlobalAlpha(v.opacity);
        if (v.bike)
        {
            bicycle(g, time, v.waiting > 0);
        }
        else
        {
            car(g, PAINT[v.id % PAINT.length], v.opacity, lights, wet);
        }
        g.restore();
    }

    private static void car(GraphicsContext g, Color paint, double opacity, double lights, double wet)
    {
        double headlights = Math.max(lights, wet * 0.62);
        if (headlights > 0)
        {
            g.setGlobalAlpha(opacity * headlights);
            g.setFill(BEAM);
            g.beginPath();
            g.moveTo(6, -3);
            g.lineTo(21, -6);
            g.lineTo(21, 6);
            g.lineTo(6, 3);
            g.fill();
        }
        if (wet > 0)
        {
            g.setGlobalAlpha(opacity * wet * 0.62);
            for (int side : new int[]{-1, 1})
            {
                g.setFill(TAIL);
                g.fillOval(-14, side * 2 - 0.65, 8, 1.3);
                g.setFill(LAMP);
                g.fillOval(7, side * 2 - 0.8, 9, 1.6);
                g.setFill(SHINE);
                g.fillOval(-11, side * 4 - 0.6, 6, 1.2);
            }
        }

        g.setGlobalAlpha(opacity * 0.38);
        g.setFill(INK);
        g.fillRoundRect(-8, -3.4, 16, 9, 6, 6);
        g.setGlobalAlpha(opacity);
        g.fillRoundRect(-7.5, -4.5, 15, 9, 5, 5);
        g.setFill(paint);
        g.fillRoundRect(-6.6, -3.65, 13.2, 7.3, 4, 4);
        g.setFill(GLASS);
        g.fillRoundRect(-5, -3, 9, 6, 3, 3);
        g.setFill(SHINE);
        g.fillRoundRect(2, -2.5, 1.5, 4, 1, 1);
        g.setFill(paint);
        g.fillRoundRect(-3.4, -2.75, 4.9, 5.5, 2, 2);
        g.setFill(Color.WHITE);
        g.fillRect(-3, -2.5, 4, 0.9);
        g.setFill(LAMP);
        g.fillRect(5.5, -2.9, 1.5, 1.9);
        g.fillRect(5.5, 1, 1.5, 1.9);
        g.setFill(TAIL);
        g.fillRect(-7, -2.6, 1.5, 1.6);
        g.fillRect(-7, 1, 1.5, 1.6);
    }

    private static void bicycle(GraphicsContext g, double seconds, boolean stopped)
    {
        double pedal = stopped ? 0 : 1.3 * Math.sin(seconds * 10);
        g.setFill(INK);
        g.fillRoundRect(-6, -1, 12, 2, 2, 2);
        g.fillRect(2.5, -3, 1, 6);
        g.fillOval(-1 + pedal, -2.6, 2, 1.5);
        g.fillOval(-1 - pedal, 1.1, 2, 1.5);
        g.setStroke(LAMP);
        g.setLineWidth(1.2);
        g.strokeLine(-1, -1.6, 3, -2.2);
        g.strokeLine(-1, 1.6, 3, 2.2);
        g.setFill(PAINT[2]);
        g.fillRoundRect(-3, -2.5, 4, 5, 3, 3);
        g.setFill(Color.WHITE);
        g.fillOval(-1, -2, 4, 4);
        g.setFill(PAINT[0]);
        g.fillRect(-0.2, -0.5, 2.5, 1);
    }
}
