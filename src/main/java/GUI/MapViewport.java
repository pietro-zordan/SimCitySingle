package GUI;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.geometry.Point2D;
import javafx.geometry.Bounds;
import javafx.geometry.BoundingBox;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

public final class MapViewport
{
    private static final double MIN_ZOOM = 0.50;
    private static final double MAX_ZOOM = 1.60;
    private static final double ZOOM_STEP = 0.10;
    private static final double VIEWPORT_WIDTH = 660;
    private static final double VIEWPORT_HEIGHT = 660;
    private static final double EXPANSION_ANIMATION_DURATION = 850;
    // Lascia alla 30x30 circa la stessa cornice visibile della vecchia 20x20.
    private static final double FIT_MARGIN = 40;
    private static final double KEYBOARD_PAN_PIXELS = 60;
    private static final double MISSILE_OVERLAY_RUNWAY = 150;

    private final StackPane zoomPane;
    private final Group zoomGroup;
    private final StackPane mapHolder;
    private final ScrollPane scrollPane;
    private final StackPane viewportLayer;
    private final Node mapContent;
    private final StackPane eventOverlay;
    private final Label zoomLabel = new Label();
    private final VBox view;
    private final HBox zoomControls;
    private final HBox zoomButtons;
    private boolean expanded;
    private boolean missileActive;
    private Timeline missilePan;
    private double savedH, savedV;
    private double zoom = 1.0;
    private Timeline zoomAnimation;

    // Crea il contenitore della mappa con i controlli di zoom e scorrimento.
    public MapViewport(Node mapContent, double initialGridWidth, double initialGridHeight, boolean expanded)
    {
        if (mapContent == null)
        {
            throw new IllegalArgumentException("Map content cannot be null");
        }

        this.expanded = expanded;
        this.mapContent = mapContent;
        zoomPane = new StackPane(mapContent);
        zoomGroup = new Group(zoomPane);
        mapHolder = new StackPane(zoomGroup);
        mapHolder.setAlignment(Pos.CENTER);
        mapHolder.setMinSize(expanded ? VIEWPORT_WIDTH : initialGridWidth,
                expanded ? VIEWPORT_HEIGHT : initialGridHeight);

        scrollPane = new ScrollPane(mapHolder);
        scrollPane.getStyleClass().add("island-map");
        // Il focus azzurro dello ScrollPane disegnava un secondo quadrato
        // attorno alla mappa, assente prima dell'espansione.
        scrollPane.setFocusTraversable(false);
        scrollPane.setStyle(
                "-fx-background-color: transparent; -fx-background: transparent;"
                        + "-fx-background-insets: -4;"
                        + "-fx-background-radius: 3;"
                        + "-fx-border-color: transparent;"
                        + "-fx-border-width: 0;"
                        + "-fx-focus-color: transparent;"
                        + "-fx-faint-focus-color: transparent;"
                        + "-fx-padding: 0;"
        );
        scrollPane.setPrefViewportWidth(expanded ? VIEWPORT_WIDTH : initialGridWidth);
        scrollPane.setPrefViewportHeight(expanded ? VIEWPORT_HEIGHT : initialGridHeight);
        scrollPane.setMaxSize(expanded ? VIEWPORT_WIDTH + 18 : initialGridWidth,
                expanded ? VIEWPORT_HEIGHT + 18 : initialGridHeight);
        scrollPane.setPannable(true);
        scrollPane.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, event ->
        {
            if (!missileActive) stopMissilePan();
        });
        scrollPane.setFitToWidth(false);
        scrollPane.setFitToHeight(false);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        // Anche se JavaFX non ricalcola subito il prefWidth di un Group
        // scalato, lo ScrollPane deve conoscere la nuova area scorrevole.
        zoomPane.scaleXProperty().addListener(new ChangeListener<Number>()
        {
            // Aggiorna le dimensioni del contenitore quando cambia l'area visibile.
            @Override
            public void changed(ObservableValue<? extends Number> value, Number oldScale, Number newScale)
            {
                updateMapHolderSize();
            }
        });

