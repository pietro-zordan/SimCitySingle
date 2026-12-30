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
    final Smog smog = new Smog();
    private final Canvas fogBack = new Canvas();
    private final Canvas fogFront = new Canvas();
    private final Canvas clouds = new Canvas();
    private final Canvas charge = new Canvas(460, 110);
    private WeatherCycle.Strike charged;
    private double sourceX;
    private final BoltLayer lightning = new BoltLayer();
    private final BoltLayer manual = new BoltLayer();
    private int shade = -1;
    private MapViewport viewport;
    private java.util.function.BiConsumer<Point2D, Boolean> hit = (point, ignite) -> { };

    void onStrike(java.util.function.BiConsumer<Point2D, Boolean> handler) { hit = handler; }
    void attachReflections(SkylineView sky)
    {
        sky.addReflections(lightning.reflection, manual.reflection);
    }

    void follow(MapViewport viewport) { this.viewport = viewport; }

    WeatherEffects()
    {
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        getChildren().addAll(smog, fogBack, fogFront, clouds, charge, lightning, manual);
    }

    void draw(Pane root, double time, WeatherCycle weather, double lights)
    {
        double mist = weather.fog();
        double storm = weather.storm();
        var strike = weather.flash(time);
        var single = weather.manualFlash(time);
        boolean hazy = viewport != null && smog.advance(time);
        setVisible(root != null && getParent() != null && (hazy || mist > 0 || storm > 0 || strike != null || single != null));
        if (!isVisible()) return;

        Point2D origin = getParent().sceneToLocal(root.localToScene(0, 0));
        Point2D corner = getParent().sceneToLocal(root.localToScene(root.getWidth(), root.getHeight()));
        double w = corner.getX() - origin.getX();
        double h = corner.getY() - origin.getY();
        if (w <= 0 || h <= 0) return;
        resizeRelocate(origin.getX(), origin.getY(), w, h);
        if (hazy) smog.drift(viewport.visibleIsland(this), time, lights);
        fogBack.setVisible(mist > 0);
        fogFront.setVisible(mist > 0);
        clouds.setVisible(storm > 0);
        var upcoming = weather.charging(time);
        charge.setVisible(storm > 0 && upcoming != null);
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
            if (upcoming != null) illuminate(upcoming, w, band, time, storm);
        }
        lightning.draw(strike, time, w, h);
        manual.draw(single, time, w, h);
    }

    // La luce cresce nello stesso banco da cui partirà la scarica.
    private void illuminate(WeatherCycle.Strike strike, double width, double band, double time, double storm)
    {
        if (charged != strike)
        {
            charged = strike;
            Random random = new Random(strike.seed());
            sourceX = Lightning.origin(strike, 1, 1, random).getX();
            GraphicsContext g = charge.getGraphicsContext2D();
            g.clearRect(0, 0, 460, 110);
            g.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#eeefff")), new Stop(0.35, Color.web("#a4bbffb0")),
                    new Stop(1, Color.web("#7375ff00"))));
            g.save();
            g.scale(1, 0.32);
            g.fillOval(0, -160, 460, 460);
            g.restore();
            // Filamenti brevi, confinati alla nube e sfumati verso le estremità.
            for (int side : new int[]{-1, 1})
            {
                double x = 230, y = 18;
                for (int i = 0; i < 13; i++)
                {
                    double nextX = x + side * random.nextDouble(6, 16);
                    double nextY = Math.max(4, Math.min(42, y + random.nextDouble(-9, 10)));
                    g.setGlobalAlpha(0.58 * (1 - i / 13.0));
                    g.setStroke(Color.web("#beccff"));
                    g.setLineWidth(4);
                    g.strokeLine(x, y, nextX, nextY);
                    g.setStroke(Color.WHITE);
                    g.setLineWidth(1.4);
                    g.strokeLine(x, y, nextX, nextY);
                    if (i % 4 == 2)
                    {
                        g.setLineWidth(0.9);
                        g.strokeLine(x, y, x + side * 19, y - 10);
                        g.strokeLine(x + side * 19, y - 10, x + side * 30, y - 9);
                    }
                    x = nextX;
                    y = nextY;
                }
            }
            g.setGlobalAlpha(1);
        }
        double t = 1 - (strike.time() - time) / 0.75;
        charge.setScaleX(band / 100);
        charge.setScaleY(band / 110);
        charge.relocate(width * sourceX - 230, (band - 110) / 2);
        charge.setOpacity(storm * t * t * 0.92);
    }

    // Un comando durante un temporale non sostituisce il fulmine naturale già in corso.
    private final class BoltLayer extends Canvas
    {
        private WeatherCycle.Strike rendered;
        private final Canvas reflection = new Canvas(200, 360);

        BoltLayer()
        {
            reflection.setManaged(false);
            reflection.setMouseTransparent(true);
            reflection.visibleProperty().bind(visibleProperty().and(WeatherEffects.this.visibleProperty()));
            reflection.opacityProperty().bind(opacityProperty());
        }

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
                Lightning bolt = new Lightning(strike, w, h);
                bolt.paint(getGraphicsContext2D(), w, h);
                bolt.reflection(reflection.getGraphicsContext2D());
            }
            // Sotto le barche, lungo il lato della costa più vicino al fulmine.
            if (viewport != null && reflection.getParent() instanceof SkylineView sea)
            {
                var coast = viewport.visibleIsland(sea);
                double scale = Math.min(sea.getWidth() / 1400, sea.getHeight() / 900);
                double x = strike.x() * sea.getWidth() < coast.getCenterX()
                        ? coast.getMinX() - 95 * scale : coast.getMaxX() + 95 * scale;
                double y = Math.min(0.79, strike.y() + 0.07) * sea.getHeight();
                reflection.setScaleX(scale);
                reflection.setScaleY(scale);
                reflection.relocate(x - 100, y - 180);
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
