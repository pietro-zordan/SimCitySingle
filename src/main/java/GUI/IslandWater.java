package GUI;

import javafx.geometry.Bounds;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.QuadCurveTo;
import javafx.scene.shape.StrokeLineCap;

import java.util.Random;

// Stesso mare a fasce della scena marina. La geometria si ricrea solo se cambiano i bordi.
final class IslandWater extends Pane
{
    private static final Color DEEP = Color.web("#1166ae");
    private static final Color FOAM = Color.web("#e1ffff");
    private static final Color[] BANDS = {Color.web("#1388c7"), Color.web("#19aedd"),
            Color.web("#26d0e2"), Color.web("#8ef4ec")};
    private final Canvas bed = new Canvas();
    private final Path surf = new Path();
    private final Path[] waves = {new Path(), new Path(), new Path()};
    private final Path[] breakers = {new Path(), new Path(), new Path(), new Path()};
    private final Path[] glitter = {new Path(), new Path(), new Path()};
    private double sunset;
    private double sunrise;
    private double previousTime;
    private double stormOffset;
    private double wind;
    private final CoastalIce ice = new CoastalIce();
    private Bounds coast;
    private DayNightView.Lighting palette;

    IslandWater()
    {
        setManaged(false);
        setMouseTransparent(true);
        surf.setFill(null);
        surf.setStrokeWidth(2.2);
        getChildren().addAll(bed, surf);
        for (Path path : waves)
        {
            path.setStroke(FOAM);
            path.setStrokeWidth(2.2);
            path.setStrokeLineCap(StrokeLineCap.ROUND);
            getChildren().add(path);
        }
        for (Path path : glitter)
        {
            path.setFill(null);
            path.setStrokeLineCap(StrokeLineCap.ROUND);
            path.setStrokeWidth(1.7);
            getChildren().add(path);
        }
        for (Path crest : breakers)
        {
            crest.setStroke(null);
            crest.setFill(FOAM);
            crest.setVisible(false);
            getChildren().add(crest);
        }
        getChildren().add(ice);
        for (var node : getChildren()) node.setManaged(false);
    }

    void update(double width, double height, Bounds island, DayNightView.Lighting light, double time, double snow,
                double dusk, double dawn)
    {
        boolean resized = width != bed.getWidth() || height != bed.getHeight() || !island.equals(coast);
        if (resized || paletteChanged(light) || Math.abs(dusk - sunset) > 0.018
                || Math.abs(dawn - sunrise) > 0.012)
        {
            palette = light;
            sunset = dusk;
            sunrise = dawn;
            coast = island;
            bed.setWidth(width);
            bed.setHeight(height);
            rebuild(width, height, resized);
        }
        double frozen = CoastalIce.amount(snow);
        double strength = Math.min(1, dusk + dawn + light.moon());
        for (int i = 0; i < glitter.length; i++)
        {
            Path path = glitter[i];
            path.setVisible(strength > 0.01);
            if (!path.isVisible()) continue;
            double pulse = 0.5 + 0.5 * Math.sin(time * (1.7 + 0.33 * i) + 2.1 * i);
            path.setTranslateX(4 * Math.sin(time + i * 2));
            path.setTranslateY(1.8 * pulse);
            path.setOpacity(strength * (0.18 + 0.81 * pulse * pulse) * (1 - 0.65 * frozen));
        }
        ice.update(coast, width, height, frozen, light.lights());
        surf.setOpacity(1 - frozen);
        if (wind == 0) waves(time, frozen);
    }

    // Integra solo la velocità aggiuntiva. Nessun salto di fase quando torna il sereno.
    void moveStorm(double time, double amount)
    {
        double dt = Math.max(0, Math.min(0.1, time - previousTime));
        previousTime = time;
        if (wind == 0 && amount == 0) return;
        wind = amount;
        stormOffset += dt * wind * 1.65;
        for (int i = 0; i < breakers.length; i++)
        {
            Path crest = breakers[i];
            crest.setVisible(wind > 0);
            double phase = (time * (0.36 + i * 0.044) + i * 0.25) % 1;
            double foam = Math.sin(Math.PI * phase);
            crest.setOpacity(wind * foam * foam * 0.92);
            crest.setTranslateX((phase - 0.5) * 55);
            crest.setTranslateY(7 * phase - 4 * foam);
        }
        if (coast != null && wind > 0) waves(time, 0);
    }