        /*
         * Le animazioni di evento vivono sopra lo ScrollPane, non dentro
         * zoomPane. Il missile rimane leggibile a ogni scala e non altera
         * le dimensioni usate per zoom, scrollbar o centratura.
         */
        eventOverlay = new StackPane();
        eventOverlay.setMouseTransparent(true);
        eventOverlay.setPickOnBounds(false);

        Rectangle overlayClip = new Rectangle();
        // Il missile deve essere visibile prima di raggiungere il bordo della
        // città; l'overlay rimane fuori dal layout e non allarga il viewport.
        overlayClip.setX(-MISSILE_OVERLAY_RUNWAY);
        overlayClip.setY(-MISSILE_OVERLAY_RUNWAY);
        overlayClip.widthProperty().bind(eventOverlay.widthProperty().add(2 * MISSILE_OVERLAY_RUNWAY));
        overlayClip.heightProperty().bind(eventOverlay.heightProperty().add(2 * MISSILE_OVERLAY_RUNWAY));
        eventOverlay.setClip(overlayClip);

        viewportLayer = new StackPane(scrollPane, eventOverlay);
        viewportLayer.setAlignment(Pos.CENTER);

        Button zoomOutButton = new Button("-");
        Button zoomInButton = new Button("+");
        Button fitGridButton = new Button("Fit");
        zoomLabel.setMinWidth(48);
        zoomLabel.setAlignment(Pos.CENTER);

        zoomOutButton.setOnAction(new EventHandler<ActionEvent>()
        {
            // Riduce il livello di zoom.
            @Override
            public void handle(ActionEvent event)
            {
                setZoom(zoom - ZOOM_STEP);
            }
        });

        zoomInButton.setOnAction(new EventHandler<ActionEvent>()
        {
            // Aumenta il livello di zoom.
            @Override
            public void handle(ActionEvent event)
            {
                setZoom(zoom + ZOOM_STEP);
            }
        });

        fitGridButton.setOnAction(new EventHandler<ActionEvent>()
        {
            // Adatta lo zoom alla dimensione della griglia.
            @Override
            public void handle(ActionEvent event)
            {
                animateToFit();
            }
        });

        scrollPane.addEventFilter(ScrollEvent.SCROLL, new EventHandler<ScrollEvent>()
        {
            // Gestisce lo zoom tramite lo scorrimento del mouse quando la mappa è espansa.
            @Override
            public void handle(ScrollEvent event)
            {
                if (missileActive || (MapViewport.this.expanded && event.isInertia()))
                {
                    event.consume();
                    return;
                }
                if (mapContent.getParent() != zoomPane || !MapViewport.this.expanded || event.getDeltaY() == 0)
                {
                    return;
                }

                if (event.getDeltaY() > 0)
                {
                    setZoom(zoom + ZOOM_STEP);
                }
                else
                {
                    setZoom(zoom - ZOOM_STEP);
                }

                event.consume();
            }
        });

        zoomButtons = new HBox(6, zoomOutButton, zoomLabel, zoomInButton, fitGridButton);
        zoomButtons.setAlignment(Pos.CENTER);
        zoomButtons.setVisible(expanded);
        zoomButtons.setManaged(expanded);

        zoomControls = new HBox(6, zoomButtons);
        zoomControls.setAlignment(Pos.CENTER);
        zoomControls.setMaxWidth(HBox.USE_PREF_SIZE);
        zoomControls.getStyleClass().add("island-zoom");

        zoomControls.setVisible(expanded);
        zoomControls.setManaged(expanded);

        view = new VBox(5, viewportLayer, zoomControls);
        view.setAlignment(Pos.CENTER);

