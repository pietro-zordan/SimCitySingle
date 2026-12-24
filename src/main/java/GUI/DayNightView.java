package GUI;

import audio.SoundManager;
import util.DayCycle;
import controller.Controller;
import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;

import java.util.Locale;
import java.util.Random;

// Un solo orologio per paesaggio, interfaccia, città e mare. I tick non lo modificano.
final class DayNightView
{
    static final double CYCLE_SECONDS = DayCycle.SECONDS;
    private static final long FRAME_INTERVAL = 80_000_000L;

    record Lighting(Color top, Color sky, Color horizon, Color tint, Color accent, Color panel,
                    double lights, double sun, double moon)
    {
        Lighting mix(Lighting other, double p)
        {
            return new Lighting(top.interpolate(other.top, p), sky.interpolate(other.sky, p),
                    horizon.interpolate(other.horizon, p), tint.interpolate(other.tint, p),
                    accent.interpolate(other.accent, p), panel.interpolate(other.panel, p),
                    lights + (other.lights - lights) * p, sun + (other.sun - sun) * p,
                    moon + (other.moon - moon) * p);
        }
    }

    private static final Lighting NIGHT = new Lighting(Color.web("#071331"), Color.web("#253e79"),
            Color.web("#966da0"), Color.web("#051234", 0.48), Color.web("#9de4fc"),
            Color.web("#101f3c"), 1, 0, 1);
    private static final Lighting DAWN = new Lighting(Color.web("#647ac0"), Color.web("#eea6ae"),
            Color.web("#ffe7a7"), Color.web("#f69085", 0.15), Color.web("#ffdda1"),
            Color.web("#3f3552"), 0.35, 0.55, 0);
    private static final Lighting DAY = new Lighting(Color.web("#3488cc"), Color.web("#8edaf4"),
            Color.web("#ffedc4"), Color.web("#fff7d4", 0), Color.web("#7af4d1"),
            Color.web("#103953"), 0, 1, 0);
    private static final Lighting SUNSET = new Lighting(Color.web("#564081"), Color.web("#fa7568"),
            Color.web("#ffcb68"), Color.web("#e05225", 0.22), Color.web("#ffc273"),
            Color.web("#432f49"), 0.48, 0.63, 0);

    // Frazioni del ciclo, indipendenti dalla durata della prova.
    private static final double[] TIMES = {0, DayCycle.DAWN, DayCycle.DAY, DayCycle.LATE_DAY,
            DayCycle.SUNSET, DayCycle.NIGHT, 1};
    private static final Lighting[] FRAMES = {NIGHT, DAWN, DAY, DAY, SUNSET, NIGHT, NIGHT};
    private final Rectangle shade = new Rectangle();
    private final Canvas lights = new Canvas();
    private final SkylineView skyline = new SkylineView();
    private final SnowWeather weather = new SnowWeather(new Random());
    private final SnowCover snowCover = new SnowCover();
    private final Snowflakes skyFlakes = new Snowflakes(false);
    private final Snowflakes mapFlakes = new Snowflakes(true);
    private SnowWeather.Frame snow = SnowWeather.CLEAR;
    private Pane blackout;
    private Lighting lighting;
    private Pane controls;
    private long startedAt;
    private long lastFrame;
    private long lastFlakeFrame;
    private double seconds;
    private SoundManager soundManager;

    private final AnimationTimer timer = new AnimationTimer()
    {
        @Override
        public void handle(long now)
        {
            if (startedAt == 0)
            {
                startedAt = now;
            }
            seconds = (now - startedAt) / 1_000_000_000.0;
            if (lastFrame == 0 || now - lastFrame >= FRAME_INTERVAL)
            {
                lastFrame = now;
                update(seconds);
            }
            if (snow.flakes() > 0 && now - lastFlakeFrame >= 30_000_000L)
            {
                lastFlakeFrame = now;
                skyFlakes.draw(seconds, snow.flakes());
                mapFlakes.draw(seconds, snow.flakes());
            }
        }
    };

    DayNightView()
    {
        shade.setMouseTransparent(true);
        lights.setMouseTransparent(true);
        apply(NIGHT);
    }

    // Il panorama sta dietro ai comandi e non intercetta mouse o tastiera.
    SkylineView attach(Pane gameRoot, Pane blackout)
    {
        this.blackout = blackout;
        skyFlakes.widthProperty().bind(gameRoot.widthProperty());
        skyFlakes.heightProperty().bind(gameRoot.heightProperty());
        controls = gameRoot;
        skyline.widthProperty().bind(gameRoot.widthProperty());
        skyline.heightProperty().bind(gameRoot.heightProperty());
        skyline.widthProperty().addListener(observable -> redrawSky());
        skyline.heightProperty().addListener(observable -> redrawSky());
        controls.visibleProperty().addListener(observable -> redrawSky());
        updatePalette();
        return skyline;
    }

    SnowCover getSnowCover() { return snowCover; }
    Snowflakes getSkyFlakes() { return skyFlakes; }
    Snowflakes getMapFlakes() { return mapFlakes; }

