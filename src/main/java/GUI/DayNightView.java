package GUI;

import audio.SoundManager;
import util.DayCycle;
import model.MatchCalendar;
import controller.Controller;
import javafx.animation.AnimationTimer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;

import java.util.Locale;

// Un solo orologio per paesaggio, interfaccia, città e mare. I tick non lo modificano.
final class DayNightView
{
    static final double CYCLE_SECONDS = DayCycle.SECONDS;
    private static final long FRAME_INTERVAL = 80_000_000L;
    private static final long PALETTE_INTERVAL = 400_000_000L;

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

    private static final Lighting NIGHT = new Lighting(Color.web("#100e36"), Color.web("#274887"),
            Color.web("#605da9"), Color.web("#10143f", 0.44), Color.web("#86eeff"),
            Color.web("#121938"), 1, 0, 1);
    private static final Lighting DAWN = new Lighting(Color.web("#6446a0"), Color.web("#ff95bb"),
            Color.web("#ffd181"), Color.web("#726bb2", 0.13), Color.web("#ffe09a"),
            Color.web("#372653"), 0.52, 0.91, 0);
    private static final Lighting DAY = new Lighting(Color.web("#3586c9"), Color.web("#8bcdf0"),
            Color.web("#d9edf5"), Color.web("#ffffff", 0), Color.web("#7af4d1"),
            Color.web("#103953"), 0, 1, 0);
    private static final Lighting SUNSET = new Lighting(Color.web("#52286f"), Color.web("#fc6386"),
            Color.web("#ffbe58"), Color.web("#91698d", 0.09), Color.web("#ffcb77"),
            Color.web("#392044"), 0.52, 0.82, 0);

    private final Rectangle shade = new Rectangle();
    private final Canvas lights = new Canvas();
    private final ParkWeather parks = new ParkWeather();
    final DoubleProperty parkDryness = new SimpleDoubleProperty();
    final BooleanProperty raining = new SimpleBooleanProperty();
    private final CityLife cityLife = new CityLife();
    private final FireBrigadeView brigade = new FireBrigadeView();
    private final SkylineView skyline = new SkylineView();
    private final WeatherCycle weather = new WeatherCycle(new java.util.Random());
    private final WeatherEffects effects = new WeatherEffects();
    private RainWeather.Frame rain = RainWeather.CLEAR;
    private final RainLayer skyRain = new RainLayer(false);
    private final RainLayer mapRain = new RainLayer(true);
    private final SnowCover snowCover = new SnowCover();
    private final Snowflakes skyFlakes = new Snowflakes(false);
    private final Snowflakes mapFlakes = new Snowflakes(true);
    private SnowWeather.Frame snow = SnowWeather.CLEAR;
    private Pane blackout;
    private Lighting lighting;
    private Pane controls;
    private long startedAt;
    private long lastFrame;
    private long lastPaletteFrame;
    private long lastWeatherFrame;
    private long lastPulse;
    private double seconds;
    private double resumedAt;
    private MatchCalendar calendar;
    Runnable onClock = () -> { };
    Runnable onMapFrame = () -> { };
    private boolean atSea;
    private double coughIntensity;
    private boolean decidingTick;
    private java.util.function.BooleanSupplier stadiumAvailable = () -> true;
    private SoundManager soundManager;