        updateZoomLabel();
        centerMap();
    }

    // Affianca i comandi della mappa a Fit, fuori dalla griglia e dalla barra delle costruzioni.
    void addMapControl(Node control)
    {
        zoomControls.getChildren().add(control);
        // I controlli aggiuntivi (come il traffico) sono disponibili anche prima dello zoom.
        zoomControls.setVisible(true);
        zoomControls.setManaged(true);
    }

    // Durante il volo si blocca la navigazione manuale, senza cambiare la scala scelta.
    void setMissileActive(boolean active)
    {
        if (missileActive == active) return;
        missileActive = active;
        zoomControls.setDisable(active);
        scrollPane.setMouseTransparent(active);
        stopMissilePan();
        if (active)
        {
            if (zoomAnimation != null) zoomAnimation.pause();
            // Se il lancio coincide con l'espansione, anche la finestra e l'overlay
            // devono già avere le nuove dimensioni prima di misurare il bersaglio.
            view.getScene().getRoot().layout();
            savedH = scrollPane.getHvalue();
            savedV = scrollPane.getVvalue();
        }
        else if (zoomAnimation != null) zoomAnimation.play();
        else panTo(savedH, savedV, null);
    }

    void frameMissileImpact(Point2D point, EventHandler<ActionEvent> launch)
    {
        Bounds window = visibleIsland(eventOverlay);
        Bounds content = mapHolder.getLayoutBounds();
        Bounds clip = scrollPane.getViewportBounds();
        double h = MissileFlight.scroll(savedH, content.getWidth() - clip.getWidth(),
                window.getMinX(), window.getWidth(), point.getX());
        double v = MissileFlight.scroll(savedV, content.getHeight() - clip.getHeight(),
                window.getMinY(), window.getHeight(), point.getY());
        panTo(h, v, launch);
    }

    private void panTo(double h, double v, EventHandler<ActionEvent> launch)
    {
        if (h == scrollPane.getHvalue() && v == scrollPane.getVvalue())
        {
            if (launch != null) launch.handle(new ActionEvent());
            return;
        }
        missilePan = new Timeline(new KeyFrame(Duration.millis(250),
                new KeyValue(scrollPane.hvalueProperty(), h, Interpolator.EASE_BOTH),
                new KeyValue(scrollPane.vvalueProperty(), v, Interpolator.EASE_BOTH)));
        missilePan.setOnFinished(event ->
        {
            missilePan = null;
            scrollPane.layout();
            if (launch != null) launch.handle(event);
        });
        missilePan.play();
    }

    private void stopMissilePan()
    {
        if (missilePan != null) missilePan.stop();
        missilePan = null;
    }

    // Applica lo zoom alla mappa espansa rispettando i limiti di ingrandimento.
    private void setZoom(double requestedZoom)
    {
        if (missileActive || !expanded)
        {
            return;
        }

        if (zoomAnimation != null)
        {
            zoomAnimation.stop();
            zoomAnimation = null;
        }

        stopMissilePan();
        double newZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, requestedZoom));
        if (Math.abs(newZoom - zoom) < 0.0001)
        {
            return;
        }

        zoom = newZoom;
        zoomPane.setScaleX(zoom);
        zoomPane.setScaleY(zoom);
        // Ricalcola subito lo scorrimento prima di posizionare gli effetti del prossimo fotogramma.
        scrollPane.layout();
        updateZoomLabel();
    }

    // Registra le scorciatoie da tastiera per controllare la mappa.
    public void installKeyboardShortcuts(Scene scene)
    {
        scene.addEventFilter(KeyEvent.KEY_TYPED, new EventHandler<KeyEvent>()
        {
            // Gestisce le scorciatoie basate sui caratteri digitati.
            @Override
            public void handle(KeyEvent event)
            {
                if (missileActive || mapContent.getParent() != zoomPane || !expanded || event.getTarget() instanceof TextInputControl
                        || event.isAltDown() || event.isControlDown() || event.isMetaDown())
                {
                    return;
                }

                // KEY_TYPED usa il carattere reale della tastiera: funziona
                // anche con layout italiani e tastierini Mac/Windows.
                if ("+".equals(event.getCharacter()))
                {
                    setZoom(zoom + ZOOM_STEP);
                    event.consume();
                }
                else if ("-".equals(event.getCharacter()))
                {
                    setZoom(zoom - ZOOM_STEP);
                    event.consume();
                }
            }
        });

        scene.addEventFilter(KeyEvent.KEY_PRESSED, new EventHandler<KeyEvent>()
        {
            // Gestisce le scorciatoie basate sui tasti premuti.
            @Override
            public void handle(KeyEvent event)
            {
                if (missileActive || mapContent.getParent() != zoomPane || !expanded || event.getTarget() instanceof TextInputControl
                        || event.isAltDown() || event.isControlDown() || event.isMetaDown())
                {
                    return;
                }

                KeyCode key = event.getCode();
                if (key == KeyCode.LEFT || key == KeyCode.RIGHT)
                {
                    panHorizontally(key == KeyCode.LEFT ? -1 : 1);
                }
                else if (key == KeyCode.UP || key == KeyCode.DOWN)
                {
                    panVertically(key == KeyCode.UP ? -1 : 1);
                }
                else
                {
                    return;
                }

                event.consume();
            }
        });
    }

    // Sposta la visuale in orizzontale quando la mappa supera la larghezza dell'area visibile.
    private void panHorizontally(int direction)
    {
        stopMissilePan();
        scrollPane.layout();
        double overflow = mapHolder.getBoundsInLocal().getWidth() - scrollPane.getViewportBounds().getWidth();
        if (overflow > 0)
        {
            double requestedPosition = scrollPane.getHvalue() + direction * KEYBOARD_PAN_PIXELS / overflow;
            scrollPane.setHvalue(Math.max(0, Math.min(1, requestedPosition)));
        }
    }

    // Aggiorna le dimensioni del contenitore della mappa espansa.
    private void updateMapHolderSize()
    {
        if (!expanded)
        {
            return;
        }

        double scale = zoomPane.getScaleX();
        mapHolder.setPrefSize(Math.max(VIEWPORT_WIDTH, zoomPane.getLayoutBounds().getWidth() * scale),
                Math.max(VIEWPORT_HEIGHT, zoomPane.getLayoutBounds().getHeight() * scale));
    }

    // Sposta la visuale in verticale quando la mappa supera l'altezza dell'area visibile.
    private void panVertically(int direction)
    {
        stopMissilePan();
        scrollPane.layout();
        double overflow = mapHolder.getBoundsInLocal().getHeight() - scrollPane.getViewportBounds().getHeight();
        if (overflow > 0)
        {
            double requestedPosition = scrollPane.getVvalue() + direction * KEYBOARD_PAN_PIXELS / overflow;
            scrollPane.setVvalue(Math.max(0, Math.min(1, requestedPosition)));
        }
    }

    // Dopo un'espansione riduce dolcemente lo zoom fino a mostrare l'intera nuova griglia e centra la visuale.
    public void animateToFit()
    {
        if (missileActive) return;
        stopMissilePan();
        if (!expanded)
        {
            expanded = true;
            mapHolder.setMinSize(VIEWPORT_WIDTH, VIEWPORT_HEIGHT);
            scrollPane.setPrefViewportWidth(VIEWPORT_WIDTH);
            scrollPane.setPrefViewportHeight(VIEWPORT_HEIGHT);
            scrollPane.setMaxSize(VIEWPORT_WIDTH + 18, VIEWPORT_HEIGHT + 18);
            zoomButtons.setVisible(true);
            zoomButtons.setManaged(true);
            zoomControls.setVisible(true);
            zoomControls.setManaged(true);
        }

        zoomPane.applyCss();
        zoomPane.layout();
        scrollPane.applyCss();
        scrollPane.layout();
        updateMapHolderSize();

        double contentWidth = zoomPane.getLayoutBounds().getWidth();
        double contentHeight = zoomPane.getLayoutBounds().getHeight();
        // Durante il passaggio 20x20 -> 30x30 il vecchio viewport può ancora
        // avere le dimensioni della 20x20 fino al prossimo impulso grafico.
        double viewportWidth = VIEWPORT_WIDTH;
        double viewportHeight = VIEWPORT_HEIGHT;

        if (contentWidth <= 0 || contentHeight <= 0 || viewportWidth <= 0 || viewportHeight <= 0)
        {
            Platform.runLater(new Runnable()
            {
                // Riprova ad adattare la mappa quando il layout è disponibile.
                @Override
                public void run()
                {
                    animateToFit();
                }
            });
            return;
        }

        double fitZoom = Math.min((viewportWidth - FIT_MARGIN) / contentWidth,
                (viewportHeight - FIT_MARGIN) / contentHeight);
        fitZoom = Math.max(MIN_ZOOM, Math.min(1.0, fitZoom));

        if (zoomAnimation != null)
        {
            zoomAnimation.stop();
        }

        final double targetZoom = fitZoom;
        zoomAnimation = new Timeline(new KeyFrame(Duration.millis(EXPANSION_ANIMATION_DURATION),
                new KeyValue(zoomPane.scaleXProperty(), targetZoom, Interpolator.EASE_BOTH),
                new KeyValue(zoomPane.scaleYProperty(), targetZoom, Interpolator.EASE_BOTH),
                new KeyValue(scrollPane.hvalueProperty(), 0.5, Interpolator.EASE_BOTH),
                new KeyValue(scrollPane.vvalueProperty(), 0.5, Interpolator.EASE_BOTH)));

        zoomAnimation.setOnFinished(new EventHandler<ActionEvent>()
        {
            // Memorizza il livello di zoom raggiunto al termine dell'animazione.
            @Override
            public void handle(ActionEvent event)
            {
                zoom = targetZoom;
                updateZoomLabel();
                zoomAnimation = null;
            }
        });

        zoomAnimation.play();
    }

    // Aggiorna l'etichetta con la percentuale di zoom.
    private void updateZoomLabel()
    {
        zoomLabel.setText(Math.round(zoom * 100) + "%");
    }

    // Programma il centraggio della mappa sul thread grafico.
    private void centerMap()
    {
        Platform.runLater(new Runnable()
        {
            // Imposta le barre di scorrimento al centro.
            @Override
            public void run()
            {
                scrollPane.setHvalue(0.5);
                scrollPane.setVvalue(0.5);
            }
        });
    }

    boolean isExpanded()
    {
        return expanded;
    }

    // Include sia lo zoom della mappa sia il ridimensionamento dell'interfaccia.
    double cellSizeOnScreen()
    {
        return GridView.CELL_SIZE * mapContent.getLocalToSceneTransform().getMxx();
    }

    // La costa segue solo la parte della griglia visibile dopo zoom e scorrimento.
    Bounds visibleIsland(Node background)
    {
        return visibleIsland(background, fullIsland(background));
    }

    Bounds fullIsland(Node background)
    {
        return background.sceneToLocal(mapContent.localToScene(mapContent.getLayoutBounds()));
    }

    Bounds visibleIsland(Node background, Bounds grid)
    {
        Bounds clip = scrollPane.getViewportBounds();
        Bounds window = background.sceneToLocal(scrollPane.localToScene(
                new BoundingBox(0, 0, clip.getWidth(), clip.getHeight())));
        return intersection(grid, window);
    }

    static Bounds intersection(Bounds grid, Bounds window)
    {
        double x = Math.max(grid.getMinX(), window.getMinX());
        double y = Math.max(grid.getMinY(), window.getMinY());
        double width = Math.min(grid.getMaxX(), window.getMaxX()) - x;
        double height = Math.min(grid.getMaxY(), window.getMaxY()) - y;
        return new BoundingBox(x, y, Math.max(0, width), Math.max(0, height));
    }

    // Restituisce il livello grafico dedicato agli effetti degli eventi.
    public StackPane getEventOverlay()
    {
        return eventOverlay;
    }

    // Restituisce il contenitore grafico della mappa.
    public VBox getView()
    {
        return view;
    }
}
