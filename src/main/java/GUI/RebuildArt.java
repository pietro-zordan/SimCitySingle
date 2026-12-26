package GUI;

import GUI.StreetTraffic.Direction;
import controller.Controller.CellState;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

// Elementi del cantiere nelle stesse coordinate delle icone cittadine da 30 px.
final class RebuildArt
{
    private static final Color INK = Color.web("#192d40");
    private static final Color SOIL = Color.web("#d3af7e");
    private static final Color SAND = Color.web("#f5d399");
    private static final Color TRACK = Color.web("#b88255");
    private static final Color STEEL = Color.web("#60788c");
    private static final Color GOLD = Color.web("#ffb41a");
    private static final Color LIGHT = Color.web("#ffef91");
    private static final Color RED = Color.web("#f03721");
    private static final Color NET = Color.web("#fb4c22", 0.53);
    private static final Color GLASS = Color.web("#86dfeb");
    private static final Color DUST = Color.web("#fff1c8", 0.78);

    private RebuildArt() { }

    static void soil(GraphicsContext g, double x, double y)
    {
        g.setFill(SOIL);
        g.fillRect(x - 15, y - 15, 30, 30);
        g.setFill(TRACK);
        for (int i = 0; i < 5; i++)
        {
            double dx = (i * 13 + y) % 23 - 12;
            double dy = (i * 19 + x) % 24 - 12;
            g.fillRoundRect(x + dx, y + dy, 3, 1.4, 1, 1);
        }
    }

    static void foundation(GraphicsContext g, double x, double y)
    {
        g.setFill(SAND);
        g.fillRect(x - 14, y - 14, 28, 28);
        g.setStroke(TRACK);
        g.setLineWidth(1.8);
        g.strokeRect(x - 10, y - 9, 20, 18);
        g.setFill(STEEL);
        for (int i = -1; i <= 1; i += 2)
        {
            g.fillRect(x + i * 10 - 1.5, y - 10, 3, 3);
            g.fillRect(x + i * 10 - 1.5, y + 7, 3, 3);
        }
        // Cataste, tavole e blocchi di cemento sui lotti ancora da ricostruire.
        boolean blocks = ((int) (x + y) % 3 == 0);
        g.setFill(blocks ? STEEL : TRACK);
        for (int i = 0; i < 3; i++)
            g.fillRect(x - 6, y - 5 + 3.5 * i, blocks ? 8 : 13, 2.5);
        g.setFill(blocks ? INK : LIGHT);
        g.fillRect(x - 4, y - 5, 1.5, 9.5);
        g.fillRect(x + (blocks ? -1 : 4), y - 5, 1.5, 9.5);
    }

    // Rete arancione a maglie incrociate, con paletti e catarifrangenti.
    static void fence(GraphicsContext g, double x, double y, Direction side, double time)
    {
        g.save();
        g.translate(x, y);
        g.rotate(90 * (side.ordinal() + 1));
        g.setFill(NET);
        g.fillRect(-15.5, -15, 31, 5);
        g.beginPath();
        for (double i = -15; i < 14; i += 5)
        {
            g.moveTo(i, -15);
            g.lineTo(i + 5, -10);
            g.moveTo(i + 5, -15);
            g.lineTo(i, -10);
        }
        g.setStroke(RED);
        g.setLineWidth(1.15);
        g.stroke();
        g.setFill(RED);
        g.fillRect(-15.5, -15, 31, 1.2);
        g.fillRect(-15.5, -10.6, 31, 1);
        g.setFill(INK);
        g.fillRect(-15, -15, 2.4, 7);
        g.setFill(Math.sin(time * 5 + x + y) > 0.4 ? LIGHT : GOLD);
        g.fillRect(-15, -15, 2.4, 2.8);
        g.restore();
    }

    private static double ease(double t, double a, double b)
    {
        double u = Math.max(0, Math.min(1, (t - a) / (b - a)));
        return u * u * (3 - 2 * u);
    }

    static void idle(GraphicsContext g, double x, double y, double t)
    {
        double phase = t * 1.9 + x + y;
        double trolley = x + 5 * Math.sin(phase);
        double hook = y + 1.5 + 3.5 * Math.cos(phase);
        crane(g, x, y, trolley, hook);
        g.setFill(STEEL);
        g.fillRect(trolley - 3.8, hook, 7.6, 4);
        g.setFill(LIGHT);
        g.fillRect(trolley - 1, hook, 2, 4);
    }

