package GUI;

import audio.SoundManager;
import java.util.Random;

import javafx.animation.AnimationTimer;
import javafx.geometry.Bounds;
import javafx.scene.control.Label;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.Stop;

// Scena a tutta finestra. Usa la stessa città della partita e lascia il turno al giocatore.
final class SeaView extends Pane
{
    private static final Color INK = Color.web("#083453");
    private static final Color FOAM = Color.web("#e1ffff");
    private static final Color[] WATER = {
            Color.web("#1166ae"), Color.web("#1388c7"), Color.web("#19aedd"),
            Color.web("#26d0e2"), Color.web("#8ef4ec"), FOAM
    };
    private final StackPane normalView;
    private final MapViewport viewport;
    private final StackPane island = new StackPane();
    private final Canvas ocean = new Canvas();
    private final Canvas flight = new Canvas();
    private Bounds lastCoast;
    private double lastWater = -1;
    private final Button next = new Button("Next Tick");
    private final SeaJump jump;
    private final SoundManager soundManager;
    private boolean automatic;
    private final SeaHunt hunt;
    private int eaten;
    private int missedRevenue;
    private final Label losses = new Label();
    private long startTime;
    private long lastFrame;
    private double seconds;
    private DayNightView lighting;
    private DayNightView.Lighting lastPalette;
    private final Color[] palette = WATER.clone();

    private final AnimationTimer timer = new AnimationTimer()
    {
        @Override
        public void handle(long now)
        {
            if (startTime == 0)
            {
                startTime = now;
            }
            seconds = (now - startTime) / 1_000_000_000.0;
            if (automatic && seconds >= 3 * SeaJump.INTERVAL)
            {
                setActive(false);
                return;
            }
            // Su schermi ad alta frequenza non accodare fotogrammi identici.
            if (lastFrame == 0 || now - lastFrame >= 15_000_000L)
            {
                lastFrame = now;
                draw(seconds);
            }
        }
    };

    SeaView(StackPane normalView, MapViewport viewport, Button nextTurn, SoundManager soundManager)
    {
        this.normalView = normalView;
        this.viewport = viewport;
        this.soundManager = soundManager;
        hunt = new SeaHunt(soundManager, this::recordLoss);
        flight.setManaged(false);
        flight.setMouseTransparent(true);
        jump = new SeaJump(flight.getGraphicsContext2D(), soundManager);
        setVisible(false);
        setManaged(false);
        setMinSize(0, 0);
        setPrefSize(0, 0);
        setStyle("-fx-background-color: #1166ae;");
        island.setMouseTransparent(true);
        island.setStyle("-fx-background-color: white;");
        next.setFocusTraversable(false);
        next.setStyle("-fx-background-color: #062d50, #85cce1, #f3fcff; -fx-background-radius: 22, 19, 17;"
                + "-fx-background-insets: 0, 3 3 4 3, 3 3 8 3; -fx-font-size: 15px; -fx-font-weight: bold;"
                + "-fx-text-fill: #083453; -fx-padding: 0 0 4 0; -fx-cursor: hand;");
        next.translateYProperty().bind(javafx.beans.binding.Bindings.when(next.pressedProperty()).then(3).otherwise(0));
        next.disableProperty().bind(nextTurn.disabledProperty());
        next.setOnAction(event -> nextTurn.fire());
        losses.setManaged(false);
        losses.setMouseTransparent(true);
        losses.setVisible(false);
        losses.setStyle("-fx-background-color: #083453; -fx-background-radius: 12; -fx-text-fill: white; -fx-padding: 9 14; -fx-font-size: 13px;");
        getChildren().addAll(ocean, hunt, flight, island, next, losses);
    }

    // Il mare segue l'orologio della città senza scurire il mostro e il pulsante.
    void setLighting(DayNightView lighting)
    {
        this.lighting = lighting;
    }

    // Le scene bloccanti riportano alla città, ma non attivano mai il mare.
    static boolean shouldClose(boolean gameOver, boolean invitation, boolean blockingAnimation)
    {
        return gameOver || invitation || blockingAnimation;
    }

    // L'evento termina dopo tre salti. La scorciatoia manuale resta disponibile senza scadenza.
    void startEncounter()
    {
        automatic = true;
        eaten = 0;
        missedRevenue = 0;
        losses.setVisible(false);
        hunt.reset();
        if (isVisible())
        {
            soundManager.startSea(true);
            jump.reset();
            seconds = 0;
            startTime = 0;
            lastFrame = 0;
        }
        else setActive(true);
    }

