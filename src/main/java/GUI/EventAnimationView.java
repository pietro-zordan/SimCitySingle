// La classe EventAnimationView gestisce le animazioni visive degli eventi speciali di gioco.
// Controlla terremoti, Tsunami, Hacker Attack, Missile Attack ed esplosioni nucleari.

package GUI;

// import Events.EnemyInvasion;
import Events.EventType;
import audio.SoundManager;
import controller.Controller;
import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.RotateTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.effect.DropShadow;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import model.ExplosionInfo;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.Random;

public final class EventAnimationView
{
    private static final int EXPLOSION_RING_DELAY = 360;
    private static final int MISSILE_FLIGHT_DURATION = 1200;
    private static final int MISSILE_IMPACT_DELAY = 220;
    private static final int MISSILE_IMPACT_DURATION = 700;
    private static final int MISSILE_START_MARGIN = 110;
    private static final double MISSILE_SHIELD_INSET = 4.0;
    private static final double MISSILE_SHIELD_ROUNDNESS = 20.0;
    private static final int MISSILE_SHIELD_SEGMENTS = 128;
    private static final int MISSILE_DEFLECTION_DURATION = 650;
    private static final int MISSILE_SHIELD_VISIBLE_DURATION = 1100;

    private final Controller controller;
    private final GridView gridView;
    private final Button nextTurnButton;
    private final SoundManager soundManager;
    private final VBox hackerAttackPanel;
    private final Label hackerBinaryCode;
    private final Group missileNode;
    private final Group missileShieldNode;
    private MapViewport missileViewport;
    private StackPane missileOverlayHost;
    private Path missileShieldOuter;
    private Ellipse missileShieldHighlight;
    private final Random random = new Random();
    private final Queue<ExplosionInfo> pendingExplosions = new ArrayDeque<>();

    private boolean tsunamiAnimationStarted;
    private boolean earthquakeAnimationStarted;
    private boolean earthquakeAnimationRunning;
    private Transition earthquakeTransition;
    // private Transition invasionTransition;
    // private EnemyInvasion.Plan lastInvasion;
    private boolean tsunamiAnimationRunning;
    private boolean economicBoomSoundStarted;
    private boolean energyCrisisSoundStarted;
    private boolean hackerAttackAnimationStarted;
    private boolean missileAnimationStarted;
    private boolean missileAnimationRunning;
    private boolean missileIntercepted;
    private StadiumImpact.Play skippedPlay;
    private StadiumImpact.Play missilePlay;
    private StadiumImpact.Play nuclearPlay;
    private StadiumImpact stadiumImpact;

    private StadiumImpact.Play currentPlay()
    {
        var calendar = controller.matchCalendar();
        double time = calendar.matchTime();
        if (time < 0 || !gridView.getDayNight().getCityLife().match.hasOpenStadium()) return null;
        return new StadiumImpact.Play(time, calendar.game());
    }

    // Il dialogo Next Tick chiude l'incontro prima che il modello estragga il missile.
    void rememberMatch() { skippedPlay = currentPlay(); }
    void forgetMatch() { skippedPlay = null; }
    private boolean fireSoundPlaying;
    private boolean explosionAnimationRunning;
    private int tsunamiCurrentStep = -1;
    private String tsunamiDirection;
    private int tsunamiAdvancementLength;
    private int missileTargetRow = -1;
    private int missileTargetColumn = -1;
    private AnimationTimer tsunamiTimer;
    private Timeline hackerCodeTimeline;
    private Transition blastTransition;
    private Timeline missileShieldTimeline;
    private BlastView blast;
    private PauseTransition nuclearAudioDuckTransition;
    private TranslateTransition missileTransition;
    private ParallelTransition missileDeflectionTransition;

    // Inizializza le dipendenze visive e costruisce i componenti grafici degli eventi.
    public EventAnimationView(Controller controller, GridView gridView,
            Button nextTurnButton, SoundManager soundManager)
    {
        if (controller == null || gridView == null || nextTurnButton == null || soundManager == null)
        {
            throw new IllegalArgumentException("Animation dependencies cannot be null");
        }

        this.controller = controller;
        this.gridView = gridView;
        this.nextTurnButton = nextTurnButton;
        this.soundManager = soundManager;

        Rectangle monitorScreen = new Rectangle(70, 42);
        monitorScreen.setArcWidth(8);
        monitorScreen.setArcHeight(8);
        monitorScreen.setFill(Color.web("#263238"));
        monitorScreen.setStroke(Color.BLACK);
        monitorScreen.setStrokeWidth(2);

        Label terminalSymbol = new Label(">_");
        terminalSymbol.setStyle(
                "-fx-text-fill: #00e676;"
                        + "-fx-font-family: monospace;"
                        + "-fx-font-size: 18px;"
                        + "-fx-font-weight: bold;"
        );

        StackPane monitor = new StackPane(monitorScreen, terminalSymbol);

        Rectangle monitorStand = new Rectangle(8, 8, Color.web("#263238"));

        Rectangle monitorBase = new Rectangle(30, 4, Color.web("#263238"));

        VBox hackerComputerIcon = new VBox(0, monitor, monitorStand, monitorBase);
        hackerComputerIcon.setAlignment(Pos.CENTER);

        Label hackerAttackText = new Label("Hacker Attack");
        hackerAttackText.setStyle("-fx-text-fill: red;" + "-fx-font-size: 14px;" + "-fx-font-weight: bold;");

        hackerBinaryCode = new Label("01001101 10110100");
        hackerBinaryCode.setStyle("-fx-text-fill: #008a36;" + "-fx-font-family: monospace;" + "-fx-font-size: 12px;");

        hackerAttackPanel = new VBox(4, hackerComputerIcon, hackerAttackText, hackerBinaryCode);
        hackerAttackPanel.setAlignment(Pos.CENTER);
        hackerAttackPanel.setStyle(
                "-fx-background-color: #e9eef5;"
                        + "-fx-border-color: red;"
                        + "-fx-border-width: 2px;"
                        + "-fx-padding: 12px;"
                        + "-fx-background-radius: 6px;"
                        + "-fx-border-radius: 6px;"
        );
        hackerAttackPanel.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        hackerAttackPanel.managedProperty().bind(hackerAttackPanel.visibleProperty());
        hackerAttackPanel.setVisible(false);
        hackerAttackPanel.setMouseTransparent(true);

        missileShieldNode = createMissileShieldNode();
        missileShieldNode.setVisible(false);
        missileShieldNode.setManaged(false);
        missileShieldNode.setMouseTransparent(true);

        missileNode = createMissileNode();
        missileNode.setVisible(false);
        // L'animazione del missile usa translateX/translateY anche fuori dalla griglia.
        // Se il nodo resta "managed", StackPane lo considera nel layout e durante
        // il volo può cambiare le dimensioni del contenuto dello ScrollPane,
        // facendo comparire le scrollbar e spostando/riscalando visivamente la mappa.
        missileNode.setManaged(false);
        missileNode.setMouseTransparent(true);
    }

