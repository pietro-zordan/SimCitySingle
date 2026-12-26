package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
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

    // Un solo disegno per fase, anche sui display Retina. Le nove celle leggono ritagli contigui.
    private static final int SCALE = 2;
    private static final Image[] STAGES = new Image[Stadium.BUILD_TICKS + 1];

    private static Image image(int work)
    {
        if (STAGES[work] == null)
        {
            Canvas canvas = new Canvas(92 * SCALE, 92 * SCALE);
            GraphicsContext g = canvas.getGraphicsContext2D();
            g.scale(SCALE, SCALE);
            draw(g, work);
            STAGES[work] = canvas.snapshot(null, null);
        }
        return STAGES[work];
    }

    static void tile(GraphicsContext g, Stadium.Section part)
    {
        int width = part.column() == 2 ? 30 : 31;
        int height = part.row() == 2 ? 30 : 31;
        g.drawImage(image(part.work()), part.column() * 31 * SCALE, part.row() * 31 * SCALE,
                width * SCALE, height * SCALE, 0, 0, width, height);
    }

    static void icon(GraphicsContext g)
    {
        g.save();
        g.scale(30.0 / 92, 30.0 / 92);
        tier(g, INK, 0, 6);
        tier(g, WHITE, 2, 0);
        tier(g, INK, 7, 0);
        box(g, GLASS, 21, 18, 50, 6);
        box(g, RED, 21, 62, 50, 6);
        pitch(g);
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
                36 - inset * 2, 36 - inset * 2);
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
                double x = 44 + 34 * Math.copySign(Math.sqrt(Math.abs(Math.cos(a))), Math.cos(a)),
                        y = 44 + 25 * Math.copySign(Math.sqrt(Math.abs(Math.sin(a))), Math.sin(a));
                box(g, INK, x, y, 4, 5);
                box(g, WALL, x, y, 3, 2);
            }
            if (stage == 1) return;
        }
        // Struttura a gradoni, con facciata vetrata sul lato dell'ingresso.
        tier(g, INK, 0, 7);
        tier(g, STEEL, 2, 7);
        box(g, INK, 18, 74, 56, 8);
        for (int x = 20; x < 74; x += 6)
        {
            box(g, GLASS, x, 76, 4, 5);
            box(g, WALL, x, 76, 4, 2);
        }
        tier(g, INK, 0, 0);
        tier(g, stage >= 4 ? WALL : STEEL, 2, 0);
        if (stage >= 4) roof(g);
        tier(g, INK, 7, 0);
        if (stage < 3) return;
        stands(g);
        if (stage >= 4) pitch(g);
        if (open) entrance(g);
    }

    private static void roof(GraphicsContext g)
    {
        tier(g, WHITE, 3, -1);
        for (int x = 28; x <= 64; x += 9)
        {
            box(g, WALL, x - 1, 11, 2, 5);
            box(g, STEEL, x, 70, 1, 5);
        }
        g.setStroke(WALL);
        g.setLineWidth(1.6);
        for (int i = 0; i < 2; i++)
        {
            g.save();
            if (i == 1)
            {
                g.translate(92, 0);
                g.scale(-1, 1);
            }
            g.strokeLine(11, 16, 16, 21);
            g.strokeLine(11, 70, 16, 65);
            for (int y = 31; y <= 55; y += 8) g.strokeLine(5, y, 10, y);
            g.restore();
        }
    }

    // Le due curve e le tribune lasciano libero il rettangolo interno, porte incluse.
    private static void stands(GraphicsContext g)
    {
        for (int side = 0; side < 2; side++)
        {
            g.save();
            if (side == 1)
            {
                g.translate(92, 86);
                g.scale(-1, -1);
            }
            Color seats = side == 0 ? Color.web("#1486db") : Color.web("#e53b41");
            Color highlight = side == 0 ? GLASS : Color.web("#ff8961");
            for (int block = 0; block < 6; block++)
            {
                int x = 20 + 9 * block;
                for (int row = 0; row < 3; row++)
                {
                    int y = 17 + 3 * row;
                    box(g, seats, x, y, 7, 2.5);
                    for (int j = 0; j < 3; j++)
                        box(g, (block + row + j) % 5 == 0 ? WHITE : highlight, x + 2.5 * j, y, 2, 1.2);
                }
            }
            for (int y = 26; y < 59; y += 3)
            {
                if (y == 41 || y == 44) continue;
                box(g, seats, 11, y, 6, 2.5);
                box(g, highlight, 11, y, 2, 1.5);
                box(g, y % 4 == 0 ? WHITE : highlight, 14, y, 2, 1.5);
            }
            box(g, seats, 14, 21, 4, 4);
            box(g, seats, 14, 61, 4, 4);
            g.restore();
        }
    }

    private static void pitch(GraphicsContext g)
    {
        // La fascia scura separa il manto erboso dalle prime file.
        box(g, Color.web("#126448"), 19, 27, 54, 32);
        Color light = Color.web("#61cf54");
        Color dark = Color.web("#40b950");
        for (int i = 0; i < 10; i++)
            box(g, i % 2 == 0 ? light : dark, 21 + i * 5, 28, 5, 30);
        g.setStroke(WHITE);
        g.setLineWidth(1);
        g.strokeRect(23.5, 29.5, 45, 27);
        g.strokeLine(46, 30, 46, 56);
        g.strokeOval(41.5, 38.5, 9, 9);
        box(g, WHITE, 45, 42, 2, 2);
        for (int x : new int[]{23, 61}) g.strokeRect(x + 0.5, 35.5, 7, 15);
        for (int x : new int[]{20, 69})
        {
            box(g, WHITE, x, 39, 3, 8);
            box(g, WALL, x + 1, 40, 1, 6);
        }
    }

    private static void entrance(GraphicsContext g)
    {
        box(g, WALL, 30, 85, 32, 6);
        box(g, STEEL, 32, 87, 28, 1);
        box(g, STEEL, 30, 89, 32, 1);
        box(g, INK, 34, 74, 24, 12);
        box(g, RED, 35, 75, 22, 3);
        for (int x = 38; x <= 50; x += 6) box(g, GLASS, x, 80, 4, 5);
        for (int x : new int[]{9, 83})
        {
            for (int y : new int[]{7, 73})
            {
                box(g, INK, x - 1, y, 3, 10);
                box(g, INK, x - 6, y - 4, 12, 8);
                box(g, STEEL, x - 5, y - 3, 10, 6);
                for (int i = -4; i <= 2; i += 3)
                {
                    box(g, WHITE, x + i, y - 2, 2, 2);
                    box(g, WHITE, x + i, y + 1, 2, 2);
                }
            }
        }
        for (int x : new int[]{16, 24, 68, 76})
        {
            g.setFill(INK);
            g.fillOval(x - 3, 83, 7, 7);
            g.setFill(Color.web("#5bce72"));
            g.fillOval(x - 3, 82, 6, 6);
        }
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
