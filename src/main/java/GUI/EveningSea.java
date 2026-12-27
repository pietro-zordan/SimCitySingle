package GUI;

import javafx.geometry.Bounds;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;

import java.util.Random;

// Riflessi sul fondale, separati dalla tinta della città. Ridisegna solo al cambio di palette.
final class EveningSea
{
    private static final Color GLOW = Color.web("#ffed9f");
    private static final Color ROSE = Color.web("#ffada3");
    private static final Color ICE = Color.web("#76e6ff");
    private static final Color LILAC = Color.web("#ac99ff");
    private static final LinearGradient SUNSET = new LinearGradient(0, 0, 0.115, 1, true,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#a33783")), new Stop(0.10, Color.web("#ff5966")),
            new Stop(0.17, Color.web("#ffb03d")), new Stop(0.225, Color.web("#ff7557")),
            new Stop(0.39, Color.web("#d73379")), new Stop(0.63, Color.web("#64288c")),
            new Stop(0.84, Color.web("#252582")), new Stop(1, Color.web("#091c56")));
    private static final LinearGradient NIGHT = new LinearGradient(0, 0, 0, 1, true,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#391974")), new Stop(0.22, Color.web("#2731a1")),
            new Stop(0.48, Color.web("#0858a4")), new Stop(0.76, Color.web("#06316e")),
            new Stop(1, Color.web("#060b32")));

    private static final Color VIOLET = Color.web("#7c4cce");
    private static final Color FLAMINGO = Color.web("#ff709e");
    private static final Color APRICOT = Color.web("#ffad6e");
    private static final Color PEARL = Color.web("#fff1b1");
    private static final Color LAGOON = Color.web("#0ac3c9");
    private static final Color INDIGO = Color.web("#26196d");

    private EveningSea() { }

    // Il primo chiarore è lilla. La fascia dorata si allarga finché il mare torna turchese.
    private static LinearGradient dawnLight(double moon, double dawn)
    {
        double morning = moon > 0 ? 0 : Math.min(1, (1 - dawn) * 1.5);
        double gold = 0.11 + 0.05 * morning;
        Color lilac = Color.web("#bda0ff");
        Color sky = Color.web("#77deff");
        return new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, FLAMINGO.interpolate(VIOLET, moon).interpolate(lilac, morning)),
                new Stop(0.055, APRICOT.interpolate(FLAMINGO, moon).interpolate(ROSE, morning)),
                new Stop(gold, PEARL.interpolate(FLAMINGO, moon).interpolate(Color.web("#fffaff"), morning)),
                new Stop(gold + 0.065, APRICOT.interpolate(FLAMINGO, moon).interpolate(ROSE, morning)),
                new Stop(0.30, FLAMINGO.interpolate(lilac, morning)),
                new Stop(0.47, VIOLET.interpolate(sky, morning)),
                new Stop(0.71, Color.web("#2263bd").interpolate(LAGOON, morning)),
                new Stop(1, INDIGO.interpolate(Color.web("#114fa8"), morning)));
    }

    static void paint(GraphicsContext g, double w, double h, Bounds island, double sunset, double moon, double dawn)
    {
        if (sunset + moon + dawn < 0.01) return;
        g.save();
        if (moon > 0)
        {
            g.setGlobalAlpha(0.49 * moon);
            g.setFill(NIGHT);
            g.fillRect(0, 0, w, h);
        }
        if (sunset > 0)
        {
            g.setGlobalAlpha(0.8 * sunset);
            g.setFill(SUNSET);
            g.fillRect(0, 0, w, h);
        }
        if (dawn > 0)
        {
            g.setGlobalAlpha(dawn * (1.48 - 0.62 * dawn));
            g.setFill(dawnLight(moon, dawn));
            g.fillRect(0, 0, w, h);
        }
        // Piccole onde sovrapposte, più fitte nella fascia luminosa all'orizzonte.
        Color highlight = ICE.interpolate(GLOW, sunset).interpolate(PEARL, dawn);
        Color ripple = LILAC.interpolate(ROSE, sunset + dawn);
        var random = new Random(506);
        int count = Math.min(540, (int) (w * h / 3400));
        for (int i = 0; i < count; i++)
        {
            double x = random.nextDouble() * w;
            double y = random.nextDouble() * h;
            if (i % 3 == 0)
            {
                double line = 0.17 - x / w * 0.115;
                line += dawn * (0.12 - line);
                y = h * line + y * 0.12 - 0.06 * h;
            }
            double width = (4 + 56 * Math.pow(random.nextDouble(), 3)) * Math.min(1.6, w / 1300);
            double alpha = 0.12 + random.nextDouble() * 0.42;
            if (island.contains(x, y)) continue;
            boolean bright = i % 3 == 0;
            double warmth = (dawn + sunset) * (bright ? 1 : Math.max(0, 1 - y / h));
            g.setGlobalAlpha(alpha * (warmth + moon * 0.53));
            g.setFill(bright ? highlight : ripple);
            g.fillRoundRect(x, y, width, bright ? 2.5 : 1.65, 3, 3);
            if (width > 30) g.fillRect(x - 9, y + 4, width * 0.48, 1);
        }
        g.restore();
    }

    // Tre gruppi di scintillii con fasi sfalsate. Nessuna particella ricreata durante l'animazione.
    static void scatter(Path[] groups, double w, double h, Bounds island)
    {
        for (Path path : groups) path.getElements().clear();
        var random = new Random(376);
        int count = Math.min(220, (int) (w * h / 8700));
        for (int i = 0; i < count; i++)
        {
            double x = random.nextDouble() * w;
            double y = random.nextDouble() * h;
            double r = 1.4 + random.nextDouble() * 3.2;
            if (island.contains(x, y)) continue;
            var elements = groups[i % groups.length].getElements();
            elements.addAll(new MoveTo(x - r, y), new LineTo(x + r, y));
            if (i % 4 == 0)
                elements.addAll(new MoveTo(x, y - r * 1.5), new LineTo(x, y + r * 1.5));
        }
    }
}