    // Imposta il contenitore sovrapposto alla mappa in cui disegnare missile e scudo.
    void setMissileViewport(MapViewport viewport)
    {
        if (viewport == null)
        {
            throw new IllegalArgumentException("Missile overlay host cannot be null");
        }

        missileViewport = viewport;
        missileOverlayHost = viewport.getEventOverlay();
    }

    // Le distruzioni istantanee sono già avvenute prima del salvataggio.
    public void resumeActiveEvent()
    {
        EventType type = controller.getActiveEventType();
        earthquakeAnimationStarted = type == EventType.EARTHQUAKE;
        tsunamiAnimationStarted = type == EventType.TSUNAMI;
        missileAnimationStarted = type == EventType.MISSILE_ATTACK;
        refresh();
    }

    // Aggiorna le animazioni e gli effetti sonori in base allo stato degli eventi.
    public void refresh()
    {
        try
        {
            // updateInvasionAnimation();
            updateEarthquakeAnimation();
            updateTsunamiAnimation();
            updateEconomicBoomSound();
            updateEnergyCrisisSound();
            updateHackerAttackAnimation();
            updateFireSound();
            updateMissileAnimation();
            updateExplosionAnimation();
        }
        catch (RuntimeException error)
        {
            recoverAnimation(error);
        }
    }

    // Anche i fotogrammi eseguiti dopo refresh devono sbloccare i comandi in caso di errore.
    private abstract class AnimationHandler implements EventHandler<ActionEvent>
    {
        // Esegue l'azione dell'animazione gestendo eventuali errori di esecuzione.
        @Override
        public final void handle(ActionEvent event)
        {
            try
            {
                run();
            }
            catch (RuntimeException error)
            {
                recoverAnimation(error);
            }
        }

        // Definisce l'azione che ciascun gestore di animazione deve eseguire.
        protected abstract void run();
    }

    // Ripristina lo stato grafico dopo un errore durante un'animazione.
    private void recoverAnimation(RuntimeException error)
    {
        System.err.println("Unable to animate event at tick " + controller.getCurrentTick());
        error.printStackTrace();
        try
        {
            stop();
        }
        catch (RuntimeException cleanupError)
        {
            // I comandi vengono ripristinati prima di arrestare i suoni.
            cleanupError.printStackTrace();
        }
        gridView.refresh();
    }

    // Aggiorna la riproduzione del suono dell'incendio in base all'evento attivo.
    private void updateFireSound()
    {
        boolean fireActive = controller.hasFlames();

        if (fireActive && !fireSoundPlaying)
        {
            soundManager.playFireSound();
            fireSoundPlaying = true;
        }
        else if (!fireActive && fireSoundPlaying)
        {
            soundManager.stopFireSound();
            fireSoundPlaying = false;
        }
    }

    // Crea gli elementi grafici che compongono lo scudo antimissile.
    private Group createMissileShieldNode()
    {
        missileShieldOuter = new Path();
        missileShieldHighlight = new Ellipse();

        missileShieldOuter.setFill(new RadialGradient(-35, 0.30, 0.34, 0.20, 1.0, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.rgb(255, 255, 225, 0.44)), new Stop(0.36, Color.rgb(255, 234, 105,
                0.26)), new Stop(0.72, Color.rgb(255, 207, 35, 0.14)), new Stop(1.0, Color.rgb(255, 188, 0, 0.025))));

        missileShieldOuter.setStroke(Color.rgb(255, 215, 0, 0.92));
        missileShieldOuter.setStrokeWidth(4);

        missileShieldOuter.setEffect(new DropShadow(12, Color.rgb(255, 210, 25, 0.62)));

