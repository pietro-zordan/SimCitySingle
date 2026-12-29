package GUI;

import controller.Controller;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.image.WritableImage;
import model.ConstructionType;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

// Due piani di pioggia, uno dietro ai comandi e uno sopra le costruzioni.
final class RainLayer extends Canvas
{
    private static final Color WATER = Color.web("#c8ecff");
    private static final Color AMBER = Color.web("#ffdc89");
    private static final Color GLINT = Color.web("#fffbd7");
    private static final RadialGradient MIST = new RadialGradient(0, 0, 0.5, 0.5, 0.5, true,
            CycleMethod.NO_CYCLE, new Stop(0, GLINT), new Stop(0.16, Color.web("#ffe490b5")),
            new Stop(0.42, Color.web("#ffbc5560")), new Stop(0.72, Color.web("#ffad421e")),
            new Stop(1, Color.web("#ffad4200")));
    private boolean halosPainted;
    private static final Color PUDDLE = Color.web("#72b1d0");
    private static final int DEPTHS = 10;
    private static final int ANGLES = 7;
    private final WritableImage[][] streaks = new WritableImage[ANGLES][DEPTHS];
    private record Drop(double x, double y, double depth) { }
    private record Road(double x, double y, boolean lamp, int direction, double phase) { }
    private record Cell(int row, int column) { }
    private final Map<Cell, Road> roads = new HashMap<>();
    private final boolean onMap;
    private final Drop[] drops;

    RainLayer(boolean onMap)
    {
        this.onMap = onMap;
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        Random random = new Random();
        drops = new Drop[onMap ? 420 : 1600];
        for (int i = 0; i < drops.length; i++)
        {
            drops[i] = new Drop(random.nextDouble(), random.nextDouble(), random.nextDouble());
        }
    }

    // Prepara una volta le gocce inclinate. JavaFX può riusarle senza tracciare
    // migliaia di segmenti con spessori e trasparenze diversi a ogni fotogramma.
    private WritableImage streak(int angle, int layer)
    {
        if (streaks[angle][layer] != null) return streaks[angle][layer];
        double depth = (layer + 0.5) / DEPTHS;
        double slope = (38 + 104.0 * angle / (ANGLES - 1)) / 500;
        int length = (int) Math.round((0.65 + depth * 0.85) * (onMap ? 8 : 15));
        var image = new WritableImage((int) Math.ceil(length * slope) + 4, length);
        var pixels = image.getPixelWriter();
        double radius = 0.35 + depth * 0.425;
        for (int y = 0; y < length; y++)
        {
            double center = 1 + y * slope;
            for (int x = (int) center - 1; x <= (int) center + 2; x++)
            {
                double coverage = Math.min(1, Math.min(2 * radius, radius + 0.5 - Math.abs(x - center)));
                if (coverage > 0) pixels.setColor(x, y, WATER.deriveColor(0, 1, 1, coverage * (0.17 + depth * 0.47)));
            }
        }
        streaks[angle][layer] = image;
        return image;
    }

    // Aggiorna i riflessi solo quando la griglia ridisegna una casella.
    void updateRoad(double x, double y, int row, int column, Controller.CellState state)
    {
        halosPainted = false;
        Cell key = new Cell(row, column);
        if (state == null || state.empty() || state.onFire() || state.displayType() != ConstructionType.ROAD)
        {
            roads.remove(key);
            return;
        }
        boolean lamp = state.powered() && CityTiles.hasLamp(row, column);
        roads.put(key, new Road(x, y, lamp, row % 2 == 0 ? 1 : -1, (row * 0.673 + column * 0.377) % 1));
    }

    void resetGrid(double width, double height)
    {
        halosPainted = false;
        roads.clear();
        setWidth(width);
        setHeight(height);
    }

    // Pioggia e nebbia si escludono. Gli aloni riusano lo stesso livello della strada.
    void fog(double amount, double lights)
    {
        setVisible(amount > 0 && lights > 0);
        if (!isVisible()) return;
        setOpacity(amount * Math.sqrt(lights));
        if (halosPainted) return;
        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        halos(g);
        halosPainted = true;
    }

    void halos(GraphicsContext g)
    {
        g.setFill(MIST);
        for (Road road : roads.values())
        {
            if (!road.lamp) continue;
            double offset = 15 - road.direction * 9;
            g.fillOval(road.x + offset - 17, road.y + offset - 17, 34, 34);
        }
    }

