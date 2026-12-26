package GUI;

import GUI.StreetTraffic.Direction;
import controller.Controller.CellState;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

// Elementi del cantiere nelle stesse coordinate delle icone cittadine da 30 px.
final class RebuildArt
{
    private static final Color INK = Color.web("#192d40");
    private static final Color SLAB = Color.web("#87a9bb");
    private static final Color CHALK = Color.web("#e6fcff");
    private static final Color JOINT = Color.web("#688ca2");
    private static final Color BRICK = Color.web("#cb6547");
    private static final Color SAND = Color.web("#f5d399");
    private static final Color TIMBER = Color.web("#b97637");
    private static final Color STEEL = Color.web("#60788c");
    private static final Color GOLD = Color.web("#ffb41a");
    private static final Color LIGHT = Color.web("#ffef91");
    private static final Color RED = Color.web("#d94337");
    private static final Color NET = Color.web("#ff6241", 0.22);
    private static final Color GLASS = Color.web("#86dfeb");
    private static final Color DUST = Color.web("#fff1c8", 0.78);

    private RebuildArt() { }

    // Le sole celle in attesa hanno una platea grigio-azzurra con i riferimenti di posa.
    static void foundation(GraphicsContext g, double x, double y)
    {
        g.setFill(SLAB);
        g.fillRect(x - 15, y - 15, 30, 30);
        g.setStroke(JOINT);
        g.setLineWidth(1);
        g.strokeRect(x - 10.5, y - 10.5, 21, 21);
        g.setFill(CHALK);
        for (int i = -1; i <= 1; i += 2)
        {
            for (int j = -1; j <= 1; j += 2)
            {
                g.fillRect(x + i * 7 - 3, y + j * 9 - 1, 6, 2);
                g.fillRect(x + i * 9 - 1, y + j * 7 - 3, 2, 6);
            }
        }

        // Pallet di mattoni, travi di legno e profilati d'acciaio.
        int load = (int) (x + 2 * y) % 3;
        g.setFill(JOINT);
        g.fillRoundRect(x - 6, y - 3, 14, 10, 2, 2);
        g.setFill(INK);
        g.fillRect(x - 7, y - 5, 14, 10);
        Color face = load == 0 ? BRICK : load == 1 ? TIMBER : STEEL;
        Color shine = load == 0 ? SAND : load == 1 ? LIGHT : CHALK;
        for (int row = 0; row < 3; row++)
        {
            double top = y - 4.5 + 3 * row;
            g.setFill(face);
            g.fillRect(x - 6, top, 12, 2.7);
            g.setFill(shine);
            g.fillRect(x - 6, top, 12, 1);
            if (load == 0)
            {
                g.setFill(INK);
                g.fillRect(x - 2 + 3 * (row % 2), top, 1, 3);
            }
        }
        if (load != 0)
        {
            g.setFill(INK);
            g.fillRect(x - 4, y - 5, 1.5, 10);
            g.fillRect(x + 2.5, y - 5, 1.5, 10);
        }
    }

    // Maglia aperta, leggermente allentata fra due paletti con fascia riflettente.
    static void fence(GraphicsContext g, double x, double y, Direction side)
    {
        g.save();
        g.translate(x, y);
        g.rotate(90 * (side.ordinal() + 1));
        g.translate(0, -14.5);
        g.setFill(NET);
        g.fillRect(-15.5, 0, 31, 3.8);
        g.setStroke(RED);
        g.setLineWidth(1.2);
        g.beginPath();
        g.moveTo(-15.5, 0);
        g.quadraticCurveTo(0, 1.25, 15.5, 0);
        g.moveTo(-15.5, 3.3);
        g.quadraticCurveTo(0, 4.55, 15.5, 3.3);
        g.stroke();
        g.setLineWidth(0.9);
        g.beginPath();
        for (int i = -14; i < 15; i += 4)
        {
            g.moveTo(i, 0.5);
            g.lineTo(i, 3.7);
        }
        g.stroke();
        g.setFill(INK);
        g.fillRoundRect(-15, -0.5, 3, 6, 1, 1);
        g.setFill(CHALK);
        g.fillRect(-14.5, 1, 2, 2);
        g.restore();
    }

    private static double ease(double t, double a, double b)
    {
        double u = Math.max(0, Math.min(1, (t - a) / (b - a)));
        return u * u * (3 - 2 * u);
    }

    static void idle(GraphicsContext g, double x, double y, double t, int side)
    {
        double phase = t * 1.9 + x + y;
        double trolley = x + 5 * Math.sin(phase);
        double hook = Math.max(15, y - 10 + 3.5 * Math.cos(phase));
        crane(g, x, y, trolley, hook, side);
        g.setFill(INK);
        g.fillRect(trolley - 4.5, hook, 9, 5);
        g.setFill(SAND);
        g.fillRect(trolley - 3.5, hook + 1, 7, 3);
        g.setFill(STEEL);
        g.fillRect(trolley - 1, hook, 2, 5);
    }

    // Il gancio prende l'icona reale, la solleva, poi la cala sulle fondamenta.
    static void place(GraphicsContext g, double x, double y, double t, CellState state, int side)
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
        crane(g, x, y, cx, hook, side);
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

    private static void crane(GraphicsContext g, double x, double y, double trolley, double hook, int side)
    {
        double mast = x + side * 11;
        double base = Math.min(y + 11, g.getCanvas().getHeight() - 8);
        double top = Math.max(11, base - 42);
        // Le estremità della freccia non attraversano la rete sul lato del mare.
        double arm = 20;
        hook = Math.max(top + 4, hook);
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
        g.moveTo(-6, -h);
        g.lineTo(0, -h - 4);
        g.lineTo(arm - 3, -h);
        g.stroke();
        g.setFill(INK);
        g.fillRect(-6, -h - 1.5, arm + 6, 5);
        g.fillRect(-6, -h + 3, 5, 4);
        g.setFill(GOLD);
        g.fillRect(-5, -h - 0.5, arm + 4, 3);
        g.setFill(LIGHT);
        g.fillRect(-5, -h - 0.5, arm + 4, 1);
        g.setFill(RED);
        g.fillRect(arm - 3, -h - 0.5, 2, 3);
        g.fillRect(-1.3, -h - 5, 2.6, 2.6);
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
