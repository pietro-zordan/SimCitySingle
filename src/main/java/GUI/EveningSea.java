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

    private EveningSea() { }

    static void paint(GraphicsContext g, double w, double h, Bounds island, double sunset, double moon)
    {
        if (sunset + moon < 0.01) return;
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
        // Piccole onde sovrapposte, più fitte nella fascia luminosa all'orizzonte.
        Color highlight = ICE.interpolate(GLOW, sunset);
        Color ripple = LILAC.interpolate(ROSE, sunset);
        var random = new Random(506);
        int count = Math.min(540, (int) (w * h / 3400));
        for (int i = 0; i < count; i++)
        {
            double x = random.nextDouble() * w;
            double y = random.nextDouble() * h;
            if (i % 3 == 0) y = h * 0.17 - x * h / w * 0.115 + y * 0.12 - 0.06 * h;
            double width = (4 + 56 * Math.pow(random.nextDouble(), 3)) * Math.min(1.6, w / 1300);
            double alpha = 0.12 + random.nextDouble() * 0.42;
            if (island.contains(x, y)) continue;
            boolean bright = i % 3 == 0;
            double warmth = bright ? sunset : sunset * Math.max(0, 1 - y / h);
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
