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
import model.ConstructionType;
import model.ExplosionInfo;

import java.util.function.IntConsumer;

// Un solo disegno locale per lampo, onda d'urto, detriti e fumo.
// Le dimensioni sono nelle coordinate originali delle tessere, prima dello zoom.
final class BlastView extends Canvas
{
    static final int CHARGE_MS = 140;
    private static final Color ICE = Color.web("#82fbff");
    private static final Color BLUE = Color.web("#188bff");
    private static final Color LIME = Color.web("#99ff6b");
    private static final Color SOOT = Color.web("#15192c");
    private static final Color CINDER = Color.web("#333449");
    private static final RadialGradient FLASH = new RadialGradient(0, 0, 0.5, 0.5, 0.5, true,
            CycleMethod.NO_CYCLE, new Stop(0, Color.WHITE), new Stop(0.24, ICE),
            new Stop(0.53, Color.web("#22aaff99")), new Stop(1, Color.TRANSPARENT));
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
    private final boolean secondary;

    BlastView(ExplosionInfo hit, int delay, int duration)
    {
        this(hit, delay, duration, false);
    }

    BlastView(ExplosionInfo hit, int delay, int duration, boolean secondary)
    {
        this.secondary = secondary;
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
        setVisible(right > left && bottom > top && right > 0 && bottom > 0
                && left < getWidth() && top < getHeight());
        crop.setX(left);
        crop.setY(top);
        crop.setWidth(Math.max(0, right - left));
        crop.setHeight(Math.max(0, bottom - top));
    }