    private boolean weatherAllowed()
    {
        return soundManager != null && controls.isVisible() && !blackout.isVisible();
    }

    void previewSnow()
    {
        if (weatherAllowed())
        {
            weather.preview(seconds);
        }
    }

    private void update(double time)
    {
        if (weatherAllowed())
        {
            snow = weather.update(time);
        }
        else
        {
            weather.suspend();
            snow = SnowWeather.CLEAR;
        }
        snowCover.setOpacity(snow.cover());
        if (snow.flakes() == 0)
        {
            skyFlakes.setVisible(false);
            mapFlakes.setVisible(false);
        }
        apply(winterLight(lightingAt(time), snow.clouds()));
        if (soundManager != null)
        {
            soundManager.setSnowIntensity(snow.flakes());
            soundManager.updateAmbience(time, CYCLE_SECONDS);
        }
    }

    // Mantiene il ciclo giorno-notte anche sotto le nuvole, con luci più calde sulla neve.
    static Lighting winterLight(Lighting base, double amount)
    {
        if (amount == 0)
        {
            return base;
        }
        double night = base.lights();
        Lighting winter = new Lighting(
                Color.web("#7da7c3").interpolate(Color.web("#182e51"), night),
                Color.web("#b8d7e8").interpolate(Color.web("#536e97"), night),
                Color.web("#f5fbff").interpolate(Color.web("#a2bfdc"), night),
                Color.web("#ceeaff", 0.12).interpolate(Color.web("#163660", 0.25), night),
                Color.web("#c8efff"), Color.web("#24405c"), 0.30 + 0.70 * night,
                base.sun() * 0.55, base.moon() * 0.66);
        return base.mix(winter, amount);
    }

    static Lighting lightingAt(double seconds)
    {
        double time = seconds / CYCLE_SECONDS;
        time -= Math.floor(time);
        for (int i = 1; i < TIMES.length; i++)
        {
            if (time <= TIMES[i])
            {
                if (FRAMES[i] == FRAMES[i - 1])
                {
                    return FRAMES[i];
                }
                double p = (time - TIMES[i - 1]) / (TIMES[i] - TIMES[i - 1]);
                return FRAMES[i - 1].mix(FRAMES[i], p * p * (3 - 2 * p));
            }
        }
        return NIGHT;
    }

    private void apply(Lighting frame)
    {
        if (!frame.equals(lighting))
        {
            lighting = frame;
            Color tint = frame.tint();
            shade.setFill(new LinearGradient(0, 0, 0.85, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, tint.deriveColor(0, 1, 1, 0.64)), new Stop(1, tint)));
            lights.setOpacity(frame.lights());
            updatePalette();
        }
        redrawSky();
    }

    private void redrawSky()
    {
        if (controls != null && controls.isVisible())
        {
            skyline.draw(lighting, seconds, snow.cover());
        }
    }

    // Colori di sfondo e accenti cambiano insieme. Il testo resta ad alto contrasto.
    private void updatePalette()
    {
        if (controls != null)
        {
            Color button = Color.web("#f5fbff").interpolate(lighting.accent(), 0.12 + lighting.lights() * 0.22);
            String style = "-city-panel: " + rgb(lighting.panel()) + "; -city-accent: " + rgb(lighting.accent())
                    + "; -city-button: " + rgb(button) + ";";
            if (!style.equals(controls.getStyle()))
            {
                controls.setStyle(style);
            }
        }
    }

    private static String rgb(Color color)
    {
        return String.format(Locale.ROOT, "#%02x%02x%02x", Math.round(color.getRed() * 255),
                Math.round(color.getGreen() * 255), Math.round(color.getBlue() * 255));
    }

    Lighting getLighting() { return lighting; }
    Rectangle getShade() { return shade; }
    Canvas getLights() { return lights; }

    void start(SoundManager soundManager)
    {
        this.soundManager = soundManager;
        startedAt = 0;
        lastFrame = 0;
        timer.start();
    }

    void stop()
    {
        timer.stop();
        stopAmbience();
    }

    // Alla sconfitta il panorama rimane animato, ma lascia spazio al suono finale.
    void stopAmbience()
    {
        if (soundManager != null)
        {
            soundManager.stopAmbience();
            soundManager = null;
        }
    }

    void resize(double width, double height)
    {
        snowCover.setWidth(width);
        snowCover.setHeight(height);
        mapFlakes.setWidth(width);
        mapFlakes.setHeight(height);
        shade.setWidth(width);
        shade.setHeight(height);
        lights.setWidth(width);
        lights.setHeight(height);
        lights.getGraphicsContext2D().clearRect(0, 0, width, height);
    }

    // Le finestre si ridisegnano solo quando cambia l'edificio, poi varia l'intensità comune.
    void renderCell(double x, double y, int row, int column, int size, Controller.CellState state)
    {
        GraphicsContext g = lights.getGraphicsContext2D();
        g.clearRect(x, y, size, size);
        if (state == null || state.empty() || !state.powered() || state.onFire())
        {
            return;
        }
        g.save();
        g.translate(x, y);
        CityTiles.lights(g, state.displayType(), row, column);
        g.restore();
    }
}
