package GUI;

import controller.Controller;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.Product;
import model.Commercial;

// Le stesse icone identificano i negozi e la merce richiesta al porto.
final class ShopTiles
{
    private static final Color INK = Color.web("#14334e");
    private static final Color WHITE = Color.web("#fff9e6");
    private static final Color FULL = Color.web("#218755");
    private static final Color SHORT = Color.web("#dc800c");
    private static final Color CLOSED = Color.web("#c73b3b");
    private static final Color GOLD = Color.web("#ffcd68");

    private ShopTiles() { }

    static final String PRODUCTION = "1 pezzo ogni " + Commercial.TICKS_PER_UNIT + " tick con corrente e organico completo";

    // La frazione di pezzo rimane nel negozio per il tick successivo.
    static String productionRate(Controller.CellState state)
    {
        int work = state.jobs() * Commercial.TICKS_PER_UNIT;
        if (work % state.workers() == 0) return "1 pezzo ogni " + work / state.workers() + " tick";
        return String.format(java.util.Locale.ITALY, "1 pezzo ogni %.2f tick in media", (double) work / state.workers());
    }

    static String name(Product product)
    {
        return switch (product)
        {
            case CLOTHING -> "Vestiti";
            case GROCERIES -> "Alimentari";
            case FURNITURE -> "Arredamento";
        };
    }

    static void draw(GraphicsContext g, Product product)
    {
        g.save();
        g.setStroke(INK);
        g.setLineWidth(1.7);
        g.setLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        switch (product)
        {
            case CLOTHING -> shirt(g);
            case GROCERIES -> groceryBag(g);
            case FURNITURE -> sofa(g);
        }
        g.restore();
    }

    // Su una casella 30×30 i due indicatori superiori restano separati anche con lo zoom.
    static void drawStatus(GraphicsContext g, Controller.CellState state)
    {
        g.save();
        if (state.unstaffed())
        {
            g.setFill(Color.rgb(17, 35, 54, 0.38));
            g.fillRect(1, 1, 28, 28);
            // Serranda sulla base, lasciando riconoscibile la merce.
            g.setFill(INK);
            g.fillRoundRect(5, 19, 20, 8, 2, 2);
            g.setFill(Color.web("#99aabb"));
            for (int y = 20; y < 26; y += 2) g.fillRect(6, y, 18, 1.3);
        }
        if (state.strikeTicks() != 0) drawStrike(g);

        Color badge = state.workers() == state.jobs() ? FULL : SHORT;
        if (state.unstaffed()) badge = CLOSED;
        g.setFill(Color.WHITE);
        g.fillOval(0, 0, 12, 12);
        g.setFill(badge);
        g.fillOval(1, 1, 10, 10);
        g.setFill(Color.WHITE);
        g.fillOval(4.4, 2.5, 3.2, 3.2);
        g.fillRoundRect(3, 6.2, 6, 3, 3, 3);

        if (!state.powered() || state.boosted())
        {
            g.setFill(INK);
            g.fillOval(19, 0, 11, 11);
            if (!state.powered())
            {
                g.setFill(GOLD);
                g.fillPolygon(new double[]{24, 28, 25, 28, 22, 24, 21},
                        new double[]{1, 1, 4.5, 4.5, 10, 6, 6}, 7);
            }
            else
            {
                g.setFill(Color.LIGHTGREEN);
                g.fillPolygon(new double[]{20.5, 24.5, 28.5}, new double[]{6, 1.5, 6}, 3);
                g.fillRect(23, 5, 3, 4);
            }
        }
        g.restore();
    }