    void draw(double time, RainWeather.Frame rain, double lights)
    {
        halosPainted = false;
        setOpacity(1);
        double width = getWidth();
        double height = getHeight();
        setVisible(width > 0 && height > 0 && (rain.drops() > 0 || onMap && rain.wet() > 0));
        if (!isVisible())
        {
            return;
        }

        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, width, height);
        paint(g, time, rain, lights);
    }

    void paint(GraphicsContext g, double time, RainWeather.Frame rain, double lights)
    {
        double width = getWidth(), height = getHeight();
        g.setStroke(WATER);
        if (onMap)
        {
            reflections(g, time, rain, lights);
        }
        else
        {
            ripples(g, time, width, height, rain.drops());
        }

        if (rain.drops() == 0)
        {
            g.setGlobalAlpha(1);
            return;
        }
        g.setGlobalAlpha(rain.drops());
        // Il vento piega le traiettorie. Le gocce vicine sono più lunghe e veloci.
        double wind = time * 90 + 40 * Math.sin(time * 1.3);
        int angle = (int) Math.round((ANGLES - 1) * (1 + Math.cos(time * 1.3)) / 2);
        int count = Math.min(drops.length, (int) (width * height / (onMap ? 2150 : 1320)));
        for (int i = 0; i < count; i++)
        {
            Drop drop = drops[i];
            double speed = 0.65 + drop.depth * 0.85;
            double x = (drop.x * (width + 20) + speed * wind) % (width + 20) - 10;
            double y = (drop.y * (height + 32) + speed * time * 500) % (height + 32) - 16;
            g.drawImage(streak(angle, (int) (drop.depth * DEPTHS)), Math.round(x) - 1, Math.round(y));
        }
        g.setGlobalAlpha(1);
    }

    // Cerchi più piccoli in lontananza, sotto la banchina del lungomare.
    private void ripples(GraphicsContext g, double time, double width, double height, double intensity)
    {
        int count = Math.min(drops.length, (int) (width / 8));
        g.setLineWidth(1.2);
        for (int i = 0; i < count; i++)
        {
            Drop drop = drops[i];
            double t = time * (1.3 + drop.depth) + drop.y;
            double age = t % 1;
            double x = (drop.x + Math.floor(t) * 0.618) % 1 * width;
            double y = (0.79 + 0.21 * drop.depth) * height;
            double radius = (2 + 17 * age) * (0.4 + drop.depth);
            g.setGlobalAlpha(intensity * (1 - age) * 0.68);
            g.strokeOval(x - radius, y - radius * 0.22, 2 * radius, radius * 0.44);
        }
    }

    private void reflections(GraphicsContext g, double time, RainWeather.Frame rain, double lights)
    {
        g.setLineWidth(0.9);
        for (Road road : roads.values())
        {
            double x = road.x + 10 + road.phase * 9;
            double y = road.y + 18 + Math.sin(road.phase * 23) * 4;
            g.setGlobalAlpha(rain.wet() * 0.36);
            g.setFill(PUDDLE);
            g.fillOval(x - 6, y - 2.5, 12, 5);
            g.setFill(WATER);
            g.fillRect(x - 4, y - 1.5, 6, 1);
            double age = (time * 0.91 + road.phase) % 1;
            if (age < 0.45)
            {
                double radius = age * 14;
                g.setGlobalAlpha(rain.drops() * (0.72 - age * 1.6));
                g.strokeOval(x - radius, y - radius * 0.42, 2 * radius, radius * 0.84);
            }
            if (road.lamp && lights > 0)
            {
                // La luce parte dalla lampada e si frammenta sul selciato bagnato.
                int sign = road.direction;
                double startX = road.x + 15 - sign * 9;
                double startY = road.y + 15 - sign * 9;
                double shimmer = Math.sin(time * 3.4 + road.phase * 17);
                double strength = lights * rain.wet() * (0.66 + 0.34 * road.phase);
                g.setGlobalAlpha(strength * 0.49);
                g.setFill(MIST);
                g.fillOval(startX + 4 * sign - 6, startY + 9 * sign - 13, 12, 26);
                for (int i = 0; i < 7; i++)
                {
                    double ripple = Math.sin(i * 4.2 + shimmer * 2 + road.phase * 9);
                    double width = 2.4 + i * 0.53 + ripple;
                    double cx = startX + sign * (1.3 + i * 0.74 + ripple);
                    double cy = startY + sign * (3 + i * (2.1 + 0.7 * road.phase) + 0.38 * shimmer);
                    g.setFill(i < 2 ? GLINT : AMBER);
                    g.setGlobalAlpha(strength * (0.79 - 0.095 * i) * (0.86 + ripple * 0.14));
                    g.fillOval(cx - width / 2, cy, width, i % 2 == 0 ? 1.55 : 0.95);
                }
            }
        }
    }
}
