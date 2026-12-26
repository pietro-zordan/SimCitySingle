package GUI;

import audio.SoundManager;
import javafx.animation.AnimationTimer;
import javafx.geometry.Bounds;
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
    private final SeaHunt hunt;
    private int eaten;
    private int missedRevenue;
    private final Label losses = new Label();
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

    SeaView(DayNightView lighting, MapViewport viewport, SoundManager soundManager)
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
        getChildren().add(losses);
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

    // Avvia o chiude la scena senza modificare il turno della città.
    void setActive(boolean active)
    {
        if (active == isVisible())
        {
            return;
        }
        setManaged(active);
        setVisible(active);
        lighting.setAtSea(active);
        if (active)
        {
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
            flight.setVisible(false);
        }
    }

    @Override
    protected void layoutChildren()
    {
        draw(seconds);
    }

    void draw(double time)
    {
        if (!isVisible() || getWidth() <= 0 || getHeight() <= 0) return;
        Bounds coast = viewport.visibleIsland(this);
        if (coast.getWidth() <= 0 || coast.getHeight() <= 0) return;
        boolean hunting = automatic && hunt.draw(time, lighting, getWidth(), getHeight(), coast);
        flight.setVisible(!hunting);
        if (!hunting) jump.draw(time, getWidth(), getHeight(), coast);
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
