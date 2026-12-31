package GUI;

import model.Product;
import javafx.geometry.Point2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.Image;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.paint.RadialGradient;

// Sagome viste dall'alto, ruotate lungo la tangente della strada.
final class StreetSprites
{
    private static final Color INK = Color.web("#142338");
    private static final Color GLASS = Color.web("#235073");
    private static final Color SHINE = Color.web("#b6edff");
    private static final Color LAMP = Color.web("#fff3b7");
    private static final Color TAIL = Color.web("#ff4635");
    private static final Color BRAKE_GLOW = Color.web("#ff230e", 0.19);
    private static final Color[] PAINT = {Color.web("#ff6048"), Color.web("#ffca3b"), Color.web("#3bb9b3"),
            Color.web("#f5f8ff"), Color.web("#69adff"), Color.web("#9aaabb"),
            Color.web("#76af7a"), Color.web("#ff9340"), Color.web("#ded6be")};
    private static final LinearGradient BEAM = new LinearGradient(6, 0, 21, 0, false, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#ffeda0", 0.75)), new Stop(1, Color.TRANSPARENT));

    private static final LinearGradient FOG_BEAM = new LinearGradient(7, 0, 37, 0, false, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#fffdea")), new Stop(0.23, Color.web("#ffeebcc4")),
            new Stop(0.65, Color.web("#fff1c945")), new Stop(1, Color.web("#fff9d900")));
    private static final LinearGradient REFLECTION = new LinearGradient(7, 0, 27, 0, false, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#ffffed")), new Stop(0.47, Color.web("#fff1aab2")),
            new Stop(1, Color.web("#ffe98700")));

    private static final Color BLUE = Color.web("#0879e5");
    private static final Color TEAL = Color.web("#00c7be");
    private static final Color GOLD = Color.web("#ffb81f");
    private static final Color IVORY = Color.web("#fff7db");
    private static final Color[] SPORT = {Color.web("#ffbf09"), Color.web("#ff2548"), Color.web("#ae69ff")};
    private static final RadialGradient FLASH = new RadialGradient(0, 0, 0.5, 0.5, 0.5, true,
            CycleMethod.NO_CYCLE, new Stop(0, Color.WHITE), new Stop(0.21, Color.CYAN),
            new Stop(0.46, Color.web("#068aff", 0.68)), new Stop(1, Color.TRANSPARENT));

    private static final Image[] CARS = new Image[PAINT.length];
    private static final Image[] SPORTS = new Image[SPORT.length];

    private StreetSprites() { }

    // Con molte auto in colonna disegna la carrozzeria una sola volta per colore.
    // I fari, le frenate e le ombre restano indipendenti per ogni mezzo.
    private static Image carSprite(StreetTraffic.Vehicle v)
    {
        Image[] cache = v.kind == StreetTraffic.Kind.SPORT ? SPORTS : CARS;
        int color = v.id % cache.length;
        if (cache[color] == null)
        {
            Canvas texture = new Canvas(60, 36);
            GraphicsContext paint = texture.getGraphicsContext2D();
            paint.translate(30, 18);
            paint.scale(3, 3);
            paint.setFill(INK);
            body(paint, v.kind, v.id, 0, false, false, null);
            SnapshotParameters params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            cache[color] = texture.snapshot(params, null);
        }
        return cache[color];
    }

    static void draw(GraphicsContext g, StreetTraffic.Vehicle v, double time, double lights, double wet, double fog)
    {
        draw(g, v, time, lights, wet, fog, true);
    }

    static void draw(GraphicsContext g, StreetTraffic.Vehicle v, double time, double lights, double wet, double fog,
                     boolean clipEntrance)
    {
        Point2D point = v.position;
        Point2D direction = v.lane.tangent(v.progress);
        g.save();
        // Solo passando sulla nave si evidenzia il suo mezzo, anche se sta uscendo dal negozio.
        if (v.highlighted)
        {
            double radius = 14 + 1.5 * Math.sin(time * 5);
            g.setStroke(INK);
            g.setLineWidth(3.2);
            g.strokeOval(point.getX() - radius, point.getY() - radius, radius * 2, radius * 2);
            g.setStroke(GOLD);
            g.setLineWidth(1.8);
            g.strokeOval(point.getX() - radius, point.getY() - radius, radius * 2, radius * 2);
        }
        if (clipEntrance && (v.starting || v.lastBlock && v.destination != null))
        {
            // Limita il disegno al lato stradale dell'ingresso, compresi fari e riflessi.
            Point2D edge = v.starting ? v.lane.a : v.lane.d;
            var side = v.starting ? v.lane.in.opposite() : v.lane.out;
            double extent = 96;
            g.beginPath();
            g.rect(edge.getX() - (1 + side.dx) * extent, edge.getY() - (1 + side.dy) * extent,
                    2 * extent, 2 * extent);
            g.clip();
        }
        g.translate(point.getX(), point.getY());
        g.rotate(Math.toDegrees(Math.atan2(direction.getY(), direction.getX())) + v.skidAngle);
        if (v.pullOver > 0)
        {
            // Accosta sempre a destra rispetto alla direzione di marcia, anche in curva.
            double shift = v.pullOver * v.pullOver * (3 - 2 * v.pullOver);
            g.translate(0, (v.bike ? 5 : 6) * shift);
            g.rotate(v.steering * 4 * shift * (1 - shift));
        }
        // Il disegno resta più stretto della corsia, inclusi fari e luci di arresto.
        double scale = v.lane.compact ? 0.46 : v.kind == StreetTraffic.Kind.FREIGHT ? 0.86 : v.bike ? 0.85 : 0.70;
        g.scale(scale, scale);
        g.setGlobalAlpha(v.opacity);
        if (!v.bike)
        {
            double intensity = v.opacity;
            if (v.starting || v.destination != null)
                intensity *= Math.max(0, 1 - Math.abs(v.beyond) / v.kind.halfLength);
            lighting(g, intensity, lights * 0.66, wet, fog, v.kind.halfLength - 7.5);
        }
        if ((v.kind == StreetTraffic.Kind.CAR || v.kind == StreetTraffic.Kind.SPORT)
                && javafx.application.Platform.isFxApplicationThread())
            g.drawImage(carSprite(v), -10, -6, 20, 12);
        else body(g, v.kind, v.id, time, v.waiting > 0, v.pursuing, v.cargo);
        if (!v.bike && v.brakes > 0)
        {
            double rear = -v.kind.halfLength;
            g.setGlobalAlpha(v.opacity * Math.min(1, v.brakes * 8));
            for (int side = -1; side <= 1; side += 2)
            {
                double y = side * 2.3;
                g.setFill(BRAKE_GLOW);
                g.fillOval(rear - 2.5, y - 2, 5, 4);
                g.setFill(TAIL);
                g.fillRoundRect(rear - 0.6, y - 1.2, 2.8, 2.4, 1, 1);
            }
        }
        g.restore();
    }

    static void body(GraphicsContext g, StreetTraffic.Kind kind, int id, double time,
                     boolean stopped, boolean pursuing, Product cargo)
    {
        switch (kind)
        {
            case BIKE -> bicycle(g, time, stopped);
            case BUS -> bus(g);
            case FREIGHT -> freight(g, cargo, time);
            case SPORT -> sport(g, SPORT[id % SPORT.length]);
            case POLICE -> patrol(g, time, pursuing);
            default -> car(g, PAINT[id % PAINT.length]);
        }
    }

    private static void lighting(GraphicsContext g, double opacity, double lights, double wet, double fog, double extra)
    {
        double headlights = Math.max(lights, wet * 0.62);
        if (headlights > 0)
        {
            g.save();
            g.translate(extra, 0);
            g.setGlobalAlpha(opacity * headlights);
            g.setFill(BEAM);
            g.beginPath();
            g.moveTo(6, -3);
            g.lineTo(21, -6);
            g.lineTo(21, 6);
            g.lineTo(6, 3);
            g.fill();
            g.restore();
        }
        if (fog > 0 || wet > 0)
        {
            g.save();
            g.translate(extra, 0);
            for (int side = -1; side <= 1; side += 2)
            {
                g.save();
                g.scale(1, side);
                if (fog > 0)
                {
                    // I due fasci si sovrappongono appena in lontananza.
                    g.setGlobalAlpha(opacity * fog * 0.86);
                    g.setFill(FOG_BEAM);
                    g.beginPath();
                    g.moveTo(6, 1.3);
                    g.lineTo(37, -2.2);
                    g.lineTo(37, 11);
                    g.lineTo(6, 3.1);
                    g.closePath();
                    g.fill();
                    g.setFill(LAMP);
                    g.fillOval(6, 1.2, 4, 1.9);
                }
                if (wet > 0)
                {
                    g.setGlobalAlpha(opacity * wet * 0.86);
                    g.setFill(REFLECTION);
                    g.fillOval(6, 1.1, 21, 2.35);
                    g.fillOval(9, 3.9, 12, 0.85);
                    g.setFill(TAIL);
                    g.fillOval(-18 - 2 * extra, 1.3, 11, 1.6);
                }
                g.restore();
            }
            g.restore();
        }

        g.setGlobalAlpha(opacity * 0.38);
        g.setFill(INK);
        g.fillRoundRect(-8 - extra, -3.4, 16 + 2 * extra, 9, 6, 6);
        g.setGlobalAlpha(opacity);
    }

    private static void car(GraphicsContext g, Color paint)
    {
        g.fillRoundRect(-7.5, -4.5, 15, 9, 5, 5);
        g.setFill(paint);
        g.fillRoundRect(-6.6, -3.65, 13.2, 7.3, 4, 4);
        g.setFill(GLASS);
        g.fillRoundRect(-5, -3, 9, 6, 3, 3);
        g.setFill(SHINE);
        g.fillRoundRect(2, -2.5, 1.5, 4, 1, 1);
        g.setFill(paint);
        g.fillRoundRect(-3.4, -2.75, 4.9, 5.5, 2, 2);
        g.setFill(Color.WHITE);
        g.fillRect(-3, -2.5, 4, 0.9);
        g.setFill(LAMP);
        g.fillRect(5.5, -2.9, 1.5, 1.9);
        g.fillRect(5.5, 1, 1.5, 1.9);
        g.setFill(TAIL);
        g.fillRect(-7, -2.6, 1.5, 1.6);
        g.fillRect(-7, 1, 1.5, 1.6);
    }

    // Autobus urbano con fiancate vetrate, porte doppie e climatizzatore sul tetto.
    // Cabina blu e cassone con il simbolo del negozio di origine.
    private static void freight(GraphicsContext g, Product cargo, double time)
    {
        g.setFill(INK);
        g.fillRoundRect(-12, -5.5, 16, 11, 2, 2);
        g.fillRoundRect(3, -5, 9, 10, 4, 4);
        g.setFill(BLUE);
        g.fillRoundRect(4.5, -4, 6.5, 8, 2, 2);
        g.setFill(GLASS);
        g.fillRoundRect(8, -3.8, 2.5, 7.6, 1.5, 1.5);
        g.setFill(SHINE);
        g.fillRect(8.5, -3, 1, 4.5);
        g.setFill(IVORY);
        g.fillRect(-11, -4.6, 14, 9.2);
        g.setFill(INK);
        g.fillRoundRect(4.5, -3.2, 2.8, 6.4, 1.2, 1.2);
        g.setFill(Math.sin(time * 6) > 0.3 ? LAMP : GOLD);
        g.fillRoundRect(5, -2.7, 1.8, 5.4, 1, 1);
        g.setFill(switch (cargo)
        {
            case CLOTHING -> TAIL;
            case GROCERIES -> TEAL;
            case FURNITURE -> GOLD;
        });
        g.fillRect(-10.5, -4.5, 1.8, 9);
        g.fillRect(0.7, -4.5, 1.8, 9);
        for (int side = -1; side <= 1; side += 2)
        {
            g.setFill(TAIL);
            g.fillRect(-12, side * 3.5 - 1, 1.3, 2);
            g.setFill(LAMP);
            g.fillRect(10.5, side * 3 - 0.8, 1.3, 1.6);
        }
        g.save();
        g.translate(-9, -5);
        g.scale(0.33, 0.33);
        ShopTiles.draw(g, cargo);
        g.restore();
    }

    private static void bus(GraphicsContext g)
    {
        g.setFill(INK);
        g.fillRoundRect(-12, -4.9, 24, 9.8, 3.5, 3.5);
        g.setFill(TEAL);
        g.fillRoundRect(-11.2, -4.1, 22.4, 8.2, 2.4, 2.4);
        g.setFill(INK);
        for (int x = -10; x < 8; x += 3)
        {
            g.fillRect(x, -4.05, 2.35, 1.65);
            g.fillRect(x, 2.4, 2.35, 1.65);
        }
        g.fillRoundRect(7.5, -3.75, 3, 7.5, 1.8, 1.8);
        g.setFill(SHINE);
        g.fillRect(8.8, -2.95, 0.8, 4.1);
        g.setFill(IVORY);
        g.fillRoundRect(-10.6, -2.8, 18, 5.6, 1.5, 1.5);
        g.setFill(GOLD);
        g.fillRect(-10.2, -2.65, 17.4, 1);
        g.fillRect(-1, 2.6, 0.8, 1.5);
        g.fillRect(6.6, 2.6, 0.8, 1.5);
        g.setFill(GLASS);
        g.fillRoundRect(-8, -1.3, 6.7, 3.4, 1.2, 1.2);
        g.setFill(SHINE);
        for (int i = 0; i < 4; i++) g.fillRect(-7.3 + i * 1.55, -0.85, 0.8, 2.5);
        g.setFill(TEAL);
        g.fillRoundRect(1, -1, 3.8, 2.9, 1, 1);
        for (int side = -1; side <= 1; side += 2)
        {
            g.setFill(TAIL);
            g.fillRect(-11.65, side * 2.8 - 0.9, 1.15, 1.8);
            g.setFill(LAMP);
            g.fillRect(10.3, side * 2.7 - 0.9, 1.25, 1.8);
        }
    }

    // Due metà speculari formano i passaruota larghi e il muso affusolato.
    private static void sport(GraphicsContext g, Color paint)
    {
        g.setFill(paint);
        g.setStroke(INK);
        g.setLineWidth(0.8);
        g.beginPath();
        g.moveTo(-8.1, -3.9);
        g.bezierCurveTo(-4.8, -5.8, -2.7, -3.4, 3, -4.35);
        g.bezierCurveTo(6, -4.9, 8.7, -3.9, 8.7, 0);
        g.bezierCurveTo(8.7, 3.9, 6, 4.9, 3, 4.35);
        g.bezierCurveTo(-2.7, 3.4, -4.8, 5.8, -8.1, 3.9);
        g.closePath();
        g.fill();
        g.stroke();
        g.setFill(INK);
        g.fillRoundRect(-9, -4.6, 1.4, 9.2, 1.2, 1.2);
        g.fillRoundRect(-6, -2.25, 3.8, 4.5, 1, 1);
        g.fillOval(-4.3, -3.25, 9, 6.5);
        g.setFill(GLASS);
        g.fillOval(-3.2, -2.9, 7.1, 5.8);
        g.setFill(paint);
        g.fillRoundRect(-3.2, -2.35, 4.4, 4.7, 2, 2);
        g.setStroke(SHINE);
        g.setLineWidth(0.8);
        g.strokeLine(1.3, -2.2, 3.25, -0.9);
        g.setFill(IVORY);
        g.fillRect(-2.85, -0.85, 3.75, 1.05);
        g.fillRect(4.5, -0.85, 3.6, 1.05);
        for (int side = -1; side <= 1; side += 2)
        {
            g.setStroke(INK);
            g.strokeLine(-4.7, side * 3.4, -2.4, side * 2.9);
            g.strokeLine(1.6, side * 3.1, 2.25, side * 4.7);
            g.setStroke(Color.WHITE);
            g.setLineWidth(1.05);
            g.strokeLine(5.4, side * 3.1, 7.3, side * 2);
            g.setFill(TAIL);
            g.fillRect(-7.65, side * 2.2 - 1.05, 1.15, 2.1);
            g.setLineWidth(0.8);
        }
        g.setFill(SHINE);
        g.fillRect(-5.3, -1.65, 0.6, 3.3);
        g.fillRect(-4, -1.65, 0.6, 3.3);
    }

    // La barra sul tetto resta spenta nel traffico ordinario.
    private static void patrol(GraphicsContext g, double time, boolean responding)
    {
        g.setFill(INK);
        g.fillRoundRect(-8, -4.7, 16, 9.4, 5, 5);
        g.setFill(BLUE);
        g.fillRoundRect(-7.2, -3.95, 14.4, 7.9, 4, 4);
        g.setFill(Color.WHITE);
        g.fillRoundRect(-4.4, -3.95, 7, 7.9, 1.2, 1.2);
        g.setFill(INK);
        g.fillRoundRect(-5.6, -2.95, 10.3, 5.9, 2.7, 2.7);
        g.setFill(SHINE);
        g.fillRect(3, -2.4, 1, 3.7);
        g.setFill(IVORY);
        g.fillRoundRect(-3.2, -2.65, 5.1, 5.3, 1.5, 1.5);
        g.setFill(INK);
        g.fillRect(-1.6, -3.8, 2.5, 7.6);
        for (int side = -1; side <= 1; side += 2)
        {
            g.setFill(TAIL);
            g.fillRect(-7.4, side * 2.25 - 0.9, 1.4, 1.8);
            g.setFill(LAMP);
            g.fillRect(6, side * 2.25 - 0.9, 1.4, 1.8);
            g.setFill(BLUE);
            g.fillRect(-1.25, side * 2.05 - 1.35, 1.8, 2.7);
        }
        if (!responding) return;
        double y = (int) (time * 8) % 2 == 0 ? 2.3 : -2.3;
        double radius = 8;
        g.setFill(FLASH);
        g.fillOval(-0.4 - radius, y - radius, radius * 2, radius * 2);
    }

    private static void bicycle(GraphicsContext g, double seconds, boolean stopped)
    {
        double pedal = stopped ? 0 : 1.3 * Math.sin(seconds * 10);
        g.setFill(INK);
        g.fillRoundRect(-6, -1, 12, 2, 2, 2);
        g.fillRect(2.5, -3, 1, 6);
        g.fillOval(-1 + pedal, -2.6, 2, 1.5);
        g.fillOval(-1 - pedal, 1.1, 2, 1.5);
        g.setStroke(LAMP);
        g.setLineWidth(1.2);
        g.strokeLine(-1, -1.6, 3, -2.2);
        g.strokeLine(-1, 1.6, 3, 2.2);
        g.setFill(PAINT[2]);
        g.fillRoundRect(-3, -2.5, 4, 5, 3, 3);
        g.setFill(Color.WHITE);
        g.fillOval(-1, -2, 4, 4);
        g.setFill(PAINT[0]);
        g.fillRect(-0.2, -0.5, 2.5, 1);
    }
}