    private void waves(double time, double frozen)
    {
        double clock = time + stormOffset;
        double tide = Math.sin(clock * 1.65) * (3.8 + 5.2 * wind) * (1 - frozen);
        surf.setScaleX(1 + tide / Math.max(1, coast.getWidth()));
        surf.setScaleY(1 + tide / Math.max(1, coast.getHeight()));
        for (int i = 0; i < waves.length; i++)
        {
            double phase = clock * (1.25 + 0.15 * i) + i * 2.1;
            waves[i].setTranslateX((4 + 5 * wind) * Math.sin(phase));
            waves[i].setTranslateY((2.2 + 2.5 * wind) * Math.cos(phase));
            waves[i].setOpacity((0.58 + 0.30 * Math.sin(phase)) * (1 - 0.4 * frozen));
        }
    }

    // Una schiuma inclinata dal vento, con la punta ricurva e due spruzzi staccati.
    private void whitecaps(double w, double h)
    {
        for (Path crest : breakers) crest.getElements().clear();
        Random random = new Random(211);
        int count = Math.min(260, (int) (w * h / 8100));
        for (int i = 0; i < count; i++)
        {
            double x = w * random.nextDouble();
            double y = h * random.nextDouble();
            if (coast.intersects(x - 54, y - 18, 108, 36)) continue;
            double r = random.nextDouble(0.58, 1.21);
            double height = r * random.nextDouble(0.6, 1.15);
            var path = breakers[i % breakers.length].getElements();
            if (i % 3 == 0)
            {
                // Schiuma già rotta, lunga e bassa.
                path.addAll(new MoveTo(x - 21 * r, y),
                        new QuadCurveTo(x - 9 * r, y + 3 * height, x - 3 * r, y - 2 * height),
                        new QuadCurveTo(x + 6 * r, y + height, x + 17 * r, y - 3 * height),
                        new QuadCurveTo(x + 4 * r, y + 4 * height, x - 3 * r, y + height),
                        new QuadCurveTo(x - 13 * r, y + 5 * height, x - 21 * r, y), new ClosePath());
            }
            else
            {
                path.addAll(new MoveTo(x - 18 * r, y + 3 * height),
                        new QuadCurveTo(x - 7 * r, y + 2 * height, x, y - 4 * height),
                        new QuadCurveTo(x + 5 * r, y - 8 * height, x + 12 * r, y - 5 * height),
                        new QuadCurveTo(x + 3 * r, y - 3 * height, x + 16 * r, y + height),
                        new QuadCurveTo(x + 9 * r, y + 2 * height, x + 4 * r, y - height),
                        new QuadCurveTo(x - 4 * r, y + 4 * height, x - 18 * r, y + 3 * height), new ClosePath());
            }
            for (int drop = 0; drop < i % 3; drop++)
            {
                double cx = x + (11 + drop * 5) * r;
                double cy = y - (9 - drop * 2) * height;
                path.addAll(new MoveTo(cx - 2 * r, cy), new QuadCurveTo(cx, cy - 3 * r, cx + 2 * r, cy),
                        new QuadCurveTo(cx, cy + 2 * r, cx - 2 * r, cy), new ClosePath());
            }
        }
    }

    // Accorpa le variazioni di colore impercettibili durante alba e tramonto.
    private boolean paletteChanged(DayNightView.Lighting light)
    {
        if (palette == null) return true;
        return Math.abs(light.moon() - palette.moon()) > 0.016
                || Math.abs(light.lights() - palette.lights()) > 0.016
                || Math.abs(light.horizon().getBlue() - palette.horizon().getBlue()) > 0.018
                || Math.abs(light.top().getBlue() - palette.top().getBlue()) > 0.018
                || Math.abs(light.horizon().getRed() - palette.horizon().getRed()) > 0.018;
    }