    private final AnimationTimer timer = new AnimationTimer()
    {
        @Override
        public void handle(long now)
        {
            if (decidingTick) return;
            if (startedAt == 0)
            {
                startedAt = now;
            }
            seconds = resumedAt + (now - startedAt) / 1_000_000_000.0;
            calendar.update(seconds, cityLife.match.hasOpenStadium() && stadiumAvailable.getAsBoolean());
            if (lastFrame == 0 || now - lastFrame >= FRAME_INTERVAL)
            {
                lastFrame = now;
                update(seconds);
                onClock.run();
            }
            else if (controls != null && controls.isVisible() && !blackout.isVisible())
            {
                skyline.moveTraffic(seconds);
            }
            // Evita di ricalcolare lo stile CSS dell'intera interfaccia a ogni fotogramma.
            if (lastPaletteFrame == 0 || now - lastPaletteFrame >= PALETTE_INTERVAL)
            {
                lastPaletteFrame = now;
                updatePalette();
            }
            // Se il disegno ha già occupato un intero fotogramma, lascia un impulso
            // libero per input e movimento delle barche prima di ridisegnare i livelli grandi.
            long elapsed = now - lastWeatherFrame;
            boolean slow = now - lastPulse >= 30_000_000L;
            lastPulse = now;
            if (elapsed >= 30_000_000L && (!slow || elapsed >= 55_000_000L))
            {
                lastWeatherFrame = now;
                effects.draw(controls, seconds, weather, lighting.lights());
                skyline.moveStorm(seconds, weather.storm());
                boolean shaking = cityLife.isShaking();
                boolean trafficVisible = weatherAllowed() && !shaking;
                boolean windowsVisible = weatherAllowed() && shaking && lights.getOpacity() > 0;
                if (!trafficVisible || brigade.isVisible() || atSea) cityLife.kittens.clear();
                double matchTime = calendar.matchTime();
                // Lo stadio può essere stato completato mentre un altro evento era già in corso.
                if (matchTime >= 0 && cityLife.match.hasOpenStadium())
                {
                    if (cityLife.vip.active()) cityLife.vip.finish();
                    if (skyline.cruise.active() && !skyline.cruise.sinking()) skyline.cruise.cancel();
                }
                cityLife.shuttle.update(seconds, skyline.cruise.pier(), skyline.cruise.dockingTime());
                cityLife.match.advance(matchTime, calendar.game(), trafficVisible, soundManager);
                skyline.matchDisplay.update(calendar, cityLife.match, trafficVisible && !atSea, soundManager);
                boolean siteVisible = cityLife.hasWorks() && soundManager != null && controls.isVisible();
                cityLife.setVisible(trafficVisible || siteVisible || windowsVisible);
                // La linea della scossa ridisegna anche i lotti vuoti. Tieni i lavori sopra di essa.
                cityLife.setViewOrder(siteVisible && shaking ? -1 : 0);
                if (trafficVisible)
                {
                    var rescue = brigade.draw(seconds);
                    soundManager.setFireBrigade(rescue.siren(), rescue.water());
                    cityLife.traffic.allowChase(!atSea && !brigade.isVisible());
                    double balance = cityLife.draw(seconds, lighting.lights(), lights.getOpacity(),
                            rain, snow.cover(), parkDryness.get(), weather.fog());
                    PoliceChase chase = cityLife.traffic.chase();
                    if (chase != null && chase.patrol.pursuing)
                        soundManager.setPoliceChase(chase.patrol.opacity,
                                (chase.patrol.position.getX() / cityLife.getWidth() - 0.5) * 1.2);
                    else soundManager.setPoliceChase(0, 0);
                    if (Double.isFinite(balance))
                    {
                        soundManager.playWetTires(balance);
                    }
                }
                else if (soundManager != null)
                {
                    if (siteVisible || windowsVisible)
                        cityLife.drawWhilePaused(seconds, lighting.lights(), windowsVisible ? lights.getOpacity() : 0);
                    cityLife.traffic.allowChase(false);
                    soundManager.setPoliceChase(0, 0);
                    soundManager.setFireBrigade(0, false);
                }
                if (siteVisible && !atSea && !blackout.isVisible())
                    cityLife.site.playSounds(soundManager, seconds, cityLife.getWidth());
                if (snow.flakes() > 0)
                {
                    skyFlakes.draw(seconds, snow.flakes());
                    mapFlakes.draw(seconds, snow.flakes());
                }
                if (rain.drops() > 0 || rain.wet() > 0)
                {
                    skyRain.draw(seconds, rain, lighting.lights());
                    mapRain.draw(seconds, rain, lights.getOpacity());
                }
                onMapFrame.run();
            }
        }
    };

    DayNightView()
    {
        cityLife.traffic.watchBrigade(brigade);
        skyline.harbor.setOnShipment(cityLife.traffic::dispatchFreight);
        shade.setMouseTransparent(true);
        lights.setMouseTransparent(true);
        apply(lightingAt(0));
    }

