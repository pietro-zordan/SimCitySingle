package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.*;
import util.DayCycle;
import java.util.Random;

// Lungomare in prospettiva. I semi fissi mantengono edifici e finestre al loro posto.
final class SkylineView extends Canvas
{
    private static final Color INK = Color.web("#07152f");
    private static final Color SUN = Color.web("#fff3b9");
    private static final Color MOON = Color.web("#e7faff");
    private final WaterfrontLife life = new WaterfrontLife(new Random().nextLong());
    private final GraphicsContext g = getGraphicsContext2D();

    SkylineView()
    {
        setManaged(false);
        setMouseTransparent(true);
    }

    void draw(DayNightView.Lighting light, double seconds, double snow, RainWeather.Frame rain)
    {
        double w = getWidth();
        double h = getHeight();
        if (w < 1 || h < 1)
        {
            return;
        }
        double water = h * 0.78;
        g.setFill(gradient(0, water, light.top(), light.sky(), light.horizon()));
        g.fillRect(0, 0, w, water + 1);
        sky(light, w, h, seconds);
        if (rain.clouds() > 0)
        {
            rainClouds(light, w, h, seconds, rain.clouds());
        }
        if (rain.rainbow() > 0 && light.sun() > 0)
        {
            rainbow(w, h, rain.rainbow() * light.sun());
        }
        g.setFill(gradient(water, h, light.horizon().interpolate(light.sky(), 0.5),
                light.sky().interpolate(INK, 0.42), light.top().interpolate(INK, 0.5)));
        g.fillRect(0, water, w, h - water);

        // I tre piani terminano sulla stessa banchina. La foschia schiarisce quelli più lontani.
        for (int layer = 0; layer < 3; layer++)
        {
            towers(light, layer, w, water, h, snow);
        }
        waterfront(light, w, water, h, seconds);
        if (snow > 0)
        {
            g.setGlobalAlpha(snow);
            g.setFill(MOON);
            g.fillRect(0, water - 11, w, 5);
            for (int x = 0; x < w; x += 44)
            {
                g.fillOval(x - 3, water - 27, 8, 3);
            }
            g.setGlobalAlpha(1);
        }
        life.draw(g, w, h, seconds, light, snow, rain);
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

    // L'arcobaleno compare dietro ai palazzi solo se torna la luce del sole.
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

    private LinearGradient gradient(double top, double bottom, Color a, Color b, Color c)
    {
        return new LinearGradient(0, top, 0, bottom, false, CycleMethod.NO_CYCLE,
                new Stop(0, a), new Stop(0.56, b), new Stop(1, c));
    }

    private void sky(DayNightView.Lighting light, double w, double h, double time)
    {
        Random random = new Random(932);
        double night = light.moon();
        if (night > 0)
        {
            for (int i = 0; i < 215; i++)
            {
                double x = random.nextDouble() * w;
                double y = random.nextDouble() * h * 0.6;
                double intensity = night * (0.62 + 0.27 * Math.sin(time * 1.3 + i));
                g.setFill(MOON.deriveColor(0, 1, 1, intensity));
                g.fillOval(x, y, 1.8, 1.8);
                if (i % 9 == 0)
                {
                    g.fillRect(x - 2, y + 0.5, 6, 1);
                    g.fillRect(x + 0.5, y - 3, 1, 8);
                }
            }
        }

        // Sole e luna hanno due orbite distinte, indipendenti dalla luminosità del cielo.
        drawAstro(DayCycle.sun(time), light.sun(), SUN, false, w, h);
        drawAstro(DayCycle.moon(time), light.moon(), MOON, true, w, h);

        // Nubi lunghe e sottili che attraversano lentamente il cielo.
        random.setSeed(296);
        for (int i = 0; i < 19; i++)
        {
            double length = 70 + 155 * random.nextDouble();
            double cx = (random.nextDouble() * (w + 260) + time * (2 + i % 4)) % (w + 260) - 260;
            double cy = (0.06 + random.nextDouble() * 0.51) * h;
            g.setFill(light.horizon().deriveColor(0, 0.75, 1, 0.13 + light.sun() * 0.21));
            g.beginPath();
            g.moveTo(cx, cy);
            for (int j = 0; j < 5; j++)
            {
                double part = length / 5;
                g.quadraticCurveTo(cx + (j + 0.48) * part, cy - part * (0.1 + random.nextDouble() * 0.55),
                        cx + (j + 1) * part, cy - (j == 4 ? 0 : 4));
            }
            g.fill();
        }
    }

    private void drawAstro(DayCycle.Celestial astro, double light, Color disc, boolean moon, double w, double h)
    {
        double strength = astro.visibility() * light;
        if (strength <= 0)
        {
            return;
        }

        // L'arco resta nella parte di cielo libera sopra i comandi.
        double x = w * 0.873;
        double y = h * (0.44 - 0.29 * astro.height());
        double r = Math.min(w * 0.036, h * 0.049);
        g.setFill(new RadialGradient(0, 0, x, y, r * 4.2, false, CycleMethod.NO_CYCLE,
                new Stop(0, disc.deriveColor(0, 1, 1, 0.63 * strength)),
                new Stop(0.38, disc.deriveColor(0, 1, 1, 0.2 * strength)),
                new Stop(1, disc.deriveColor(0, 1, 1, 0))));
        g.fillRect(x - 5 * r, y - 5 * r, r * 10, r * 10);
        g.setFill(disc.deriveColor(0, 1, 1, strength));
        g.fillOval(x - r, y - r, r * 2, r * 2);
        if (moon)
        {
            g.setFill(Color.rgb(130, 176, 224, 0.30 * strength));
            g.fillOval(x - r * 0.68, y - r * 0.5, r * 0.47, r * 0.47);
            g.fillOval(x - r * 0.41, y + r * 0.27, r * 0.35, r * 0.35);
            g.fillOval(x + r * 0.31, y - r * 0.41, r * 0.22, r * 0.22);
        }
    }

    private void towers(DayNightView.Lighting light, int layer, double w, double line, double h, double snow)
    {
        Random layout = new Random(310 + layer);
        double unit = Math.max(0.25, h / 900);
        Color haze = light.horizon().interpolate(light.sky(), 0.57);
        Color facade = haze.interpolate(INK, 0.27 + layer * 0.21 + light.lights() * 0.24);
        for (double x = -12; x < w; )
        {
            double width = (18 + layer * 9 + layout.nextInt(27)) * unit;
            double height = (50 + layout.nextInt(125) + (2 - layer) * 22) * unit;
            if (layout.nextDouble() < 0.15)
            {
                height *= 1.56;
            }
            double roof = line - height;
            Color wall = facade.interpolate(INK, layout.nextDouble() * 0.28);
            g.setFill(wall);
            g.fillRect(x, roof, width + 1, height);
            g.fillRect(x + width * 0.17, roof - 7, width * 0.63, 8);
            if (height > h * 0.22)
            {
                g.fillRect(x + width * 0.44, roof - 30, 2, 26);
                g.setFill(Color.web("#ff846d"));
                g.fillOval(x + width * 0.44 - 1, roof - 31, 4, 4);
            }
            g.setFill(wall.interpolate(INK, 0.28));
            g.fillRect(x + width * 0.72, roof, width * 0.28, height);
            if (snow > 0)
            {
                g.setGlobalAlpha(snow * (0.50 + layer * 0.24));
                g.setFill(MOON);
                g.fillRoundRect(x - 1, roof - 2, width + 2, 4, 4, 4);
                g.fillRoundRect(x + width * 0.17 - 1, roof - 10, width * 0.63 + 2, 5, 5, 5);
                g.setGlobalAlpha(1);
            }
            if (layer > 0)
            {
                windows(light, x, roof, width, line, layer);
            }
            if (layer == 2)
            {
                reflections(light, x, width, line, h - line, wall);
            }
            x += width;
        }
    }

    private void windows(DayNightView.Lighting light, double x, double roof, double width, double line, int layer)
    {
        Random panes = new Random((long) (x * 37 + layer));
        Color glass = light.sky().deriveColor(0, 0.7, 1.2, 0.38);
        Color warm = glass.interpolate(SUN, light.lights() * 0.95);
        Color cool = glass.interpolate(MOON, light.lights() * 0.85);
        for (double y = roof + 8; y < line - 5; y += 11)
        {
            for (double left = x + 5; left < x + width - 7; left += 8)
            {
                double p = panes.nextDouble();
                if (p < 0.56)
                {
                    g.setFill(p < 0.36 ? warm : cool);
                    g.fillRect(left, y, 4, layer == 1 ? 3 : 5);
                }
            }
        }
    }

    private void reflections(DayNightView.Lighting light, double x, double width, double line, double depth, Color wall)
    {
        Random r = new Random((long) x);
        for (int i = 0; i < 36; i++)
        {
            double t = i / 36.0;
            double dx = (9 + 35 * t) * (r.nextDouble() - 0.5);
            g.setFill(wall.deriveColor(0, 1, 1, (1 - t) * 0.52));
            g.fillRect(x + dx, line + depth * t, width * (1 - 0.28 * t), depth / 36 + 0.5);
            if (r.nextDouble() > 0.3)
            {
                g.setFill(SUN.deriveColor(0, 1, 1, (1 - t) * light.lights() * 0.58));
                g.fillRect(x + width * 0.45 + dx, line + depth * t, 3 + t * 9, 2.3);
            }
        }
    }

    // Strisce spezzate seguono il moto della superficie, sotto i lampioni del molo.
    private void waterfront(DayNightView.Lighting light, double w, double line, double h, double time)
    {
        g.setFill(INK);
        g.fillRect(0, line - 9, w, 10);
        for (int i = 0; i < w; i += 44)
        {
            g.fillRect(i, line - 23, 2, 16);
            g.setFill(SUN.interpolate(INK, 1 - light.lights()));
            g.fillOval(i - 2, line - 25, 6, 5);
            g.setFill(INK);
        }
        Random ripple = new Random(315);
        double solar = DayCycle.sun(time).visibility() * light.sun();
        double lunar = DayCycle.moon(time).visibility() * light.moon();
        double strength = solar + lunar;
        Color shine = light.horizon();
        if (solar > 0)
        {
            shine = SUN;
        }
        else if (lunar > 0)
        {
            shine = MOON;
        }
        double depth = h - line;
        double center = 0.873 * w;
        g.setFill(new RadialGradient(0, 0, center, line, depth, false, CycleMethod.NO_CYCLE,
                new Stop(0, shine.deriveColor(0, 1, 1, 0.36 * strength)), new Stop(1, shine.deriveColor(0, 1, 1, 0))));
        g.fillRect(center - depth, line, 2 * depth, depth);
        for (int i = 0; i < 48; i++)
        {
            double t = i / 48.0;
            double offset = Math.sin(i * 42.6 + time) * (7 + 34 * t);
            double width = (9 + 45 * t) * (1.2 + Math.sin(i * 5 + time * 1.32));
            g.setFill(shine.deriveColor(0, 1, 1, 0.84 * (1 - t) * strength));
            g.fillRoundRect(center + offset - width / 2, line + t * depth, width, 2.7, 2, 2);
        }
        for (int i = 0; i < 640; i++)
        {
            double y = ripple.nextDouble();
            double x = ripple.nextDouble() * w + 6 * Math.sin(i + time * 1.4);
            double distance = Math.abs(x - 0.873 * w) / (20 + 75 * y);
            double alpha = 0.04 + 0.18 * ripple.nextDouble() + 0.6 * strength * Math.max(0, 1 - distance);
            g.setFill(shine.deriveColor(0, 1, 1, alpha));
            g.fillRect(x, line + y * (h - line), 3 + y * 24, 1.6);
        }
    }
}
