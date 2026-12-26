package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.Stadium;

// Un unico disegno 92 × 92. Ogni casella conserva la propria porzione anche durante una scossa.
final class StadiumArt
{
    private static final Color INK = Color.web("#112b45");
    private static final Color STEEL = Color.web("#527791");
    private static final Color WALL = Color.web("#d7eef0");
    private static final Color GOLD = Color.web("#ffb41d");
    private static final Color RED = Color.web("#f04d36");
    private static final Color DIRT = Color.web("#876e56");
    private static final Color GLASS = Color.web("#4cd2f1");
    private static final Color WHITE = Color.web("#fffdeb");

    static void tile(GraphicsContext g, Stadium.Section part)
    {
        g.beginPath();
        g.rect(0, 0, part.column() == 2 ? 30 : 31, part.row() == 2 ? 30 : 31);
        g.clip();
        g.translate(-31 * part.column(), -31 * part.row());
        draw(g, part.work());
    }

    static void icon(GraphicsContext g)
    {
        g.save();
        g.scale(30.0 / 92, 30.0 / 92);
        draw(g, Stadium.BUILD_TICKS);
        g.restore();
    }

    private static void box(GraphicsContext g, Color color, double x, double y, double w, double h)
    {
        g.setFill(color);
        g.fillRect(x, y, w, h);
    }

    private static void tier(GraphicsContext g, Color color, double inset, double dy)
    {
        g.setFill(color);
        g.fillRoundRect(3 + inset, 9 + inset + dy, 86 - inset * 2, 68 - inset * 2,
                58 - inset * 2, 58 - inset * 2);
    }

    private static void draw(GraphicsContext g, int stage)
    {
        boolean open = stage == Stadium.BUILD_TICKS;
        box(g, INK, 0, 0, 92, 92);
        box(g, open ? Color.web("#468779") : Color.web("#ad9071"), 1, 1, 90, 90);
        if (!open)
        {
            for (int i = 0; i < 44; i++)
                box(g, DIRT, 3 + i * 41 % 83, 4 + i * 23 % 81, 3, 1);
            for (int x = 0; x < 5; x++)
            {
                box(g, INK, 18 + 11 * x, 84, 11, 6);
                box(g, x < stage ? GLASS : STEEL, 19 + 11 * x, 85, 9, 4);
            }
            tier(g, Color.web("#735c50"), 5, 1);
            tier(g, Color.web("#957256"), 8, 3);
            if (stage == 0) return;
            tier(g, INK, 4, 3);
            tier(g, WALL, 5, 3);
            tier(g, STEEL, 9, 3);
            for (int i = 0; i < 20; i++)
            {
                double a = i * Math.PI / 10;
                double x = 44 + 35 * Math.cos(a), y = 44 + 26 * Math.sin(a);
                box(g, INK, x, y, 4, 5);
                box(g, WALL, x, y, 3, 2);
            }
            if (stage == 1) return;
        }
        // La facciata, i settori delle due tifoserie e la copertura sopra gli spalti.
        tier(g, INK, 0, 8);
        tier(g, STEEL, 2, 7);
        for (int i = 0; i < 9; i++)
        {
            double y = 75 - Math.pow(i - 4, 2) * 0.39;
            box(g, WALL, 20 + i * 6, y, 3, 6);
        }
        tier(g, INK, 0, 0);
        tier(g, stage >= 4 ? WHITE : STEEL, 2, 0);
        tier(g, stage >= 4 ? WALL : INK, 5, 0);
        tier(g, INK, 8, 0);
        if (stage < 3) return;
        for (int i = 0; i < 48; i++)
        {
            double a = i * Math.PI / 24;
            double x = 44 + 30 * Math.cos(a), y = 41 + 21 * Math.sin(a);
            box(g, i % 6 == 0 ? WALL : i < 24 ? RED : GLASS, x, y, 3.6, 4);
            box(g, i % 4 == 0 ? WHITE : GOLD, x + 1, y + 1, 1.4, 1.4);
        }
        if (stage >= 4) pitch(g);
        if (!open) return;
        box(g, INK, 35, 75, 22, 10);
        box(g, RED, 36, 76, 20, 3);
        for (int i = 0; i < 3; i++) box(g, GLASS, 38 + i * 6, 80, 4, 4);
        for (int x : new int[]{11, 81})
            for (int y : new int[]{8, 67})
            {
                box(g, INK, x - 1, y, 3, 13);
                box(g, INK, x - 7, y - 4, 14, 8);
                for (int i = 0; i < 3; i++) box(g, WHITE, x - 5 + i * 4, y - 2, 3, 4);
            }
    }

