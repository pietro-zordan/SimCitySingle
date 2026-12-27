package GUI;

import javafx.geometry.Bounds;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.transform.Rotate;
import util.DayCycle;

import java.util.Random;

// Il mare è dietro al gioco. Non sposta la griglia, non cattura input e non ha un timer proprio.
final class SkylineView extends Pane
{
    private static final Color INK = Color.web("#07152f");
    private static final Color SUN = Color.web("#fff3ad");
    private static final Color MOON = Color.web("#e7faff");
    private static final Color[] RAINBOW = {Color.web("#ff6967"), Color.web("#ffac48"), Color.web("#fff475"),
            Color.web("#62f59b"), Color.web("#5acaff"), Color.web("#9470ff"), Color.web("#e797ff")};
    final TsunamiWave wave = new TsunamiWave();
    final HarborView harbor = new HarborView();
    final CoastFrame frame = new CoastFrame();
    private final IslandWater water = new IslandWater();
    final BoatTraffic boats = new BoatTraffic(new Random().nextLong());
    private final Canvas disc = new Canvas();
    private final Canvas aircraft = new Canvas(220, 42);
    private final Canvas flock = new Canvas(150, 100);
    private boolean beacon;
    private double lastWingFrame = Double.NEGATIVE_INFINITY;
    private final Rotate heading = new Rotate(0, 195, 21);
    private final Canvas passing = new Canvas();
    private final GraphicsContext g = passing.getGraphicsContext2D();
    private final WaterfrontLife life = new WaterfrontLife(new Random().nextLong());
    private MapViewport viewport;
    private static final double DAWN_OFFSET = DayCycle.sun(0).progress();
    private DayNightView.Lighting lighting = DayNightView.lightingAt(0);
    private double time;
    private double snow;
    private RainWeather.Frame rain = RainWeather.CLEAR;

    SkylineView()
    {
        setMinSize(0, 0);
        setPrefSize(0, 0);
        setMouseTransparent(true);
        disc.setManaged(false);
        aircraft.setManaged(false);
        aircraft.setMouseTransparent(true);
        aircraft.setVisible(false);
        aircraft.getTransforms().add(heading);
        flock.setManaged(false);
        flock.setMouseTransparent(true);
        flock.setVisible(false);
        passing.setManaged(false);
        getChildren().addAll(water, frame, wave.sea, disc, boats.trail, boats, harbor, passing);
    }

    // Il mostro emerge dietro gli scafi, lasciando intatti il cielo e il pontile.
    void attachMonster(Canvas hunt, Canvas flight)
    {
        getChildren().addAll(getChildren().indexOf(boats.trail), java.util.List.of(hunt, flight));
    }

    void setAtSea(boolean active)
    {
        water.setAtSea(active);
    }

    Canvas flight() { return aircraft; }
    Canvas flock() { return flock; }

    void follow(MapViewport viewport)
    {
        this.viewport = viewport;
        wave.follow(viewport);
    }

    @Override
    protected void layoutChildren()
    {
        draw(lighting, time, snow, rain);
    }

    void draw(DayNightView.Lighting light, double seconds, double snow, RainWeather.Frame rain)
    {
        this.lighting = light;
        this.time = seconds;
        this.snow = snow;
        this.rain = rain;
        double w = getWidth();
        double h = getHeight();
        if (viewport == null || w <= 0 || h <= 0) return;
        Bounds grid = viewport.fullIsland(this);
        Bounds coast = viewport.visibleIsland(this, grid);
        if (coast.getWidth() <= 0 || coast.getHeight() <= 0) return;
        water.update(w, h, coast, light, seconds, snow);
        frame.update(grid, coast);
        drawSky(w, h);
        boats.draw(w, h, coast, viewport.cellSizeOnScreen(), time, lighting.lights(), snow, rain.clouds());
        harbor.draw(w, h, grid, coast, time, lighting.lights(), snow);
        var scene = life.sceneAt(time);
        moveFlights(scene, w, h);
        drawPassages(w, h, coast, scene == WaterfrontLife.Scene.METEOR);
    }

    void moveTraffic(double time)
    {
        this.time = time;
        boats.move(time);
        harbor.moveShip(time);
        moveFlights(life.sceneAt(time), getWidth(), getHeight());
    }

    record Orbit(double x, double y, double radius) { }

    // Il centro segue il bordo dello schermo, anche durante lo zoom della griglia.
    static Orbit orbit(double w, double h, double progress)
    {
        double radius = Math.min(78, Math.min(w, h) * 0.079);
        double distance = (progress % 1) * 2 * (w + h);
        if (distance <= w) return new Orbit(distance, 0, radius);
        distance -= w;
        if (distance <= h) return new Orbit(w, distance, radius);
        distance -= h;
        if (distance <= w) return new Orbit(w - distance, h, radius);
        return new Orbit(0, h - (distance - w), radius);
    }

