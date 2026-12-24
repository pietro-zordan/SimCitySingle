package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.Random;

// Un salto comprende l'avviso sotto la superficie, il volo e le onde del tuffo.
final class SeaJump
{
    private static final double INTERVAL = 3.1;
    private static final Color FOAM = Color.web("#f5ffff");
    private static final Color SPRAY = Color.web("#6af2fc");
    private static final Color BLUE = Color.web("#095388");
    private static final Color SHADOW = Color.rgb(3, 43, 82, 0.46);
    private final Random random = new Random();
    private final GraphicsContext g;
    private final SeaMonster monster;
    private int cycle = -1;
    private int side = -1;
    private double position;
    private int direction;

    SeaJump(GraphicsContext graphics)
    {
        g = graphics;
        monster = new SeaMonster(graphics);
    }

    // Sceglie un nuovo tratto di mare solo tra due salti, mai durante il volo.
    void draw(double seconds, double width, double height, double shore)
    {
        int current = (int) (seconds / INTERVAL);
        if (cycle != current)
        {
            cycle = current;
            int previous = side;
            do
            {
                side = random.nextInt(4);
            }
            while (side == previous);
            position = random.nextDouble();
            direction = random.nextBoolean() ? 1 : -1;
        }

        boolean horizontal = side < 2;
        double x = 132 + position * (width - 264);
        double y = 172 + position * (height - 216);
        double travel = 3;
        double rise = 136;
        double scale = 0.275;
        if (horizontal)
        {
            y = shore - 8;
            if (side == 1)
            {
                y += height - shore;
            }
            travel = 148;
            rise = 81;
            scale = 0.435;
        }
        else
        {
            x = shore / 2;
            if (side == 3)
            {
                x = width - x;
            }
        }

        g.save();
        g.translate(x, y);
        g.scale(direction, 1);
        animate(seconds - cycle * INTERVAL, travel, rise, scale, horizontal);
        g.restore();
    }

    // La parabola prosegue sotto il pelo dell'acqua. Il ritaglio fa emergere prima la testa.
    private void animate(double time, double travel, double rise, double scale, boolean horizontal)
    {
        double phase = (time - 0.38) / 1.8;
        double x = (phase - 0.5) * travel;
        double depth = 112 * scale;
        double y = depth - 4 * rise * phase * (1 - phase);
        double entry = -0.36 * travel;
        double landing = 0.32 * travel;
        // Nei salti più alti lungo i lati verticali il mostro tocca l'acqua più tardi.
        double impactTime = horizontal ? 1.60 : 1.99;

        if (time < 0.76)
        {
            bubbles(entry, time);
        }
        if (phase >= 0 && phase <= 1)
        {
            g.save();
            g.setGlobalAlpha(Math.min(1, Math.min(phase, 1 - phase) * 9));
            g.setFill(SHADOW);
            g.fillOval(x - 80 * scale, -4, 160 * scale, 8);
            g.setGlobalAlpha(1);
            g.beginPath();
            g.rect(-160, -200, 320, 200);
            g.clip();
            g.translate(x, y);
            g.rotate(76 * (phase - 0.5));
            g.scale(scale, scale);
            monster.draw(phase);
            g.restore();
        }
        splash(entry, time - 0.42, 0.78);
        splash(landing, time - impactTime, 1);
    }

    private void bubbles(double x, double time)
    {
        g.setStroke(FOAM);
        g.setLineWidth(1.6);
        for (int i = 0; i < 7; i++)
        {
            double t = (time - i * 0.055) / 0.43;
            if (t >= 0 && t <= 1)
            {
                double size = 2 + 5 * t;
                g.strokeOval(x + 13 * Math.sin(i * 4 + t), 2 - t * (8 + i * 2), size, size);
            }
        }
    }

    // Le gocce ricadono mentre i due anelli si allargano e si dissolvono.
    private void splash(double x, double elapsed, double size)
    {
        if (elapsed < 0 || elapsed > 1.15)
        {
            return;
        }
        g.save();
        g.translate(x, 0);
        g.scale(size, size);
        g.setGlobalAlpha(1 - elapsed / 1.15);
        for (int i = 0; i < 2; i++)
        {
            double radius = 8 + 22 * elapsed + i * 6;
            g.setLineWidth(2);
            g.setStroke(BLUE);
            g.strokeOval(-radius, -radius * 0.14 + 1, 2 * radius, radius * 0.28);
            g.setStroke(FOAM);
            g.strokeOval(-radius, -radius * 0.14, 2 * radius, radius * 0.28);
        }

        double t = elapsed / 0.68;
        if (t <= 1)
        {
            double arc = 4 * t * (1 - t);
            for (int i = -5; i <= 5; i++)
            {
                double dx = i * (2 + 5 * t);
                double dy = -(18 + 13 * Math.cos(8 * i)) * arc;
                g.setFill(FOAM);
                g.fillOval(dx - 1.7, dy - 4, 3.4, 5);
            }
            g.scale(0.52 + t * 0.54, arc);
            g.beginPath();
            g.appendSVGPath("M-28 0 Q-21 -2 -32 -16 Q-26 -18 -16 -9 Q-25 -37 -15 -25 Q-6 -4 0 -12 Q9 -4 15 -23 Q24 -33 17 -8 Q28 -19 32 -14 Q24 -10 28 0 Q0 8 -28 0 Z");
            g.setFill(SPRAY);
            g.fill();
            g.setStroke(FOAM);
            g.setLineWidth(3);
            g.stroke();
        }
        g.restore();
    }
}