    // Il gancio prende l'icona reale, la solleva, poi la cala sulle fondamenta.
    static void place(GraphicsContext g, double x, double y, double t, CellState state)
    {
        double lift = ease(t, 0.32, 1.22);
        double land = ease(t, 1.36, 2.12);
        double release = ease(t, 2.12, 2.74);
        double travel = lift - land;
        double cx = x + 5 * Math.sin(4 * t) * travel;
        double cy = y + 6 * (1 - lift) - Math.min(11, (y - 10) * 0.5) * travel;
        double size = 0.17 + 0.40 * lift + 0.43 * land;
        g.save();
        g.setGlobalAlpha(g.getGlobalAlpha() * (1 - release));
        double hook = Math.max(8, cy - 14 * size - 3 - release * 12);
        crane(g, x, y, cx, hook);
        if (t < 2.12)
        {
            g.setStroke(INK);
            g.setLineWidth(0.9);
            g.strokeLine(cx, hook, cx - size * 12, cy - 11 * size);
            g.strokeLine(cx, hook, cx + size * 12, cy - 11 * size);
            g.save();
            g.translate(cx, cy);
            g.rotate(8 * Math.sin(5.4 * t) * travel);
            g.scale(size, size);
            g.translate(-15, -15);
            g.setFill(GridView.getConstructionColor(state.displayType()));
            g.fillRoundRect(0, 0, 30, 30, 3, 3);
            g.setStroke(INK);
            g.strokeRect(0, 0, 30, 30);
            if (state.product() == null) CityTiles.draw(g, state.displayType());
            else ShopTiles.draw(g, state.product());
            g.restore();
        }
        if (t > 2.05)
        {
            g.setFill(DUST);
            for (int i = 0; i < 10; i++)
            {
                double a = i * Math.PI / 5;
                double r = 2.5 + 3 * release;
                double d = 13 + release * 10;
                g.fillOval(x + d * Math.cos(a) - r, y + d * Math.sin(a) - r, r * 2, r * 2);
            }
        }
        g.restore();
    }

    private static void crane(GraphicsContext g, double x, double y, double trolley, double hook)
    {
        double side = x > g.getCanvas().getWidth() - 34 ? 1 : -1;
        double mast = x + side * 12;
        double base = y + 12;
        double top = Math.max(5, base - 42);
        g.save();
        g.translate(mast, base);
        g.scale(-side, 1);
        double h = base - top;
        g.setFill(INK);
        g.fillRoundRect(-5, -3, 11, 5, 2, 2);
        g.fillRect(-3, -h, 6, h);
        g.setFill(GOLD);
        g.fillRect(-2.2, -h, 4.4, h - 1);
        g.setStroke(INK);
        g.setLineWidth(1);
        g.beginPath();
        for (int i = 0; i + 5 < h; i += 5)
        {
            g.moveTo(-2, -i);
            g.lineTo(2, -i - 5);
        }
        g.moveTo(-5, -h);
        g.lineTo(0, -h - 4);
        g.lineTo(21, -h);
        g.stroke();
        g.setFill(INK);
        g.fillRect(-6, -h - 1.5, 33, 5);
        g.fillRect(-6, -h + 3, 5, 4);
        g.setFill(GOLD);
        g.fillRect(-5, -h - 0.5, 31, 3);
        g.setFill(LIGHT);
        g.fillRect(-5, -h - 0.5, 31, 1);
        g.setFill(INK);
        g.fillRoundRect(1, -h + 2, 7, 7, 2, 2);
        g.setFill(GLASS);
        g.fillRect(2, -h + 3, 5, 3);
        g.restore();
        g.setStroke(INK);
        g.setLineWidth(1.1);
        g.strokeLine(trolley, top + 2, trolley, hook);
        g.setFill(INK);
        g.fillRect(trolley - 2, top, 4, 4);
        g.fillRoundRect(trolley - 1.8, hook - 2, 3.6, 3.4, 1, 1);
    }

    static void truck(GraphicsContext g, double tip, double age)
    {
        g.setFill(INK);
        g.fillRoundRect(-11, -5, 22, 10, 3, 3);
        g.setFill(GOLD);
        g.fillRoundRect(3, -4.1, 7, 8.2, 2, 2);
        g.setFill(INK);
        g.fillRect(6, -3.4, 2.7, 6.8);
        g.setFill(GLASS);
        g.fillRect(7, -3, 1, 6);
        g.setFill(Math.sin(age * 19) > 0 ? LIGHT : RED);
        g.fillOval(3, -1.5, 3, 3);
        g.setFill(STEEL);
        g.fillRect(-10, -4, 12, 8);
        g.save();
        g.translate(-10, 0);
        g.rotate(-tip * 17);
        g.setFill(GOLD);
        g.fillRect(0, -4.5, 12, 9);
        g.setFill(INK);
        g.fillRect(1, -3.5, 10, 7);
        g.setFill(SAND);
        if (age < 1.31) g.fillRect(1, -3, 9, 6);
        else if (age < 1.7)
            for (int i = 0; i < 7; i++)
                g.fillOval(-i * tip * 2, Math.sin(i * 5) * 3 - 1, 2.7, 2.7);
        g.restore();
    }
}