    private void drawSky(double w, double h)
    {
        DayCycle.Celestial sun = DayCycle.sun(time);
        DayCycle.Celestial moon = DayCycle.moon(time);
        boolean night = moon.visibility() > sun.visibility();
        DayCycle.Celestial astro = night ? moon : sun;
        double progress = astro.progress() - DAWN_OFFSET;
        if (progress < 0) progress++;
        Orbit position = orbit(w, h, progress);
        double r = position.radius();
        disc.setVisible(r > 1 && astro.visibility() > 0);
        if (!disc.isVisible()) return;

        double size = Math.ceil(6 * r);
        if (disc.getWidth() != size)
        {
            disc.setWidth(size);
            disc.setHeight(size);
        }
        double inward = Math.hypot(w / 2 - position.x(), h / 2 - position.y());
        double dx = (w / 2 - position.x()) / inward;
        double dy = (h / 2 - position.y()) / inward;
        // La parte del canvas che sarebbe fuori dallo schermo ospita il riflesso.
        double cx = night ? (3 - 1.6 * dx) * r : 3 * r;
        double cy = night ? (3 - 1.6 * dy) * r : 3 * r;
        disc.relocate(position.x() - cx, position.y() - cy);
        double brightness = night ? lighting.moon() : lighting.sun();
        double strength = astro.visibility() * Math.sqrt(brightness);
        Color color = night ? MOON : SUN;
        GraphicsContext pen = disc.getGraphicsContext2D();
        pen.clearRect(0, 0, size, disc.getHeight());
        pen.save();
        pen.translate(cx, cy);
        pen.setGlobalAlpha(strength);
        pen.setFill(new RadialGradient(0, 0, 0, 0, 3 * r, false, CycleMethod.NO_CYCLE,
                new Stop(0, color), new Stop(0.39, color.deriveColor(0, 1, 1, 0.42)),
                new Stop(1, Color.TRANSPARENT)));
        pen.fillRect(-3 * r, -3 * r, 6 * r, 6 * r);
        pen.setLineCap(StrokeLineCap.ROUND);
        // Il bagliore rimane sul mare dietro ai pulsanti.
        pen.setStroke(night ? MOON : Color.web("#ffdb62"));
        if (night)
        {
            for (int i = 0; i < 10; i++)
            {
                double x = Math.cos(2.4 * i) * r * (1.55 + i * 0.12);
                double y = Math.sin(2.4 * i) * r * 1.65;
                double ray = r * (0.06 + 0.045 * Math.sin(time * 1.8 + i));
                pen.strokeLine(x - ray, y, x + ray, y);
                pen.strokeLine(x, y - 1.4 * ray, x, y + 1.4 * ray);
            }
        }
        else
        {
            pen.setLineWidth(r * 0.10);
            for (int i = 0; i < 12; i++)
            {
                double angle = i * Math.PI / 6 + 0.04 * Math.sin(time * 0.54);
                double rayX = r * Math.cos(angle);
                double rayY = r * Math.sin(angle);
                double reach = 1.45 + 0.1 * Math.sin(time + i);
                pen.strokeLine(1.19 * rayX, 1.19 * rayY, reach * rayX, reach * rayY);
            }
        }
        Color bottom = night ? Color.web("#acd9fb") : Color.web("#ffce39");
        pen.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.WHITE), new Stop(0.4, color), new Stop(1, bottom)));
        pen.fillOval(-r, -r, 2 * r, 2 * r);
        pen.setStroke(night ? MOON : Color.web("#ffb532"));
        pen.setLineWidth(0.048 * r);
        pen.strokeOval(-r, -r, 2 * r, 2 * r);
        if (night)
        {
            pen.setFill(Color.rgb(85, 140, 202, 0.27));
            pen.fillOval(-0.67 * r, -0.5 * r, 0.5 * r, 0.5 * r);
            pen.fillOval(-0.38 * r, 0.3 * r, 0.32 * r, 0.32 * r);
            pen.fillOval(0.32 * r, -0.35 * r, 0.24 * r, 0.24 * r);
        }
        if (night)
        {
            Moonlight.draw(pen, dx * 1.1 * r, dy * 1.1 * r, dx, dy, 3.25 * r, 1.06 * r, strength, time);
            pen.restore();
            return;
        }
        pen.setStroke(color);
        for (int i = 0; i < 13; i++)
        {
            double t = i / 13.0;
            double offset = r * (0.25 + t * 0.48) * Math.sin(time * 1.4 + i * 2.4);
            double distance = r * (1.72 + t);
            double x = dx * distance - dy * offset;
            double y = dy * distance + dx * offset;
            double length = r * (0.19 - t * 0.1) * (1 + 0.5 * Math.sin(i + time * 2));
            pen.setLineWidth(r * 0.038);
            pen.setGlobalAlpha(strength * (1 - t) * 0.65);
            pen.strokeLine(x - length, y, x + length, y);
        }
        pen.restore();
    }

    // La posizione segue ogni fotogramma. Cambiano solo le ali e il lampeggiante.
    private void moveFlights(WaterfrontLife.Scene scene, double w, double h)
    {
        double clear = 1 - Math.max(snow, rain.clouds());
        boolean flying = scene == WaterfrontLife.Scene.PLANE && clear > 0 && aircraft.getParent() != null;
        if (flying)
        {
            var route = life.flight(w, h);
            position(aircraft, route.x(), route.y(), 195, 21);
            heading.setAngle(route.angle());
            aircraft.setOpacity(clear);
            boolean blink = time % 1.7 < 0.23;
            if (!aircraft.isVisible() || blink != beacon)
            {
                beacon = blink;
                life.drawPlane(aircraft.getGraphicsContext2D(), blink);
            }
        }
        aircraft.setVisible(flying);

        boolean birds = scene == WaterfrontLife.Scene.GULLS && clear > 0 && flock.getParent() != null;
        if (birds)
        {
            var route = life.flock(w, h, time);
            position(flock, route.x(), route.y(), route.anchorX(), 50);
            flock.setOpacity(clear * route.opacity());
            if (!flock.isVisible() || time < lastWingFrame || time - lastWingFrame >= 1.0 / 30)
            {
                lastWingFrame = time;
                life.drawGulls(flock.getGraphicsContext2D(), time, route);
            }
        }
        flock.setVisible(birds);
    }

    private void position(Canvas sprite, double x, double y, double anchorX, double anchorY)
    {
        var point = sprite.getParent().sceneToLocal(localToScene(x, y));
        sprite.setTranslateX(point.getX() - anchorX);
        sprite.setTranslateY(point.getY() - anchorY);
    }

    // Il livello largo quanto la finestra serve solo per il meteo e la meteora.
    private void drawPassages(double w, double h, Bounds coast, boolean meteor)
    {
        boolean weather = rain.clouds() > 0 || rain.rainbow() > 0;
        passing.setVisible(meteor || weather);
        if (!passing.isVisible()) return;

        double height = Math.ceil(h * 0.56);
        if (passing.getWidth() != w || passing.getHeight() != height)
        {
            passing.setWidth(w);
            passing.setHeight(height);
        }
        g.clearRect(0, 0, w, height);
        g.save();
        if (rain.clouds() > 0) rainClouds(lighting, w, h, time, rain.clouds());
        if (rain.rainbow() > 0 && lighting.sun() > 0) rainbow(coast, rain.rainbow() * lighting.sun());
        if (meteor) life.drawMeteor(g, w, h, 1 - Math.max(snow, rain.clouds()));
        g.restore();
    }

    // Banchi di nubi a due profondità, con una base ondulata che scorre nel vento.
    private void rainClouds(DayNightView.Lighting light, double w, double h, double time, double amount)
    {
        g.save();
        for (int layer = 0; layer < 2; layer++)
        {
            double unit = h * (0.09 + 0.04 * layer);
            double y = h * (0.18 - layer * 0.09);
            double offset = time * (8 + 7 * layer) % (unit * 4);
            g.setFill(light.top().interpolate(INK, 0.28 + 0.19 * layer));
            g.setGlobalAlpha(amount * (0.4 + 0.18 * layer));
            g.beginPath();
            g.moveTo(-unit * 5, -1);
            for (double x = offset - unit * 5; x < w + unit; x += unit * 4)
            {
                g.lineTo(x, y);
                g.bezierCurveTo(x + unit * 0.2, y + unit, x + unit * 1.1, y + unit, x + unit * 1.5, y + unit * 0.4);
                g.bezierCurveTo(x + unit * 2, y + unit, x + unit * 3.7, y + unit * 0.5, x + unit * 4, y);
            }
            g.lineTo(w + unit * 5, -1);
            g.closePath();
            g.fill();
        }
        g.restore();
    }

    record Rainbow(double center, double base, double radiusX, double radiusY, double band) { }

    // Usa solo il cielo sopra le celle visibili, anche con la mappa ingrandita e decentrata.
    static Rainbow rainbowAbove(Bounds coast, double canvasHeight)
    {
        double space = Math.max(0, Math.min(canvasHeight, coast.getMinY()));
        double radiusX = Math.min(coast.getWidth() * 0.46, space * 2);
        double radiusY = Math.min(space * 0.82, radiusX * 0.72);
        double band = radiusY * 0.046;
        return new Rainbow(coast.getCenterX(), space * 0.91, radiusX, radiusY, band);
    }

    private void rainbow(Bounds coast, double strength)
    {
        Rainbow arc = rainbowAbove(coast, passing.getHeight());
        if (arc.band() < 0.5) return;
        g.save();
        g.setGlobalAlpha(0.65 * strength);
        g.setLineWidth(arc.band() + 0.5);
        double rx = arc.radiusX();
        double ry = arc.radiusY();
        for (Color color : RAINBOW)
        {
            // Le estremità svaniscono poco sopra il bordo dell'isola.
            g.setStroke(new LinearGradient(0, arc.base() - ry, 0, arc.base(), false, CycleMethod.NO_CYCLE,
                    new Stop(0.48, color), new Stop(1, Color.TRANSPARENT)));
            g.strokeArc(arc.center() - rx, arc.base() - ry, 2 * rx, 2 * ry, 0, 180,
                    javafx.scene.shape.ArcType.OPEN);
            rx -= arc.band();
            ry -= arc.band();
        }
        g.restore();
    }
}
