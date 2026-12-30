package GUI;

import audio.SoundManager;
import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.util.Duration;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;

// L'incontro usa la costa e il cielo della città. In primo piano restano le perdite dei moli.
final class SeaView extends Pane
{
    private final MapViewport viewport;
    private final Canvas flight = new Canvas();
    private final SeaJump jump;
    private final SoundManager soundManager;
    private boolean automatic;
    private boolean bubbling;
    private final DoubleProperty panelOpacity = new SimpleDoubleProperty(1);
    private final Timeline returnPanels = new Timeline(new KeyFrame(Duration.millis(620),
            new KeyValue(panelOpacity, 1, Interpolator.EASE_BOTH)));
    private final SeaHunt hunt;
    private final SeaWarning warning;
    private int eaten;
    private int missedRevenue;
    private final Label losses = new Label();
    private final Label banner = new Label("Event in progress  ·  SEA MONSTER");
    private long startTime;
    private long lastFrame;
    private double seconds;
    private final DayNightView lighting;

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
            if (automatic && seconds >= SeaWarning.DURATION + 3 * SeaJump.INTERVAL)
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

    SeaView(DayNightView lighting, MapViewport viewport, SoundManager soundManager, Pane left, Pane right)
    {
        this.lighting = lighting;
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
        setPickOnBounds(true);
        flight.setVisible(false);
        lighting.attachMonster(hunt, flight);
        losses.setManaged(false);
        losses.setMouseTransparent(true);
        losses.setVisible(false);
        losses.setStyle("-fx-background-color: #083453; -fx-background-radius: 12; -fx-text-fill: white; -fx-padding: 9 14; -fx-font-size: 13px;");
        warning = new SeaWarning(left, right);
        // Il pannello degli eventi scompare insieme ai comandi durante la scena del mostro.
        banner.setManaged(false);
        banner.setMouseTransparent(true);
        banner.setStyle("-fx-background-color: #083453; -fx-background-radius: 12; -fx-text-fill: white;"
                + "-fx-padding: 8 15; -fx-font-size: 14px; -fx-font-weight: bold;");
        getChildren().addAll(warning, losses, banner);
    }

    // Le scene bloccanti riportano alla città, ma non attivano mai il mare.
    static boolean shouldClose(boolean gameOver, boolean invitation, boolean blockingAnimation)
    {
        return gameOver || invitation || blockingAnimation;
    }

    // Restano nel layout anche durante la dissolvenza, senza spostare la città.
    void bindPanel(Pane panel)
    {
        panel.opacityProperty().bind(panelOpacity);
        panel.visibleProperty().bind(panelOpacity.greaterThan(0));
    }

    static double warningOpacity(double time)
    {
        double t = Math.max(0, Math.min(1, (time - 0.9) / (SeaWarning.DURATION - 0.9)));
        return 1 - t * t * (3 - 2 * t);
    }

    // L'evento termina dopo tre salti. La scorciatoia manuale resta disponibile senza scadenza.
    void startEncounter()
    {
        if (isVisible()) return;
        automatic = true;
        setActive(true);
    }

    // Avvia o chiude la scena senza modificare il turno della città.
    void setActive(boolean active)
    {
        if (active == isVisible()) return;
        if (active)
        {
            warning.begin();
            bubbling = false;
        }
        setManaged(active);
        setVisible(active);
        if (active)
        {
            eaten = 0;
            missedRevenue = 0;
            jump.reset();
            seconds = 0;
            startTime = 0;
            lastFrame = 0;
            requestLayout();
            timer.start();
        }
        else
        {
            timer.stop();
            if (panelOpacity.get() < 1) returnPanels.playFromStart();
            soundManager.stopSeaBubbles();
            automatic = false;
            hunt.reset();
            losses.setVisible(false);
            flight.setVisible(false);
            if (!warning.isVisible())
            {
                lighting.setAtSea(false);
                soundManager.stopSea();
            }
            warning.setVisible(false);
        }
    }

    @Override
    protected void layoutChildren()
    {
        banner.autosize();
        banner.relocate((getWidth() - banner.getWidth()) / 2, 12);
        draw(seconds);
    }

    void draw(double time)
    {
        if (!isVisible() || getWidth() <= 0 || getHeight() <= 0) return;
        Bounds coast = viewport.visibleIsland(this);
        if (coast.getWidth() <= 0 || coast.getHeight() <= 0) return;
        if (time < SeaWarning.DURATION)
        {
            warning.draw(time, coast);
            if (!bubbling)
            {
                bubbling = true;
                double x = sceneToLocal(warning.origin(coast)).getX();
                soundManager.playSeaBubbles((x / getWidth() - 0.5) * 1.4);
            }
            if (time >= 0.9)
            {
                returnPanels.stop();
                panelOpacity.set(warningOpacity(time));
            }
            return;
        }
        if (warning.isVisible())
        {
            returnPanels.stop();
            panelOpacity.set(0);
            warning.setVisible(false);
            soundManager.stopSeaBubbles();
            lighting.setAtSea(true);
            soundManager.startSea(automatic);
        }
        // La prima emersione avviene sempre nel punto annunciato, anche con una nave di passaggio.
        time -= SeaWarning.DURATION;
        boolean opening = time < SeaJump.INTERVAL;
        boolean hunting = !opening && automatic && hunt.draw(time, lighting, getWidth(), getHeight(), coast);
        flight.setVisible(!hunting);
        if (opening)
        {
            var water = flight.getParent();
            Point2D origin = water.sceneToLocal(warning.origin(coast));
            jump.opening(time, getWidth(), getHeight(), water.sceneToLocal(localToScene(coast)), origin);
        }
        else if (!hunting) jump.draw(time, getWidth(), getHeight(), coast);
        if (losses.isVisible())
        {
            Canvas monster = hunting ? hunt : flight;
            double center = monster.getLayoutX() + monster.getWidth() / 2;
            double x = center >= getWidth() / 2 ? 12 : getWidth() - losses.getWidth() - 12;
            losses.relocate(Math.max(0, x), getHeight() - losses.getHeight() - 12);
        }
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
}
