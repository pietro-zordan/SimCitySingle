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
import util.DayCycle;

import java.util.Random;

// Il mare è dietro al gioco. Non sposta la griglia, non cattura input e non ha un timer proprio.
final class SkylineView extends Pane
{
    private static final Color INK = Color.web("#07152f");
    private static final Color SUN = Color.web("#fff3ad");
    private static final Color MOON = Color.web("#e7faff");
    private final IslandWater water = new IslandWater();
    private final Canvas disc = new Canvas();
    private final Canvas passing = new Canvas();
    private final GraphicsContext g = passing.getGraphicsContext2D();
    private final WaterfrontLife life = new WaterfrontLife(new Random().nextLong());
    private MapViewport viewport;
    static final double ORBIT_SPACE = 60;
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
        passing.setManaged(false);
        getChildren().addAll(water, disc, passing);
    }

    void follow(MapViewport viewport)
    {
        this.viewport = viewport;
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
        Bounds coast = viewport.visibleIsland(this);
        if (coast.getWidth() <= 0 || coast.getHeight() <= 0) return;
        water.update(w, h, coast, light, seconds);
        drawSky(coast);
        drawPassages(w, h);
    }

    record Orbit(double x, double y, double radius) { }

    // Un giro in senso orario dal centro del lato inferiore, con angoli arrotondati.
    // Si misura la distanza lungo i lati e gli archi per non accelerare nelle curve.
    static Orbit orbit(Bounds coast, double scale, double progress)
    {
        double offset = ORBIT_SPACE * 0.53 * scale;
        double radius = offset * 0.55;
        double width = coast.getWidth();
        double height = coast.getHeight();
        double arc = Math.PI * offset / 2;
        double perimeter = 2 * (width + height) + 4 * arc;
        double distance = (progress * perimeter + width / 2) % perimeter;
        double x = coast.getMaxX();
        double y = coast.getMaxY();

        for (int side = 0; side < 4; side++)
        {
            double length = side % 2 == 0 ? width : height;
            double angle = (side + 1) * Math.PI / 2;
            double dx = -Math.sin(angle);
            double dy = Math.cos(angle);
            if (distance < length)
            {
                return new Orbit(x + dx * distance + dy * offset, y + dy * distance - dx * offset, radius);
            }
            x += dx * length;
            y += dy * length;
            distance -= length;
            if (distance <= arc)
            {
                double theta = angle + distance / offset;
                return new Orbit(x + Math.cos(theta) * offset, y + Math.sin(theta) * offset, radius);
            }
            distance -= arc;
        }
        return new Orbit(coast.getMaxX(), coast.getMaxY() + offset, radius);
    }

    private void drawSky(Bounds coast)
    {
        DayCycle.Celestial sun = DayCycle.sun(time);
        DayCycle.Celestial moon = DayCycle.moon(time);
        boolean night = moon.visibility() > sun.visibility();
        DayCycle.Celestial astro = night ? moon : sun;
        double scale = viewport.getView().getLocalToSceneTransform().getMxx();
        Orbit position = orbit(coast, scale, astro.progress());
        double r = position.radius();
        disc.setVisible(r > 1 && astro.visibility() > 0);
        if (!disc.isVisible()) return;

        double size = Math.ceil(6 * r);
        if (disc.getWidth() != size)
        {
            disc.setWidth(size);
            disc.setHeight(Math.ceil(r * 7.5));
        }
        disc.relocate(position.x() - 3 * r, position.y() - 3 * r);
        double brightness = night ? lighting.moon() : lighting.sun();
        double strength = astro.visibility() * Math.sqrt(brightness);
        Color color = night ? MOON : SUN;
        GraphicsContext pen = disc.getGraphicsContext2D();
        pen.clearRect(0, 0, size, disc.getHeight());
        pen.save();
        pen.translate(3 * r, 3 * r);
        pen.setGlobalAlpha(strength);
        pen.setFill(new RadialGradient(0, 0, 0, 0, 3 * r, false, CycleMethod.NO_CYCLE,
                new Stop(0, color), new Stop(0.39, color.deriveColor(0, 1, 1, 0.42)),
                new Stop(1, Color.TRANSPARENT)));
        pen.fillRect(-3 * r, -3 * r, 6 * r, 6 * r);
        pen.setLineCap(StrokeLineCap.ROUND);
        // Il bordo scuro separa il disco dalla schiuma chiara.
        pen.setFill(Color.web("#0d3b5f", 0.46));
        pen.fillOval(-1.48 * r, -1.48 * r, 2.96 * r, 2.96 * r);
        pen.setStroke(night ? MOON : Color.web("#ffc34c"));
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
                double dx = r * Math.cos(angle);
                double dy = r * Math.sin(angle);
                double reach = 1.45 + 0.1 * Math.sin(time + i);
                pen.strokeLine(1.19 * dx, 1.19 * dy, reach * dx, reach * dy);
            }
        }
        Color bottom = night ? Color.web("#acd9fb") : Color.web("#ffc552");
        pen.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.WHITE), new Stop(0.4, color), new Stop(1, bottom)));
        pen.fillOval(-r, -r, 2 * r, 2 * r);
        pen.setStroke(night ? MOON : Color.web("#ed921d"));
        pen.setLineWidth(0.075 * r);
        pen.strokeOval(-r, -r, 2 * r, 2 * r);
        if (night)
        {
            pen.setFill(Color.rgb(85, 140, 202, 0.27));
            pen.fillOval(-0.67 * r, -0.5 * r, 0.5 * r, 0.5 * r);
            pen.fillOval(-0.38 * r, 0.3 * r, 0.32 * r, 0.32 * r);
            pen.fillOval(0.32 * r, -0.35 * r, 0.24 * r, 0.24 * r);
        }
        // Riflesso spezzato delle onde, più tenue allontanandosi dal disco.
        for (int i = 0; i < 16; i++)
        {
            double t = i / 16.0;
            double offset = r * (0.21 + t * 0.6) * Math.sin(time * 1.4 + i * 2.4);
            double length = r * (0.66 - t * 0.35) * (1 + 0.5 * Math.sin(i + time * 2));
            double y = r * (1.64 + t * 2.84);
            pen.setLineWidth(r * 0.07);
            pen.setGlobalAlpha(strength * (1 - t) * 0.78);
            pen.strokeLine(offset - length, y, offset + length, y);
        }
        pen.restore();
    }

    // Si aggiorna soltanto la fascia interessata dal passaggio. A riposo il livello resta nascosto.
    private void drawPassages(double w, double h)
    {
        WaterfrontLife.Scene scene = life.sceneAt(time);
        boolean weather = rain.clouds() > 0 || rain.rainbow() > 0;
        passing.setVisible(scene != null || weather);
        if (!passing.isVisible()) return;

        boolean boat = scene == WaterfrontLife.Scene.BOAT;
        double top = boat && !weather ? Math.floor(h * 0.75) : 0;
        double height = Math.ceil((boat ? h : h * 0.56) - top);
        if (passing.getWidth() != w || passing.getHeight() != height)
        {
            passing.setWidth(w);
            passing.setHeight(height);
        }
        passing.relocate(0, top);
        g.clearRect(0, 0, w, height);
        g.save();
        g.translate(0, -top);
        if (rain.clouds() > 0) rainClouds(lighting, w, h, time, rain.clouds());
        if (rain.rainbow() > 0 && lighting.sun() > 0) rainbow(w, h, rain.rainbow() * lighting.sun());
        if (scene != null) life.draw(g, w, h, time, lighting, snow, rain);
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

    // L'arcobaleno compare sul mare solo se torna la luce del sole.
    private void rainbow(double w, double h, double strength)
    {
        double radius = Math.min(w * 0.25, h * 0.40);
        double band = radius * 0.018;
        g.save();
        g.setGlobalAlpha(0.33 * strength);
        g.setLineWidth(band + 0.5);
        for (String color : new String[]{"#ff7169", "#ffba62", "#fff38a", "#76f3bf", "#7edfff", "#a18aff"})
        {
            g.setStroke(Color.web(color));
            g.strokeArc(w * 0.74 - radius, h * 0.55 - radius, radius * 2, radius * 2,
                    0, 180, javafx.scene.shape.ArcType.OPEN);
            radius -= band;
        }
        g.restore();
    }

}