    // Il panorama sta dietro ai comandi e non intercetta mouse o tastiera.
    SkylineView attach(Pane gameRoot, Pane blackout)
    {
        this.blackout = blackout;
        effects.attachReflections(skyline);
        skyRain.widthProperty().bind(gameRoot.widthProperty());
        skyRain.heightProperty().bind(gameRoot.heightProperty());
        skyFlakes.widthProperty().bind(gameRoot.widthProperty());
        skyFlakes.heightProperty().bind(gameRoot.heightProperty());
        controls = gameRoot;
        updatePalette();
        return skyline;
    }

    RainLayer getSkyRain() { return skyRain; }
    RainLayer getMapRain() { return mapRain; }
    SnowCover getSnowCover() { return snowCover; }
    Snowflakes getSkyFlakes() { return skyFlakes; }
    Snowflakes getMapFlakes() { return mapFlakes; }

    private boolean weatherAllowed()
    {
        return soundManager != null && controls.isVisible() && !blackout.isVisible();
    }

    WeatherEffects effects() { return effects; }

    boolean canStrike()
    {
        return weatherAllowed() && controls.getWidth() > 0 && controls.getHeight() > 0
                && weather.manualFlash(seconds) == null;
    }

    // Disegna subito il lampo, prima che un nuovo tick possa spostare la griglia.
    void strikeAt(Point2D scenePoint)
    {
        if (!canStrike()) return;
        Point2D local = controls.sceneToLocal(scenePoint);
        weather.strikeAt(seconds, local.getX() / controls.getWidth(), local.getY() / controls.getHeight());
        effects.draw(controls, seconds, weather, lighting.lights());
    }

    void toggleWeather(WeatherCycle.Type type)
    {
        if (weatherAllowed()) weather.toggle(type, seconds);
    }

    private void update(double time)
    {
        if (weatherAllowed()) weather.update(time);
        else weather.suspend(time);
        snow = weather.snow();
        rain = weather.rain();
        raining.set(rain.drops() > 0);
        parkDryness.set(parks.update(time, rain.drops()));
        snowCover.setOpacity(snow.cover());
        if (snow.flakes() == 0)
        {
            skyFlakes.setVisible(false);
            mapFlakes.setVisible(false);
        }
        if (rain.drops() == 0)
        {
            skyRain.setVisible(false);
        }
        skyline.skyTime = calendar.skyTime();
        Lighting base = rainLight(winterLight(lightingAt(skyline.skyTime), snow.clouds()), rain.clouds());
        apply(atmosphere(base, weather.storm(), weather.fog()));
        if (weather.fog() > 0 && lights.isVisible())
        {
            mapRain.fog(weather.fog(), lights.getOpacity());
        }
        else if (rain.wet() == 0 && rain.drops() == 0)
        {
            mapRain.setVisible(false);
        }
        if (soundManager != null)
        {
            soundManager.setSnowIntensity(snow.flakes());
            soundManager.setRainIntensity(rain.drops());
            var thunder = weather.thunder(time);
            if (thunder != null) soundManager.playThunder(thunder.strength(), thunder.x() * 2 - 1);
            soundManager.updateAmbience(time, CYCLE_SECONDS, skyline.skyTime);
            soundManager.updateSmog(time, weatherAllowed() && !atSea ? coughIntensity : 0);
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
                base.top().interpolate(Color.web("#9ab6cb").interpolate(Color.web("#182e51"), night), 0.55),
                base.sky().interpolate(Color.web("#bed3e0").interpolate(Color.web("#536e97"), night), 0.45),
                base.horizon().interpolate(Color.web("#e4eef5").interpolate(Color.web("#7794b7"), night), 0.35),
                base.tint().interpolate(Color.web("#ceeaff", 0.10).interpolate(Color.web("#163660", 0.45), night), 0.4),
                base.accent(), base.panel(), base.lights(),
                base.sun() * 0.55, base.moon() * 0.66);
        return base.mix(winter, amount);
    }

