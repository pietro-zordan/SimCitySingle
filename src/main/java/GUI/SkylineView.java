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
    final MatchDisplay matchDisplay = new MatchDisplay();
    final TsunamiWave wave = new TsunamiWave();
    final HarborView harbor = new HarborView();
    final CoastFrame frame = new CoastFrame();
    final CruiseShip cruise = new CruiseShip();
    private final IslandWater water = new IslandWater();
    final BoatTraffic boats = new BoatTraffic(new Random().nextLong(), cruise);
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
    private static final double MORNING_ARC =
            DayCycle.sun((DayCycle.DAY - DayCycle.DAWN) * DayCycle.SECONDS).progress() - DAWN_OFFSET;
    private DayNightView.Lighting lighting = DayNightView.lightingAt(0);
    private double time;
    double skyTime;
    private double sunset;
    private double dawn;
    private double snow;
    private boolean thunderstorm;
    private double sunSide;
    private static final double[] RAY_SLOPES = {-0.43, -0.32, -0.23, -0.05, 0.14, 0.25, 0.41};
    private static final double[] RAY_WIDTHS = {0.034, 0.018, 0.095, 0.128, 0.023, 0.076, 0.025};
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
        getChildren().addAll(water, frame, wave.sea, disc, boats.trail, boats, harbor, cruise, passing, matchDisplay);
    }

    // Il mostro emerge dietro gli scafi, lasciando intatti il cielo e il pontile.
    void attachMonster(Canvas hunt, Canvas flight)
    {
        getChildren().addAll(getChildren().indexOf(boats.trail), java.util.List.of(hunt, flight));
    }

    void addReflections(Canvas lightning, Canvas manual)
    {
        getChildren().addAll(getChildren().indexOf(water) + 1, java.util.List.of(lightning, manual));
    }

    Canvas flight() { return aircraft; }
    Canvas flock() { return flock; }

    void follow(MapViewport viewport)
    {
        this.viewport = viewport;
        matchDisplay.follow(viewport);
        wave.follow(viewport);
    }

    @Override
    protected void layoutChildren()
    {
        draw(lighting, time, snow, rain, thunderstorm);
    }

    void moveStorm(double seconds, double storm)
    {
        water.moveStorm(seconds, storm);
    }

    void draw(DayNightView.Lighting light, double seconds, double snow, RainWeather.Frame rain, boolean storm)
    {
        this.lighting = light;
        this.time = seconds;
        this.snow = snow;
        this.thunderstorm = storm;
        this.rain = rain;
        if (!storm || rain.rainbow() == 0) sunSide = 0;
        double w = getWidth();
        double h = getHeight();
        if (viewport == null || w <= 0 || h <= 0)
        {
            harbor.advanceTrade(seconds);
            cruise.advance(seconds);
            return;
        }
        Bounds grid = viewport.fullIsland(this);
        Bounds coast = viewport.visibleIsland(this, grid);
        if (coast.getWidth() <= 0 || coast.getHeight() <= 0)
        {
            harbor.advanceTrade(seconds);
            cruise.advance(seconds);
            return;
        }
        double clear = Math.min(1, light.sun() / 0.82 + light.moon());
        DayCycle.Blend phase = DayCycle.blend(skyTime, DayCycle.SECONDS);
        sunset = phase.weight(DayCycle.Phase.DUSK) * clear;
        dawn = phase.weight(DayCycle.Phase.DAWN) * clear;
        water.update(w, h, coast, light, seconds, snow, sunset, dawn);
        frame.update(grid, coast);
        drawSky(w, h);
        harbor.draw(w, h, grid, coast, time, lighting.lights(), snow);
        cruise.update(time, w, h, harbor.cruiseDock(cruise.pier()));
        boats.draw(w, h, coast, viewport.cellSizeOnScreen(), time, lighting.lights(), snow, rain.clouds());
        var scene = life.sceneAt(time);
        moveFlights(scene, w, h);
        drawPassages(w, h, coast, scene == WaterfrontLife.Scene.METEOR);
    }

    void moveTraffic(double time)
    {
        this.time = time;
        harbor.moveShip(time);
        cruise.move(time);
        boats.move(time);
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

    // Il sole emerge oltre il pannello delle statistiche, poi si raccorda alla traiettoria diurna.
    static Orbit sunrise(double w, double h, double progress)
    {
        double arc = progress - DAWN_OFFSET;
        if (arc >= MORNING_ARC) return orbit(w, h, arc);
        double remaining = 1 - arc / MORNING_ARC;
        double shift = 0.31 * w * remaining * remaining / (2 * (w + h));
        Orbit point = orbit(w, h, Math.max(0, arc + shift));
        double lift = Math.sin(Math.PI * progress / (MORNING_ARC + DAWN_OFFSET));
        return new Orbit(point.x(), point.y() + point.radius() * 0.65 * lift * lift, point.radius());
    }

    private void drawSky(double w, double h)
    {
        DayCycle.Celestial sun = DayCycle.sun(skyTime);
        DayCycle.Celestial moon = DayCycle.moon(skyTime);
        boolean night = moon.visibility() > sun.visibility();
        DayCycle.Celestial astro = night ? moon : sun;
        double progress = astro.progress() - DAWN_OFFSET;
        if (progress < 0) progress++;
        Orbit position = night ? orbit(w, h, progress) : sunrise(w, h, sun.progress());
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
        double lowSun = sunset + dawn;
        double cx = (3 - 1.6 * dx * (night ? 1 : lowSun)) * r;
        double cy = (3 - 1.6 * dy * (night ? 1 : lowSun)) * r;
        disc.relocate(position.x() - cx, position.y() - cy);
        double brightness = night ? lighting.moon() : lighting.sun();
        double strength = astro.visibility() * Math.sqrt(brightness);
        Color color = night ? MOON : SUN.interpolate(Color.web("#ffe58b"), sunset).interpolate(Color.web("#fffbd7"), dawn);
        Color halo = night ? Color.web("#78c9ff") : SUN.interpolate(Color.web("#ff8839"), sunset).interpolate(Color.web("#ffbe6b"), dawn);
        GraphicsContext pen = disc.getGraphicsContext2D();
        pen.clearRect(0, 0, size, disc.getHeight());
        pen.save();
        pen.translate(cx, cy);
        pen.setGlobalAlpha(strength);
        pen.setFill(new RadialGradient(0, 0, 0, 0, 3 * r, false, CycleMethod.NO_CYCLE,
                new Stop(0, color), new Stop(0.39, halo.deriveColor(0, 1, 1, 0.42 + lowSun * 0.28)),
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
            pen.setGlobalAlpha(strength * (1 - 0.85 * lowSun));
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
        pen.setGlobalAlpha(strength);
        Color bottom = night ? Color.web("#98bfff") : Color.web("#ffce39").interpolate(Color.web("#ff543e"), sunset).interpolate(Color.web("#ff9062"), dawn);
        pen.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.WHITE), new Stop(0.4, color), new Stop(1, bottom)));
        pen.fillOval(-r, -r, 2 * r, 2 * r);
        pen.setStroke(night ? MOON : Color.web("#ffb532").interpolate(Color.web("#fff7ca"), lowSun));
        pen.setLineWidth(0.048 * r);
        pen.strokeOval(-r, -r, 2 * r, 2 * r);
        if (night)
        {
            pen.setFill(Color.rgb(85, 140, 202, 0.27));
            pen.fillOval(-0.67 * r, -0.5 * r, 0.5 * r, 0.5 * r);
            pen.fillOval(-0.38 * r, 0.3 * r, 0.32 * r, 0.32 * r);
            pen.fillOval(0.32 * r, -0.35 * r, 0.24 * r, 0.24 * r);
        }
        if (!night && dawn > 0)
        {
            morningReflection(pen, r, dawn * strength);
        }
        else if (night || sunset > 0)
        {
            Moonlight.draw(pen, dx * r, dy * r, dx, dy, 3.35 * r, 1.18 * r,
                    strength * (night ? 1 : lowSun), time, !night);
        }
        if (night)
        {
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
            pen.setGlobalAlpha(strength * (1 - t) * 0.65 * (1 - lowSun));
            pen.strokeLine(x - length, y, x + length, y);
        }
        pen.restore();
    }

    // Riflessi orizzontali sotto il sole nascente, con scintille che seguono le onde.
    private void morningReflection(GraphicsContext pen, double radius, double strength)
    {
        pen.save();
        double width = 1.5 * radius;
        pen.setGlobalAlpha(0.52 * strength);
        pen.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#fffbd7")), new Stop(1, Color.TRANSPARENT)));
        pen.fillOval(-width, radius * 0.4, width * 2, radius * 1.45);
        for (int i = 0; i < 50; i++)
        {
            double t = i / 50.0;
            double pulse = 0.5 + 0.5 * Math.sin(i * 3.2 + time * 2.8);
            double swell = Math.sin(time * 1.7 + i * 0.8);
            double x = radius * (0.32 + t) * Math.sin(i * 2.39 + time * 0.26);
            double y = radius * (0.95 + 1.42 * t) + 2 * swell;
            double half = radius * (0.12 + 0.35 * pulse) * (1 - 0.65 * t);
            pen.setGlobalAlpha(strength * (0.45 + 0.55 * pulse) * (1 - t));
            pen.setStroke(i % 3 == 0 ? SUN : Color.WHITE);
            pen.setLineWidth(1 + 1.7 * pulse);
            pen.strokeLine(x - half, y, x + half, y + swell);
            if (i % 5 == 0)
            {
                double tip = 6 * pulse;
                pen.setLineWidth(1.4);
                pen.strokeLine(x, y - tip, x, y + tip);
            }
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
        if (rain.rainbow() > 0 && lighting.sun() > 0)
        {
            double sun = rain.rainbow() * lighting.sun();
            if (thunderstorm) sunbeams(w, h, sun);
            rainbow(coast, sun);
        }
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

    // La schiarita resta dietro la città. La luce entra dal lato del sole.
    private void sunbeams(double w, double h, double strength)
    {
        if (sunSide == 0)
        {
            Orbit sun = sunrise(w, h, DayCycle.sun(skyTime).progress());
            sunSide = sun.x() < w * 0.5 ? 1 : -1;
        }
        double x = w * (0.5 - sunSide * 0.265);
        g.save();
        g.translate(x, 0);
        g.scale(sunSide, 1);
        g.setGlobalAlpha(strength);
        double radius = h * 0.24;
        g.setFill(new RadialGradient(0, 0, 0, 0, radius, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#fffbd7cf")), new Stop(1, Color.web("#fff9c600"))));
        g.fillRect(-radius, 0, radius * 2, radius);
        for (int i = 0; i < RAY_SLOPES.length; i++)
        {
            double slope = RAY_SLOPES[i] + 0.06 * Math.sin(time * 0.57 + i * 0.16);
            double length = h * (0.39 + 0.12 * Math.cos(i * 2.4));
            double half = RAY_WIDTHS[i] * length;
            g.setFill(new LinearGradient(0, 0, 0, length, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#fffce494")), new Stop(0.55, Color.web("#fff7c43d")),
                    new Stop(1, Color.web("#fff9d400"))));
            g.beginPath();
            g.moveTo(slope * 60 - half * 0.12, 0);
            g.lineTo(slope * 60 + half * 0.12, 0);
            g.lineTo(slope * (60 + length) + half, length);
            g.lineTo(slope * (60 + length) - half, length);
            g.fill();
        }
        // Restano due lembi di nuvola, con il bordo controluce ai lati del varco.
        g.scale(h / 900, h / 900);
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#7d9bb4")), new Stop(0.82, Color.web("#d1e4ec")),
                new Stop(1, Color.web("#fff4d1"))));
        for (int side : new int[]{-1, 1})
        {
            for (int i = 0; i < 6; i++)
            {
                double r = 28 + 12 * Math.sin(i * 2.4 + side);
                double cx = side * (55 + i * 36 + 10 * Math.sin(time * 0.55));
                g.setGlobalAlpha(strength * (0.85 - i * 0.14));
                g.fillOval(cx - 1.4 * r, -r * 1.2, 2.8 * r, 2.1 * r);
            }
        }
        // Scintillii sul tratto di mare illuminato.
        g.setFill(Color.web("#fffee0"));
        for (int i = 0; i < 14; i++)
        {
            double t = time * 1.6 + i * 4.3;
            double px = 56 * Math.sin(i * 9.2) + 6 * Math.sin(t);
            double py = 63 + (i * 73 % 202);
            double size = 1.4 + 2.1 * Math.pow(Math.sin(t), 4);
            g.setGlobalAlpha(strength * size / 4);
            g.fillOval(px - size, py - 0.8, size * 2, 1.6);
            g.fillOval(px - 0.7, py - size * 1.3, 1.4, size * 2.6);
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
