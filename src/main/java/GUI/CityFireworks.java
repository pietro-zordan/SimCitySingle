package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;

// Solo i fuochi più alti passano davanti alla città. Il lancio coincide con il pontone sulla baia.
final class CityFireworks extends Canvas
{
    private static final Color HONEY = Color.web("#ffb12b");
    private static final Color GOLD = Color.web("#fff28a");
    private static final Color AQUA = Color.web("#39edff");
    private static final Color PINK = Color.web("#ff5ba7");
    private static final Color WHITE = Color.web("#ffffed");
    private static final double TURN = Math.PI * 2;
    private static final RadialGradient HALO = new RadialGradient(0, 0, 0.5, 0.5, 0.5, true,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#10102d")),
            new Stop(0.55, Color.web("#170c35b0")), new Stop(1, Color.TRANSPARENT));
    private final GraphicsContext g = getGraphicsContext2D();

    CityFireworks()
    {
        super(620, 380);
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        g.setLineCap(StrokeLineCap.ROUND);
    }

    // Il tempo è lo stesso dei fuochi sulla costa, anche quando salta un fotogramma.
    void draw(double x, double y, double scale, double time)
    {
        setVisible(time >= 1.24 && time < VictoryFireworks.DURATION);
        if (!isVisible()) return;
        setScaleX(scale);
        setScaleY(scale);
        relocate(x - getWidth() / 2, y - getHeight() / 2 + scale * 170);
        g.clearRect(0, 0, getWidth(), getHeight());
        g.save();
        g.translate(310, 20);
        for (int side : new int[]{-1, 1})
        {
            double spiralTime = time - (side < 0 ? 2.15 : 3.35);
            if (launch(spiralTime, side * 158, 134, 93, 2.05))
            {
                spiral(spiralTime, side);
                g.restore();
            }
            double starTime = time - 5.18 - side * 0.09;
            if (launch(starTime, side * 134, 119, 90, 2.0))
            {
                star(starTime, side < 0 ? GOLD : AQUA);
                g.restore();
            }
        }
        double age = time - 8.62;
        if (launch(age, 0, 156, 142, 2.86))
        {
            crown(age);
            g.restore();
        }
        g.restore();
    }

    // Prima della detonazione rimane una scia curva. Poi si disegna rispetto al centro del fiore.
    private boolean launch(double age, double x, double y, double size, double life)
    {
        if (age < -0.9 || age >= life) return false;
        g.save();
        if (age < 0)
        {
            double u = 1 + age / 0.9;
            for (int i = 0; i < 17 && u >= 0; i++, u -= 0.017)
            {
                g.setGlobalAlpha(1 - i / 17.0);
                double rise = u * (1.65 - 0.65 * u);
                double drift = 14 * Math.sin(Math.PI * u);
                spark(x * u + drift, y * rise, i == 0 ? 3.7 : 1.65 - i * 0.075, GOLD);
            }
            g.restore();
            return false;
        }
        g.translate(x, y);
        double fade = Math.min(1, (life - age) / 0.72);
        double halo = size * (0.55 + 0.95 * Math.min(1, age * 2.5));
        g.setGlobalAlpha(0.81 * fade);
        g.setFill(HALO);
        g.fillOval(-halo, -halo, halo * 2, halo * 2);
        if (age < 0.24)
        {
            g.setGlobalAlpha(0.9 * (1 - age / 0.24));
            spark(0, 0, 14 + 55 * age, HONEY);
        }
        g.setGlobalAlpha(fade);
        return true;
    }

    private void spark(double x, double y, double r, Color color)
    {
        double opacity = g.getGlobalAlpha();
        g.setFill(color);
        g.setGlobalAlpha(opacity * 0.24);
        g.fillOval(x - r * 2, y - r * 2, r * 4, r * 4);
        g.setGlobalAlpha(opacity);
        g.fillOval(x - r, y - r, 2 * r, 2 * r);
        if (r > 2)
        {
            g.setFill(WHITE);
            g.fillRect(x - r * 1.7, y - 0.65, 3.4 * r, 1.3);
            g.fillRect(x - 0.65, y - r * 1.7, 1.3, 3.4 * r);
        }
    }