    // Le nubi velano gli astri e rendono visibili le prime luci anche di giorno.
    static Lighting rainLight(Lighting base, double amount)
    {
        if (amount == 0)
        {
            return base;
        }
        double night = base.lights();
        Lighting overcast = new Lighting(
                Color.web("#344c69").interpolate(Color.web("#0b1630"), night),
                Color.web("#66869f").interpolate(Color.web("#1e3551"), night),
                Color.web("#b1ceda").interpolate(Color.web("#425775"), night),
                Color.web("#1a3b61", 0.24).interpolate(Color.web("#091c3a", 0.50), night),
                base.accent().interpolate(Color.web("#aeddf6"), 0.55),
                base.panel().interpolate(Color.web("#162d4d"), 0.6),
                0.36 + 0.64 * night, base.sun() * 0.08, base.moon() * 0.16);
        return base.mix(overcast, amount);
    }

    private static Lighting atmosphere(Lighting base, double storm, double fog)
    {
        if (storm == 0 && fog == 0) return base;
        double night = base.lights();
        if (storm > 0)
        {
            Lighting dark = new Lighting(Color.web("#21293d").interpolate(Color.web("#091125"), night),
                    Color.web("#47546c").interpolate(Color.web("#172642"), night),
                    Color.web("#8595a3").interpolate(Color.web("#344763"), night), Color.web("#182443", 0.36 + night * 0.18),
                    base.accent(), base.panel(), 0.68 + night * 0.32, 0, 0);
            return base.mix(dark, storm);
        }
        Color mist = Color.web("#cedee1").interpolate(Color.web("#42516c"), night);
        return base.mix(new Lighting(mist.darker(), mist, mist, base.tint(), base.accent(),
                base.panel(), 0.4 + night * 0.6, base.sun() * 0.2, base.moon() * 0.32), fog);
    }

    static Lighting lightingAt(double seconds)
    {
        DayCycle.Blend blend = DayCycle.blend(seconds, CYCLE_SECONDS);
        Lighting from = palette(blend.from());
        Lighting to = palette(blend.to());
        if (from == to)
        {
            return from;
        }
        return from.mix(to, blend.progress());
    }

    private static Lighting palette(DayCycle.Phase phase)
    {
        switch (phase)
        {
            case DAWN: return DAWN;
            case DAY: return DAY;
            case DUSK: return SUNSET;
            default: return NIGHT;
        }
    }

    private void apply(Lighting frame)
    {
        if (!frame.equals(lighting))
        {
            lighting = frame;
            applyCityLights();
        }
        redrawSky();
    }

