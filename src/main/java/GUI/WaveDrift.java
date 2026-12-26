package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.function.Consumer;

// Coordinate relative alla costa: lungo la riva, poi distanza verso l'interno.
// Mantiene la sagoma del mezzo al momento dell'impatto, indipendente dal traffico.
record WaveDrift(double along, double inland, double heading, double start, double opacity,
                 Consumer<GraphicsContext> sprite)
{
    // Breve spinta verso terra. Il riflusso raccoglie anche chi è entrato in acqua più tardi.
    double distance(double phase, double peak, double limit, double end)
    {
        double ride = Math.min(1, Math.max(0, Math.min(phase, peak) - start));
        double push = Math.max(0, Math.min(22, (limit - inland - 6) * 0.6));
        double top = inland + push * ride * (2 - ride);
        double turn = Math.max(peak, start);
        double u = Math.min(1, Math.max(0, (phase - turn) / (end - turn)));
        return top - (top + 51) * u * u * (3 - 2 * u);
    }

    void draw(GraphicsContext g, double phase, double peak, double limit, double end,
              boolean horizontal, boolean reverse, Color foam, Color mint)
    {
        double y = distance(phase, peak, limit, end);
        double age = phase - start;
        double spin = Math.sin(along * 2.67) >= 0 ? 1 : -1;
        double pull = Math.max(0, inland - y);
        double x = along + spin * (6 * Math.sin(age * 3) + pull * 0.07);
        double sink = Math.min(1, Math.max(0, (-y - 19) / 30));
        double scale = 1 - 0.76 * sink;
        double alpha = opacity * (1 - sink);
        g.save();
        g.translate(x, y);
        double wake = 2 + 5 * Math.min(1, age * 5);
        g.setGlobalAlpha(0.65 * alpha);
        g.setFill(mint);
        g.fillOval(-wake * 1.8, -wake, wake * 3.6, wake * 2);
        g.save();
        g.setGlobalAlpha(alpha);
        // Annulla la rotazione e l'eventuale riflessione della costa per la sola sagoma.
        double sign = reverse ? -1 : 1;
        if (horizontal) g.scale(1, sign);
        else g.transform(0, sign, 1, 0, 0, 0);
        g.rotate(heading + spin * (age * 53 + pull * 1.4 + 17 * Math.sin(age * 4)));
        g.scale(scale, scale);
        sprite.accept(g);
        g.restore();
        g.setGlobalAlpha(alpha);
        g.setFill(foam);
        for (int i = 0; i < 9; i++)
        {
            double a = i * 2.4 + age;
            double radius = 1.2 + 0.65 * Math.cos(i + age * 6);
            double distance = wake + 4 * Math.sin(i + age * 5);
            g.fillOval(1.45 * distance * Math.cos(a) - radius, distance * Math.sin(a) - radius,
                    radius * 2, radius * 2);
        }
        g.restore();
    }
}