    private static void pitch(GraphicsContext g)
    {
        box(g, Color.web("#147643"), 21, 27, 50, 32);
        for (int i = 0; i < 8; i++)
            box(g, Color.web(i % 2 == 0 ? "#52c65a" : "#31ad51"), 22 + i * 6, 28, 6, 30);
        g.setStroke(WHITE);
        g.setLineWidth(1.2);
        g.strokeRect(23, 29, 46, 28);
        g.strokeLine(46, 29, 46, 57);
        g.strokeOval(41, 38, 10, 10);
        for (int x : new int[]{23, 61}) g.strokeRect(x, 35, 8, 16);
        for (int x : new int[]{20, 69}) box(g, WHITE, x, 39, 3, 8);
    }

    // I mezzi usano l'orologio della città, anche fra due pressioni di Next Tick.
    static void machinery(GraphicsContext g, double x, double y, int stage, double time)
    {
        g.save();
        g.translate(x, y);
        g.beginPath();
        g.rect(1, 1, 90, 82);
        g.clip();
        double t = time + x * 0.03 + y * 0.07;
        if (stage < 2)
        {
            excavator(g, t);
            if (stage == 1) RebuildArt.idle(g, 67, 45, t, 1);
        }
        else
        {
            crane(g, t, false);
            crane(g, t + 2.4, true);
            // Scintille di saldatura lungo la tribuna.
            double phase = t % 2.4;
            if (phase < 0.5)
            {
                double weld = 39 + 14 * Math.sin(Math.floor(t / 2.4));
                for (int i = -3; i <= 3; i++)
                    box(g, i % 2 == 0 ? WHITE : GOLD, weld + i * phase * 6,
                            65 - phase * (18 + 8 * Math.cos(i * 5)) + phase * phase * 40, 1.7, 1.7);
            }
        }
        double age = t % 5;
        g.translate(66 - 36 * Math.min(1, Math.min(age, (5 - age) / 2)), 76);
        g.scale(0.94, 0.94);
        double tip = Math.max(0, 1 - Math.abs(age - 1.55) * 2);
        RebuildArt.truck(g, tip, age);
        g.restore();
    }

    private static void crane(GraphicsContext g, double t, boolean right)
    {
        g.save();
        if (right)
        {
            g.translate(92, 11);
            g.scale(-1, 1);
        }
        double trolley = 29 + Math.sin(t * 1.5) * 10;
        double hook = 28 + Math.cos(t * 2.3) * 10;
        box(g, INK, 5, 49, 16, 5);
        box(g, INK, 9, 8, 8, 43);
        box(g, GOLD, 10, 9, 6, 41);
        g.setStroke(INK);
        g.setLineWidth(1.3);
        for (int i = 13; i < 47; i += 6)
            g.strokeLine(10, i, 16, i + 5);
        g.strokeLine(4, 10, 13, 3);
        g.strokeLine(13, 3, 42, 10);
        box(g, RED, 11, 2, 4, 3);
        box(g, INK, 2, 9, 43, 6);
        box(g, GOLD, 3, 10, 41, 3);
        box(g, INK, 14, 14, 9, 7);
        box(g, GLASS, 15, 15, 6, 4);
        g.strokeLine(trolley, 13, trolley, hook);
        g.strokeLine(trolley, hook, trolley - 5, hook + 4);
        g.strokeLine(trolley, hook, trolley + 5, hook + 4);
        box(g, INK, trolley - 2, 11, 4, 5);
        box(g, INK, trolley - 7, hook + 4, 14, 5);
        box(g, WALL, trolley - 6, hook + 5, 12, 2);
        g.restore();
    }

    // Braccio e avambraccio ruotano attorno a perni distinti.
    private static void excavator(GraphicsContext g, double t)
    {
        g.save();
        g.translate(25 + 6 * Math.sin(t), 48);
        g.setFill(INK);
        g.fillRoundRect(-13, 3, 29, 8, 8, 8);
        for (int i = -9; i <= 12; i += 5) box(g, STEEL, i, 5, 3, 4);
        box(g, INK, -12, -6, 25, 10);
        box(g, GOLD, -11, -5, 23, 7);
        box(g, INK, -4, -15, 12, 13);
        box(g, GLASS, -2, -13, 8, 8);
        g.rotate(-48 + Math.sin(t * 2) * 19);
        for (int i = 0; i < 2; i++)
        {
            double length = i == 0 ? 24 : 18;
            box(g, INK, 0, -3, length + 2, 6);
            box(g, GOLD, 1, -1.6, length, 3.2);
            g.setFill(INK);
            g.fillOval(-3, -3, 6, 6);
            g.translate(length, 0);
            g.rotate(107 + 19 * Math.cos(t * 2));
        }
        g.setFill(INK);
        g.fillRoundRect(-5, -4, 11, 9, 4, 4);
        box(g, GOLD, -4, -3, 8, 6);
        g.restore();
    }
}
