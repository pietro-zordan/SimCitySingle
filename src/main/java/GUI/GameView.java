package GUI;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import Events.EventType;
import audio.SoundManager;
import controller.Controller;
import controller.GameObserver;
import javafx.animation.PauseTransition;
import javafx.animation.AnimationTimer;
import util.PerformanceMonitor;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.concurrent.WorkerStateEvent;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.beans.binding.BooleanExpression;
import javafx.scene.control.Button;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import model.Achievement;
import model.ConstructionType;
import model.FreemasonryChoice;
import policies.PolicyType;
import progress.ProgressManager;

// La classe GameView rappresenta la schermata principale del gioco e implementa GameObserver per reagire ai cambiamenti del modello.
// Assembla tutte le sotto-viste (griglia, statistiche, grafici, barra costruzioni, animazioni) e gestisce la pulsantiera di controllo.
public final class GameView implements GameObserver
{
    private final Controller controller;
    private final GameNavigation navigation;
    private final ProgressManager progressManager;
    private final SoundManager soundManager;
    private final AchievementNotificationView achievementNotificationView;
    private final Runnable achievementSaveAction;
    private final String saveFilePath;
    private final GridView gridView;
    private MapViewport mapViewport;
    private SeaView sea;
    private NewsHelicopter news;
    private final CasinoEvents specialEvents = new CasinoEvents();
    private boolean monsterKeyHeld;
    private boolean roadKeyHeld;
    private boolean matchKeyHeld;
    private boolean happinessKeyHeld;
    private boolean budgetKeyHeld;
    private final ChartView chartView;
    private final GameStatusView statusView;
    private final ConstructionToolbarView constructionToolbarView;
    private final LoanView loanView;
    private final EventAnimationView eventAnimationView;
    private final MailboxView mailboxView;
    private UfoEncounterView ufoEncounterView;
    private final GameOverView gameOverView;
    private final FreemasonryInvitationView invitationView;
    private final RaEyeView raEyeView = new RaEyeView();
    private final ExecutorService tickExecutor =
            Executors.newSingleThreadExecutor(new ThreadFactory()
            {
                // Crea il thread in background dedicato all'avanzamento dei tick.
                @Override
                public Thread newThread(Runnable runnable)
                {
                    Thread thread = new Thread(runnable, "simcity-tick");
                    thread.setDaemon(true);
                    return thread;
                }
            });
    private BorderPane gameRoot;

    private final Label toast = new Label();
    private final PauseTransition toastHidePause = new PauseTransition(Duration.seconds(4));

    private final Button nextTurnButton = new Button("Next Tick");

    private final Button tsunamiInsuranceButton = new Button("Tsunami insurance");

    private final Label tsunamiInsuranceInfoLabel = new Label();

    private final Button confirmTsunamiInsuranceButton = new Button("Apply insurance");

    private final Button cancelTsunamiInsuranceButton = new Button("Cancel");

    private final HBox tsunamiInsuranceActions = new HBox(5,
            confirmTsunamiInsuranceButton, cancelTsunamiInsuranceButton);

    private final VBox tsunamiInsuranceBox = new VBox(5, tsunamiInsuranceInfoLabel, tsunamiInsuranceActions);

    private final Label nuclearFireProtectionInfoLabel = new Label();
    private final Button confirmNuclearFireProtectionButton = new Button("Apply protection");
    private final Button cancelNuclearFireProtectionButton = new Button("Not now");
    private final HBox nuclearFireProtectionActions = new HBox(5,
            confirmNuclearFireProtectionButton, cancelNuclearFireProtectionButton);
    private final VBox nuclearFireProtectionBox = new VBox(5,
            nuclearFireProtectionInfoLabel, nuclearFireProtectionActions);

    private int dismissedNuclearProtectionCount = -1;

    private final MissileDefenseView missileDefenseView;

    private final Button demolitionButton = new Button("Demolish");

    private final Scene scene;
    private boolean observerRegistered;
    private volatile boolean closed;
    private boolean defeatSoundPlayed;
    private volatile boolean tickInProgress;
    private final TickGate tickGate = new TickGate();
    private final PauseTransition tickHold = new PauseTransition(Duration.millis(600));
    private boolean longPressHandled;
    private int messagesBeforeTick;
    private final PauseTransition coastalDemo = new PauseTransition(Duration.seconds(3));
    private final PauseTransition tickCooldown = new PauseTransition(Duration.millis(TickGate.COOLDOWN_MILLIS));
    private final AtomicBoolean refreshScheduled = new AtomicBoolean(false);
    private AnimationTimer performanceTimer;

    // Inizializza la vista di gioco istanziando le sotto-viste, configurando i componenti di controllo e registrandosi come observer.
    public GameView(Controller controller, GameNavigation navigation, ProgressManager progressManager,
            String saveFilePath, SoundManager soundManager, Runnable achievementSaveAction)
    {
        if (controller == null || navigation == null || progressManager == null
                || saveFilePath == null || soundManager == null || achievementSaveAction == null)
        {
            throw new IllegalArgumentException("Game view dependencies cannot be null");
        }

        this.controller = controller;
        this.navigation = navigation;
        gameOverView = new GameOverView(navigation);
        this.progressManager = progressManager;
        this.saveFilePath = saveFilePath;
        this.soundManager = soundManager;
        achievementNotificationView = new AchievementNotificationView(soundManager);
        this.achievementSaveAction = achievementSaveAction;

        configureToast();
        configureNextTurnButton();

        loanView = new LoanView(controller, new Consumer<String>()
        {
            // Mostra i messaggi del pannello di difesa come notifiche temporanee.
            @Override
            public void accept(String message)
            {
                showToast(message);
            }
        });

        configureTsunamiInsuranceButton();
        configureNuclearFireProtection();
        missileDefenseView = new MissileDefenseView(controller, this::showToast, soundManager::playShieldCharge);

        gridView = new GridView(controller,
                new Consumer<String>()
                {
                    // Mostra gli esiti delle interazioni con la griglia.
                    @Override
                    public void accept(String message)
                    {
                        showToast(message);
                    }
                },
                new Runnable()
                {
                    // Riproduce il suono della demolizione.
                    @Override
                    public void run()
                    {
                        soundManager.playDemolitionSound();
                    }
                },
                new Runnable()
                {
                    // Riproduce il suono del piazzamento.
                    @Override
                    public void run()
                    {
                        soundManager.playPlacementSound();
                    }
                },
                new Runnable()
                {
                    // Riproduce il suono dell'espansione della griglia.
                    @Override
                    public void run()
                    {
                        soundManager.playGridExpansionSound();
                    }
                }
        );

        configureDemolitionButton();

        chartView = new ChartView(controller);
        statusView = new GameStatusView(controller, raEyeView);

        constructionToolbarView = new ConstructionToolbarView(controller, gridView::setSelectedType,
                gridView::selectRoad);

        gridView.getDayNight().parkDryness.addListener((property, oldValue, dry) ->
                constructionToolbarView.refreshPark(dry.doubleValue()));

        eventAnimationView = new EventAnimationView(controller, gridView, nextTurnButton, soundManager);

        mailboxView = new MailboxView(controller.getMailbox(), soundManager);
        mailboxView.setBetting(controller);
        gridView.getDayNight().onClock = this::onClock;

        invitationView = new FreemasonryInvitationView(
                new Consumer<FreemasonryChoice>()
                {
                    // Registra la scelta relativa alla loggia e aggiorna la relativa icona.
                    @Override
                    public void accept(FreemasonryChoice choice)
                    {
                        if (controller.chooseFreemasonry(choice))
                        {
                            raEyeView.refresh(controller.getFreemasonryChoice());
                        }
                    }
                },
                new Runnable()
                {
                    // Ripristina l'interattività della schermata dopo la chiusura dell'invito, salvo fine partita.
                    @Override
                    public void run()
                    {
                        gameRoot.setDisable(controller.isGameOver());
                    }
                }
        );

        scene = createScene();

        initializeDisplayedState();

        controller.addObserver(this);
        observerRegistered = true;
        startPerformanceMonitoring();
    }

    // Il profiler è opzionale: la partita normale non avvia un timer aggiuntivo.
    private void startPerformanceMonitoring()
    {
        if (PerformanceMonitor.isEnabled())
        {
            PerformanceMonitor.resetPulses();
            performanceTimer = new AnimationTimer()
            {
                // Registra gli impulsi del thread grafico.
                @Override
                public void handle(long now)
                {
                    PerformanceMonitor.pulse(now);
                }
            };
            performanceTimer.start();
        }
    }

