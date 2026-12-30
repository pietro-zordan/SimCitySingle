package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.Product;
import model.Commercial;

// Le stesse icone identificano i negozi e la merce richiesta al porto.
final class ShopTiles
{
    private static final Color INK = Color.web("#14334e");
    private static final Color WHITE = Color.web("#fff9e6");
    private static final Color GOLD = Color.web("#ffcd68");

    private ShopTiles() { }

    static final String PRODUCTION = "1 pezzo ogni " + Commercial.TICKS_PER_UNIT + " tick con corrente";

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

    // Lascia riconoscibile la merce nella metà superiore. Il numero indica i turni di chiusura.
    static void drawStrike(GraphicsContext g, int ticks)
    {
        g.save();
        g.setFill(Color.rgb(20, 38, 61, 0.36));
        g.fillRect(1, 1, 28, 28);
        g.setFill(INK);
        g.fillRoundRect(2, 14, 26, 15, 8, 8);
        g.setFill(GOLD);
        g.fillOval(4, 16, 11, 11);
        g.setStroke(INK);
        g.setLineWidth(1.5);
        g.strokeLine(9.5, 18, 9.5, 21.5);
        g.strokeLine(9.5, 21.5, 12, 23);
        g.setFill(WHITE);
        g.setFont(javafx.scene.text.Font.font("System", javafx.scene.text.FontWeight.BOLD, 13));
        g.setTextAlign(javafx.scene.text.TextAlignment.CENTER);
        g.setTextBaseline(javafx.geometry.VPos.CENTER);
        g.fillText(Integer.toString(ticks), 21, 21);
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