        missileShieldHighlight.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true,
                CycleMethod.NO_CYCLE, new Stop(0.0, Color.rgb(255, 255, 250, 0.26)), new Stop(1.0, Color.TRANSPARENT)));
        missileShieldHighlight.setStroke(Color.TRANSPARENT);
        missileShieldHighlight.setRotate(-12);

        updateMissileShieldGeometry();

        Group shield = new Group(missileShieldOuter, missileShieldHighlight);

        double width = gridView.getGridVisualWidth();
        double height = gridView.getGridVisualHeight();
        shield.setClip(new Rectangle(-width / 2.0, -height / 2.0, width, height));
        return shield;
    }

    /*
     * Una superellisse segue la mappa e arrotonda solo gli angoli.
     * I centri delle celle agli angoli restano protetti; il bordo luminoso
     * occupa quasi soltanto lo spazio della griglia.
     */
    private double[] getMissileShieldRadii()
    {
        Bounds renderedBounds = getRenderedGridBoundsInOverlay();

        double halfWidth;
        double halfHeight;

        if (renderedBounds != null)
        {
            halfWidth = renderedBounds.getWidth() / 2.0;
            halfHeight = renderedBounds.getHeight() / 2.0;
        }
        else
        {
            halfWidth = gridView.getGridVisualWidth() / 2.0;
            halfHeight = gridView.getGridVisualHeight() / 2.0;
        }

        return new double[] {
                Math.max(1.0, halfWidth - MISSILE_SHIELD_INSET),
                Math.max(1.0, halfHeight - MISSILE_SHIELD_INSET)
        };
    }

    // Riporta missile e distanze grafiche alla proporzione delle celle: sulla
    // 20x20 resta 1, sulla 30x30 fittata si riduce insieme alla mappa.
    private double getRenderedMapScale()
    {
        Bounds renderedBounds = getRenderedGridBoundsInOverlay();
        if (renderedBounds == null)
        {
            return 1.0;
        }
        return renderedBounds.getWidth() / gridView.getGridVisualWidth();
    }

    // Converte il rettangolo visibile della griglia nelle coordinate del pannello delle animazioni.
    private Bounds getRenderedGridBoundsInOverlay()
    {
        if (missileOverlayHost == null || missileOverlayHost.getScene() == null
                || gridView.getView().getScene() == null)
        {
            return null;
        }

        Bounds sceneBounds = gridView.getView().localToScene(gridView.getView().getLayoutBounds());

        return missileOverlayHost.sceneToLocal(sceneBounds);
    }

    // Calcola il centro della griglia per allineare il missile e lo scudo.
    private Point2D getRenderedGridCenterInOverlay()
    {
        Bounds bounds = getRenderedGridBoundsInOverlay();

        if (bounds == null)
        {
            double centerX = missileOverlayHost == null ? 0.0 : missileOverlayHost.getWidth() / 2.0;
            double centerY = missileOverlayHost == null ? 0.0 : missileOverlayHost.getHeight() / 2.0;
            return new Point2D(centerX, centerY);
        }

        double centerX = (bounds.getMinX() + bounds.getMaxX()) / 2.0;
        double centerY = (bounds.getMinY() + bounds.getMaxY()) / 2.0;
        return new Point2D(centerX, centerY);
    }

    // Posiziona gli elementi del missile e dello scudo rispetto alla mappa visualizzata.
    private void positionMissileOverlayNodes()
    {
        Point2D center = getRenderedGridCenterInOverlay();

        if (missileNode != null)
        {
            missileNode.setLayoutX(center.getX());
            missileNode.setLayoutY(center.getY());
        }

        if (missileShieldNode != null)
        {
            missileShieldNode.setLayoutX(center.getX());
            missileShieldNode.setLayoutY(center.getY());
        }
    }

    // Ricalcola il contorno dello scudo usando le dimensioni e il centro indicati.
    private void updateShieldOutline(Path outline, double radiusX, double radiusY, double centerY)
    {
        outline.getElements().clear();

        for (int step = 0; step < MISSILE_SHIELD_SEGMENTS; step++)
        {
            double angle = 2.0 * Math.PI * step / MISSILE_SHIELD_SEGMENTS;

            double cosine = Math.cos(angle);
            double sine = Math.sin(angle);
            double exponent = 2.0 / MISSILE_SHIELD_ROUNDNESS;

            double x = radiusX * Math.copySign(Math.pow(Math.abs(cosine), exponent), cosine);
            double y = centerY + radiusY * Math.copySign(Math.pow(Math.abs(sine), exponent), sine);

            if (step == 0)
            {
                outline.getElements().add(new MoveTo(x, y));
            }
            else
            {
                outline.getElements().add(new LineTo(x, y));
            }
        }

        outline.getElements().add(new ClosePath());
    }

    // Valuta la posizione di un punto rispetto allo scudo: il valore 1 corrisponde al bordo.
    private double shieldEquation(double x, double y, double radiusX, double radiusY)
    {
        double horizontalTerm = Math.pow(Math.abs(x / radiusX), MISSILE_SHIELD_ROUNDNESS);
        double verticalTerm = Math.pow(Math.abs(y / radiusY), MISSILE_SHIELD_ROUNDNESS);
        return horizontalTerm + verticalTerm;
    }

    // Aggiorna la geometria dello scudo in base alle dimensioni della mappa.
    private void updateMissileShieldGeometry()
    {
        positionMissileOverlayNodes();

        double[] radii = getMissileShieldRadii();

        double radiusX = radii[0];
        double radiusY = radii[1];

        updateShieldOutline(missileShieldOuter, radiusX, radiusY, 0);

        missileShieldHighlight.setRadiusX(radiusX * 0.34);
        missileShieldHighlight.setRadiusY(radiusY * 0.13);
        missileShieldHighlight.setCenterX(-radiusX * 0.18);
        missileShieldHighlight.setCenterY(-radiusY * 0.32);
    }

    // Aggiorna il ritaglio dello scudo quando la griglia cambia dimensione.
    private void updateMissileShieldClip()
    {
        if (missileShieldNode == null || !(missileShieldNode.getClip() instanceof Rectangle))
        {
            return;
        }

        Rectangle clip = (Rectangle) missileShieldNode.getClip();

        double[] radii = getMissileShieldRadii();

        double width = (radii[0] + MISSILE_SHIELD_INSET) * 2.0;

        double height = (radii[1] + MISSILE_SHIELD_INSET) * 2.0;

        clip.setX(-width / 2.0);
        clip.setY(-height / 2.0);
        clip.setWidth(width);
        clip.setHeight(height);
    }

    // Crea il nodo grafico che rappresenta il missile.
    private Group createMissileNode()
    {
        Rectangle body = new Rectangle(-18, -5, 32, 10);
        body.setArcWidth(8);
        body.setArcHeight(8);
        body.setFill(Color.LIGHTGRAY);
        body.setStroke(Color.DARKSLATEGRAY);

        Polygon nose = new Polygon(14.0, -5.0, 25.0, 0.0, 14.0, 5.0);
        nose.setFill(Color.DARKRED);

        Polygon upperFin = new Polygon(-9.0, -5.0, -17.0, -13.0, 0.0, -5.0);
        upperFin.setFill(Color.DARKRED);

        Polygon lowerFin = new Polygon(-9.0, 5.0, -17.0, 13.0, 0.0, 5.0);
        lowerFin.setFill(Color.DARKRED);

        Polygon flame = new Polygon(-18.0, -3.5, -29.0, 0.0, -18.0, 3.5);
        flame.setFill(Color.ORANGE);

        return new Group(flame, upperFin, lowerFin, body, nose);
    }

    /* Invasione nemica temporaneamente disattivata.
    // Ogni piano viene animato una volta sola, anche se la GUI viene aggiornata più volte nello stesso tick.
    private void updateInvasionAnimation()
    {
        EnemyInvasion.Plan plan = controller.getInvasionTurn();
        if (plan == null || plan == lastInvasion)
        {
            return;
        }

        lastInvasion = plan;
        if (plan.targets().isEmpty() && plan.militaryLosses() == 0)
        {
            return;
        }
        nextTurnButton.setDisable(true);
        double duration = gridView.prepareInvasion(plan, this::startNuclearExplosionAudio);
        invasionTransition = new Transition()
        {
            {
                setCycleDuration(Duration.seconds(duration));
                setInterpolator(Interpolator.LINEAR);
            }

            @Override
            protected void interpolate(double fraction)
            {
                try
                {
                    gridView.renderInvasion(fraction);
                }
                catch (RuntimeException error)
                {
                    recoverAnimation(error);
                }
            }
        };
        invasionTransition.setOnFinished(new AnimationHandler()
        {
            // Le esplosioni dell'assalto sono già state mostrate durante l'avanzata.
            @Override
            protected void run()
            {
                invasionTransition = null;
                gridView.clearInvasion();
                startWaitingExplosionIfReady();
                if (!explosionAnimationRunning)
                {
                    nextTurnButton.setDisable(false);
                }
            }
        });
        invasionTransition.play();
    }

    public boolean isInvasionAnimationRunning()
    {
        return invasionTransition != null;
    }
    */

    // Avvia l'animazione del terremoto quando viene rilevato un nuovo evento.
    private void updateEarthquakeAnimation()
    {
        boolean active = controller.getActiveEventType() == EventType.EARTHQUAKE;
        if (active && !earthquakeAnimationStarted)
        {
            earthquakeAnimationStarted = true;
            earthquakeAnimationRunning = true;
            nextTurnButton.setDisable(true);
            gridView.prepareEarthquake(controller.getActiveEarthquakeDirection(),
                    controller.getActiveEarthquakeLineIndex());
            soundManager.playEarthquakeSound();
            earthquakeTransition = new Transition()
            {
                {
                    setCycleDuration(Duration.seconds(GridView.EARTHQUAKE_SECONDS));
                    setInterpolator(Interpolator.LINEAR);
                }

                // Ridisegna la scossa in base alla frazione di animazione trascorsa.
                @Override
                protected void interpolate(double fraction)
                {
                    try
                    {
                        gridView.renderEarthquake(fraction);
                    }
                    catch (RuntimeException error)
                    {
                        recoverAnimation(error);
                    }
                }
            };
            earthquakeTransition.setOnFinished(new AnimationHandler()
            {
                // Conclude la scossa, ferma il suono e avvia eventuali esplosioni in attesa.
                @Override
                protected void run()
                {
                    gridView.clearEarthquake();
                    earthquakeAnimationRunning = false;
                    earthquakeTransition = null;
                    soundManager.stopEarthquakeSound();
                    gridView.refresh();
                    // Una centrale nucleare colpita esplode dopo la scossa.
                    startWaitingExplosionIfReady();
                    if (!explosionAnimationRunning && !missileAnimationRunning && !tsunamiAnimationRunning)
                    {
                        nextTurnButton.setDisable(false);
                    }
                }
            });
            earthquakeTransition.play();
        }
        else if (!active)
        {
            earthquakeAnimationStarted = false;
        }
    }

    // Aggiorna l'animazione dello tsunami in base allo stato dell'evento.
    private void updateTsunamiAnimation()
    {
        boolean tsunamiActive = controller.getActiveEventType() == EventType.TSUNAMI;

        if (tsunamiActive && !tsunamiAnimationStarted)
        {
            tsunamiAnimationStarted = true;
            startTsunamiAnimation();
        }
        else if (!tsunamiActive)
        {
            tsunamiAnimationStarted = false;
        }
    }

    // Avvia o interrompe il suono del boom economico.
    private void updateEconomicBoomSound()
    {
        boolean economicBoomActive = controller.getActiveEventType() == EventType.ECONOMIC_BOOM;

        if (economicBoomActive && !economicBoomSoundStarted)
        {
            economicBoomSoundStarted = true;
            soundManager.playEconomicBoomSound();
        }
        else if (!economicBoomActive)
        {
            economicBoomSoundStarted = false;
        }
    }

    // Avvia o interrompe il suono della crisi energetica.
    private void updateEnergyCrisisSound()
    {
        boolean energyCrisisActive = controller.getActiveEventType() == EventType.ENERGY_CRISIS;

        if (energyCrisisActive && !energyCrisisSoundStarted)
        {
            energyCrisisSoundStarted = true;
            soundManager.playEnergyCrisisSound();
        }
        else if (!energyCrisisActive)
        {
            energyCrisisSoundStarted = false;
        }
    }

    // Prepara e avvia la sequenza grafica dello tsunami.
    private void startTsunamiAnimation()
    {
        tsunamiAnimationRunning = true;
        nextTurnButton.setDisable(true);
        soundManager.playTsunamiSound();

        tsunamiDirection = controller.getActiveTsunamiDirection();

        tsunamiAdvancementLength = controller.getActiveTsunamiAdvancementLength();

        tsunamiCurrentStep = -1;

        var day = gridView.getDayNight();
        var wave = day.wave();
        wave.begin(tsunamiDirection, tsunamiAdvancementLength, gridView.getGridVisualWidth(),
                gridView.getGridVisualHeight(), day.getLighting().lights());
        gridView.prepareStadiumFlood(tsunamiDirection, tsunamiAdvancementLength);
        tsunamiTimer = new AnimationTimer()
        {
            @Override
            public void handle(long now)
            {
                try
                {
                    double fraction = wave.frameFraction(now);
                    double phase = wave.draw(fraction, day);
                    if (gridView.drawStadiumFlood(phase))
                    {
                        day.getCityLife().match.cancel();
                        soundManager.stopStadiumWave();
                    }
                    // Anche con un fotogramma in ritardo ogni fila viene raggiunta una volta sola.
                    while (tsunamiCurrentStep < tsunamiAdvancementLength && phase >= tsunamiCurrentStep + 2)
                    {
                        tsunamiCurrentStep++;
                        if (tsunamiCurrentStep > 0)
                            gridView.floodLine(wave.horizontal(), wave.line(tsunamiCurrentStep - 1));
                        if (tsunamiCurrentStep < tsunamiAdvancementLength)
                            day.harbor().wave(tsunamiDirection, wave.line(tsunamiCurrentStep), day.seconds());
                        startWaitingExplosionIfReady();
                    }
                    if (fraction >= 1)
                    {
                        stop();
                        clearTsunamiAnimation();
                    }
                }
                catch (RuntimeException error)
                {
                    recoverAnimation(error);
                }
            }
        };
        tsunamiTimer.start();
    }

    // Rimuove gli effetti dello tsunami e ripristina lo stato dell'animazione.
    private void clearTsunamiAnimation()
    {
        gridView.clearTsunami();
        var day = gridView.getDayNight();
        if (!controller.reconstructionLots().isEmpty())
            day.getCityLife().site.afterWave(day.seconds(), day.wave().horizontal());
        tsunamiTimer = null;
        tsunamiAnimationRunning = false;
        tsunamiCurrentStep = -1;
        tsunamiDirection = null;
        tsunamiAdvancementLength = 0;

        startWaitingExplosionIfReady();

        if (!explosionAnimationRunning && !missileAnimationRunning)
        {
            gridView.refresh();
            nextTurnButton.setDisable(false);
        }
    }

    // Aggiorna l'effetto visivo dell'attacco hacker in base all'evento attivo.
    private void updateHackerAttackAnimation()
    {
        boolean hackerAttackActive = controller.getActiveEventType() == EventType.HACKER_ATTACK;

        if (hackerAttackActive && !hackerAttackAnimationStarted)
        {
            hackerAttackAnimationStarted = true;
            startHackerAttackAnimation();
        }
        else if (!hackerAttackActive)
        {
            stopHackerCodeAnimation();
            hackerAttackAnimationStarted = false;
            hackerAttackPanel.setVisible(false);
            hackerAttackPanel.setOpacity(1.0);
        }
    }

    // Avvia l'effetto grafico dell'attacco hacker.
    private void startHackerAttackAnimation()
    {
        soundManager.playHackerAttackSound();
        hackerAttackPanel.setVisible(true);
        hackerAttackPanel.setOpacity(0.0);

        Timeline timeline = new Timeline(new KeyFrame(Duration.ZERO, new KeyValue(hackerAttackPanel.opacityProperty(),
                0.0)), new KeyFrame(Duration.millis(120), new KeyValue(hackerAttackPanel.opacityProperty(),
                1.0)), new KeyFrame(Duration.millis(240), new KeyValue(hackerAttackPanel.opacityProperty(),
                0.2)), new KeyFrame(Duration.millis(360), new KeyValue(hackerAttackPanel.opacityProperty(),
                1.0)), new KeyFrame(Duration.millis(500), new KeyValue(hackerAttackPanel.opacityProperty(),
                0.4)), new KeyFrame(Duration.millis(650), new KeyValue(hackerAttackPanel.opacityProperty(), 1.0)));

        timeline.play();
        startHackerCodeAnimation();
    }

    // Avvia l'aggiornamento periodico del testo binario dell'attacco hacker.
    private void startHackerCodeAnimation()
    {
        hackerCodeTimeline = new Timeline(new KeyFrame(Duration.millis(180),
                        new AnimationHandler()
                        {
                            // Genera e mostra un nuovo blocco di codice binario.
                            @Override
                            protected void run()
                            {
                                hackerBinaryCode.setText(generateBinaryCode());
                            }
                        }
                ));

        hackerCodeTimeline.setCycleCount(Timeline.INDEFINITE);
        hackerCodeTimeline.play();
    }

    // Interrompe l'aggiornamento periodico del codice binario.
    private void stopHackerCodeAnimation()
    {
        if (hackerCodeTimeline != null)
        {
            hackerCodeTimeline.stop();
            hackerCodeTimeline = null;
        }
    }

    // Genera il testo binario casuale utilizzato nell'animazione.
    private String generateBinaryCode()
    {
        StringBuilder code = new StringBuilder();

        for (int index = 0; index < 16; index++)
        {
            if (index == 8)
            {
                code.append(" ");
            }

            if (Math.random() < 0.5)
            {
                code.append("0");
            }
            else
            {
                code.append("1");
            }
        }

        return code.toString();
    }

    // Controlla se deve essere avviata una nuova animazione missilistica.
    private void updateMissileAnimation()
    {
        boolean missileActive = controller.getActiveEventType() == EventType.MISSILE_ATTACK;

        if (missileActive && !missileAnimationStarted)
        {
            missileAnimationStarted = true;
            startMissileAnimation();
        }
        else if (!missileActive && !missileAnimationRunning)
        {
            missileAnimationStarted = false;
        }
    }

    // Prepara e avvia il movimento del missile verso il bersaglio o lo scudo.
    private void startMissileAnimation()
    {
        missileTargetRow = controller.getActiveMissileTargetRow();

        missileTargetColumn = controller.getActiveMissileTargetColumn();

        if (missileTargetRow < 0 || missileTargetColumn < 0)
        {
            missileAnimationStarted = false;
            return;
        }

        missileIntercepted = controller.isActiveMissileIntercepted();

        missileAnimationRunning = true;
        nextTurnButton.setDisable(true);

        if (missileOverlayHost == null || missileOverlayHost.getScene() == null)
        {
            missileAnimationStarted = false;
            missileAnimationRunning = false;
            nextTurnButton.setDisable(false);
            return;
        }

        /*
         * Il bersaglio viene convertito dalla cella reale alle coordinate
         * dell'overlay sopra lo ScrollPane. Lo zoom della griglia non entra
         * quindi nella dimensione o nella traiettoria grafica del missile.
         */
        missileViewport.setMissileActive(true);
        positionMissileOverlayNodes();
        if (!missileIntercepted)
        {
            missilePlay = skippedPlay != null ? skippedPlay : currentPlay();
            if (missilePlay != null)
            {
                stadiumImpact = gridView.prepareStadiumImpact(missileTargetRow, missileTargetColumn);
                if (stadiumImpact != null && skippedPlay != null) stadiumImpact.hold(missilePlay);
            }
        }

        Point2D targetInScene = gridView.getCellCenterInScene(missileTargetRow, missileTargetColumn);

        Point2D targetInOverlay = missileOverlayHost.sceneToLocal(targetInScene);

        Point2D gridCenter = getRenderedGridCenterInOverlay();

        double targetX = targetInOverlay.getX() - gridCenter.getX();

        double targetY = targetInOverlay.getY() - gridCenter.getY();

        double[] startPosition = getRandomMissileStartPosition(targetX, targetY);

        double startX = startPosition[0];
        double startY = startPosition[1];

        double endX = targetX;
        double endY = targetY;

        if (missileIntercepted)
        {
            double[] interceptionPoint = getShieldIntersection(startX, startY, targetX, targetY);

            endX = interceptionPoint[0];
            endY = interceptionPoint[1];
        }

        double angle = Math.toDegrees(Math.atan2(endY - startY, endX - startX));

        double missileScale = getRenderedMapScale();
        missileNode.setScaleX(missileScale);
        missileNode.setScaleY(missileScale);
        missileNode.setOpacity(1.0);
        missileNode.setRotate(angle);
        missileNode.setVisible(true);

        missileTransition = new TranslateTransition(Duration.millis(MISSILE_FLIGHT_DURATION), missileNode);

        missileTransition.setFromX(startX);
        missileTransition.setFromY(startY);
        missileTransition.setToX(endX);
        missileTransition.setToY(endY);

        final double missileStartX = startX;
        final double missileStartY = startY;
        final double missileEndX = endX;
        final double missileEndY = endY;

        missileTransition.setOnFinished(
                new AnimationHandler()
                {
                    // Al termine del volo, avvia la deviazione oppure l'animazione dell'impatto.
                    @Override
                    protected void run()
                    {
                        missileTransition = null;

                        if (missileIntercepted)
                        {
                            startMissileDeflectionAnimation(missileStartX, missileStartY, missileEndX, missileEndY);
                        }
                        else
                        {
                            missileNode.setVisible(false);
                            startMissileImpactAnimation();
                        }
                    }
                }
        );

        soundManager.playMissileSound();
        missileTransition.play();
    }

    // Calcola una posizione iniziale casuale del missile rispetto al bersaglio.
    private double[] getRandomMissileStartPosition(double targetX, double targetY)
    {
        double[] radii = getMissileShieldRadii();
        double radiusX = radii[0];
        double radiusY = radii[1];
        double margin = MISSILE_START_MARGIN * getRenderedMapScale();

        // Le sei provenienze della vecchia 20x20, sempre oltre lo scudo.
        int startSide = random.nextInt(6);
        if (startSide == 0)
        {
            return new double[] {-radiusX - margin, -radiusY - margin};
        }
        if (startSide == 1)
        {
            return new double[] {radiusX + margin, -radiusY - margin};
        }
        if (startSide == 2)
        {
            return new double[] {-radiusX - margin, targetY};
        }
        if (startSide == 3)
        {
            return new double[] {radiusX + margin, targetY};
        }
        if (startSide == 4)
        {
            return new double[] {-radiusX - margin, radiusY + margin};
        }
        return new double[] {radiusX + margin, radiusY + margin};
    }

    // Trova il bordo della stessa superellisse disegnata sulla griglia.
    private double[] getShieldIntersection(double startX, double startY, double targetX, double targetY)
    {
        double[] radii = getMissileShieldRadii();

        double radiusX = radii[0];
        double radiusY = radii[1];

        double dx = targetX - startX;
        double dy = targetY - startY;

        double startValue = shieldEquation(startX, startY, radiusX, radiusY);

        double targetValue = shieldEquation(targetX, targetY, radiusX, radiusY);

        /*
         * Il caso normale e: partenza fuori (>1), bersaglio dentro (<=1).
         * Se per una configurazione futura non fosse cosi, evitiamo il
         * "finto impatto" quasi istantaneo e lasciamo arrivare il missile
         * verso il bersaglio invece di produrre una geometria instabile.
         */
        if (startValue <= 1.0 || targetValue > 1.0)
        {
            return new double[] {
                    targetX,
                    targetY
            };
        }

        double outside = 0.0;
        double inside = 1.0;

        for (int iteration = 0; iteration < 40; iteration++)
        {
            double middle = (outside + inside) / 2.0;
            double x = startX + dx * middle;
            double y = startY + dy * middle;

            if (shieldEquation(x, y, radiusX, radiusY) > 1.0)
            {
                outside = middle;
            }
            else
            {
                inside = middle;
            }
        }

        return new double[] {
                startX + dx * inside,
                startY + dy * inside
        };
    }

    // Anima il missile deviato dopo l'intercettazione dello scudo.
    private void startMissileDeflectionAnimation(double startX, double startY, double impactX, double impactY)
    {
        soundManager.playMissileShieldImpactSound();
        showMissileShieldImpact();

        double incomingX = impactX - startX;

        double incomingY = impactY - startY;

        double[] radii = getMissileShieldRadii();

        double radiusX = radii[0];
        double radiusY = radii[1];

        double normalX = Math.copySign(Math.pow(Math.abs(impactX / radiusX),
                MISSILE_SHIELD_ROUNDNESS - 1.0), impactX) / radiusX;

        double normalY = Math.copySign(Math.pow(Math.abs(impactY / radiusY),
                MISSILE_SHIELD_ROUNDNESS - 1.0), impactY) / radiusY;

        double normalLength = Math.sqrt(normalX * normalX + normalY * normalY);

        if (normalLength == 0)
        {
            normalLength = 1;
        }

        normalX /= normalLength;
        normalY /= normalLength;

        double dot = incomingX * normalX + incomingY * normalY;

        double reflectedX = incomingX - 2.0 * dot * normalX;

        double reflectedY = incomingY - 2.0 * dot * normalY;

        double reflectedLength = Math.sqrt(reflectedX * reflectedX + reflectedY * reflectedY);

        if (reflectedLength == 0)
        {
            reflectedLength = 1;
        }

        reflectedX /= reflectedLength;
        reflectedY /= reflectedLength;

        double bounceDistance = Math.max(140 * getRenderedMapScale(), Math.min(radiusX, radiusY) * 0.35);

        double downwardFall = Math.max(55 * getRenderedMapScale(), radiusY * 0.10);

        double bounceX = impactX + reflectedX * bounceDistance;

        double bounceY = impactY + reflectedY * bounceDistance + downwardFall;

        missileNode.setRotate(Math.toDegrees(Math.atan2(bounceY - impactY, bounceX - impactX)));

        TranslateTransition bounce = new TranslateTransition(Duration.millis(MISSILE_DEFLECTION_DURATION), missileNode);

        bounce.setFromX(impactX);
        bounce.setFromY(impactY);
        bounce.setToX(bounceX);
        bounce.setToY(bounceY);

        FadeTransition fade = new FadeTransition(Duration.millis(MISSILE_DEFLECTION_DURATION), missileNode);

        fade.setFromValue(1.0);
        fade.setToValue(0.0);

        RotateTransition spin = new RotateTransition(Duration.millis(MISSILE_DEFLECTION_DURATION), missileNode);

        spin.setByAngle(150);

        missileDeflectionTransition = new ParallelTransition(bounce, fade, spin);

        missileDeflectionTransition.setOnFinished(
                new AnimationHandler()
                {
                    // Nasconde il missile deviato e conclude l'animazione.
                    @Override
                    protected void run()
                    {
                        missileDeflectionTransition = null;
                        missileNode.setVisible(false);
                        missileNode.setOpacity(1.0);
                        finishMissileAnimation();
                    }
                }
        );

        missileDeflectionTransition.play();
    }

    // Mostra l'effetto grafico dell'impatto contro lo scudo.
    private void showMissileShieldImpact()
    {
        updateMissileShieldGeometry();
        updateMissileShieldClip();

        if (missileShieldTimeline != null)
        {
            missileShieldTimeline.stop();
        }

        missileShieldNode.setVisible(true);
        missileShieldNode.setOpacity(0.0);

        missileShieldTimeline = new Timeline(new KeyFrame(Duration.ZERO, new KeyValue(missileShieldNode
                .opacityProperty(), 0.0)), new KeyFrame(Duration.millis(90), new KeyValue(missileShieldNode
                .opacityProperty(), 0.86)), new KeyFrame(Duration.millis(310), new KeyValue(missileShieldNode
                .opacityProperty(), 0.48)), new KeyFrame(Duration.millis(MISSILE_SHIELD_VISIBLE_DURATION),
                new KeyValue(missileShieldNode.opacityProperty(), 0.0)));

        missileShieldTimeline.setOnFinished(
                new AnimationHandler()
                {
                    // Nasconde lo scudo dopo l'effetto di intercettazione.
                    @Override
                    protected void run()
                    {
                        missileShieldNode.setVisible(false);
                        missileShieldTimeline = null;
                    }
                }
        );

        missileShieldTimeline.play();
    }

    private void endStadiumMatch(StadiumImpact.Play play)
    {
        stadiumImpact.strike(play);
        if (controller.matchCalendar().matchTime() >= 0) controller.matchCalendar().skipMatch();
        gridView.getDayNight().getCityLife().match.cancel();
        soundManager.stopStadiumWave();
    }

    // Avvia la sequenza grafica dell'impatto del missile sulla griglia.
    private void startMissileImpactAnimation()
    {
        if (stadiumImpact != null)
        {
            var play = currentPlay();
            endStadiumMatch(play != null ? play : missilePlay);
        }
        soundManager.playMissileGridImpactSound();
        gridView.clearExplosion();

        playBlast(new ExplosionInfo(missileTargetRow, missileTargetColumn, 1),
                MISSILE_IMPACT_DELAY, MISSILE_IMPACT_DURATION, this::finishMissileAnimation);
    }

    // Ripristina lo stato grafico e conclude l'animazione del missile.
    private void finishMissileAnimation()
    {
        gridView.clearExplosion();
        missileAnimationRunning = false;
        missileIntercepted = false;
        missileTargetRow = -1;
        missileTargetColumn = -1;

        startWaitingExplosionIfReady();
        if (!explosionAnimationRunning) missileViewport.setMissileActive(false);

        if (!explosionAnimationRunning && !tsunamiAnimationRunning)
        {
            gridView.refresh();
            nextTurnButton.setDisable(false);
        }
    }

    // Aggiorna la gestione delle esplosioni da visualizzare.
    private void updateExplosionAnimation()
    {
        List<ExplosionInfo> newExplosions = controller.consumeExplosions();

        for (ExplosionInfo explosion : newExplosions)
        {
            /* Invasione nemica temporaneamente disattivata.
            // Le esplosioni legate all'invasione hanno già un istante preciso nell'animazione.
            if (lastInvasion == null || lastInvasion.blasts().stream().noneMatch(blast -> blast.explosion() == explosion))
            {
                pendingExplosions.offer(explosion);
            }
            */
            if (explosion.stadiumHit() != null)
            {
                gridView.waitForStadiumWave(explosion.stadiumHit());
                nuclearPlay = skippedPlay != null ? skippedPlay : currentPlay();
            }
            gridView.getDayNight().harbor().prepareBlast(explosion);
            pendingExplosions.offer(explosion);
        }

        startWaitingExplosionIfReady();
    }

    // Avvia un'esplosione in attesa quando le animazioni precedenti lo consentono.
    private void startWaitingExplosionIfReady()
    {
        if (explosionAnimationRunning || missileAnimationRunning
                // || earthquakeAnimationRunning || isInvasionAnimationRunning() || pendingExplosions.isEmpty())
                || earthquakeAnimationRunning || pendingExplosions.isEmpty())
        {
            return;
        }

        if (!tsunamiAnimationRunning)
        {
            startNextExplosionAnimation();
            return;
        }

        ExplosionInfo readyExplosion = null;

        for (ExplosionInfo explosion : pendingExplosions)
        {
            int requiredStep = getExplosionStartStep(explosion);

            if (requiredStep < 0 || tsunamiCurrentStep >= requiredStep)
            {
                readyExplosion = explosion;
                break;
            }
        }

        if (readyExplosion == null)
        {
            return;
        }

        pendingExplosions.remove(readyExplosion);
        startExplosionAnimation(readyExplosion);
    }

    // Determina il passo dell'animazione in cui può iniziare l'esplosione.
    private int getExplosionStartStep(ExplosionInfo explosion)
    {
        int plantStep;

        if ("UP".equals(tsunamiDirection))
        {
            plantStep = explosion.getRow();
        }
        else if ("DOWN".equals(tsunamiDirection))
        {
            plantStep = controller.getNumberOfRows() - 1 - explosion.getRow();
        }
        else if ("LEFT".equals(tsunamiDirection))
        {
            plantStep = explosion.getColumn();
        }
        else if ("RIGHT".equals(tsunamiDirection))
        {
            plantStep = controller.getNumberOfColumns() - 1 - explosion.getColumn();
        }
        else
        {
            return -1;
        }

        if (plantStep < 0 || plantStep >= tsunamiAdvancementLength)
        {
            return -1;
        }

        return plantStep + 1;
    }

    // Preleva la prossima esplosione in coda e ne avvia l'animazione.
    private void startNextExplosionAnimation()
    {
        ExplosionInfo explosion = pendingExplosions.poll();

        if (explosion == null)
        {
            return;
        }

        startExplosionAnimation(explosion);
    }

    // Crea e avvia la sequenza di espansione grafica dell'esplosione.
    private void startExplosionAnimation(ExplosionInfo explosion)
    {
        explosionAnimationRunning = true;
        nextTurnButton.setDisable(true);
        gridView.clearExplosion();

        if (explosion.isNuclear()) soundManager.quietBeforeBlast(BlastView.CHARGE_MS);

        int duration = (explosion.getRadius() + 2) * EXPLOSION_RING_DELAY;
        playBlast(explosion, EXPLOSION_RING_DELAY, duration, this::finishExplosionAnimation);
    }

    // Il missile e le centrali in catena condividono una sola animazione alla volta.
    private void playBlast(ExplosionInfo hit, int delay, int duration, Runnable finish)
    {
        var target = hit.stadiumHit();
        int contact = target == null ? 0 : target.ring()*delay;
        int total = target == null && stadiumImpact == null ? duration
                : Math.max(duration, contact + StadiumImpact.DURATION);
        blast = new BlastView(hit, delay, duration);
        if (missileOverlayHost != null) missileOverlayHost.getChildren().add(blast);
        blastTransition = new Transition()
        {
            private boolean collapsed;
            private boolean awaitingBoom = hit.isNuclear();

            {
                setCycleDuration(Duration.millis(total));
                setInterpolator(Interpolator.LINEAR);
            }

            @Override
            protected void interpolate(double fraction)
            {
                try
                {
                    double elapsed = fraction * total;
                    if (awaitingBoom && elapsed >= BlastView.CHARGE_MS)
                    {
                        awaitingBoom = false;
                        startNuclearExplosionAudio();
                    }
                    if (elapsed <= duration || blast.getOpacity() > 0)
                    {
                        if (missileViewport != null) blast.align(missileViewport, gridView);
                        blast.advance(Math.min(1, elapsed/duration), radius -> {
                            if (hit.isNuclear())
                            {
                                DayNightView day = gridView.getDayNight();
                                day.harbor().blastRing(hit, radius, day.seconds());
                                if (target != null && radius == target.ring())
                                {
                                    // Dopo il crollo la vista non ha più un campo su cui leggere i giocatori.
                                    var play = currentPlay();
                                    stadiumImpact = gridView.startNuclearCollapse(hit);
                                    endStadiumMatch(play != null ? play : nuclearPlay);
                                    nuclearPlay = null;
                                    collapsed = true;
                                }
                            }
                            gridView.showExplosionRing(hit.getRow(), hit.getColumn(), radius, hit.getRadius());
                        });
                    }
                    if (stadiumImpact != null)
                    {
                        if (!collapsed && elapsed >= 3450)
                        {
                            gridView.collapseStadium();
                            collapsed = true;
                        }
                        stadiumImpact.draw((elapsed-contact)/1000);
                    }
                }
                catch (RuntimeException error)
                {
                    recoverAnimation(error);
                }
            }
        };
        blastTransition.setOnFinished(new AnimationHandler()
        {
            @Override
            protected void run()
            {
                clearBlast();
                finish.run();
            }
        });
        blastTransition.play();
    }

    private void clearBlast()
    {
        gridView.clearStadiumImpact();
        stadiumImpact = null;
        missilePlay = null;
        if (blastTransition != null) blastTransition.stop();
        if (blast != null && blast.getParent() instanceof StackPane host)
            host.getChildren().remove(blast);
        blastTransition = null;
        blast = null;
    }

    // Riproduce l'audio dell'esplosione nucleare attenuando temporaneamente gli altri effetti.
    private void startNuclearExplosionAudio()
    {
        if (nuclearAudioDuckTransition != null)
        {
            nuclearAudioDuckTransition.stop();
        }

        soundManager.duckLongEventSoundsForNuclearExplosion();

        soundManager.playNuclearExplosionSound();

        nuclearAudioDuckTransition = new PauseTransition(Duration.millis(1800));

        nuclearAudioDuckTransition.setOnFinished(
                new AnimationHandler()
                {
                    // Ripristina il volume degli effetti sonori dopo l'esplosione nucleare.
                    @Override
                    protected void run()
                    {
                        soundManager.restoreLongEventSoundsAfterNuclearExplosion();

                        nuclearAudioDuckTransition = null;
                    }
                }
        );

        nuclearAudioDuckTransition.play();
    }

    // Rimuove gli effetti dell'esplosione e gestisce le successive animazioni in attesa.
    private void finishExplosionAnimation()
    {
        gridView.clearExplosion();
        explosionAnimationRunning = false;

        if (!pendingExplosions.isEmpty())
        {
            startWaitingExplosionIfReady();
        }

        if (!explosionAnimationRunning)
        {
            if (!missileAnimationRunning && missileViewport != null) missileViewport.setMissileActive(false);
            if (!tsunamiAnimationRunning) gridView.refresh();

            if (!tsunamiAnimationRunning && !missileAnimationRunning)
            {
                nextTurnButton.setDisable(false);
            }
        }
    }

    // Indica se l'animazione dello tsunami è in corso.
    public boolean isTsunamiAnimationRunning()
    {
        return tsunamiAnimationRunning;
    }

    // Indica se l'animazione del terremoto è in corso.
    public boolean isEarthquakeAnimationRunning()
    {
        return earthquakeAnimationRunning;
    }

    // Indica se l'animazione del missile è in corso.
    public boolean isMissileAnimationRunning()
    {
        return missileAnimationRunning;
    }

    // Indica se l'animazione di un'esplosione è in corso.
    public boolean isExplosionAnimationRunning()
    {
        return explosionAnimationRunning;
    }

    // Restituisce il pannello grafico dell'attacco hacker.
    public VBox getHackerAttackPanel()
    {
        return hackerAttackPanel;
    }

    // Restituisce il nodo grafico del missile.
    public Group getMissileNode()
    {
        return missileNode;
    }

    // Restituisce il nodo grafico dello scudo antimissile.
    public Group getMissileShieldNode()
    {
        return missileShieldNode;
    }

    // Interrompe le animazioni e gli effetti sonori gestiti dalla vista.
    public void stop()
    {
        /* Invasione nemica temporaneamente disattivata.
        if (invasionTransition != null)
        {
            invasionTransition.stop();
            invasionTransition = null;
        }
        gridView.clearInvasion();
        */
        if (earthquakeTransition != null)
        {
            earthquakeTransition.stop();
            earthquakeTransition = null;
        }
        gridView.clearEarthquake();
        earthquakeAnimationRunning = false;
        earthquakeAnimationStarted = false;
        if (tsunamiTimer != null)
        {
            tsunamiTimer.stop();
            tsunamiTimer = null;
        }

        if (missileTransition != null)
        {
            missileTransition.stop();
            missileTransition = null;
        }

        clearBlast();

        if (missileShieldTimeline != null)
        {
            missileShieldTimeline.stop();
            missileShieldTimeline = null;
        }

        if (missileDeflectionTransition != null)
        {
            missileDeflectionTransition.stop();
            missileDeflectionTransition = null;
        }

        if (nuclearAudioDuckTransition != null)
        {
            nuclearAudioDuckTransition.stop();
            nuclearAudioDuckTransition = null;
        }

        stopHackerCodeAnimation();
        fireSoundPlaying = false;

        pendingExplosions.clear();
        gridView.waitForStadiumWave(null);
        nuclearPlay = null;
        gridView.getDayNight().harbor().clearBlasts();
        gridView.clearExplosion();
        gridView.clearTsunami();

        tsunamiAnimationRunning = false;
        tsunamiAnimationStarted = false;
        economicBoomSoundStarted = false;
        hackerAttackAnimationStarted = false;
        missileAnimationRunning = false;
        if (missileViewport != null) missileViewport.setMissileActive(false);
        missileAnimationStarted = false;
        missileIntercepted = false;
        explosionAnimationRunning = false;
        tsunamiCurrentStep = -1;
        tsunamiDirection = null;
        tsunamiAdvancementLength = 0;
        missileTargetRow = -1;
        missileTargetColumn = -1;

        missileNode.setVisible(false);
        missileNode.setOpacity(1.0);
        missileNode.setTranslateX(0);
        missileNode.setTranslateY(0);

        missileShieldNode.setVisible(false);
        missileShieldNode.setOpacity(0.0);

        nextTurnButton.setDisable(false);
        hackerAttackPanel.setVisible(false);

        soundManager.stopEarthquakeSound();
        soundManager.restoreLongEventSoundsAfterNuclearExplosion();
        soundManager.stopTsunamiSound();
        soundManager.stopFireSound();
    }
}