    // La luce della città segue l'ora e il meteo anche durante i fuochi.
    private void applyCityLights()
    {
        Color tint = lighting.tint();
        Color top = tint.deriveColor(0, 1, 1, 0.64);
        shade.setFill(new LinearGradient(0, 0, 0.85, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, top), new Stop(1, tint)));
        lights.setOpacity(lighting.lights());
    }

    private void redrawSky()
    {
        if (controls != null && controls.isVisible() && !blackout.isVisible())
        {
            skyline.draw(lighting, seconds, snow.cover(), rain, weather.type() == WeatherCycle.Type.STORM);
        }
        else
        {
            skyline.harbor.advanceTrade(seconds);
            skyline.cruise.advance(seconds);
        }
    }

    // Colori di sfondo e accenti cambiano insieme. Il testo resta ad alto contrasto.
    private void updatePalette()
    {
        // I pannelli nascosti non devono cambiare le misure del viewport durante il salto.
        if (controls != null && !atSea)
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

    double seconds() { return seconds; }
    double seaIce() { return CoastalIce.amount(snow.cover()); }
    Lighting getLighting() { return lighting; }
    BoatTraffic boats() { return skyline.boats; }
    TsunamiWave wave() { return skyline.wave; }
    CruiseShip cruise() { return skyline.cruise; }
    HarborView harbor() { return skyline.harbor; }

    void attachMonster(Canvas hunt, Canvas flight)
    {
        skyline.attachMonster(hunt, flight);
    }

    void setAtSea(boolean active)
    {
        atSea = active;
        if (!active) updatePalette();
    }

    Rectangle getShade() { return shade; }
    Canvas getLights() { return lights; }
    FireBrigadeView brigade() { return brigade; }

    void dispatch(Controller controller)
    {
        effects.smog.setPollution(controller.getPollution());
        coughIntensity = controller.getPopulation() > 0 ? Smog.intensity(controller.getPollution()) : 0;
        brigade.dispatch(controller, seconds);
    }

    CityLife getCityLife() { return cityLife; }

    void setStadiumAvailability(java.util.function.BooleanSupplier available) { stadiumAvailable = available; }

    void start(SoundManager soundManager, MatchCalendar calendar)
    {
        this.soundManager = soundManager;
        this.calendar = calendar;
        resumedAt = calendar.seconds();
        seconds = resumedAt;
        if (resumedAt > 0) weather.suspend(resumedAt);
        skyline.skyTime = calendar.skyTime();
        apply(lightingAt(skyline.skyTime));
        startedAt = 0;
        lastFrame = 0;
        lastPaletteFrame = 0;
        timer.start();
    }

    boolean jumpToMatchEvening()
    {
        if (decidingTick || calendar == null) return false;
        double before = calendar.seconds();
        if (!calendar.jumpToMatchEvening(stadiumAvailable.getAsBoolean())) return false;
        seconds = calendar.seconds();
        cityLife.match.cancel();
        if (soundManager != null) soundManager.stopStadiumWave();
        if (seconds > before)
        {
            // Riancora l'AnimationTimer, altrimenti il fotogramma successivo annulla il salto.
            resumedAt = seconds;
            startedAt = 0;
            lastWeatherFrame = lastFrame = lastPaletteFrame = 0;
            weather.suspend(seconds);
            update(seconds);
            updatePalette();
        }
        return true;
    }

    void pauseForTickChoice()
    {
        decidingTick = true;
        soundManager.stopStadiumWave();
    }

    void resumeAfterTickChoice(boolean skip)
    {
        if (skip)
        {
            calendar.skipMatch();
            cityLife.match.cancel();
            skyline.matchDisplay.update(calendar, cityLife.match, false, soundManager);
        }
        resumedAt = seconds;
        startedAt = 0;
        lastWeatherFrame = lastFrame = 0;
        decidingTick = false;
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

    void resize(double width, double height, double step)
    {
        skyline.frame.reset(width, height, step);
        skyline.harbor.reset(width, height, step);
        cityLife.reset(width, height, step);
        brigade.reset(width, height, step);
        mapRain.resetGrid(width, height);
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

    // Aggiorna i livelli grafici solo per le caselle cambiate.
    void renderCell(double x, double y, int row, int column, int size, Controller.CellState state)
    {
        skyline.frame.setRoad(row, column, state != null && !state.empty()
                && state.displayType() == model.ConstructionType.ROAD && !state.onFire());
        skyline.harbor.updateCell(row, column, state != null && !state.empty()
                && state.type() == model.ConstructionType.PORT && !state.onFire());
        cityLife.updateCell(x, y, row, column, state);
        mapRain.updateRoad(x, y, row, column, state);
        GraphicsContext g = lights.getGraphicsContext2D();
        g.clearRect(x, y, size, size);
        paintLights(g, x, y, row, column, state);
    }

    void drawZoom(GraphicsContext g, double left, double top)
    {
        if (cityLife.isVisible())
            cityLife.paintFrame(g, seconds, lighting.lights(), lights.getOpacity(), rain, snow.cover(),
                    parkDryness.get(), weather.fog(), left, top);
        if (mapFlakes.isVisible()) mapFlakes.paint(g, seconds, snow.flakes());
        if (mapRain.isVisible())
        {
            if (weather.fog() > 0)
            {
                g.save();
                g.setGlobalAlpha(mapRain.getOpacity());
                mapRain.halos(g);
                g.restore();
            }
            else mapRain.paint(g, seconds, rain, lights.getOpacity());
        }
    }

    static void paintLights(GraphicsContext g, double x, double y, int row, int column, Controller.CellState state)
    {
        if (state == null || state.empty())
        {
            return;
        }
        g.save();
        g.translate(x, y);
        // Il fuoco rimane luminoso di notte anche in assenza di corrente.
        if (state.onFire())
        {
            CityTiles.fire(g);
        }
        else if (state.stadium() != null)
        {
            StadiumArt.lights(g, state.stadium());
        }
        else if (state.powered() && !state.unstaffed() && state.strikeTicks() == 0 && state.roadSection() == null)
        {
            CityTiles.lights(g, state.displayType(), row, column);
        }
        g.restore();
    }
}