    // Il passaggio da un tick al successivo non interrompe il volo.
    void setActive(boolean active)
    {
        if (active == isVisible())
        {
            return;
        }
        normalView.setVisible(!active);
        setManaged(active);
        setVisible(active);
        if (active)
        {
            lastCoast = null;
            viewport.moveToSea(island);
            if (lighting != null)
            {
                getChildren().addAll(2, java.util.List.of(lighting.boats().trail, lighting.boats(), lighting.harbor()));
            }
            jump.reset();
            soundManager.startSea(automatic);
            seconds = 0;
            startTime = 0;
            lastFrame = 0;
            requestLayout();
            timer.start();
        }
        else
        {
            automatic = false;
            hunt.reset();
            losses.setVisible(false);
            timer.stop();
            soundManager.stopSea();
            viewport.restoreFromSea(island);
            if (lighting != null) lighting.restoreTraffic();
        }
    }

    // Centra anche una città già espansa. La scala di gioco resta memorizzata nel viewport.
    @Override
    protected void layoutChildren()
    {
        double w = getWidth();
        double h = getHeight();
        if (w != ocean.getWidth() || h != ocean.getHeight())
        {
            ocean.setWidth(w);
            ocean.setHeight(h);
            lastCoast = null;
        }
        double size = Math.floor(Math.min(720, Math.min(w * 0.56, h * 0.62)));
        double original = island.prefWidth(-1);
        if (original <= 0 || size <= 0)
        {
            return;
        }
        island.resizeRelocate((w - original) / 2, h * 0.47 - original / 2, original, original);
        island.setScaleX(size / original);
        island.setScaleY(size / original);
        double buttonWidth = Math.min(148, w * 0.48);
        double buttonHeight = Math.min(46, h * 0.14);
        next.resizeRelocate((w - buttonWidth) / 2, h * 0.91 - buttonHeight / 2, buttonWidth, buttonHeight);
        draw(seconds);
    }

    void draw(double time)
    {
        double w = ocean.getWidth();
        double h = ocean.getHeight();
        Bounds coast = island.localToParent(island.getLayoutBounds());
        if (!isVisible() || w <= 0 || h <= 0 || coast.getWidth() <= 0)
        {
            return;
        }
        // Solo l'acqua occupa l'intera finestra. Le onde si muovono di pochi pixel al secondo.
        boolean redrawWater = time < lastWater || time - lastWater >= 0.12 || !coast.equals(lastCoast);
        if (redrawWater)
        {
            drawWater(w, h, coast, time);
            lastWater = time;
            lastCoast = coast;
        }
        if (lighting != null)
        {
            if (redrawWater) lighting.drawSeaTraffic(w, h, coast, viewport.cellSizeOnScreen());
            else
            {
                lighting.boats().move(lighting.seconds());
                lighting.harbor().moveShip(lighting.seconds());
            }
            boolean hunting = automatic && hunt.draw(time, lighting, w, h, coast);
            flight.setVisible(!hunting);
            if (hunting)
            {
                if (losses.isVisible()) placeLosses(hunt);
                return;
            }
        }
        jump.draw(time, w, h, coast);
        if (losses.isVisible()) placeLosses(flight);
    }

    // Il riepilogo resta nell'angolo opposto al salto, fuori dalla traiettoria del mostro.
    private void placeLosses(Canvas monster)
    {
        double center = monster.getLayoutX() + monster.getWidth() / 2;
        double x = center >= getWidth() / 2 ? 12 : getWidth() - losses.getWidth() - 12;
        losses.relocate(Math.max(0, x), 12);
    }

