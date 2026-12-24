package GUI;

import controller.Controller;
import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import model.ConstructionType;

// Illumina la mappa senza modificare il modello o far avanzare i tick.
final class DayNightView
{
    static final double CYCLE_SECONDS = 300.0;
    private static final long FRAME_INTERVAL = 33_000_000L;
    private static final Color NIGHT = Color.rgb(10, 23, 65, 0.56);
    private static final Color DAY = Color.rgb(255, 255, 255, 0);
    private static final Color DAWN = Color.rgb(245, 139, 103, 0.27);
    private static final Color SUNSET = Color.rgb(255, 133, 59, 0.32);

    record Lighting(Color tint, double lights) { }

    private static final double[] TIMES = {0, 15.6, 36, 180, 204, 228, CYCLE_SECONDS};
    private static final Lighting[] FRAMES = {
            new Lighting(NIGHT, 1), new Lighting(DAWN, 0.35),
            new Lighting(DAY, 0), new Lighting(DAY, 0),
            new Lighting(SUNSET, 0.25), new Lighting(NIGHT, 1),
            new Lighting(NIGHT, 1)
    };

    private final Rectangle shade = new Rectangle();
    private final Canvas lights = new Canvas();
    private Lighting lighting = FRAMES[0];
    private long startedAt;
    private long lastFrame;

    private final AnimationTimer timer = new AnimationTimer()
    {
        @Override
        public void handle(long now)
        {
            if (startedAt == 0)
            {
                startedAt = now;
            }
            if (now - lastFrame < FRAME_INTERVAL)
            {
                return;
            }
            lastFrame = now;
            apply(lightingAt((now - startedAt) / 1_000_000_000.0));
        }
    };

    DayNightView()
    {
        shade.setMouseTransparent(true);
        lights.setMouseTransparent(true);
        apply(lighting);
    }

    // Interpola le fasi con una curva morbida e senza salti fra due giornate.
    static Lighting lightingAt(double seconds)
    {
        double time = seconds % CYCLE_SECONDS;
        if (time < 0)
        {
            time += CYCLE_SECONDS;
        }
        for (int i = 1; i < TIMES.length; i++)
        {
            if (time <= TIMES[i])
            {
                double p = (time - TIMES[i - 1]) / (TIMES[i] - TIMES[i - 1]);
                p = p * p * (3 - 2 * p);
                Lighting from = FRAMES[i - 1];
                Lighting to = FRAMES[i];
                return new Lighting(from.tint().interpolate(to.tint(), p),
                        from.lights() + (to.lights() - from.lights()) * p);
            }
        }
        return FRAMES[0];
    }

    private void apply(Lighting frame)
    {
        if (frame.equals(lighting) && frame.tint().equals(shade.getFill()))
        {
            return;
        }
        lighting = frame;
        shade.setFill(frame.tint());
        lights.setOpacity(frame.lights());
    }

    Lighting getLighting()
    {
        return lighting;
    }

    Rectangle getShade()
    {
        return shade;
    }

    Canvas getLights()
    {
        return lights;
    }

    // Il mare usa lo stesso colore della griglia, anche durante il cambio di scena.
    Rectangle createMatchingShade()
    {
        Rectangle copy = new Rectangle();
        copy.setMouseTransparent(true);
        copy.fillProperty().bind(shade.fillProperty());
        return copy;
    }

    void start()
    {
        startedAt = 0;
        lastFrame = 0;
        timer.start();
    }

    void stop()
    {
        timer.stop();
    }

    // Le dimensioni seguono esattamente il Canvas degli edifici.
    void resize(double width, double height)
    {
        shade.setWidth(width);
        shade.setHeight(height);
        lights.setWidth(width);
        lights.setHeight(height);
        lights.getGraphicsContext2D().clearRect(0, 0, width, height);
    }

    // Ridisegna le luci soltanto quando cambia la cella, non a ogni fotogramma.
    void renderCell(double x, double y, int row, int column, int size, Controller.CellState state)
    {
        GraphicsContext g = lights.getGraphicsContext2D();
        g.clearRect(x, y, size, size);
        if (state == null || state.empty() || !state.powered() || state.onFire())
        {
            return;
        }
        ConstructionType type = state.displayType();
        if (type == null)
        {
            return;
        }

        g.save();
        switch (type)
        {
            case RESIDENTIAL:
            case COMMERCIAL:
            case INDUSTRIAL:
            case BANK:
            case CONSTRUCTION_COMPANY:
            case POLICE_STATION:
            case MILITARY_BASE:
            case WASTE_TREATMENT_PLANT:
            case POWER_PLANT:
            case NUCLEAR_PLANT:
                // Alcune finestre restano spente; la disposizione è stabile fra i tick.
                for (int i = 0; i < 3; i++)
                {
                    if (Math.floorMod(row * 13 + column * 7 + i, 5) != 0)
                    {
                        lamp(g, x + 7 + i * 8, y + size - 7, 3.2, Color.web("#ffe1a0"));
                    }
                }
                break;
            case ROAD:
                if ((row + column) % 2 == 0)
                {
                    lamp(g, x + 6, y + 6, 2.6, Color.web("#fff0bb"));
                }
                break;
            case MASONIC_LODGE:
                lamp(g, x + size / 2.0, y + 7, 3.0, Color.web("#ffd16b"));
                break;
            default:
                break;
        }
        g.restore();
    }

    // Un alone delicato e un punto caldo: il simbolo centrale della cella resta leggibile.
    private void lamp(GraphicsContext g, double x, double y, double radius, Color color)
    {
        g.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), 0.13));
        g.fillOval(x - radius * 2, y - radius * 2, radius * 4, radius * 4);
        g.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), 0.38));
        g.fillOval(x - radius, y - radius, radius * 2, radius * 2);
        g.setFill(color);
        g.fillRect(x - radius * 0.55, y - radius * 0.45, radius * 1.1, radius * 0.9);
    }
}
