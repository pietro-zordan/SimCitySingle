package GUI;

import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import model.ExplosionInfo;

import java.util.function.IntConsumer;

// Un solo disegno locale per lampo, onda d'urto, detriti e fumo.
// Le dimensioni sono nelle coordinate originali delle tessere, prima dello zoom.
final class BlastView extends Canvas
{
    private static final Color INK = Color.web("#29253e");
    private static final Color ASH = Color.web("#514967");
    private static final Color SMOKE = Color.web("#817993");
    private static final Color STEAM = Color.web("#c0b9c9");
    private static final Color RED = Color.web("#d33930");
    private static final Color ORANGE = Color.web("#ff7926");
    private static final Color GOLD = Color.web("#ffce39");
    private static final Color HOT = Color.web("#fffbd2");
    private static final RadialGradient GLOW = new RadialGradient(0, 0, 0.5, 0.5, 0.5, true,
            CycleMethod.NO_CYCLE, new Stop(0, HOT), new Stop(0.42, GOLD), new Stop(1, Color.TRANSPARENT));
    // I fiocchi della stessa fascia condividono le quattro tinte per tutto il fotogramma.
    private record Palette(Color edge, Color shade, Color body, Color light)
    {
        Palette(double heat)
        {
            this(INK.interpolate(RED, heat), ASH.interpolate(ORANGE, heat),
                    SMOKE.interpolate(GOLD, heat), STEAM.interpolate(HOT, heat));
        }
    }

    private final GraphicsContext g = getGraphicsContext2D();
    private final Rectangle crop = new Rectangle();
    private final ExplosionInfo hit;
    private final int delay;
    private final int duration;
    private int nextRing;

    BlastView(ExplosionInfo hit, int delay, int duration)
    {
        this.hit = hit;
        this.delay = delay;
        this.duration = duration;
        double side = 2 * ((hit.getRadius() + 1) * (GridView.CELL_SIZE + 1) + 10);
        setWidth(side);
        setHeight(side);
        setManaged(false);
        setMouseTransparent(true);
        setClip(crop);
    }

    // Il lampo può estendersi sull'acqua, ma non oltre un bordo tagliato dallo zoom.
    void align(MapViewport viewport, GridView grid)
    {
        var host = viewport.getEventOverlay();
        var island = viewport.fullIsland(host);
        var visible = viewport.visibleIsland(host, island);
        double scale = island.getWidth() / grid.getGridVisualWidth();
        setVisible(scale > 0 && visible.getWidth() > 0 && visible.getHeight() > 0);
        if (!isVisible()) return;
        Point2D center = host.sceneToLocal(grid.getCellCenterInScene(hit.getRow(), hit.getColumn()));
        double half = getWidth() / 2;
        relocate(center.getX() - half, center.getY() - half);
        setScaleX(scale);
        setScaleY(scale);
        double left = visible.getMinX() - island.getMinX() > 0.1
                ? half + (visible.getMinX() - center.getX()) / scale : 0;
        double top = visible.getMinY() - island.getMinY() > 0.1
                ? half + (visible.getMinY() - center.getY()) / scale : 0;
        double right = island.getMaxX() - visible.getMaxX() > 0.1
                ? half + (visible.getMaxX() - center.getX()) / scale : getWidth();
        double bottom = island.getMaxY() - visible.getMaxY() > 0.1
                ? half + (visible.getMaxY() - center.getY()) / scale : getHeight();
        crop.setX(left);
        crop.setY(top);
        crop.setWidth(Math.max(0, right - left));
        crop.setHeight(Math.max(0, bottom - top));
    }

    // Un frame lento può attraversare più anelli, ognuno deve causare un solo impatto.
    void advance(double fraction, IntConsumer reveal)
    {
        double ms = duration * fraction;
        while (nextRing <= hit.getRadius() && ms >= nextRing * delay)
            reveal.accept(nextRing++);

        // Sfuma l'intero disegno, così i contorni degli sbuffi nascosti non riaffiorano.
        setOpacity(1 - ease(fraction, hit.isNuclear() ? 0.66 : 0.52, 1));
        g.clearRect(0, 0, getWidth(), getHeight());
        if (fraction >= 1 || !isVisible()) return;
        g.save();
        g.translate(getWidth() / 2, getHeight() / 2);
        g.setLineCap(StrokeLineCap.ROUND);
        double range = (hit.getRadius() + 0.5) * (GridView.CELL_SIZE + 1);
        double wave = Math.min(1, ms / (delay * (hit.getRadius() + 0.5)));
        double flash = 1 - ease(fraction, 0.02, 0.36);
        g.setGlobalAlpha(0.78 * flash);
        g.setFill(GLOW);
        double glow = range * (0.56 + wave * 0.5);
        g.fillOval(-glow, -glow, glow * 2, glow * 2);
        shock(wave, range);
        if (hit.isNuclear()) mushroom(fraction);
        else burst(fraction);
        sparks(fraction, range);
        g.restore();
    }

    private static double ease(double t, double start, double end)
    {
        double u = Math.max(0, Math.min(1, (t - start) / (end - start)));
        return u * u * (3 - 2 * u);
    }

    // La polvere segue il perimetro delle caselle raggiunte, con angoli smussati.
    private void shock(double t, double range)
    {
        if (t >= 1) return;
        double r = 5 + t * (range - 5);
        double fade = 1 - ease(t, 0.68, 1);
        double round = r * (1.9 - t);
        g.setGlobalAlpha(0.18 * fade);
        g.setFill(ORANGE);
        g.fillRoundRect(-r, -r, 2 * r, 2 * r, round, round);
        g.setGlobalAlpha(0.76 * fade);
        g.setStroke(GOLD);
        g.setLineWidth(4.5);
        g.strokeRoundRect(-r, -r, 2 * r, 2 * r, round, round);
        g.setStroke(HOT);
        g.setLineWidth(1.8);
        g.strokeRoundRect(-r - 2, -r - 2, 2 * r + 4, 2 * r + 4, round, round);
        g.setGlobalAlpha(0.46 * fade);
        g.strokeOval(-r * 0.89, -r * 0.89, r * 1.78, r * 1.78);
    }

