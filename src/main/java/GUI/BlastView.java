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

    // Le polveri corrono sul terreno, la colonna sale e la sommità si espande più lentamente.
    private void mushroom(double t)
    {
        double rise = 1 - Math.pow(1 - t, 3);
        double height = 8 + 79 * rise + 18 * t;
        double spread = 0.16 + 0.84 * (1 - (1 - t) * (1 - t));
        double heat = 1 - ease(t, 0.12, 0.79);
        double drift = 11 * t * t;
        double curl = Math.sin(t * 9);

        g.save();
        g.setGlobalAlpha(0.26 * (1 - t));
        g.setFill(INK);
        g.fillOval(-78 * rise, -21 * rise, 156 * rise, 46 * rise);
        g.setGlobalAlpha(1);
        g.save();
        g.transform(spread, 0, -drift / 100, height / 100, 0, 0);
        column(curl, heat);
        g.restore();

        g.save();
        g.scale(0.13 + rise, 0.32 + rise * 0.68);
        g.setGlobalAlpha(1 - ease(t, 0.37, 0.92));
        groundDust(heat, curl);
        g.restore();

        g.translate(drift, -height);
        g.scale(spread, 0.3 + 0.58 * rise + 0.12 * t);
        crown(heat, curl);
        g.restore();

        g.setGlobalAlpha(1 - ease(t, 0.06, 0.26));
        star(22 + 60 * rise, GOLD);
        star(15 + 44 * rise, HOT);
    }

    // Il fumo si stringe alla base del vortice e si apre sotto la nube.
    private void column(double curl, double heat)
    {
        g.setFill(INK.interpolate(RED, heat * 0.8));
        g.beginPath();
        g.moveTo(-44, 3);
        g.bezierCurveTo(-31, -8, -20, -8, -19, -25);
        g.quadraticCurveTo(-10, -31, -15 + 3 * curl, -50);
        g.bezierCurveTo(-21, -54, -13, -65, -44, -91);
        g.lineTo(45, -91);
        g.bezierCurveTo(23, -78, 26, -68, 16, -60);
        g.quadraticCurveTo(19, -51, 12 + 3 * curl, -45);
        g.bezierCurveTo(10, -28, 24, -23, 21, -18);
        g.quadraticCurveTo(25, -9, 47, 2);
        g.closePath();
        g.fill();

        g.setFill(ASH.interpolate(ORANGE, heat));
        g.beginPath();
        g.moveTo(-30, 0);
        g.quadraticCurveTo(-14, -12, -16, -24);
        g.bezierCurveTo(-3, -34, -12 + 4 * curl, -70, -29, -85);
        g.lineTo(35, -85);
        g.quadraticCurveTo(11, -66, 10 + 3 * curl, -47);
        g.quadraticCurveTo(4, -26, 29, 0);
        g.fill();
        g.setFill(SMOKE.interpolate(GOLD, heat));
        g.beginPath();
        g.moveTo(-20, -6);
        g.bezierCurveTo(0, -32, -5, -57, -19, -77);
        g.lineTo(-2, -69);
        g.lineTo(12, -79);
        g.bezierCurveTo(-9 + 9 * curl, -50, 10, -28, 6, -23);
        g.lineTo(4, -36);
        g.quadraticCurveTo(3, -16, -20, -6);
        g.fill();
    }

    private void groundDust(double heat, double curl)
    {
        g.setFill(ASH.interpolate(RED, heat * 0.7));
        g.beginPath();
        g.moveTo(-78, 7);
        g.quadraticCurveTo(-75, -3, -63, -3);
        g.bezierCurveTo(-61, -14, -48, -9, -42, -13);
        g.quadraticCurveTo(-30, -26, -13, -14);
        g.quadraticCurveTo(-6, -19, 8, -12);
        g.bezierCurveTo(20, -26, 43, -19, 49, -10);
        g.quadraticCurveTo(56, -13, 61, -5);
        g.quadraticCurveTo(74, -7, 81, 5);
        g.quadraticCurveTo(62, 16, 43, 11);
        g.quadraticCurveTo(30, 23, 18, 17);
        g.quadraticCurveTo(0, 28, -18, 16);
        g.quadraticCurveTo(-35, 20, -42, 12);
        g.quadraticCurveTo(-58, 14, -78, 7);
        g.fill();
        g.setFill(SMOKE.interpolate(ORANGE, heat));
        g.beginPath();
        g.moveTo(-67, 3);
        g.quadraticCurveTo(-47, -3, -38, -7);
        g.quadraticCurveTo(-23, -22 + curl * 5, -9, -8);
        g.quadraticCurveTo(-1, -14, 8, -9);
        g.quadraticCurveTo(24, -19, 38, -9);
        g.quadraticCurveTo(58, -4, 65, 3);
        g.quadraticCurveTo(52, 1, 38, 6);
        g.quadraticCurveTo(29, -1, 15, 11);
        g.quadraticCurveTo(5, 6, -9, 13);
        g.quadraticCurveTo(-21, 1, -35, 6);
        g.quadraticCurveTo(-48, -1, -67, 3);
        g.fill();
    }

    // Un profilo continuo per la sommità, con un bordo rovente che si raffredda
    // dal lato esterno verso il punto in cui arriva la colonna.
    private void crown(double heat, double curl)
    {
        double roll = curl * 4;
        g.setFill(INK.interpolate(RED, heat * 0.68));
        g.beginPath();
        g.moveTo(-70, 9);
        g.bezierCurveTo(-82, 5, -80, -12, -65, -14);
        g.quadraticCurveTo(-62, -29, -43, -26 - roll);
        g.bezierCurveTo(-35, -39, -25, -35, -19, -38);
        g.bezierCurveTo(-8, -49 - roll, 16, -46, 22, -37);
        g.quadraticCurveTo(41, -41, 49, -26 + roll);
        g.quadraticCurveTo(67, -27, 70, -12);
        g.bezierCurveTo(87, -5, 78, 11, 68, 12);
        g.quadraticCurveTo(60, 25, 41, 19);
        g.quadraticCurveTo(29, 29, 14, 22);
        g.quadraticCurveTo(1, 28, -14, 23);
        g.quadraticCurveTo(-34, 30, -45, 18);
        g.quadraticCurveTo(-63, 23, -70, 9);
        g.fill();

        g.setFill(ASH.interpolate(ORANGE, heat));
        g.beginPath();
        g.moveTo(-71, 6);
        g.quadraticCurveTo(-79, -8, -60, -11);
        g.quadraticCurveTo(-57, -26, -41, -22 - roll);
        g.quadraticCurveTo(-33, -36, -16, -34);
        g.bezierCurveTo(-6, -45 - roll, 12, -43, 21, -33);
        g.quadraticCurveTo(39, -37, 46, -21 + roll);
        g.quadraticCurveTo(62, -25, 67, -9);
        g.quadraticCurveTo(81, -2, 70, 7);
        g.quadraticCurveTo(59, -4, 50, 3);
        g.quadraticCurveTo(41, 13, 30, 5 + roll);
        g.quadraticCurveTo(15, 11, 2, 8);
        g.quadraticCurveTo(-12, 18, -32, 6 - roll);
        g.quadraticCurveTo(-48, 11, -52, 3);
        g.quadraticCurveTo(-59, -2, -71, 6);
        g.fill();

        g.setFill(SMOKE.interpolate(GOLD, heat));
        g.beginPath();
        g.moveTo(-58, -8);
        g.quadraticCurveTo(-50, -22 - roll, -37, -17);
        g.quadraticCurveTo(-32, -33, -14, -29);
        g.quadraticCurveTo(4, -46 - roll, 19, -28);
        g.quadraticCurveTo(36, -33, 45, -13 + roll);
        g.quadraticCurveTo(34, -21, 22, -13);
        g.quadraticCurveTo(9, -22, -8, -11);
        g.quadraticCurveTo(-19, -17, -31, -8);
        g.quadraticCurveTo(-43, -15, -58, -8);
        g.fill();

        g.setGlobalAlpha(heat);
        g.setFill(GOLD);
        g.beginPath();
        g.moveTo(-53, 13);
        g.quadraticCurveTo(-34, 17, -27, 11);
        g.quadraticCurveTo(-12, 21, 4, 13);
        g.quadraticCurveTo(18, 16, 31, 11);
        g.quadraticCurveTo(45, 16, 56, 10);
        g.bezierCurveTo(29, 25, -28, 29, -53, 13);
        g.fill();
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
