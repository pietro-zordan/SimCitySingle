package GUI;

import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

import java.util.Random;

// Sopra la griglia, sotto i pannelli. I livelli si spostano senza ridisegnare ogni fotogramma.
final class WeatherEffects extends Pane
{
    private final Canvas fogBack = new Canvas();
    private final Canvas fogFront = new Canvas();
    private final Canvas clouds = new Canvas();
    private final BoltLayer lightning = new BoltLayer();
    private final BoltLayer manual = new BoltLayer();
    private int shade = -1;
    private MapViewport viewport;
    private java.util.function.BiConsumer<Point2D, Boolean> hit = (point, ignite) -> { };

    void onStrike(java.util.function.BiConsumer<Point2D, Boolean> handler) { hit = handler; }
    void follow(MapViewport viewport) { this.viewport = viewport; }

    WeatherEffects()
    {
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        getChildren().addAll(fogBack, fogFront, clouds, lightning, manual);
    }

    void draw(Pane root, double time, WeatherCycle weather, double lights)
    {
        double mist = weather.fog();
        double storm = weather.storm();
        var strike = weather.flash(time);
        var single = weather.manualFlash(time);
        setVisible(root != null && getParent() != null && (mist > 0 || storm > 0 || strike != null || single != null));
        if (!isVisible()) return;

        Point2D origin = getParent().sceneToLocal(root.localToScene(0, 0));
        Point2D corner = getParent().sceneToLocal(root.localToScene(root.getWidth(), root.getHeight()));
        double w = corner.getX() - origin.getX();
        double h = corner.getY() - origin.getY();
        if (w <= 0 || h <= 0) return;
        resizeRelocate(origin.getX(), origin.getY(), w, h);
        fogBack.setVisible(mist > 0);
        fogFront.setVisible(mist > 0);
        clouds.setVisible(storm > 0);
        if (mist > 0)
        {
            int level = (int) Math.round(lights * 5);
            if (shade != level)
            {
                shade = level;
                fog(fogBack, 35, shade / 5.0);
                fog(fogFront, 97, shade / 5.0);
            }
            drift(fogBack, w, h, mist, 0.17 * Math.sin(time * 0.069));
            drift(fogFront, w, h, mist, 0.2 * Math.cos(time * 0.104));
        }
        if (storm > 0)
        {
            int width = (int) Math.ceil(w * 1.32);
            int height = (int) Math.ceil(h * 0.10);
            if (clouds.getWidth() != width || clouds.getHeight() != height) clouds(width, height);
            // Adatta la fascia al margine sopra la prima riga, anche durante lo zoom.
            double top = viewport == null ? height : viewport.visibleIsland(this).getMinY();
            double band = Math.max(0, Math.min(height, top - 3));
            clouds.setScaleY(band / height);
            clouds.setTranslateY((band - height) / 2);
            clouds.setTranslateX(w * (0.15 * Math.sin(time * 0.11) - 0.16));
            clouds.setOpacity(0.91 * storm);
        }
        lightning.draw(strike, time, w, h);
        manual.draw(single, time, w, h);
    }

    // Un comando durante un temporale non sostituisce il fulmine naturale già in corso.
    private final class BoltLayer extends Canvas
    {
        private WeatherCycle.Strike rendered;

        void draw(WeatherCycle.Strike strike, double time, double w, double h)
        {
            setVisible(strike != null);
            if (strike == null) return;
            if (strike != rendered || getWidth() != w || getHeight() != h)
            {
                // Il comando manuale ha già gestito il bersaglio. Solo il temporale tenta l'accensione qui.
                if (rendered != strike)
                {
                    hit.accept(localToScene(strike.x() * w, strike.y() * h), this == lightning && strike.canIgnite());
                }
                rendered = strike;
                setWidth(w);
                setHeight(h);
                new Lightning(strike, w, h).paint(getGraphicsContext2D(), w, h);
            }
            setOpacity(Lightning.brightness(time - strike.time()) * (0.67 + 0.33 * strike.strength()));
        }
    }

    // Due strati di nubi con il bordo inferiore chiaro e la parte alta in ombra.
    private void clouds(int width, int height)
    {
        clouds.setWidth(width);
        clouds.setHeight(height);
        GraphicsContext g = clouds.getGraphicsContext2D();
        g.clearRect(0, 0, width, height);
        Random random = new Random(87);
        for (int layer = 0; layer < 3; layer++)
        {
            Color base = Color.web("#8793a3").interpolate(Color.web("#2b3447"), layer * 0.44);
            double line = height * (0.48 - 0.2 * layer);
            for (double x = 0; x < width + height; x += height * 0.44)
            {
                double y = line - height * random.nextDouble(0.04, 0.27);
                double radius = height * random.nextDouble(0.30, 0.53);
                g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                        new Stop(0, base.darker()), new Stop(0.87, base),
                        new Stop(1, base.interpolate(Color.web("#dae4f6"), 0.23))));
                g.fillOval(x - radius * 1.6, y - radius, radius * 3.2, radius * 2);
            }
        }
    }

    private void fog(Canvas layer, int seed, double night)
    {
        layer.setWidth(540);
        layer.setHeight(240);
        GraphicsContext g = layer.getGraphicsContext2D();
        g.clearRect(0, 0, 540, 240);
        Random random = new Random(seed);
        Color color = Color.web("#f5fbff").interpolate(Color.web("#9cb1c9"), night * 0.79);
        for (int i = 0; i < 145; i++)
        {
            double x = random.nextDouble(540);
            double y = random.nextDouble(240);
            double r = random.nextDouble(30, 92);
            g.save();
            g.translate(x, y);
            g.scale(1, random.nextDouble(0.13, 0.38));
            g.setFill(new RadialGradient(0, 0, 0, 0, r, false, CycleMethod.NO_CYCLE,
                    new Stop(0, color.deriveColor(0, 1, 1, 0.42)), new Stop(1, Color.TRANSPARENT)));
            g.fillOval(-r, -r, 2 * r, 2 * r);
            g.restore();
        }
    }

    private void drift(Canvas layer, double w, double h, double amount, double shift)
    {
        layer.setScaleX(w * 1.55 / layer.getWidth());
        layer.setScaleY(h * 1.12 / layer.getHeight());
        layer.relocate((w - layer.getWidth()) / 2 + w * shift, (h - layer.getHeight()) / 2);
        layer.setOpacity(amount * 0.53);
    }
}