    // Il missile solleva uno sbuffo basso con una stella di fuoco al centro.
    private void burst(double t)
    {
        double spread = 1 - (1 - t) * (1 - t);
        double fire = 1 - ease(t, 0.18, 0.62);
        Palette smoke = new Palette(fire);
        g.setGlobalAlpha(1);
        for (int i = 0; i < 9; i++)
        {
            double a = i * 2.4;
            double d = 5 + (18 + i % 3 * 3) * spread;
            double r = (7 + i % 4) * (0.5 + spread);
            puff(Math.cos(a) * d, Math.sin(a) * d * 0.72 - t * 19, r, smoke);
        }
        g.setGlobalAlpha(fire);
        double r = 14 + 29 * spread;
        star(r, RED);
        star(r * 0.85, GOLD);
        star(r * 0.52, HOT);
    }

    private void star(double r, Color color)
    {
        g.setFill(color);
        g.beginPath();
        for (int i = 0; i < 20; i++)
        {
            double a = i * Math.PI / 10 + 0.18;
            double d = r * (i % 2 == 1 ? 0.44 : i % 4 == 0 ? 1 : 0.8);
            g.lineTo(Math.cos(a) * d, Math.sin(a) * d);
        }
        g.closePath();
        g.fill();
    }

    // Colonna incandescente, corona di condensazione e cappello che sale raffreddandosi.
    private void mushroom(double t)
    {
        double rise = 1 - Math.pow(1 - t, 3);
        double height = 7 + 91 * rise;
        double width = 8 + 48 * rise;
        double fire = 1 - ease(t, 0.21, 0.8);
        Palette core = new Palette(fire);
        Palette dust = new Palette(fire * 0.62);
        Palette rim = new Palette(fire * 0.82);
        g.setGlobalAlpha(0.24);
        g.setFill(INK);
        g.fillOval(-width, -width * 0.32, width * 2, width * 0.76);
        g.setGlobalAlpha(1);
        for (int i = 0; i < 13; i++)
        {
            double a = i * 2.4;
            double d = (35 + (i % 4) * 11) * rise;
            puff(Math.cos(a) * d, Math.sin(a) * d * 0.42, 6 + 9 * rise, dust);
        }
        for (int i = 0; i < 8; i++)
        {
            double u = i / 7.0;
            double dx = (i % 2 == 0 ? -1 : 1) * (3 + 3 * Math.sin(t * 11 + i));
            puff(dx, -u * height, 10 + rise * (6 + 8 * Math.abs(2 * u - 1)), core);
        }
        g.setStroke(HOT);
        g.setLineWidth(2.5);
        g.setGlobalAlpha(0.84 * ease(t, 0.1, 0.26) * (1 - ease(t, 0.48, 0.8)));
        g.strokeOval(-width * 0.86, -height * 0.61, width * 1.72, 12);
        g.setGlobalAlpha(1);
        for (int i = -3; i <= 3; i++)
        {
            double x = i * width / 3;
            double y = -height + (i * i - 4) * rise * 2.6;
            puff(x, y, (0.48 + 0.04 * Math.cos(i * 3 + t * 8)) * width, core);
        }
        for (int i = -2; i <= 2; i++)
            puff(i * width * 0.37, -height + width * (0.23 + 0.03 * i * i), width * 0.34, rim);
        g.setGlobalAlpha(1 - ease(t, 0.06, 0.26));
        star(22 + 60 * rise, GOLD);
        star(15 + 44 * rise, HOT);
    }

    private void puff(double x, double y, double r, Palette palette)
    {
        g.setFill(palette.edge);
        g.fillOval(x - r, y - r, 2 * r, 2 * r);
        g.setFill(palette.shade);
        g.fillOval(x - r * 0.91, y - r * 0.93, 1.82 * r, 1.68 * r);
        g.setFill(palette.body);
        g.fillOval(x - r * 0.8, y - r * 0.88, 1.54 * r, 1.27 * r);
        g.setFill(palette.light);
        g.fillOval(x - r * 0.62, y - r * 0.82, 0.91 * r, 0.41 * r);
    }

    private void sparks(double t, double range)
    {
        int count = hit.isNuclear() ? 32 : 16;
        for (int i = 0; i < count; i++)
        {
            double u = t * (1.08 + 0.12 * (i % 5));
            if (u >= 1) continue;
            double a = i * 2.4 + hit.getColumn();
            double d = range * (0.55 + (i % 4) * 0.13) * (2 * u - u * u);
            double x = Math.cos(a) * d;
            double y = Math.sin(a) * d * 0.79 - 0.25 * range * u * (1 - u);
            g.setGlobalAlpha(1 - ease(u, 0.62, 1));
            if (i % 3 == 0)
            {
                g.save();
                g.translate(x, y);
                g.rotate(510 * u + i);
                g.setFill(INK);
                g.fillRect(-2, -2, 5, 4);
                g.setFill(ORANGE);
                g.fillRect(-2, -2, 4, 2);
                g.restore();
            }
            else
            {
                g.setStroke(ORANGE);
                g.setLineWidth(2.6);
                g.strokeLine(x * 0.87, y * 0.87, x, y);
                g.setFill(HOT);
                g.fillOval(x - 1.6, y - 1.6, 3.2, 3.2);
            }
        }
    }
}
