package GUI;

import javafx.geometry.Bounds;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

import java.util.Random;

// Due banchi di foschia con particelle di fuliggine. Le texture si disegnano solo all'occorrenza.
final class Smog extends Pane
{
    static final int LIMIT = 10_000;
    private static final double SIZE = 768;
    private final Canvas amber = new Canvas();
    private final Canvas soot = new Canvas();
    private double target;
    private double density;
    private double lastTime = Double.NaN;

    Smog()
    {
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        getChildren().addAll(amber, soot);
    }

    static double intensity(int pollution)
    {
        if (pollution <= LIMIT) return 0;
        return Math.min(1, 0.4 + 0.6 * (pollution - LIMIT) / LIMIT);
    }

    void setPollution(int pollution)
    {
        target = intensity(pollution);
    }

    boolean advance(double time)
    {
        double elapsed = Double.isNaN(lastTime) ? 0 : Math.min(0.25, Math.max(0, time - lastTime));
        lastTime = time;
        // Gli scatti di Next Tick non accelerano la transizione.
        double step = elapsed / 3;
        if (density < target) density = Math.min(target, density + step);
        else density = Math.max(target, density - step);
        setVisible(density > 0);
        return density > 0;
    }

    void drift(Bounds island, double time, double night)
    {
        if (amber.getWidth() == 0)
        {
            paint(amber, Color.web("#c29650"), 38, 0.21, 64);
            paint(soot, Color.web("#675852"), 52, 0.18, 109);
        }
        // I bordi trasparenti sconfinano appena sulla costa. I pannelli restano leggibili.
        double w = island.getWidth(), h = island.getHeight();
        setScaleX(w * 1.18 / SIZE);
        setScaleY(h * 1.18 / SIZE);
        resizeRelocate(island.getCenterX() - SIZE / 2, island.getCenterY() - SIZE / 2, SIZE, SIZE);
        amber.setTranslateX(20 * Math.sin(time * 0.093));
        amber.setTranslateY(8 * Math.cos(time * 0.068));
        soot.setTranslateX(25 * Math.sin(time * 0.13 + 1.7));
        soot.setTranslateY(12 * Math.cos(time * 0.091));
        amber.setOpacity(density * (0.74 - 0.39 * night));
        soot.setOpacity(density * (0.67 - 0.14 * night));
    }

    private static void paint(Canvas layer, Color color, int banks, double opacity, int seed)
    {
        layer.setWidth(SIZE);
        layer.setHeight(SIZE);
        var g = layer.getGraphicsContext2D();
        var random = new Random(seed);
        g.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, color.deriveColor(0, 1, 1, opacity)),
                new Stop(1, color.deriveColor(0, 1, 1, 0))));
        for (int i = 0; i < banks; i++)
        {
            double w = random.nextDouble(230, 510);
            double h = random.nextDouble(90, 260);
            g.fillOval(random.nextDouble(0, SIZE - w), random.nextDouble(0, SIZE - h), w, h);
        }
        g.setFill(color.darker());
        for (int i = 0; i < 95; i++)
        {
            double diameter = random.nextDouble(1.2, 3.2);
            g.setGlobalAlpha(random.nextDouble(0.26, 0.75));
            g.fillOval(random.nextDouble(80, SIZE - 80), random.nextDouble(80, SIZE - 80), diameter, diameter);
        }
    }
}