    // Configura lo stile grafico e lo stato iniziale dell'etichetta toast usata per le notifiche temporanee.
    private void configureToast()
    {
        toast.setStyle(
                "-fx-background-color: rgba(0,0,0,0.75);"
                        + "-fx-text-fill: white;"
                        + "-fx-padding: 5 16;"
                        + "-fx-background-radius: 8;"
                        + "-fx-font-size: 14px;"
        );

        toast.setWrapText(true);
        toast.setTextAlignment(TextAlignment.CENTER);
        toast.setAlignment(Pos.CENTER);
        toast.setVisible(false);
        toast.setMouseTransparent(true);

        toastHidePause.setOnFinished(
                new EventHandler<ActionEvent>()
                {
                    // Nasconde la notifica temporanea alla scadenza.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        toast.setVisible(false);
                    }
                }
        );
    }

    // Configura le dimensioni e il click sul pulsante di avanzamento del turno.
    private void configureNextTurnButton()
    {
        tickCooldown.setOnFinished(event ->
        {
            int remaining = tickGate.finishCooldown();
            if (!closed && !eventAnimationView.isTsunamiAnimationRunning()
                    && !eventAnimationView.isEarthquakeAnimationRunning()
                    && !eventAnimationView.isMissileAnimationRunning()
                    && !eventAnimationView.isExplosionAnimationRunning())
            {
                nextTurnButton.setDisable(false);
                if (remaining > 0 && canContinueTicks()) advanceTickInBackground(remaining);
            }
        });
        nextTurnButton.setMaxWidth(Double.MAX_VALUE);
        nextTurnButton.setFocusTraversable(false);
        nextTurnButton.setStyle("-fx-focus-color: transparent;" + "-fx-faint-focus-color: transparent;");
        nextTurnButton.setTooltip(new Tooltip("Click for one tick. Hold for up to five ticks, stopping at events."));
        nextTurnButton.setOnAction(event -> advanceTickInBackground(1));
        nextTurnButton.addEventFilter(MouseEvent.MOUSE_PRESSED, event ->
        {
            if (event.getButton() != MouseButton.PRIMARY) return;
            longPressHandled = false;
            tickHold.playFromStart();
        });
        nextTurnButton.addEventFilter(MouseEvent.MOUSE_RELEASED, event ->
        {
            if (event.getButton() != MouseButton.PRIMARY) return;
            tickHold.stop();
            if (longPressHandled) nextTurnButton.disarm();
        });
        nextTurnButton.setOnMouseExited(event -> tickHold.stop());
        tickHold.setOnFinished(event ->
        {
            if (closed || !nextTurnButton.isArmed() || nextTurnButton.isDisabled()) return;
            longPressHandled = true;
            // Impedisce al rilascio del mouse di aggiungere un sesto turno.
            nextTurnButton.disarm();
            gridView.cancelDemolition();
            advanceTickInBackground(TickGate.LONG_PRESS_TICKS);
        });
    }

    private boolean matchInProgress()
    {
        return controller.matchCalendar().matchTime() >= 0 && gridView.getDayNight().getCityLife().match.hasOpenStadium();
    }

    // Controlla di nuovo al termine della pausa: la mappa può cambiare anche tra due tick.
    private boolean canContinueTicks()
    {
        return canInteract() && !sea.isVisible() && controller.getActiveEventType() == null
                && !controller.hasPendingExplosions() && !fireResponseActive() && !matchInProgress()
                && controller.getMailbox().getMessageCount() == messagesBeforeTick;
    }

    // Il dialogo si apre prima di occupare il turno. Chiudendolo si torna alla stessa azione.
    private void confirmMatchSkip()
    {
        var day = gridView.getDayNight();
        ButtonType watch = new ButtonType("Keep watching", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType skip = new ButtonType("Next Tick", ButtonBar.ButtonData.YES);
        var dialog = new Alert(Alert.AlertType.WARNING,
                "If you press Next Tick, you’ll miss the rest of the match.", watch, skip);
        dialog.initOwner(nextTurnButton.getScene().getWindow());
        dialog.setTitle("Match in progress");
        dialog.setHeaderText("Warning");
        dialog.setOnHidden(event ->
        {
            boolean advance = !closed && dialog.getResult() == skip;
            if (advance) eventAnimationView.rememberMatch();
            day.resumeAfterTickChoice(advance);
            if (advance)
            {
                onClock();
                advanceTickInBackground(1);
            }
        });
        day.pauseForTickChoice();
        dialog.show();
    }

    // Il modello lavora su un solo thread; durante il calcolo la GUI non puo modificarlo.
    private void advanceTickInBackground(int ticks)
    {
        if (closed || tickInProgress || sea.isVisible() || gameRoot.isDisabled() || nextTurnButton.isDisabled()
                || blockingAnimation() || controller.isGameOver() || controller.isFreemasonryInvitationPending()
                || tickGate.isBusy())
        {
            return;
        }
        if (matchInProgress())
        {
            confirmMatchSkip();
            return;
        }
        messagesBeforeTick = controller.getMailbox().getMessageCount();
        // Durante un evento già in corso ogni pressione mantiene il passo singolo.
        if (ticks > 1 && !canContinueTicks()) ticks = 1;
        if (!tickGate.tryStart(ticks)) return;

        final Controller.TickCheckpoint checkpoint;
        try
        {
            checkpoint = controller.createTickCheckpoint();
        }
        catch (RuntimeException error)
        {
            tickGate.finishCooldown();
            eventAnimationView.forgetMatch();
            showToast("Unable to prepare tick: " + error.getMessage());
            return;
        }

        tickInProgress = true;
        nextTurnButton.setDisable(true);
        // Il filtro della scena blocca anche i comandi da tastiera durante il calcolo.
        // Disabilitare tutta la gerarchia qui costringerebbe JavaFX a ricalcolare ogni controllo.
        gameRoot.setMouseTransparent(true);

        Task<Boolean> tickTask = new Task<Boolean>()
        {
            // Fa avanzare la simulazione di un tick nel thread dedicato.
            @Override
            protected Boolean call()
            {
                long started = PerformanceMonitor.start();
                try
                {
                    return controller.updateOfOneTick();
                }
                finally
                {
                    PerformanceMonitor.end("Tick: totale modello e controller", started);
                }
            }
        };

        tickTask.setOnSucceeded(
                new EventHandler<WorkerStateEvent>()
                {
                    // Gestisce il completamento corretto del tick.
                    @Override
                    public void handle(WorkerStateEvent event)
                    {
                        finishTick(tickTask.getValue());
                    }
                }
        );
        tickTask.setOnFailed(
                new EventHandler<WorkerStateEvent>()
                {
                    // Gestisce l'errore verificatosi durante il tick.
                    @Override
                    public void handle(WorkerStateEvent event)
                    {
                        failTick(tickTask.getException(), checkpoint);
                    }
                }
        );

        try
        {
            tickExecutor.execute(tickTask);
        }
        catch (RuntimeException error)
        {
            failTick(error, checkpoint);
        }
    }

    // Aggiorna la GUI e riabilita i comandi quando il modello ha finito.
    private void finishTick(boolean criminalActivityCreated)
    {
        tickInProgress = false;
        if (closed)
        {
            return;
        }

        try
        {
            syncRain();
            showTickFeedback(criminalActivityCreated);
            if (controller.getCurrentTick() == 508 && controller.isUfoScheduled())
            {
                // Arresta anche l'eventuale animazione iniziata prima
                // dei cinque turni riservati all'avvistamento.
                eventAnimationView.stop();
            }
            refreshScheduled.set(false);
            updateDisplayedState();
            // L'incontro si avvia solo avanzando al tick 510, non ricaricando
            // una partita già salvata su quel numero di tick.
            if (controller.getCurrentTick() == 510 && controller.isUfoScheduled())
            {
                closeSea();
            }
            ufoEncounterView.playIfNeeded();
            if (controller.seaMonsterThisTick() && canInteract() && !eventNeedsMap() && !fireResponseActive())
            {
                sea.startEncounter();
                controller.registerSeaMonsterEncounter();
            }
            if (!canContinueTicks() || criminalActivityCreated || controller.wasTerroristicGroupCreated()
                    || controller.didBlackoutOccurThisTick() || controller.wasTsunamiReconstructionCompletedThisTick()
                    || controller.getRemovedCriminalActivities() > 0 || controller.getRemovedTerroristicGroups() > 0)
                tickGate.cancelSequence();
        }
        finally
        {
            releaseTickControls();
        }
    }

    // Il controller può essere stato modificato solo in parte: non riabilitare la vecchia vista.
    private void failTick(Throwable error, Controller.TickCheckpoint checkpoint)
    {
        if (closed) return;
        System.err.println("Unable to advance tick:");
        error.printStackTrace();
        navigation.recoverFailedTick(checkpoint);
    }

    // Non si accodano click: il turno successivo aspetta anche un breve intervallo grafico.
    private void releaseTickControls()
    {
        eventAnimationView.forgetMatch();
        gameRoot.setMouseTransparent(false);
        gameRoot.setDisable(controller.isGameOver() || controller.isFreemasonryInvitationPending());
        nextTurnButton.setDisable(true);
        tickCooldown.playFromStart();
        clearControlFocus();
    }

    private boolean blockingAnimation()
    {
        return eventAnimationView.isTsunamiAnimationRunning()
                || eventAnimationView.isEarthquakeAnimationRunning()
                || eventAnimationView.isMissileAnimationRunning()
                || eventAnimationView.isExplosionAnimationRunning()
                || (ufoEncounterView != null && ufoEncounterView.getView().isVisible());
    }

    // Sposta il focus dai controlli alla schermata di gioco.
    private void clearControlFocus()
    {
        Platform.runLater(new Runnable()
        {
            // Assegna il focus alla schermata se è ancora aperta e abilitata.
            @Override
            public void run()
            {
                if (!closed && gameRoot != null && !gameRoot.isDisabled())
                {
                    gameRoot.requestFocus();
                }
            }
        });
    }

    // Riproduce i suoni e mostra le notifiche del turno sul thread JavaFX.
    private void showTickFeedback(boolean criminalActivityCreated)
    {
        if (!controller.isGameOver())
        {
            soundManager.playTickAdvanceSound();

            if (controller.didBlackoutOccurThisTick() && controller.getActiveEventType() != EventType.ENERGY_CRISIS)
            {
                soundManager.playBlackoutSound();
            }
        }

        showInvitationIfNeeded();

        int militaryRemovals = controller.getRemovedTerroristicGroupsByMilitary();

        int policeTerroristRemovals = controller.getRemovedTerroristicGroups() - militaryRemovals;

        if (controller.isActiveMissileIntercepted())
        {
            showToast("Missile intercepted! Missile Defense: " + controller.getMissileDefenseHitsRemaining() + "/3");
        }
        else if (controller.wasTsunamiReconstructionCompletedThisTick())
        {
            showToast("Insurance reconstruction completed!");
        }
        else if (militaryRemovals > 0)
        {
            String groupText = militaryRemovals == 1 ? " terrorist group!" : " terrorist groups!";

            showToast("Military base eliminated " + militaryRemovals + groupText, true);
        }
        else if (controller.wasTerroristicGroupCreated())
        {
            showToast("Warning: a terrorist group has appeared!", true);
        }
        else if (policeTerroristRemovals > 0 && controller.getRemovedCriminalActivities() > 0)
        {
            showToast("Criminal activity and terrorist group eliminated by the police!", true);
        }
        else if (policeTerroristRemovals > 0)
        {
            showToast("Terrorist group eliminated by the police!", true);
        }
        else if (controller.getRemovedCriminalActivities() > 0)
        {
            showToast("Criminal activity eliminated by the police!", true);
        }
        else if (criminalActivityCreated)
        {
            showToast("Warning: criminal activity has appeared!", true);
        }
    }

    // Crea e struttura la scena JavaFX organizzando i pannelli laterali, la griglia centrale e la barra inferiore in un BorderPane.
    private Scene createScene()
    {
        Button changePolicyButton = createPolicyButton();

        Button saveButton = createSaveButton();

        Button restartButton = createRestartButton();

        Button homeButton = createHomeButton();

        cancelDemolitionWhenUsed(nextTurnButton);
        cancelDemolitionWhenUsed(changePolicyButton);
        for (Button button : loanView.getButtons())
        {
            cancelDemolitionWhenUsed(button);
        }
        cancelDemolitionWhenUsed(tsunamiInsuranceButton);
        cancelDemolitionWhenUsed(confirmTsunamiInsuranceButton);
        cancelDemolitionWhenUsed(cancelTsunamiInsuranceButton);
        cancelDemolitionWhenUsed(confirmNuclearFireProtectionButton);
        cancelDemolitionWhenUsed(cancelNuclearFireProtectionButton);
        for (Button button : missileDefenseView.getButtons())
        {
            cancelDemolitionWhenUsed(button);
        }
        cancelDemolitionWhenUsed(saveButton);
        cancelDemolitionWhenUsed(restartButton);
        cancelDemolitionWhenUsed(homeButton);
        cancelDemolitionWhenUsed(chartView.getSwitchButton());

        // ---------- PANNELLO LATERALE SINISTRO ----------
        VBox leftPanel = new VBox(5, statusView.getInfoPanel(),
                saveButton, restartButton, homeButton, chartView.getView(), chartView.getSwitchButton());

        leftPanel.setAlignment(Pos.TOP_CENTER);

        leftPanel.setPadding(new Insets(10, 10, 10, 20));

        leftPanel.setPrefWidth(305);
        chartView.getView().getStyleClass().add("chart-card");
        nextTurnButton.getStyleClass().add("next-turn");
        VBox.setMargin(nextTurnButton, new Insets(0, 3, 0, 3));

        // ---------- PANNELLO LATERALE DESTRO ----------
        VBox notifications = new VBox(10, statusView.getEventBanner(),
                eventAnimationView.getHackerAttackPanel(), mailboxView.getView());
        notifications.setAlignment(Pos.BOTTOM_CENTER);

        VBox actions = new VBox(10, loanView.getActionButton(), loanView.getRequestBox(),
                tsunamiInsuranceButton, tsunamiInsuranceBox, nuclearFireProtectionBox,
                missileDefenseView.getActionButton(), missileDefenseView.getView(), demolitionButton);
        actions.setAlignment(Pos.TOP_CENTER);
        actions.getStyleClass().add("city-actions");
        // Evita la cornice vuota quando non ci sono ancora azioni disponibili.
        BooleanExpression anyAction = actions.getChildren().get(0).visibleProperty();
        for (int i = 1; i < actions.getChildren().size(); i++)
        {
            anyAction = anyAction.or(actions.getChildren().get(i).visibleProperty());
        }
        actions.visibleProperty().bind(anyAction);
        // Quando manca spazio si scorre il pannello senza tagliare le spiegazioni.
        actions.setMinHeight(VBox.USE_PREF_SIZE);
        actions.setMaxHeight(VBox.USE_PREF_SIZE);

        Button trafficButton = RoadTools.trafficButton(gridView::showTraffic);
        trafficButton.setVisible(controller.trafficEnabled());
        trafficButton.managedProperty().bind(trafficButton.visibleProperty());
        trafficButton.setMaxWidth(Double.MAX_VALUE);

        // I comandi fissi restano sotto la posta, con il traffico subito sotto Next Tick.
        VBox rightPanel = new VBox(10, createScrollableSection(notifications),
                nextTurnButton, trafficButton, changePolicyButton, createScrollableSection(actions));

        rightPanel.setPadding(new Insets(10, 14, 10, 10));

        // La comparsa di banner/eventi (es. Hacker Attack) non deve
        // cambiare la larghezza del pannello laterale e spostare la mappa.
        rightPanel.setMinWidth(220);
        rightPanel.setPrefWidth(220);
        rightPanel.setMaxWidth(220);

        // ---------- GRIGLIA CENTRATA ----------
        mapViewport = new MapViewport(gridView.getView(),
                gridView.getGridVisualWidth(), gridView.getGridVisualHeight(), controller.getNumberOfRows() > 20
                || controller.getNumberOfColumns() > 20);

        // Missile e scudo stanno sopra il viewport; la loro geometria viene
        // adattata alla scala della griglia al momento dell'evento.
        mapViewport.getEventOverlay().getChildren().addAll(eventAnimationView.getMissileShieldNode(),
                eventAnimationView.getMissileNode());

        eventAnimationView.setMissileViewport(mapViewport);
        gridView.setExpansionViewAction(new Runnable()
        {
            // Adatta la visualizzazione quando la griglia viene espansa.
            @Override
            public void run()
            {
                trafficButton.setVisible(controller.trafficEnabled());
                mapViewport.animateToFit();
            }
        });

        // Se carichiamo direttamente un salvataggio già espanso, non avviene
        // alcuna nuova espansione e quindi il callback sopra non viene chiamato.
        // In quel caso mostriamo subito i controlli di zoom e adattiamo la
        // griglia al viewport, esattamente come dopo un'espansione normale.
        if (controller.getNumberOfRows() > 20 || controller.getNumberOfColumns() > 20)
        {
            Platform.runLater(new Runnable()
            {
                // Adatta la visualizzazione alle dimensioni della griglia caricata.
                @Override
                public void run()
                {
                    mapViewport.animateToFit();
                }
            });
        }

        // Usa lo spazio già riservato sopra l'isola. Il testo non ridimensiona la mappa.
        double headroom = mapViewport.isExpanded() ? 156 : 108;
        var achievement = achievementNotificationView.getView();
        StackPane notices = new StackPane(achievement, toast);
        notices.setMouseTransparent(true);
        notices.setMinSize(0, headroom);
        notices.setPrefSize(0, headroom);
        notices.setMaxHeight(headroom);
        StackPane.setAlignment(achievement, Pos.TOP_CENTER);
        StackPane.setAlignment(toast, Pos.BOTTOM_CENTER);
        VBox gridColumn = new VBox(notices, mapViewport.getView());
        gridColumn.setAlignment(Pos.CENTER);

        HBox centralContent = new HBox(leftPanel, sideGap(), gridColumn, sideGap(), rightPanel);

        // Permette al pannello destro di adattarsi anche alle finestre basse.
        centralContent.setMinHeight(0);
        centralContent.setAlignment(Pos.CENTER);

        VBox bottomPanel = new VBox(5, gridView.getInfoLabel(), constructionToolbarView.getView());

        bottomPanel.setAlignment(Pos.CENTER);
        bottomPanel.getStyleClass().add("city-tools");
        bottomPanel.setMaxWidth(VBox.USE_PREF_SIZE);
        BorderPane.setAlignment(bottomPanel, Pos.CENTER);
        BorderPane.setMargin(bottomPanel, new Insets(3, 0, 12, 0));

        bottomPanel.setPadding(new Insets(5, 0, 10, 0));

        // ---------- ORDINE GRAFICO ----------
        gameRoot = new BorderPane();
        gameRoot.setFocusTraversable(true);
        gameRoot.getStyleClass().add("city-game");
        gameRoot.getStylesheets().add(GameView.class.getResource("/city.css").toExternalForm());

        gameRoot.setCenter(centralContent);

        gameRoot.setBottom(bottomPanel);

        StackPane rootWithToast = new StackPane(fitGameToWindow(mapViewport),
                gameOverView.getView(), invitationView.getView());

        // Il lettore delle lettere e l'icona d'angolo restano sopra al gioco.
        mailboxView.attachTo(rootWithToast);

        // Il buio dell'incontro UFO copre anche i pannelli laterali.
        ufoEncounterView = new UfoEncounterView(controller, gridView, mapViewport, soundManager);
        rootWithToast.getChildren().add(ufoEncounterView.getView());

        StackPane.setAlignment(gameOverView.getView(), Pos.CENTER);

        DayNightView dayNight = gridView.getDayNight();
        SkylineView background = dayNight.attach(rootWithToast, ufoEncounterView.getView());
        background.follow(mapViewport);
        dayNight.effects().follow(mapViewport);
        dayNight.effects().onStrike((point, ignite) ->
        {
            if (!sea.isVisible() && mapViewport.visibleIsland(background).contains(background.sceneToLocal(point)))
            {
                gridView.lightningAt(point, ignite && canInteract());
            }
        });
        dayNight.raining.addListener((property, previous, raining) -> syncRain());
        syncRain();
        dayNight.brigade().onArrival((station, target) ->
                canInteract() && controller.extinguish(target.row(), target.column(), station));
        // Il volo passa davanti alla mappa e dietro ai pannelli. Non entra nel layout.
        centralContent.getChildren().addAll(background.flight(), background.flock(), dayNight.effects());
        leftPanel.setViewOrder(-1);
        rightPanel.setViewOrder(-1);
        rootWithToast.getChildren().add(0, background);
        rootWithToast.getChildren().add(1, dayNight.getSkyFlakes());
        rootWithToast.getChildren().add(2, dayNight.getSkyRain());
        news = new NewsHelicopter(mapViewport, soundManager);
        // Sopra la città, sotto le finestre di dialogo.
        rootWithToast.getChildren().add(rootWithToast.getChildren().indexOf(gameOverView.getView()), news);
        rootWithToast.getChildren().add(rootWithToast.getChildren().indexOf(news), background.matchDisplay.finale);
        sea = new SeaView(dayNight, mapViewport, soundManager, leftPanel, rightPanel);
        sea.visibleProperty().addListener((observable, previous, active) ->
        {
            if (active) news.stop();
        });
        // Il pannello resta disabilitato anche se termina il cooldown del tick che ha avviato l'incontro.
        rightPanel.disableProperty().bind(sea.visibleProperty());
        // I pannelli restano nel layout anche quando sono nascosti. La mappa non si sposta.
        for (Pane panel : List.of(leftPanel, rightPanel, bottomPanel))
        {
            sea.bindPanel(panel);
        }
        dayNight.setStadiumAvailability(() -> !tickInProgress && controller.hasOpenStadium());
        dayNight.start(soundManager, controller.matchCalendar());
        Scene gameScene = new Scene(new StackPane(rootWithToast, sea), 1400, 900);
        dayNight.cruise().setOnDock(soundManager::playCruiseHorn);
        dayNight.cruise().setOnPlunge(() -> soundManager.playSeaPlunge(true));
        dayNight.harbor().connect(new CargoView(gameScene, controller, this::canInteract, soundManager::playCargoPaid, dayNight.getCityLife().traffic));
        gameScene.addEventFilter(KeyEvent.ANY, event ->
        {
            // Una pressione prolungata deve cambiare lo stato una volta sola.
            if (event.getEventType() == KeyEvent.KEY_RELEASED && event.getCode() == KeyCode.K)
                monsterKeyHeld = false;
            if (event.getEventType() == KeyEvent.KEY_RELEASED && event.getCode() == KeyCode.D)
                roadKeyHeld = false;
            if (event.getEventType() == KeyEvent.KEY_RELEASED
                    && (event.getCode() == KeyCode.O || event.getCode() == KeyCode.F8))
                matchKeyHeld = false;
            if (event.getEventType() == KeyEvent.KEY_RELEASED && event.getCode() == KeyCode.H)
                happinessKeyHeld = false;
            if (event.getEventType() == KeyEvent.KEY_RELEASED && event.getCode() == KeyCode.E)
                budgetKeyHeld = false;
            if (event.getEventType() == KeyEvent.KEY_PRESSED && event.getCode() == KeyCode.E
                    && event.isShiftDown() && (event.isMetaDown() || event.isControlDown()))
            {
                if (!budgetKeyHeld && canInteract() && !sea.isVisible()
                        && !(gameScene.getFocusOwner() instanceof javafx.scene.control.TextInputControl))
                {
                    budgetKeyHeld = true;
                    int amount = controller.increaseBudgetForTesting();
                    showToast("Budget +" + amount + " € · Totale: " + controller.getBudget() + " €");
                }
                event.consume();
                return;
            }
            if (event.getEventType() == KeyEvent.KEY_PRESSED && event.getCode() == KeyCode.H
                    && event.isShiftDown() && (event.isMetaDown() || event.isControlDown()))
            {
                if (!happinessKeyHeld && canInteract() && !sea.isVisible()
                        && !(gameScene.getFocusOwner() instanceof javafx.scene.control.TextInputControl))
                {
                    happinessKeyHeld = true;
                    controller.decreaseHappinessForTesting();
                    showToast("Felicità -10000 · Totale: " + controller.getHappiness());
                }
                event.consume();
                return;
            }
            // Intercetta il comando prima dei controlli JavaFX, anche con una lettera aperta.
            if (event.getEventType() == KeyEvent.KEY_PRESSED
                    && (event.getCode() == KeyCode.F8
                    || (event.getCode() == KeyCode.O && event.isShiftDown()
                        && (event.isMetaDown() || event.isControlDown()))))
            {
                if (!matchKeyHeld)
                {
                    matchKeyHeld = true;
                    jumpToMatchEvening();
                }
                event.consume();
                return;
            }
            if (tickInProgress) event.consume();
        });
        gameScene.addEventFilter(MouseEvent.ANY, event ->
        {
            if (event.getEventType() == MouseEvent.MOUSE_PRESSED) tickGate.cancelSequence();
            if (tickInProgress) event.consume();
        });
        gameScene.addEventFilter(ActionEvent.ACTION, event ->
        {
            if (tickInProgress) event.consume();
        });
        mapViewport.installKeyboardShortcuts(gameScene);
        gameScene.getAccelerators().put(new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN,
                KeyCombination.SHIFT_DOWN), this::toggleSeaMonster);
        gameScene.getAccelerators().put(new KeyCodeCombination(KeyCode.D, KeyCombination.SHORTCUT_DOWN,
                KeyCombination.SHIFT_DOWN), () ->
        {
            if (roadKeyHeld || !canInteract() || sea.isVisible()
                    || gameScene.getFocusOwner() instanceof javafx.scene.control.TextInputControl) return;
            roadKeyHeld = true;
            if (!gridView.destroyRoadUnderPointer()) showToast("Porta il cursore su una strada della città.");
        });
        gameScene.getAccelerators().put(new KeyCodeCombination(KeyCode.G, KeyCombination.SHORTCUT_DOWN,
                KeyCombination.SHIFT_DOWN), this::startFriendly);
        gameScene.getAccelerators().put(new KeyCodeCombination(KeyCode.X, KeyCombination.SHORTCUT_DOWN,
                KeyCombination.SHIFT_DOWN), this::triggerStadiumMissile);
        gameScene.getAccelerators().put(new KeyCodeCombination(KeyCode.B, KeyCombination.SHORTCUT_DOWN,
                KeyCombination.SHIFT_DOWN), () ->
        {
            if (canInteract() && !sea.isVisible() && dayNight.getLights().isVisible())
                background.matchDisplay.launchFireworks(dayNight.seconds());
        });
        gameScene.getAccelerators().put(new KeyCodeCombination(KeyCode.U, KeyCombination.SHORTCUT_DOWN,
                KeyCombination.SHIFT_DOWN), this::triggerPortTsunami);
        gameScene.getAccelerators().put(new KeyCodeCombination(KeyCode.M, KeyCombination.META_DOWN,
                KeyCombination.SHIFT_DOWN), this::toggleSea);
        gameScene.getAccelerators().put(new KeyCodeCombination(KeyCode.R, KeyCombination.META_DOWN,
                KeyCombination.SHIFT_DOWN), () ->
        {
            if (closed) return;
            soundManager.reconnectAudio();
            showToast("Riavvio dell'audio…");
        });
        gameScene.getAccelerators().put(new KeyCodeCombination(KeyCode.L, KeyCombination.META_DOWN,
                KeyCombination.SHIFT_DOWN), () ->
        {
            if (!canInteract() || sea.isVisible() || !dayNight.canStrike()) return;
            var visible = background.localToScene(mapViewport.visibleIsland(background));
            var target = gridView.igniteRandomVisibleBuilding(visible);
            if (target != null) dayNight.strikeAt(target);
            else if (controller.hasOrdinaryEvent()) showToast("Attendi la fine dell'evento in corso.");
            else showToast("Nessun edificio visibile può essere incendiato in questo momento.");
        });
        addEventShortcut(gameScene, KeyCode.J, CasinoEvents.Event.KITTENS);
        addEventShortcut(gameScene, KeyCode.I, CasinoEvents.Event.CHASE);
        addEventShortcut(gameScene, KeyCode.V, CasinoEvents.Event.VIP);
        addEventShortcut(gameScene, KeyCode.C, CasinoEvents.Event.CRUISE);
        addWeatherShortcut(gameScene, KeyCode.N, dayNight, WeatherCycle.Type.SNOW);
        addWeatherShortcut(gameScene, KeyCode.P, dayNight, WeatherCycle.Type.RAIN);
        addWeatherShortcut(gameScene, KeyCode.T, dayNight, WeatherCycle.Type.STORM);
        addWeatherShortcut(gameScene, KeyCode.F, dayNight, WeatherCycle.Type.FOG);
        return gameScene;
    }

    // Se il meteo cambia durante il calcolo del turno, lo applichiamo appena termina.
    private void syncRain()
    {
        if (!closed && !tickInProgress) controller.setRaining(gridView.getDayNight().raining.get());
    }

    // Gli effetti non possono modificare il modello mentre il thread del tick lo aggiorna.
    private boolean canInteract()
    {
        return !closed && !tickInProgress && !gameRoot.isDisabled() && !blockingAnimation()
                && !controller.isGameOver() && !controller.isFreemasonryInvitationPending();
    }

    private boolean eventNeedsMap()
    {
        EventType event = controller.getActiveEventType();
        return event == EventType.MISSILE_ATTACK || event == EventType.EARTHQUAKE
                || event == EventType.TSUNAMI || event == EventType.FIRE || controller.hasPendingExplosions();
    }

    private void onClock()
    {
        if (closed || tickInProgress || controller.isGameOver()) return;
        // La scena del crollo usa ancora i giocatori e il risultato della vecchia partita.
        // Chiude la stagione appena l'animazione ha finito, prima di riaprire i comandi.
        if (!blockingAnimation() || controller.hasOpenStadium())
        {
            if (controller.updateFootball())
            {
                mailboxView.refresh();
                statusView.updateBudget();
            }
            controller.syncMatchTraffic();
            int matchRevenue = controller.claimMatchRevenue();
            if (matchRevenue > 0)
            {
                statusView.updateBudget();
                showToast("Incasso partita   ·   +" + matchRevenue + " €");
            }
            mailboxView.refreshBet();
        }
        var day = gridView.getDayNight();
        var cruise = day.cruise();
        if (cruise.active() && !cruise.sinking() && !day.getCityLife().vip.ready()) cruise.cancel();
        if (cruise.hitIce(day.seconds(), day.seaIce()))
        {
            int lost = controller.registerCruiseWreck();
            String toll = lost == 1 ? "1 vittima" : lost + " vittime";
            showToast("Nave da crociera capovolta tra i ghiacci  ·  " + toll);
        }
        var event = specialEvents.due(day.seconds(), controller.matchCalendar().season());
        if (event != null) launchEvent(event, false);
    }

    private void addEventShortcut(Scene scene, KeyCode key, CasinoEvents.Event event)
    {
        scene.getAccelerators().put(new KeyCodeCombination(key, KeyCombination.SHORTCUT_DOWN,
                KeyCombination.SHIFT_DOWN), () -> launchEvent(event, true));
    }

    private void launchEvent(CasinoEvents.Event event, boolean manual)
    {
        var day = gridView.getDayNight();
        if (!canInteract() || sea.isVisible() || !day.getLights().isVisible()) return;
        var life = day.getCityLife();
        if (event == CasinoEvents.Event.KITTENS)
        {
            if (life.kittens.active()) return;
            if (day.brigade().isVisible() || !life.kittens.launch(day.seconds(), mapViewport.visibleIsland(life)))
            {
                if (manual) showToast("Servono tre caselle stradali libere in linea, senza emergenze.");
            }
            return;
        }
        if (event == CasinoEvents.Event.CHASE)
        {
            if (life.traffic.chase() != null) showToast("Inseguimento già in corso.");
            else if (!life.traffic.launchChase(day.seconds()) && manual)
                showToast("Serve un percorso libero di almeno sette caselle stradali.");
            return;
        }
        double duration = event == CasinoEvents.Event.CRUISE
                ? CruiseShip.END + day.harbor().cruiseDelay() : VipNight.DURATION;
        if (!eventSlotFree(day, duration))
        {
            if (manual) showToast("Evento già in corso o calcio d’inizio imminente.");
            return;
        }
        if (!life.vip.ready() || !controller.hasActiveCasino())
        {
            if (manual) showToast("Serve un casinò alimentato.");
            return;
        }
        if (event == CasinoEvents.Event.CRUISE)
        {
            if (!day.harbor().hasPorts())
            {
                if (manual) showToast("Serve anche un porto.");
            }
            else if (!day.cruise().launch(day.seconds(), day.harbor(), life.shuttle) && manual)
                showToast("Crociera già in corso o molo fuori dalla visuale.");
        }
        else if (life.vip.launch(day.seconds()))
        {
            // La scorciatoia serve per provare l'animazione, non per generare denaro.
            int reward = manual ? 0 : controller.rewardVipNight();
            statusView.updateBudget();
            showToast(reward > 0 ? "Serata VIP   ·   +" + reward + " €" : "Serata VIP");
        }
        else if (manual) showToast("Serata già in corso o ingresso del casinò occupato.");
    }

    private boolean eventSlotFree(DayNightView day, double duration)
    {
        var life = day.getCityLife();
        var calendar = controller.matchCalendar();
        if (life.match.active()) return false;
        if (life.match.finished())
        {
            double after = calendar.sinceWhistle();
            double finale = calendar.game().homeWins() ? 2 + VictoryFireworks.DURATION : 4;
            if (after >= 0 && after < finale) return false;
        }
        return CasinoEvents.available(calendar, life.match.hasOpenStadium(), day.cruise().active(),
                life.vip.active(), duration);
    }

    private void triggerStadiumMissile()
    {
        if (!canInteract() || tickGate.isBusy() || sea.isVisible()) return;
        if (!controller.hasOpenStadium())
        {
            showToast("Serve uno stadio completato.");
            return;
        }
        var day = gridView.getDayNight();
        if (controller.matchCalendar().matchTime() < 0 && !eventSlotFree(day, 0))
        {
            showToast("Attendi la fine dello spettacolo in corso.");
            return;
        }
        if (!controller.triggerStadiumMissile()) showToast("Attendi la fine dell’evento in corso.");
        else updateDisplayedState();
    }

    private void startFriendly()
    {
        if (!canInteract() || tickGate.isBusy() || sea.isVisible()) return;
        var day = gridView.getDayNight();
        boolean ready = day.getCityLife().match.hasOpenStadium();
        if (!ready) showToast("Serve uno stadio completato.");
        else if (!day.getLights().isVisible()) showToast("Attendi la fine dell'evento in corso.");
        else if (!eventSlotFree(day, model.MatchCalendar.DURATION))
            showToast("Evento già in corso o calcio d’inizio imminente.");
        else controller.matchCalendar().startFriendly(true);
    }

    // Raggiunge il prepartita ufficiale e mostra la lettera con la schedina.
    private void jumpToMatchEvening()
    {
        if (closed) return;
        if (!canInteract() || sea.isVisible())
        {
            showToast("Comando non disponibile: attendi la fine del turno o dell'animazione.");
            return;
        }
        if (!controller.hasOpenStadium())
        {
            showToast("Serve uno stadio completato e non in fiamme.");
            return;
        }
        if (!controller.hasActiveCasino())
        {
            showToast("Serve un casinò alimentato.");
            return;
        }
        var day = gridView.getDayNight();
        var life = day.getCityLife();
        if (eventNeedsMap() || fireResponseActive() || day.cruise().sinking())
        {
            showToast("Attendi la fine dell'emergenza in corso.");
            return;
        }
        // La scorciatoia non deve aspettare che finiscano gli spettacoli ordinari.
        if (day.cruise().active()) day.cruise().cancel();
        if (life.vip.active()) life.vip.finish();
        controller.claimMatchRevenue();
        controller.updateFootball();
        if (!day.jumpToMatchEvening())
        {
            showToast("Impossibile spostare l'orologio: chiudi eventuali finestre del turno.");
            return;
        }
        // Il primo aggiornamento può regolare la puntata precedente; il secondo
        // consegna l'invito della prossima partita senza duplicare lettere o incassi.
        controller.updateFootball();
        controller.updateFootball();
        mailboxView.refresh();
        statusView.updateBudget();
        int round = controller.matchCalendar().openRound();
        if (round < 0 || !mailboxView.openMessage(controller.matchCalendar().invitation(round)))
        {
            showToast("Calendario aggiornato, ma invito alle scommesse non disponibile.");
            return;
        }
        showToast("Partita ufficiale stasera · schedina aperta.");
    }

    // Lascia il tempo di vedere lo stadio e di completare il primo disegno del molo.
    void startCoastalDemo()
    {
        coastalDemo.setOnFinished(event -> triggerPortTsunami());
        coastalDemo.playFromStart();
    }

    // Avvia lo stesso tsunami degli eventi casuali, compresi danni, animazione e assicurazione.
    private void triggerPortTsunami()
    {
        if (!canInteract() || tickGate.isBusy() || sea.isVisible()) return;
        var day = gridView.getDayNight();
        var target = day.harbor().tsunamiTarget(day.seconds());
        if (target == null) showToast("Costruisci prima un porto.");
        else if (!controller.triggerPortTsunami(target.row(), target.column()))
            showToast("Attendi la fine dell'evento in corso.");
    }

    // Comando segreto valido solo per la partita in corso.
    private void toggleSeaMonster()
    {
        if (monsterKeyHeld || closed || tickInProgress || controller.isGameOver()) return;
        monsterKeyHeld = true;
        boolean disabled = !controller.isSeaMonsterDisabled();
        controller.setSeaMonsterDisabled(disabled);
        if (disabled) closeSea();
        showToast(disabled ? "Mostro marino disattivato" : "Mostro marino riattivato");
    }

    // Copre anche il rientro dei mezzi, che continua dopo l'ultima fiamma.
    private boolean fireResponseActive()
    {
        return controller.getActiveEventType() == EventType.FIRE || gridView.getDayNight().brigade().isVisible();
    }

    // La scorciatoia manuale apre e chiude la scena del mostro.
    private void toggleSea()
    {
        if (!canInteract() || tickGate.isBusy()) return;
        if (controller.isSeaMonsterDisabled())
        {
            showToast("Mostro marino disattivato");
            return;
        }
        if (sea.isVisible()) closeSea();
        else if (fireResponseActive()) showToast("Attendi il rientro dei vigili del fuoco");
        else sea.setActive(true);
    }

    // La griglia resta sempre nello stesso viewport.
    private void closeSea()
    {
        sea.setActive(false);
    }

    private void addWeatherShortcut(Scene scene, KeyCode key, DayNightView dayNight, WeatherCycle.Type type)
    {
        scene.getAccelerators().put(new KeyCodeCombination(key, KeyCombination.META_DOWN,
                KeyCombination.SHIFT_DOWN), () ->
        {
            if (canInteract() && !sea.isVisible())
            {
                dayNight.toggleWeather(type);
            }
        });
    }

    // I due spazi crescono in modo simmetrico, fino a cinque caselle per lato.
    private static Pane sideGap()
    {
        Pane gap = new Pane();
        gap.setMouseTransparent(true);
        gap.setMaxWidth(5 * GridView.CELL_SIZE);
        HBox.setHgrow(gap, Priority.ALWAYS);
        return gap;
    }

    // Nelle finestre piccole riduce insieme la città e i comandi, lasciando il panorama a piena risoluzione.
    private Pane fitGameToWindow(MapViewport viewport)
    {
        Pane frame = new Pane(gameRoot)
        {
            @Override
            protected void layoutChildren()
            {
                if (getWidth() <= 0 || getHeight() <= 0)
                {
                    return;
                }
                boolean expanded = viewport.isExpanded();
                // Lascia almeno due caselle tra la mappa e ciascun pannello.
                double minWidth = expanded ? 1330 : 1270;
                // Riserva spazio per le cinque fasce d'acqua in alto e i moli in basso.
                double minHeight = expanded ? 1120 : 986;
                // Mantiene lo spazio per i moli anche se un impatto distrugge l’ultimo porto.
                viewport.getView().setSpacing(expanded ? 36 : 5);
                double scale = Math.min(1, Math.min(getWidth() / minWidth, getHeight() / minHeight));
                double width = getWidth() / scale;
                double height = getHeight() / scale;
                gameRoot.resizeRelocate((getWidth() - width) / 2, (getHeight() - height) / 2, width, height);
                gameRoot.setScaleX(scale);
                gameRoot.setScaleY(scale);
            }
        };
        frame.setMinSize(0, 0);
        return frame;
    }

    // Lascia scorrere solo la sezione che non entra nella finestra.
    private ScrollPane createScrollableSection(VBox content)
    {
        ScrollPane section = new ScrollPane(content);
        section.setFitToWidth(true);
        section.setFitToHeight(true);
        section.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        section.setMinHeight(0);
        section.setPrefHeight(0);
        // Il tema JavaFX sceglie testo bianco se lo sfondo ereditato è trasparente.
        section.setStyle("-fx-background-color: transparent; -fx-background: transparent;"
                + "-fx-text-background-color: #263446; -fx-padding: 0;");
        VBox.setVgrow(section, Priority.ALWAYS);
        return section;
    }

    // Collega al pulsante l'annullamento della modalità demolizione.
    private void cancelDemolitionWhenUsed(Button button)
    {
        button.addEventFilter(ActionEvent.ACTION,
                new EventHandler<ActionEvent>()
                {
                    // Disattiva la modalità demolizione prima di eseguire il comando.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        gridView.cancelDemolition();
                    }
                }
        );
    }

    // Crea e restituisce il pulsante che apre il menu a tendina per il cambio della politica di gioco.
    private Button createPolicyButton()
    {
        final Button button = new Button("Change policy");

        button.setMaxWidth(Double.MAX_VALUE);

        button.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Apre il menu delle politiche cittadine.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        showPolicyMenu(button);
                    }
                }
        );

        return button;
    }

    // Verifica la disponibilita del cambio politica e mostra il ContextMenu con le opzioni selezionabili.
    private void showPolicyMenu(Button policyButton)
    {
        if (!controller.canChangePolicy())
        {
            showToast("Cannot change policy now! Please wait another " + controller
                    .getTicksToPolicyChange() + " tick.");

            return;
        }

        List<PolicyType> policyTypes = List.of(PolicyType.STANDARD, PolicyType.ENVIRONMENTAL, PolicyType.INDUSTRIAL);

        ContextMenu policyMenu = new ContextMenu();

        for (final PolicyType policyType : policyTypes)
        {
            MenuItem item = new MenuItem(policyType.getDisplayName());

            item.setOnAction(
                    new EventHandler<ActionEvent>()
                    {
                        // Applica la politica selezionata dal giocatore.
                        @Override
                        public void handle(ActionEvent event)
                        {
                            changePolicy(policyType);
                        }
                    }
            );

            policyMenu.getItems().add(item);
        }

        policyMenu.show(policyButton, Side.BOTTOM, 30, 0);
    }

    // Tenta di cambiare la politica attiva tramite il controller e notifica all'utente l'esito dell'operazione.
    private void changePolicy(PolicyType policyType)
    {
        if (controller.changePolicy(policyType))
        {
            showToast("Policy changed to: " + policyType.getDisplayName());
        }
        else
        {
            showToast("Impossible to change the Policy.");
        }
    }

    // Mantiene leggibili i pulsanti affiancati anche quando compare la barra di scorrimento.
    private void configureInsuranceActions(HBox actions, Button confirm, Button cancel)
    {
        actions.setAlignment(Pos.CENTER);
        for (Button button : List.of(confirm, cancel))
        {
            button.setMaxWidth(Double.MAX_VALUE);
            button.setWrapText(true);
            button.setTextAlignment(TextAlignment.CENTER);
            button.setPadding(new Insets(5, 6, 5, 6));
        }
    }

    // Configura i controlli grafici dell'assicurazione contro lo tsunami.
    private void configureTsunamiInsuranceButton()
    {
        tsunamiInsuranceButton.setMaxWidth(Double.MAX_VALUE);
        tsunamiInsuranceButton.setWrapText(true);
        tsunamiInsuranceButton.setTextAlignment(TextAlignment.CENTER);

        tsunamiInsuranceButton.managedProperty().bind(tsunamiInsuranceButton.visibleProperty());

        tsunamiInsuranceButton.setVisible(false);

        tsunamiInsuranceBox.setAlignment(Pos.CENTER);

        tsunamiInsuranceBox.managedProperty().bind(tsunamiInsuranceBox.visibleProperty());

        tsunamiInsuranceBox.setVisible(false);

        tsunamiInsuranceInfoLabel.setWrapText(true);

        configureInsuranceActions(tsunamiInsuranceActions,
                confirmTsunamiInsuranceButton, cancelTsunamiInsuranceButton);

        tsunamiInsuranceButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Mostra il pannello di conferma dell'assicurazione.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        showTsunamiInsuranceConfirmation();
                    }
                }
        );

        confirmTsunamiInsuranceButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Conferma l'acquisto o l'estensione dell'assicurazione.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        applyTsunamiInsurance();
                    }
                }
        );

        cancelTsunamiInsuranceButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Chiude il pannello di conferma senza acquistare l'assicurazione.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        tsunamiInsuranceBox.setVisible(false);
                    }
                }
        );
    }

    /*
     * Mostra la conferma direttamente nel pannello del gioco,
     * come avviene per il prestito, evitando finestre JavaFX separate.
     */
    private void showTsunamiInsuranceConfirmation()
    {
        int cost = controller.getTsunamiInsuranceCost();

        int coveredBuildings = controller.getTsunamiInsuranceBuildingCount();

        int discount = controller.getTsunamiInsuranceDiscountPercentage();

        String action = controller.isTsunamiInsuranceActive()
                ? "Extend tsunami insurance" : "Activate tsunami insurance";

        tsunamiInsuranceInfoLabel.setText(
                action
                        + "\nBuildings to cover: "
                        + coveredBuildings
                        + "\nBank discount: "
                        + discount
                        + "%\nCost: "
                        + cost
                        + " €"
        );

        tsunamiInsuranceBox.setVisible(true);
    }

    // Acquista o estende l'assicurazione e comunica l'esito al giocatore.
    private void applyTsunamiInsurance()
    {
        int cost = controller.getTsunamiInsuranceCost();

        boolean extending = controller.isTsunamiInsuranceActive();

        if (controller.buyTsunamiInsurance())
        {
            tsunamiInsuranceBox.setVisible(false);

            if (extending)
            {
                showToast("Tsunami insurance extended for " + cost + " €.");
            }
            else
            {
                showToast("Tsunami insurance activated for " + cost + " €.");
            }
        }
        else
        {
            showToast("Unable to apply tsunami insurance. Check your budget.");
        }
    }

    // Configura il messaggio automatico per la protezione avanzata delle centrali nucleari dagli incendi.
    private void configureNuclearFireProtection()
    {
        nuclearFireProtectionBox.setAlignment(Pos.CENTER);
        nuclearFireProtectionBox.managedProperty().bind(nuclearFireProtectionBox.visibleProperty());
        nuclearFireProtectionBox.setVisible(false);

        nuclearFireProtectionInfoLabel.setWrapText(true);
        configureInsuranceActions(nuclearFireProtectionActions,
                confirmNuclearFireProtectionButton, cancelNuclearFireProtectionButton);

        confirmNuclearFireProtectionButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Conferma l'acquisto della protezione antincendio nucleare.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        applyNuclearFireProtection();
                    }
                }
        );

        cancelNuclearFireProtectionButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Chiude l'offerta di protezione e memorizza il numero di centrali non protette.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        dismissedNuclearProtectionCount = controller.getNuclearPlantsNeedingFireProtectionCount();
                        nuclearFireProtectionBox.setVisible(false);
                    }
                }
        );
    }

    // Applica la protezione e chiude subito il messaggio dopo la risposta dell'utente.
    private void applyNuclearFireProtection()
    {
        int cost = controller.getNuclearFireProtectionCost();
        int plantsToProtect = controller.getNuclearPlantsNeedingFireProtectionCount();

        nuclearFireProtectionBox.setVisible(false);

        if (controller.buyNuclearFireProtection())
        {
            dismissedNuclearProtectionCount = -1;

            String plantText = "nuclear plants";
            if (plantsToProtect == 1)
            {
                plantText = "nuclear plant";
            }

            showToast(
                    "Advanced fire protection applied to "
                            + plantsToProtect
                            + " "
                            + plantText
                            + " for "
                            + cost
                            + " €."
            );
        }
        else
        {
            dismissedNuclearProtectionCount = plantsToProtect;
            showToast("Unable to apply advanced fire protection. Check your budget.");
        }
    }

    // Mostra la richiesta solo quando esistono banca e centrali nucleari ancora non protette.
    private void refreshNuclearFireProtection()
    {
        int plantsToProtect = controller.getNuclearPlantsNeedingFireProtectionCount();

        if (plantsToProtect == 0)
        {
            dismissedNuclearProtectionCount = -1;
        }

        if (!controller.canBuyNuclearFireProtection() || plantsToProtect == dismissedNuclearProtectionCount)
        {
            nuclearFireProtectionBox.setVisible(false);
            return;
        }

        int cost = controller.getNuclearFireProtectionCost();
        int discount = controller.getNuclearFireProtectionDiscountPercentage();

        String plantText = "nuclear plants";
        if (plantsToProtect == 1)
        {
            plantText = "nuclear plant";
        }

        nuclearFireProtectionInfoLabel.setText(
                "Apply advanced fire protection to "
                        + plantsToProtect
                        + " "
                        + plantText
                        + "?\nBank discount: "
                        + discount
                        + "%\nCost: "
                        + cost
                        + " €"
        );

        nuclearFireProtectionBox.setVisible(true);
    }

    // Configura il pulsante per attivare la demolizione.
    private void configureDemolitionButton()
    {
        demolitionButton.setMaxWidth(Double.MAX_VALUE);

        demolitionButton.managedProperty().bind(demolitionButton.visibleProperty());

        demolitionButton.setVisible(false);

        demolitionButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Attiva la modalità demolizione della griglia.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        gridView.activateDemolition();
                    }
                }
        );
    }

    // Mostra il pulsante di demolizione solo se esiste almeno un'impresa edile.
    private void refreshDemolitionButton()
    {
        boolean constructionCompanyPresent = false;

        for (int row = 0; row < controller.getNumberOfRows() && !constructionCompanyPresent; row++)
        {
            for (int column = 0; column < controller.getNumberOfColumns(); column++)
            {
                Controller.CellState state = controller.getCellState(row, column);

                if (!state.empty() && state.type() == ConstructionType.CONSTRUCTION_COMPANY)
                {
                    constructionCompanyPresent = true;
                    break;
                }
            }
        }

        demolitionButton.setVisible(constructionCompanyPresent);
    }

    // Crea e restituisce il pulsante per avviare il salvataggio della partita su file.
    private Button createSaveButton()
    {
        Button button = new Button("Save Game");

        button.setMaxWidth(Double.MAX_VALUE);

        button.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Salva la partita corrente.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        saveGame();
                    }
                }
        );

        return button;
    }

    // Esegue il salvataggio dello stato di gioco tramite il progressManager mostrando un messaggio toast di successo o errore.
    private void saveGame()
    {
        try
        {
            progressManager.saveGame(controller, saveFilePath);

            // Lo scatto conferma acusticamente solo i salvataggi riusciti.
            soundManager.playSaveGameSound();

            showToast("Game saved successfully");
        }
        catch (IllegalStateException exception)
        {
            showToast(exception.getMessage());
        }
        catch (IOException exception)
        {
            showToast("Saving error: " + exception.getMessage());
        }
    }

    // Crea e restituisce il pulsante per ricominciare la partita senza salvare i progressi correnti.
    private Button createRestartButton()
    {
        Button button = new Button("Restart Game (without saving)");

        button.setMaxWidth(Double.MAX_VALUE);

        button.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Avvia una nuova partita.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        navigation.restartGame();
                    }
                }
        );

        return button;
    }

    // Crea e restituisce il pulsante per abbandonare la partita corrente e tornare alla schermata principale.
    private Button createHomeButton()
    {
        Button button = new Button("Return to home");

        button.setMaxWidth(Double.MAX_VALUE);

        button.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Torna al menu principale.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        navigation.returnToHome();
                    }
                }
        );

        return button;
    }

    // Esegue il primo aggiornamento dei valori grafici di tutte le sotto-viste all'avvio della schermata.
    private void initializeDisplayedState()
    {
        statusView.updateBudget();
        statusView.updateStatistics();
        soundManager.setCityPopulation(controller.getPopulation());
        statusView.updateTick();

        constructionToolbarView.refreshCosts();

        constructionToolbarView.refreshAvailability();

        loanView.refresh();
        refreshTsunamiInsuranceButton();
        refreshNuclearFireProtection();
        missileDefenseView.refresh();
        mailboxView.refresh();
        refreshDemolitionButton();

        gridView.refresh();
        raEyeView.refresh(controller.getFreemasonryChoice());
        statusView.updateEventBanner();
        if (!controller.isGameOver())
        {
            eventAnimationView.resumeActiveEvent();
        }
        showGameOverIfNeeded();

        // Anche una partita salvata al turno 500 deve mostrare la scelta.
        Platform.runLater(
                new Runnable()
                {
                    // Controlla se deve essere visualizzato l'invito alla loggia.
                    @Override
                    public void run()
                    {
                        showInvitationIfNeeded();
                    }
                }
        );
    }

    // Mostra l'invito alla loggia quando è in attesa di risposta.
    private void showInvitationIfNeeded()
    {
        if (!closed && !controller.isGameOver() && controller.isFreemasonryInvitationPending()
                && !invitationView.isShowing())
        {
            gameRoot.setDisable(true);
            invitationView.show();
            soundManager.playParchmentSound();
        }
    }

    // Gestisce la schermata e gli effetti della fine della partita.
    private void showGameOverIfNeeded()
    {
        if (controller.isGameOver())
        {
            gameRoot.setDisable(true);
            eventAnimationView.stop();

            if (!defeatSoundPlayed)
            {
                gridView.getDayNight().stopAmbience();
                soundManager.stopGameplaySounds();
                soundManager.playDefeatSound();
                defeatSoundPlayed = true;
            }

            gameOverView.show();
        }
    }

    // Le notifiche del tick vengono applicate alla fine del lavoro sul modello.
    @Override
    public void refreshGameView()
    {
        if (closed || (tickInProgress && !Platform.isFxApplicationThread()))
        {
            return;
        }

        /*
         * Diverse azioni possono notificare il controller molte volte nello
         * stesso impulso grafico (per esempio il trascinamento di una lunga
         * strada). Senza coalescing ogni notifica accodava un refresh completo
         * della griglia: su 30x30 potevano accumularsi decine di refresh.
         */
        if (!refreshScheduled.compareAndSet(false, true))
        {
            return;
        }

        Platform.runLater(
                new Runnable()
                {
                    // Esegue sul thread grafico l'aggiornamento della vista programmato.
                    @Override
                    public void run()
                    {
                        if (refreshScheduled.getAndSet(false)) updateDisplayedState();
                    }
                }
        );
    }

    // Aggiorna tutte le sotto-viste solo dal thread JavaFX.
    private void updateDisplayedState()
    {
        if (closed || tickInProgress)
        {
            return;
        }

        long started = PerformanceMonitor.start();
        statusView.updateBudget();

        boolean gameOver = controller.isGameOver();

        gridView.ensureGridSize();

        if (sea.isVisible())
        {
            if (SeaView.shouldClose(gameOver, controller.isFreemasonryInvitationPending(), eventNeedsMap() || blockingAnimation()))
            {
                closeSea();
            }
        }

        if (gameOver)
        {
            eventAnimationView.stop();
        }
        else
        {
            eventAnimationView.refresh();
        }

        if (gameOver || (!eventAnimationView.isTsunamiAnimationRunning()
                && !eventAnimationView.isEarthquakeAnimationRunning() && !eventAnimationView.isMissileAnimationRunning()
                // && !eventAnimationView.isInvasionAnimationRunning() && !eventAnimationView.isExplosionAnimationRunning()))
                && !eventAnimationView.isExplosionAnimationRunning()))
        {
            gridView.refresh();
        }

        if (gameOver || controller.isFreemasonryInvitationPending()) news.stop();
        else if (!sea.isVisible()) news.report(controller, gridView);
        statusView.updateStatistics();
        soundManager.setCityPopulation(controller.getPopulation());

        constructionToolbarView.refreshCosts();

        constructionToolbarView.refreshAvailability();

        loanView.refresh();
        refreshTsunamiInsuranceButton();
        refreshNuclearFireProtection();
        missileDefenseView.refresh();
        mailboxView.refresh();
        refreshDemolitionButton();

        statusView.updateTick();
        statusView.updateEventBanner();
        raEyeView.refresh(controller.getFreemasonryChoice());

        chartView.refresh();

        if (!gameOver)
        {
            checkNewAchievements();
        }

        showGameOverIfNeeded();

        showInvitationIfNeeded();
        PerformanceMonitor.end("GUI: aggiornamento totale", started);
    }

    // Aggiorna visibilità e disponibilità del pulsante dell'assicurazione.
    private void refreshTsunamiInsuranceButton()
    {
        boolean hasBanks = controller.hasBanks();
        boolean insuranceActive = controller.isTsunamiInsuranceActive();

        // La polizza già acquistata resta visibile anche se tutte le banche perdono corrente.
        tsunamiInsuranceButton.setVisible(hasBanks || insuranceActive);

        if (!hasBanks && !insuranceActive)
        {
            tsunamiInsuranceBox.setVisible(false);
            return;
        }

        boolean canApplyInsurance = controller.canBuyTsunamiInsurance();

        tsunamiInsuranceButton.setDisable(!canApplyInsurance);
        // Lo stato della polizza deve restare leggibile anche con il pulsante disabilitato.
        tsunamiInsuranceButton.setStyle(canApplyInsurance ? "" :
                "-fx-opacity: 1; -fx-text-fill: #475569; -fx-background-color: #e2e8f0;");

        if (!canApplyInsurance)
        {
            tsunamiInsuranceBox.setVisible(false);
        }

        if (!insuranceActive)
        {
            tsunamiInsuranceButton.setText("Tsunami insurance");
        }
        else if (canApplyInsurance)
        {
            tsunamiInsuranceButton.setText("Extend tsunami insurance");
        }
        else if (!hasBanks && controller.getTsunamiInsuranceBuildingCount() > 0)
        {
            tsunamiInsuranceButton.setText("Extend tsunami insurance\nPowered bank required");
        }
        else
        {
            tsunamiInsuranceButton.setText("Tsunami insurance\nup to date");
        }
    }

    // Mostra a schermo un messaggio informativo per 4 secondi.
    // Un nuovo toast riavvia lo stesso timer, evitando che un vecchio timer
    // nasconda prematuramente il messaggio più recente.
    private void showToast(String message)
    {
        showToast(message, false);
    }

    private void showToast(String message, boolean compact)
    {
        toastHidePause.stop();

        // Gli avvisi di sicurezza occupano una sola riga tra obiettivi e mappa.
        toast.setWrapText(!compact);
        toast.setMaxSize(compact ? Label.USE_PREF_SIZE : 580, compact ? 32 : 46);
        StackPane.setMargin(toast, new Insets(0, 0, compact ? 16 : 4, 0));
        toast.setText(message);
        toast.setVisible(true);

        toastHidePause.playFromStart();
    }

    // Restituisce l'oggetto Scene principale contenente l'intera interfaccia di gioco.
    public Scene getScene()
    {
        return scene;
    }

    // Rimuove la vista dal ruolo di observer e arresta le animazioni attive per rilasciare correttamente le risorse.
    public void close()
    {
        closed = true;
        coastalDemo.stop();
        tickHold.stop();
        tickGate.cancelSequence();
        tickCooldown.stop();
        if (performanceTimer != null)
        {
            performanceTimer.stop();
        }
        tickExecutor.shutdown();

        if (observerRegistered)
        {
            controller.removeObserver(this);
            observerRegistered = false;
        }

        if (defeatSoundPlayed)
        {
            soundManager.stopDefeatSound();
        }

        toastHidePause.stop();
        achievementNotificationView.stop();
        mailboxView.stop();
        ufoEncounterView.stop();
        sea.setActive(false);
        news.stop();
        eventAnimationView.stop();
        gridView.getDayNight().stop();
        soundManager.stopGameplaySounds();
        gridView.stop();
        invitationView.stop();
    }

    // Mostra le notifiche dei nuovi obiettivi sbloccati.
    private void checkNewAchievements()
    {
        Achievement achievement = controller.consumeNewlyUnlockedAchievement();

        boolean unlockedSomething = false;

        while (achievement != null)
        {
            unlockedSomething = true;

            achievementNotificationView.show(achievement);

            achievement = controller.consumeNewlyUnlockedAchievement();
        }

        if (unlockedSomething)
        {
            achievementSaveAction.run();
        }
    }
}