    // Un frame lento può attraversare più anelli, ognuno deve causare un solo impatto.
    void advance(double fraction, IntConsumer reveal)
    {
        double ms = duration * fraction;
        while (nextRing <= hit.getRadius() && ms + 1e-6 >= nextRing * delay)
            reveal.accept(nextRing++);

        // Sfuma l'intero disegno, così i contorni degli sbuffi nascosti non riaffiorano.
        setOpacity(1 - ease(fraction, hit.isNuclear() ? 0.66 : 0.52, 1));
        g.clearRect(0, 0, getWidth(), getHeight());
        if (fraction >= 1 || !isVisible()) return;
        g.save();
        g.translate(getWidth() / 2, getHeight() / 2);
        g.setLineCap(StrokeLineCap.ROUND);
        double range = (hit.getRadius() + 0.5) * (GridView.CELL_SIZE + 1);
        if (hit.isNuclear()) reactor(ms, range);
        else
        {
            double wave = Math.min(1, ms / (delay * (hit.getRadius() + 0.5)));
            double flash = 1 - ease(fraction, 0.02, 0.36);
            g.setGlobalAlpha(0.78 * flash);
            g.setFill(GLOW);
            double glow = range * (0.56 + wave * 0.5);
            g.fillOval(-glow, -glow, glow * 2, glow * 2);
            shock(wave, range);
            burst(fraction);
            sparks(fraction, range);
        }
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

    // La torre si spacca lungo l'asse della cupola. Il lampo rimane locale alla mappa.
    private void reactor(double ms, double range)
    {
        if (ms < CHARGE_MS)
        {
            double u = ms / CHARGE_MS;
            // Il reattore colpito è già coperto dall’onda. Non ridisegnare la torre sul lotto vuoto.
            if (secondary)
            {
                halo(9 + 20*u, 0.6 + 0.3*u, GLOW);
                return;
            }
            halo(46 - 25*u, 0.85, FLASH);
            g.setFill(SOOT);
            g.setGlobalAlpha(1);
            g.fillRoundRect(-15, -15, 30, 30, 4, 4);
            for (int side = -1; side <= 1; side += 2)
            {
                g.save();
                g.translate(side*2*u, 0);
                g.rotate(side*9*u);
                g.beginPath();
                g.rect(side < 0 ? -15 : 1, -15, side < 0 ? 16 : 14, 30);
                g.clip();
                g.translate(-15, -15);
                CityTiles.draw(g, ConstructionType.NUCLEAR_PLANT);
                g.restore();
            }
            halo(8 + 14*u, u, FLASH);
            return;
        }

        double t = (ms - CHARGE_MS) / (duration - CHARGE_MS);
        double rings = ms < delay ? (ms - CHARGE_MS) / (delay - CHARGE_MS) : ms / delay;
        pressure(rings / (hit.getRadius() + 0.5), range);
        g.save();
        if (secondary)
        {
            double scale = 0.58 + 0.05 * ((hit.getRow() * 7 + hit.getColumn()) % 4);
            g.scale(scale, scale);
        }
        plume(t);
        g.restore();
        fragments(t, range);
        if (secondary) range *= 0.45;
        double flash = 1 - ease(t, 0.025, 0.19);
        if (flash > 0)
        {
            halo(range * (0.49 + 0.53*ease(t, 0, 0.1)), flash, FLASH);
            g.setGlobalAlpha(flash);
            g.setFill(Color.WHITE);
            double w = range * (0.36 + 0.58*ease(t, 0, 0.08));
            g.fillOval(-w, -2*flash, 2*w, 4*flash);
            g.fillOval(-3*flash, -w*0.52, 6*flash, w*1.04);
        }
    }

    private void halo(double r, double alpha, RadialGradient paint)
    {
        g.setGlobalAlpha(alpha);
        g.setFill(paint);
        g.fillOval(-r, -r, 2*r, 2*r);
    }

    // Il fronte segue gli anelli di danno. I banchi di polvere rimangono nella scia.
    private void pressure(double u, double range)
    {
        if (u >= 1) return;
        double r = range * u;
        double fade = (secondary ? 0.3 : 1) * (1 - ease(u, 0.82, 1));
        g.setGlobalAlpha(fade * 0.33);
        g.setStroke(BLUE);
        g.setLineWidth(13);
        g.strokeOval(-r, -r, 2*r, 2*r);
        g.setGlobalAlpha(fade * 0.8);
        g.setLineWidth(4);
        g.setStroke(ICE);
        g.strokeOval(-r, -r, 2*r, 2*r);
        g.setStroke(Color.WHITE);
        g.setLineWidth(1.7);
        g.strokeOval(-r-2, -r-2, 2*r+4, 2*r+4);
        for (int i = 0; i < (secondary ? 10 : 30); i++)
        {
            double a = i * 2.4;
            double d = r * (0.75 + 0.14*Math.sin(i*17));
            double size = (4 + i%6) * u;
            double x = d*Math.cos(a), y = d*Math.sin(a);
            g.setGlobalAlpha(0.38 * fade);
            g.setFill(ASH);
            g.fillOval(x-1.6*size, y, 3.2*size, 0.6*size);
            g.setFill(STEAM);
            g.fillOval(x-size, y-size*0.7, 1.75*size, size);
            g.fillOval(x, y-size*0.36, 1.2*size, 0.8*size);
            g.setFill(Color.WHITE);
            g.fillOval(x-size*0.78, y-size*0.74, size, size*0.36);
            g.setGlobalAlpha(fade);
            g.setStroke(ICE);
            g.setLineWidth(1.4);
            g.strokeLine(x*1.12, y*1.12, x*1.06, y*1.06);
        }
    }

    // Lingue di fuoco di altezze diverse, poi fumo scuro che si arriccia e deriva.
    private void plume(double t)
    {
        double heat = 1 - ease(t, 0.13, 0.58);
        double spread = 1 - Math.pow(1-t, 5);
        halo(48 + 55*spread, 0.9*heat, GLOW);
        g.setGlobalAlpha(0.35);
        g.setFill(SOOT);
        g.fillOval(-51*spread, -10*spread, 102*spread, 27*spread);
        // I riccioli condividono un solo profilo che cambia mentre il vento li allontana.
        double drift = 32*t*t;
        double rise = 62*t;
        double density = ease(t, 0.06, 0.31) * (1 - 0.64*ease(t, 0.56, 1));
        g.setGlobalAlpha(density);
        g.save();
        g.translate(drift, -rise);
        g.scale(spread, spread);
        smoke(t, 1, 0, SOOT);
        smoke(t, 0.95, -2, CINDER);
        smoke(t, 0.8, -6, ASH);
        smoke(t, 0.77, -2, CINDER);
        smoke(t, 0.68, 6, INK);
        // Piccole lingue di fumo si staccano dal fronte in salita.
        for (int i = 0; i < 10; i++)
        {
            double u = (t*1.6 + i*0.37)%1;
            double x = 52*Math.sin(i*3.47) + u*16;
            double y = -10 - 49*u + 10*Math.cos(8*i);
            double size = (7 + i%3*3) * Math.sin(Math.PI*u);
            g.setGlobalAlpha(density * (1-u));
            g.setFill(i%2 == 0 ? CINDER : ASH);
            g.fillOval(x-size, y-size, size*2, size*1.7);
            g.fillOval(x, y-1.2*size, size*1.4, size*1.5);
        }
        g.restore();
        if (heat <= 0) return;
        g.setGlobalAlpha(heat);
        g.save();
        g.translate(0, -t*24);
        g.scale(heat, heat);
        fire(t, spread, 1, RED);
        fire(t, spread, 0.86, ORANGE);
        fire(t, spread, 0.67, GOLD);
        fire(t, spread, 0.41, HOT);
        g.restore();
        halo(37*heat, heat, GLOW);
    }

    private void smoke(double t, double scale, double offset, Color color)
    {
        g.save();
        g.translate(0, offset);
        g.scale(scale, scale);
        g.setFill(color);
        g.beginPath();
        double x = 51, y = 0;
        g.moveTo(x, y);
        for (int i = 1; i <= 14; i++)
        {
            double a = i*Math.PI/7;
            double r = 51 + Math.sin(a)*(9*Math.cos(4*a+7*t) + 5*Math.sin(6*a-5*t));
            double nextX = r*Math.cos(a), nextY = r*Math.sin(a)*0.68;
            double curl = 0.48 + 0.23*Math.sin(i*9 + 9*t);
            double dx = (nextY-y)*curl, dy = (x-nextX)*curl;
            g.bezierCurveTo(x + dx, y + dy, nextX + dx, nextY + dy, nextX, nextY);
            x = nextX;
            y = nextY;
        }
        g.fill();
        g.restore();
    }

    private void fire(double t, double spread, double scale, Color color)
    {
        g.setFill(color);
        g.beginPath();
        for (int i = 0; i < 36; i++)
        {
            double a = i*Math.PI/18;
            double length = (0.43 + spread) * scale * (1 + 0.12*Math.sin(i+30*t));
            double r = length * (i%2 == 0 ? 37 + 17*Math.cos(7*a) : 22);
            double x = r*Math.cos(a), y = r*Math.sin(a) - 0.22*r;
            if (i%2 == 0) g.lineTo(x, y);
            else g.quadraticCurveTo(x*0.72, y*0.72, x+4*Math.sin(a), y-4*Math.cos(a));
        }
        g.closePath();
        g.fill();
    }

    // Schegge di metallo e vetro con traiettorie balistiche. Gli ultimi tizzoni salgono col fumo.
    private void fragments(double t, double range)
    {
        for (int i = 0; i < (secondary ? 15 : 47); i++)
        {
            double u = t * (1.24 + 0.23*(i%6));
            if (u >= 1) continue;
            double a = i*2.4 + hit.getColumn() + 0.63 * hit.getRow();
            double d = range * (0.53 + 0.1*(i%5));
            double x = d*Math.cos(a)*u;
            double y = d*Math.sin(a)*u*0.81 - range*u*(1-u)*(0.65 + 0.32*(i%4));
            g.setGlobalAlpha(1 - ease(u, 0.58, 1));
            boolean glass = i%3 == 1;
            g.setStroke(glass ? ICE : ORANGE);
            g.setLineWidth(i%3 == 0 ? 2.7 : 1.3);
            double tail = 0.08*(1-u);
            g.strokeLine(x - d*Math.cos(a)*tail, y - (d*Math.sin(a)*0.81
                    - range*(1-2*u)*(0.65 + 0.32*(i%4)))*tail, x, y);
            g.save();
            g.translate(x, y);
            g.rotate(790*u + i*45);
            if (i%3 == 0)
            {
                g.setFill(SOOT);
                g.fillRect(-3, -2.5, 7, 5);
                g.setFill(ORANGE);
                g.fillRect(-3, -2.5, 6, 2);
            }
            g.setFill(glass ? Color.WHITE : HOT);
            g.beginPath();
            g.moveTo(-2, -1.6); g.lineTo(3, -1); g.lineTo(-1, 2);
            g.fill();
            g.restore();
        }
        for (int i = 0; i < (secondary ? 8 : 24); i++)
        {
            double u = (t - 0.38 - (i%7)*0.039)*2.65;
            if (u <= 0 || u >= 1) continue;
            double x = Math.sin(i*2.4)*(13 + i%6*5) + 9*u;
            double y = 8*Math.cos(i*2.4) - u*(28 + i%5*10);
            g.setGlobalAlpha(Math.sin(Math.PI*u));
            g.setStroke(i%3 == 0 ? GOLD : LIME);
            g.setLineWidth(1.9);
            g.strokeLine(x, y, x-1, y+3);
        }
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
        for (int i = 0; i < 16; i++)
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