    private void drawWater(double w, double h, Bounds coast, double time)
    {
        GraphicsContext g = ocean.getGraphicsContext2D();
        g.setLineCap(StrokeLineCap.ROUND);
        if (lighting == null)
        {
            g.setFill(WATER[0]);
        }
        else
        {
            DayNightView.Lighting frame = lighting.getLighting();
            if (frame != lastPalette)
            {
                lastPalette = frame;
                for (int i = 0; i < WATER.length; i++)
                {
                    palette[i] = WATER[i].interpolate(frame.sky(), (1 - frame.sun()) * 0.28)
                            .interpolate(frame.top(), frame.lights() * (0.78 - 0.09 * i));
                }
            }
            g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, frame.horizon().interpolate(palette[0], 0.53)),
                    new Stop(0.58, palette[0]), new Stop(1, palette[0].darker())));
        }
        g.fillRect(0, 0, w, h);
        drawCoast(g, coast, time);
        drawWaves(g, w, h, coast, time);
        g.setStroke(INK);
        g.setLineWidth(7);
        g.strokeRect(coast.getMinX(), coast.getMinY(), coast.getWidth(), coast.getHeight());
        drawReflections(g, coast, time);
    }

    // Mostra il mancato incasso senza sottrarre denaro dal bilancio della città.
    private void recordLoss(int reward)
    {
        eaten++;
        missedRevenue += reward;
        losses.setText("Portacontainer divorate  " + eaten + "   ·   Ricavi potenziali persi  " + missedRevenue + " €");
        losses.setVisible(true);
        losses.applyCss();
        losses.autosize();
    }

    // Brevi riflessi caldi al tramonto e freddi durante la notte.
    private void drawReflections(GraphicsContext g, Bounds coast, double time)
    {
        if (lighting == null)
        {
            return;
        }

        DayNightView.Lighting frame = lighting.getLighting();
        Color tint = frame.tint();
        boolean warm = tint.getRed() > tint.getBlue();
        double strength = warm ? tint.getOpacity() : frame.lights() * 0.65;
        double channel = coast.getMinX();
        if (strength < 0.02 || channel < 12)
        {
            return;
        }

        if (!warm && frame.moon() > 0)
        {
            var moon = util.DayCycle.moon(lighting.seconds());
            double center = channel * (0.32 + 0.36 * moon.progress());
            Moonlight.draw(g, center, 0, 0, 1, ocean.getHeight() * 0.76,
                    Math.min(115, channel * 0.39), frame.moon() * moon.visibility(), lighting.seconds());
        }
        g.save();
        for (int side = 0; side < 2; side++)
        {
            double center = side == 0 ? channel / 2 : ocean.getWidth() - channel / 2;
            for (int i = 0; i < 13; i++)
            {
                double y = ocean.getHeight() * (0.18 + i * 0.055);
                double x = center + Math.sin(i * 2.3 + time * 0.55) * channel * 0.16;
                double length = Math.min(54, channel * 0.22) * (0.5 + 0.5 * Math.sin(i * 1.8 + time));
                g.setStroke(frame.accent().deriveColor(0, 1, 1, strength * (0.55 + 0.33 * Math.sin(i + time))));
                g.setLineWidth(1.5 + i * 0.12);
                g.strokeLine(x - length, y, x + length, y);
            }
        }
        g.restore();
    }

    // La schiuma segue i quattro lati della città, anche ridimensionando la finestra.
    private void drawCoast(GraphicsContext g, Bounds coast, double time)
    {
        double width = coast.getWidth();
        for (int band = 1; band < WATER.length; band++)
        {
            double distance = (6 - band) * Math.min(30, width / 24.0);
            double length = width + 2 * distance;
            int crests = Math.max(4, (int) (length / (58 - band * 6)));
            g.save();
            g.translate(coast.getMinX() - distance, coast.getMinY() - distance);
            g.setFill(palette[band]);
            g.beginPath();
            g.moveTo(0, 0);
            for (int side = 0; side < 4; side++)
            {
                for (int i = 0; i < crests; i++)
                {
                    double step = length / crests;
                    double wave = Math.sin(time * 1.8 + i * 0.96 + side + band);
                    g.quadraticCurveTo((i + 0.5) * step, -step * (0.36 + 0.21 * wave), (i + 1) * step, 0);
                }
                g.translate(length, 0);
                g.rotate(90);
            }
            g.closePath();
            g.fill();
            g.restore();
        }
    }

    // Il seme fisso evita che le creste cambino posto tra un fotogramma e l'altro.
    private void drawWaves(GraphicsContext g, double w, double h, Bounds coast, double time)
    {
        Random texture = new Random(317);
        int count = (int) Math.min(1450, w * h / 1320);
        for (int i = 0; i < count; i++)
        {
            double x = w * texture.nextDouble();
            double y = h * texture.nextDouble();
            if (coast.contains(x, y))
            {
                continue;
            }
            double phase = time * 1.8 + i;
            x += 5 * Math.sin(phase);
            y += 2.4 * Math.cos(phase);
            double size = 1 + Math.sin(phase) * 0.28;
            if (i % 5 == 0)
            {
                g.setStroke(i % 10 == 0 ? palette[5] : palette[3]);
                g.setLineWidth(2.4);
                g.beginPath();
                g.moveTo(x - 11 * size, y);
                g.quadraticCurveTo(x - 5 * size, y + 5, x, y - 1);
                g.quadraticCurveTo(x + 5 * size, y + 5, x + 11 * size, y);
                g.stroke();
            }
            else if (i % 7 == 0)
            {
                g.setFill(FOAM);
                g.fillOval(x, y, 3 * size, 3 * size);
                g.fillOval(x + 5, y - 2, 1.7, 1.7);
            }
            else if (i % 13 == 0)
            {
                g.setStroke(FOAM);
                g.setLineWidth(1.7);
                double ray = 4 * (1 + Math.sin(phase));
                g.strokeLine(x - ray * 0.5, y, x + ray * 0.5, y);
                g.strokeLine(x, y - ray, x, y + ray);
            }
            else
            {
                g.setStroke(i % 2 == 0 ? palette[2] : palette[1]);
                g.setLineWidth(2.2);
                g.strokeLine(x - 7 * size, y, x + 7 * size, y);
            }
        }
    }
}