    // Cronometro fermo in basso a destra. La riapertura dipende dalla felicità.
    private static void drawStrike(GraphicsContext g)
    {
        g.save();
        g.setFill(Color.rgb(20, 38, 61, 0.36));
        g.fillRect(1, 1, 28, 28);
        g.translate(22, 22);
        g.scale(0.75, 0.75);
        g.setStroke(INK);
        g.setLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        g.setLineWidth(3);
        g.strokeLine(0, -8, 0, -11);
        g.strokeLine(5, -5, 7, -7);
        g.setFill(INK);
        g.fillRoundRect(-4, -13, 8, 4, 3, 3);
        g.fillOval(-9, -9, 18, 18);
        g.setFill(GOLD);
        g.fillRoundRect(-2.5, -12, 5, 1.5, 1, 1);
        g.fillOval(-7.3, -7.3, 14.6, 14.6);
        g.setFill(WHITE);
        g.fillOval(-5.8, -5.8, 11.6, 11.6);
        g.setLineWidth(2);
        g.strokeLine(0, 0, 0, -4.3);
        g.strokeLine(0, 0, 3.2, 1.8);
        g.setFill(INK);
        g.fillOval(-1.3, -1.3, 2.6, 2.6);
        g.restore();
    }

    private static void shirt(GraphicsContext g)
    {
        g.beginPath();
        g.moveTo(11, 5);
        g.bezierCurveTo(12, 10, 18, 10, 19, 5);
        g.lineTo(24, 7);
        g.lineTo(28, 14);
        g.lineTo(23, 17);
        g.lineTo(22, 14);
        g.lineTo(22, 25);
        g.lineTo(8, 25);
        g.lineTo(8, 14);
        g.lineTo(7, 17);
        g.lineTo(2, 14);
        g.lineTo(6, 7);
        g.closePath();
        g.setFill(WHITE);
        g.fill();
        g.stroke();
        g.setFill(Color.web("#ee634f"));
        g.fillRect(9, 18, 12, 3);
        g.fillRect(16, 11, 4, 4);
        g.setFill(GOLD);
        g.fillRect(16, 11, 4, 1);
    }

    private static void groceryBag(GraphicsContext g)
    {
        // Pane, verdura e pomodoro spuntano dalla busta di carta.
        g.save();
        g.translate(7, 4);
        g.rotate(-18);
        g.setFill(Color.web("#ef933a"));
        g.fillRoundRect(-3, -1, 6, 14, 6, 6);
        g.strokeRoundRect(-3, -1, 6, 14, 6, 6);
        g.setStroke(WHITE);
        g.strokeLine(-1.6, 4, 1, 3);
        g.strokeLine(-1.6, 8, 1, 7);
        g.restore();
        g.setFill(Color.web("#7fd94b"));
        g.fillOval(17, 3, 6, 12);
        g.strokeOval(17, 3, 6, 12);
        g.fillOval(21, 6, 6, 9);
        g.strokeOval(21, 6, 6, 9);
        g.setFill(Color.web("#ff524c"));
        g.fillOval(11, 7, 9, 9);
        g.strokeOval(11, 7, 9, 9);

        g.setFill(GOLD);
        g.fillRoundRect(4, 12, 22, 14, 3, 3);
        g.strokeRoundRect(4, 12, 22, 14, 3, 3);
        g.setFill(Color.web("#d98a39"));
        g.fillRect(21, 13, 4, 12);
        g.setFill(WHITE);
        g.fillRect(5, 13, 16, 2);
        g.beginPath();
        g.moveTo(9, 16);
        g.bezierCurveTo(9, 24, 17, 24, 17, 16);
        g.stroke();
    }

    private static void sofa(GraphicsContext g)
    {
        g.setFill(INK);
        g.fillRect(6, 22, 3, 4);
        g.fillRect(21, 22, 3, 4);
        g.setFill(GOLD);
        g.fillRoundRect(5, 6, 20, 15, 6, 6);
        g.strokeRoundRect(5, 6, 20, 15, 6, 6);
        g.strokeLine(15, 7, 15, 16);
        g.setFill(Color.web("#ee862c"));
        g.fillRoundRect(3, 16, 24, 7, 4, 4);
        g.strokeRoundRect(3, 16, 24, 7, 4, 4);
        g.setFill(GOLD);
        for (int x : new int[]{2, 22})
        {
            g.fillRoundRect(x, 12, 6, 10, 5, 5);
            g.strokeRoundRect(x, 12, 6, 10, 5, 5);
        }
        g.setFill(WHITE);
        g.fillRect(9, 17, 12, 1);
    }
}
