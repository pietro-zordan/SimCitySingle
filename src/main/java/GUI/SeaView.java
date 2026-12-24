package GUI;

import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ScrollPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

import java.util.Random;

// Cornice temporanea della mappa. Il tempo dei salti è indipendente dai tick della città.
final class SeaView extends Canvas
{
    private static final int FIRST_TICK = 20;
    private static final int TICKS = 10;
    private static final double SHORE = 80;
    private static final Color INK = Color.web("#083453");
    private static final Color FOAM = Color.web("#e1ffff");
    private static final Color[] WATER = {
            Color.web("#1166ae"), Color.web("#1388c7"), Color.web("#19aedd"),
            Color.web("#26d0e2"), Color.web("#8ef4ec"), FOAM
    };
    private final ScrollPane map;
    private final SeaJump jump = new SeaJump(getGraphicsContext2D());
    private final AnimationTimer timer = new AnimationTimer()
    {
        private long startTime;
        private long lastFrame;

        @Override
        public void start()
        {
            startTime = 0;
            lastFrame = 0;
            super.start();
        }

        @Override
        public void handle(long now)
        {
            if (startTime == 0)
            {
                startTime = now;
            }
            if (now - lastFrame >= 30_000_000)
            {
                lastFrame = now;
                draw((now - startTime) / 1_000_000_000.0);
            }
        }
    };

    SeaView(ScrollPane map)
    {
        this.map = map;
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        layoutXProperty().bind(map.layoutXProperty());
        layoutYProperty().bind(map.layoutYProperty());
        widthProperty().bind(map.widthProperty());
        heightProperty().bind(map.heightProperty());
    }

    static boolean isVisibleAt(int tick)
    {
        return tick >= FIRST_TICK && tick < FIRST_TICK + TICKS;
    }

    // I refresh intermedi e i clic ripetuti non riavviano il salto.
    void setActive(boolean active)
    {
        if (active == isVisible())
        {
            return;
        }
        setVisible(active);
        if (active)
        {
            timer.start();
        }
        else
        {
            timer.stop();
            map.setScaleX(1);
            map.setScaleY(1);
        }
    }

    // Riduce la sola rappresentazione della città e lascia intatte le coordinate delle celle.
    void draw(double seconds)
    {
        double w = getWidth();
        double h = getHeight();
        if (w < 2 * SHORE || h < 2 * SHORE)
        {
            return;
        }
        double t = Math.min(1, seconds / 0.65);
        double margin = SHORE * t * t * (3 - 2 * t);
        map.setScaleX(1 - 2 * margin / w);
        map.setScaleY(1 - 2 * margin / h);
        GraphicsContext g = getGraphicsContext2D();
        g.setLineCap(StrokeLineCap.ROUND);
        g.setFill(WATER[0]);
        g.fillRoundRect(0, 0, w, h, 22, 22);
        drawCoast(g, w, h, seconds);
        drawWaves(g, w, h, seconds);
        if (seconds >= 0.65)
        {
            jump.draw(seconds - 0.65, w, h, SHORE);
        }

        g.setStroke(INK);
        g.setLineWidth(4);
        g.strokeRoundRect(2, 2, w - 4, h - 4, 20, 20);
        g.setLineWidth(6);
        g.strokeRect(SHORE, SHORE, w - 2 * SHORE, h - 2 * SHORE);
    }

    // Fasce irregolari sempre più chiare fino alla schiuma sulla riva.
    private void drawCoast(GraphicsContext g, double w, double h, double time)
    {
        for (int band = 1; band < WATER.length; band++)
        {
            double inset = 14 * band;
            g.setFill(WATER[band]);
            g.save();
            g.beginPath();
            g.moveTo(inset, inset);
            for (int side = 0; side < 4; side++)
            {
                double length = side % 2 == 0 ? w : h;
                for (double x = inset; x < length - inset; x += 24)
                {
                    double next = Math.min(length - inset, x + 24);
                    double swell = 6 * Math.sin(time * 1.7 + x * 0.038 + side + band);
                    g.quadraticCurveTo((x + next) / 2, inset - 7 + swell, next, inset);
                }
                g.translate(length, 0);
                g.rotate(90);
            }
            g.closePath();
            g.fill();
            g.restore();
        }
    }

    // Il seme fisso mantiene le singole creste nella stessa zona tra un fotogramma e l'altro.
    private void drawWaves(GraphicsContext g, double w, double h, double time)
    {
        Random texture = new Random(317);
        for (int i = 0; i < 520; i++)
        {
            double x = 14 + (w - 28) * texture.nextDouble();
            double y = 10 + (h - 20) * texture.nextDouble();
            double edge = Math.min(Math.min(x, w - x), Math.min(y, h - y));
            if (edge > SHORE - 5)
            {
                continue;
            }
            double phase = time * 2 + i;
            x += 3 * Math.sin(phase);
            y += 1.6 * Math.cos(phase);
            double size = 1 + Math.sin(phase) * 0.3;
            if (i % 5 == 0)
            {
                g.setStroke(i % 10 == 0 ? FOAM : WATER[4]);
                g.setLineWidth(2);
                g.beginPath();
                g.moveTo(x - 9 * size, y);
                g.quadraticCurveTo(x - 5 * size, y + 4, x, y - 1);
                g.quadraticCurveTo(x + 5 * size, y + 4, x + 9 * size, y);
                g.stroke();
            }
            else if (i % 7 == 0)
            {
                g.setFill(FOAM);
                g.fillOval(x, y, 3 * size, 3 * size);
                g.fillOval(x + 5, y - 2, 1.7, 1.7);
            }
            else
            {
                g.setStroke(i % 2 == 0 ? WATER[4] : WATER[0]);
                g.setLineWidth(1.6);
                g.strokeLine(x - 4 * size, y, x + 4 * size, y);
            }
        }
    }
}
