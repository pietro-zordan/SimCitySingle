package GUI;

import GUI.StreetTraffic.Vehicle;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

// La scena usa l'asse della volante. Le portiere si aprono verso l'esterno su ogni lato della mappa.
final class ArrestScene
{
    static final double DURATION = 5.65;
    private static final Color UNIFORM = Color.web("#186bdc");
    private static final Color INK = Color.web("#0c1b33");
    private static final Color SKIN = Color.web("#ffcd96");
    private static final Color JACKET = Color.web("#ff9726");
    private static final Color CAR = Color.web("#ff2548");
    private static final Color GOLD = Color.web("#ffdf44");

    private ArrestScene() { }

    private static double ease(double t, double start, double end)
    {
        double u = Math.max(0, Math.min(1, (t - start) / (end - start)));
        return u * u * (3 - 2 * u);
    }

    static void draw(GraphicsContext g, Vehicle patrol, Vehicle driver, double t)
    {
        double gap = patrol.position.distance(driver.position);
        g.save();
        g.translate(patrol.position.getX(), patrol.position.getY());
        double angle = 90 * patrol.lane.out.ordinal();
        g.rotate(angle);
        g.setGlobalAlpha(patrol.opacity);

        double front = ease(t, 0, 0.22) - ease(t, 0.64, 0.94)
                + ease(t, 4.05, 4.32) - ease(t, 4.82, 5.12);
        for (int side = -1; side <= 1; side += 2)
            door(g, 3, side, front, Color.WHITE);
        door(g, gap + 3, -1, ease(t, 1.18, 1.44) - ease(t, 1.88, 2.15), CAR);
        door(g, -1, -1, ease(t, 3.19, 3.5) - ease(t, 4.01, 4.24), Color.WHITE);

        // Un agente raggiunge il conducente, l'altro controlla il lato del passeggero.
        double exit = ease(t, 0.18, 0.61) - ease(t, 4.38, 4.85);
        if (exit > 0)
        {
            double walk = ease(t, 0.59, 1.88);
            double left = (gap + 5.8) * (walk - ease(t, 2.63, 4.3));
            double right = (gap - 3) * (walk - ease(t, 3.18, 4.32));
            person(g, angle, left, -8.6 * exit, exit, true, 0, t);
            person(g, angle, right, 8.4 * exit, exit, true, 0, t + 0.18);
        }

        // Il guidatore alza le mani, si fa accompagnare alla portiera posteriore e sale.
        double out = ease(t, 1.42, 1.87) - ease(t, 3.63, 4.02);
        if (out > 0)
        {
            double walk = ease(t, 2.63, 3.68);
            double hands = ease(t, 1.86, 2.14) - ease(t, 2.47, 2.72);
            person(g, angle, gap - 1 - (gap + 3) * walk, -8.6 * out, out, false, hands, t);
        }
        g.restore();
    }

    private static void door(GraphicsContext g, double x, int side, double open, Color paint)
    {
        if (open <= 0) return;
        g.save();
        g.translate(x, side * 4);
        g.rotate(-side * 68 * open);
        g.setFill(INK);
        g.fillRoundRect(-5.3, -1.2, 5.6, 2.4, 1, 1);
        g.setFill(paint);
        g.fillRect(-4.7, -0.65, 4.5, 1.3);
        g.restore();
    }

    // Berretto con visiera e distintivo per gli agenti, giubbotto arancione per il guidatore.
    private static void person(GraphicsContext g, double angle, double x, double y, double size,
                               boolean officer, double hands, double t)
    {
        g.save();
        g.translate(x, y);
        g.rotate(-angle);
        g.scale(size, size);
        double stride = 0.8 * Math.sin(18 * t) * (1 - hands);
        g.setFill(INK);
        g.fillOval(-2.6, 0.9 + stride, 2.1, 2.7);
        g.fillOval(0.5, 0.9 - stride, 2.1, 2.7);
        g.fillRoundRect(-3.2, -1.2, 6.4, 4.3, 2, 2);
        g.setFill(officer ? UNIFORM : JACKET);
        g.fillRoundRect(-2.7, -0.9, 5.4, 3.1, 1.5, 1.5);
        for (int side = -1; side <= 1; side += 2)
        {
            double handY = 1 + side * stride - 4.5 * hands;
            g.setStroke(officer ? UNIFORM : JACKET);
            g.setLineWidth(1.5);
            g.strokeLine(side * 2.1, 0.4, side * 3.1, handY);
            g.setFill(SKIN);
            g.fillOval(side * 3.1 - 0.85, handY - 0.85, 1.7, 1.7);
        }
        g.setFill(SKIN);
        g.fillOval(-1.9, -3.4, 3.8, 3.8);
        g.setFill(INK);
        g.fillOval(-2.35, -4.5, 4.7, 3.5);
        if (officer)
        {
            g.setFill(UNIFORM);
            g.fillOval(-2, -4.1, 4, 2.1);
            g.setFill(Color.WHITE);
            g.fillRoundRect(-2.5, -2.5, 5, 1, 1, 1);
            g.setFill(GOLD);
            g.fillOval(-0.7, -3.85, 1.4, 1.4);
            g.fillRect(0.5, 0.55, 1.15, 1.15);
        }
        g.restore();
    }
}