    // Due girandole controrotanti. Ogni braccio lascia una coda di brace.
    private void spiral(double age, int side)
    {
        double opacity = g.getGlobalAlpha();
        for (int arm = 0; arm < 10; arm++)
        {
            Color color = arm % 2 == 0 ? AQUA : PINK;
            for (int i = 0; i < 14; i++)
            {
                double t = age - i * 0.053;
                if (t <= 0) break;
                double angle = arm * TURN / 10 + side * (t * 2.6 - 0.5 * t * t);
                double radius = 92 * (1 - Math.exp(-1.75 * t)) * (arm % 2 == 0 ? 1 : 0.79);
                double x = radius * Math.cos(angle), y = radius * Math.sin(angle) + 10 * t * t;
                g.setGlobalAlpha(opacity * (1 - i / 15.0));
                if (i == 0) spark(x, y, 3.4, color);
                else
                {
                    g.setFill(i % 4 == 0 ? WHITE : color);
                    g.fillOval(x - 1.7, y - 1.7, 3.4, 3.4);
                }
            }
        }
    }

    // Punte a cinque raggi con una seconda stella che si apre in ritardo.
    private void star(double age, Color color)
    {
        double opacity = g.getGlobalAlpha();
        for (int ring = 0; ring < 2; ring++)
        {
            double t = age - ring * 0.25;
            if (t < 0) break;
            double radius = (ring == 0 ? 89 : 49) * (1 - Math.exp(-4.3 * t));
            double fall = 10 * t * t;
            for (int i = 0; i < 10; i++)
            {
                double a = TURN * i / 10 - Math.PI / 2;
                double b = a + TURN / 10;
                double ra = radius * (i % 2 == 0 ? 1 : 0.48);
                double rb = radius * (i % 2 == 0 ? 0.48 : 1);
                for (int k = 0; k < 7; k++)
                {
                    double u = k / 7.0;
                    double x = ra * Math.cos(a) * (1 - u) + rb * Math.cos(b) * u;
                    double y = ra * Math.sin(a) * (1 - u) + rb * Math.sin(b) * u;
                    double pulse = Math.cos(age * 14 + i * 3 + k);
                    g.setGlobalAlpha(opacity * (0.83 + pulse * 0.17));
                    spark(x, y + fall, k == 0 ? 3.3 : 1.7 + 0.25 * pulse, ring == 0 ? color : WHITE);
                }
            }
        }
    }

    // Dodici comete d'oro si dividono in piccoli fiori attorno al nucleo azzurro.
    private void crown(double age)
    {
        double opacity = g.getGlobalAlpha();
        for (int i = 0; i < 12; i++)
        {
            double a = TURN * i / 12;
            double split = 0.63 + (i % 3) * 0.095;
            double radius = i % 2 == 0 ? 110 : 92;
            double x = radius * Math.cos(a), y = radius * Math.sin(a);
            double t = Math.min(1, age / split);
            double head = t * (2 - t);
            double tail = Math.max(0, head - 0.64 + Math.max(0, age - split));
            if (tail < head)
            {
                g.setGlobalAlpha(opacity * Math.min(1, (head - tail) * 2));
                g.setStroke(HONEY);
                g.setLineWidth(2.4);
                g.strokeLine(x * tail, y * tail, x * head, y * head);
                spark(x * head, y * head, 3.8, WHITE);
            }
            double bloom = age - split;
            if (bloom < 0) continue;
            double r = 34 * (1 - Math.exp(-3.3 * bloom));
            for (int k = 0; k < 14; k++)
            {
                double angle = TURN * k / 14 + a;
                double fall = (11 + k % 3 * 3) * bloom * bloom;
                double px = x + r * Math.cos(angle), py = y + r * Math.sin(angle) + fall;
                g.setGlobalAlpha(opacity * (0.77 + 0.23 * Math.cos(k + age * 18)));
                g.setStroke(i % 2 == 0 ? HONEY : AQUA);
                g.setLineWidth(1.35);
                g.strokeLine(px - (34 - r) * Math.cos(angle) * 0.33,
                        py - (34 - r) * Math.sin(angle) * 0.33 - fall * 0.25, px, py);
                spark(px, py, k % 4 == 0 ? 2.5 : 1.6, k % 3 == 0 ? GOLD : WHITE);
            }
        }
        g.setGlobalAlpha(opacity);
        if (age >= 0.45) star(age - 0.45, AQUA);
    }
}