    private void rebuild(double w, double h, boolean resized)
    {
        GraphicsContext g = bed.getGraphicsContext2D();
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#228ac2")), new Stop(0.58, DEEP), new Stop(1, DEEP.darker())));
        g.fillRect(0, 0, w, h);
        double unit = Math.min(30, Math.min(coast.getWidth(), coast.getHeight()) / 24);
        for (int band = 0; band < BANDS.length; band++)
        {
            outline(g, (5 - band) * unit, 52 - band * 6, band, false);
        }
        outline(g, unit, 26, BANDS.length, resized);
        texture(g, w, h, resized);
        if (resized) whitecaps(w, h);

        Color sky = palette.horizon();
        double night = palette.lights();
        double dusk = Math.max(0, sky.getRed() - sky.getBlue());
        Color foam = FOAM.interpolate(palette.sky(), night * 0.55);
        foam = foam.interpolate(Color.web("#fff2ac"), sunset * 0.85)
                .interpolate(Color.web("#67eaff"), palette.moon() * 0.66)
                .interpolate(Color.web("#fff6d0"), sunrise);
        surf.setStroke(foam);
        for (int i = 0; i < glitter.length; i++)
            glitter[i].setStroke(i == 1 ? FOAM : Color.web("#7cdfff").interpolate(Color.web("#ffe68b"), sunset + sunrise));
        for (Path path : waves) path.setStroke(foam);
        // Il velo del cielo si fonde con il fondale qui, evitando una seconda superficie a tutto schermo.
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, sky.interpolate(palette.top(), night).deriveColor(0, 1, 1,
                        0.23 + 0.54 * night + 0.28 * dusk)),
                new Stop(0.55, palette.top().deriveColor(0, 1, 1, 0.68 * night)),
                new Stop(1, palette.top().deriveColor(0, 1, 0.76, 0.76 * night))));
        g.fillRect(0, 0, w, h);
        EveningSea.paint(g, w, h, coast, sunset, palette.moon(), sunrise);
        if (resized) EveningSea.scatter(glitter, w, h, coast);
    }

    // I lati possono avere lunghezze diverse durante lo zoom.
    private void outline(GraphicsContext g, double distance, double spacing, int band, boolean updateSurf)
    {
        double x = coast.getMinX() - distance;
        double y = coast.getMinY() - distance;
        double w = coast.getWidth() + 2 * distance;
        double h = coast.getHeight() + 2 * distance;
        boolean foam = band == BANDS.length;
        g.beginPath();
        g.moveTo(x, y);
        if (updateSurf) surf.getElements().setAll(new MoveTo(x, y));
        for (int side = 0; side < 4; side++)
        {
            double length = side % 2 == 0 ? w : h;
            double dx = 0;
            double dy = 0;
            switch (side)
            {
                case 0 -> dx = 1;
                case 1 -> dy = 1;
                case 2 -> dx = -1;
                case 3 -> dy = -1;
            }
            int count = Math.max(4, (int) (length / spacing));
            double step = length / count;
            for (int i = 0; i < count; i++)
            {
                double crest = step * (0.36 + 0.2 * Math.sin(i * 1.2 + side + band));
                double cx = x + dx * (i + 0.5) * step + dy * crest;
                double cy = y + dy * (i + 0.5) * step - dx * crest;
                double endX = x + dx * (i + 1) * step;
                double endY = y + dy * (i + 1) * step;
                if (updateSurf) surf.getElements().add(new QuadCurveTo(cx, cy, endX, endY));
                g.quadraticCurveTo(cx, cy, endX, endY);
            }
            x += dx * length;
            y += dy * length;
        }
        if (updateSurf) surf.getElements().add(new ClosePath());
        g.closePath();
        g.setFill(foam ? FOAM : BANDS[band]);
        g.fill();
    }

    private void texture(GraphicsContext g, double w, double h, boolean resized)
    {
        if (resized)
        {
            for (Path path : waves) path.getElements().clear();
        }
        Random random = new Random(317);
        int spacing = 1550;
        int interval = 6;
        int count = (int) Math.min(1450, w * h / spacing);
        g.setLineCap(StrokeLineCap.ROUND);
        for (int i = 0; i < count; i++)
        {
            double x = w * random.nextDouble();
            double y = h * random.nextDouble();
            if (coast.contains(x, y)) continue;
            double size = 0.72 + random.nextDouble() * 0.54;
            if (i % interval == 0)
            {
                if (!resized) continue;
                Path path = waves[(i / interval) % waves.length];
                path.getElements().addAll(new MoveTo(x - 11 * size, y),
                        new QuadCurveTo(x - 5 * size, y + 5, x, y - 1),
                        new QuadCurveTo(x + 5 * size, y + 5, x + 11 * size, y));
            }
            else if (i % 7 == 0)
            {
                g.setFill(FOAM);
                g.fillOval(x, y, 3 * size, 3 * size);
                g.fillOval(x + 5, y - 2, 1.7, 1.7);
            }
            else
            {
                g.setStroke(BANDS[i % 2]);
                g.setLineWidth(2);
                g.strokeLine(x - 7 * size, y, x + 7 * size, y);
            }
        }
    }
}
