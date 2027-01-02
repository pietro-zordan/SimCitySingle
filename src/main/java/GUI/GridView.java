package GUI;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

// import Events.EnemyInvasion;
import Events.EventType;
import controller.Controller;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.geometry.Bounds;
import javafx.geometry.VPos;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.util.Duration;
import model.ConstructionType;
import model.Product;
import model.Road;
import model.Traffic;
import model.PortTrade;
import model.ExplosionInfo;

// Rappresenta la griglia con due Canvas: uno per gli edifici, uno per gli effetti temporanei.
// Il modello e il controller restano separati dalla rappresentazione grafica.
public final class GridView
{
    static final int CELL_SIZE = 30; // pixel
    static final double EARTHQUAKE_SECONDS = 5.0;
    private static final double CRISIS_OVERLAY_OPACITY = 0.16;
    private static final Paint MILITARY_CAMOUFLAGE = createMilitaryCamouflagePattern();

    private final Controller controller;
    private final Consumer<String> errorHandler;
    private final Runnable demolitionSound;
    private final Runnable placementSound;
    private final Runnable expansionSound;
    private Runnable expansionViewAction;
    private final GridPane view;
    private final Label infoLabel;
    private SignalMenu signalMenu;
    private static final Color CRISIS_BORDER = Color.web("#a76cdd");
    private static final Color CRISIS_FILL = Color.web("#171326");
    private static final Color GRASS_BORDER = Color.web("#6F8F55");
    private static final Color GRASS_ICON = Color.web("#2F5D31");
    private static final Color ROAD_PREVIEW = Color.rgb(60, 185, 230, 0.42);
    private static final Color SPARK_COLOR = Color.web("#f0d7ff");
    private static final Font POWER_FONT = Font.font("System", 16);
    private static final Font BOOST_FONT = Font.font("System", FontWeight.BOLD, 22);
    private static final Font GRASS_FONT = Font.font("System", FontWeight.BOLD, 21);
    private static final Font SPARK_FONT = Font.font("System", FontWeight.BOLD, 13);

    private final Canvas buildingsCanvas = new Canvas();
    private final Canvas effectsCanvas = new Canvas();
    private final DayNightView dayNight = new DayNightView();
    private final StackPane canvasLayer = new StackPane(buildingsCanvas,
            dayNight.getSnowCover(), dayNight.getShade(), dayNight.getLights(),
            dayNight.getCityLife(), dayNight.brigade(), dayNight.getMapFlakes(), dayNight.getMapRain(),
            dayNight.wave().land, effectsCanvas);
    private final VenueZoom zoom = new VenueZoom(canvasLayer);
    private Controller.CellState[][] renderedStates;
    private boolean[][] crisisCells;
    private boolean hasRenderedFrame;
    private boolean lastRenderedCrisisState;
    private boolean roadPreviewVisible;
    private boolean effectsVisible;

    private record CellPosition(int row, int column) { }
    private final List<CellPosition> crisisEligibleSparks = new ArrayList<>();
    private final List<CellPosition> crisisVisibleSparks = new ArrayList<>();
    private final Random crisisRandom = new Random();
    private Timeline crisisSparkTimeline;
    private boolean energyCrisisActive;

    /* Invasione nemica temporaneamente disattivata.
    private InvasionAnimation invasion;
    private double invasionTime;
    private Runnable invasionExplosionSound;
    private EnemyInvasion.Plan survivors;
    private boolean mouseTransparentBeforeInvasion;
    */
    private boolean earthquakeActive;
    private boolean mouseTransparentBeforeEarthquake;
    private final List<CellPosition> earthquakeCells = new ArrayList<>();
    private final Map<CellPosition, EarthquakeGhost> earthquakeGhosts = new HashMap<>();
    private record EarthquakeGhost(double delay, double duration) { }
    private WritableImage earthquakeSnapshot;
    private double earthquakeProgress;

    // Un solo tooltip viene riutilizzato per tutta la griglia.
    private final Tooltip cellTooltip = new Tooltip();
    private final PauseTransition tooltipDelay = new PauseTransition(Duration.millis(100));
    private CellPosition hoveredCell;
    private Point2D pointerOnMap;
    private CellPosition pressedCell;
    private double tooltipX;
    private double tooltipY;

    private boolean trafficVisible;
    private Road.Kind selectedRoad = Road.Kind.CLASSIC;
    private ConstructionType selectedType = ConstructionType.COMMERCIAL;
    private boolean demolitionActive = false;
    private boolean roadDragActive;
    private RoadStroke stroke;
    private CellPosition roadOrigin;
    private int dragOffsetRow, dragOffsetColumn;
    private String roadError;

    // Inizializza i due livelli grafici e i gestori del mouse.
    public GridView(Controller controller, Consumer<String> errorHandler,
            Runnable demolitionSound, Runnable placementSound, Runnable expansionSound)
    {
        if (controller == null || errorHandler == null || demolitionSound == null || placementSound == null
                || expansionSound == null)
        {
            throw new IllegalArgumentException("Grid view dependencies cannot be null");
        }

        this.controller = controller;
        this.errorHandler = errorHandler;
        this.demolitionSound = demolitionSound;
        this.placementSound = placementSound;
        this.expansionSound = expansionSound;

        // ---------- GRIGLIA CENTRATA ----------
        view = new GridPane();
        view.setHgap(1);
        view.setVgap(1);
        view.setPadding(Insets.EMPTY);
        view.setAlignment(Pos.CENTER);

        infoLabel = new Label("Clicca su una casella per colorarla");
        infoLabel.setPadding(new Insets(5));

        effectsCanvas.setMouseTransparent(true);
        canvasLayer.setStyle("-fx-background-color: #95a8af;");
        view.add(canvasLayer, 0, 0);
        view.getChildren().add(zoom);
        dayNight.onMapFrame = this::refreshVenue;
        configureMouse();
        rebuildCells();
        dayNight.parkDryness.addListener(observable -> refreshParks());
    }

    // La siccità cambia l'aspetto dei soli parchi, senza richiedere un tick.
    private void refreshParks()
    {
        zoom.invalidateMap();
        if (earthquakeActive) return;
        for (int row = 0; row < renderedStates.length; row++)
        {
            for (int col = 0; col < renderedStates[row].length; col++)
            {
                var state = renderedStates[row][col];
                if (state != null && state.displayType() == ConstructionType.PARK && !state.onFire())
                    drawCell(buildingsCanvas.getGraphicsContext2D(), cellX(col), cellY(row), state, crisisCells[row][col]);
            }
        }
    }

    // Ricrea la rappresentazione grafica quando cambia la dimensione della griglia.
    private void rebuildCells()
    {
        // clearInvasion();
        clearEarthquake();
        stop();
        pointerOnMap = null;
        pressedCell = null;
        roadDragActive = false;
        roadPreviewVisible = false;

        int rows = controller.getNumberOfRows();
        int columns = controller.getNumberOfColumns();
        renderedStates = new Controller.CellState[rows][columns];
        crisisCells = new boolean[rows][columns];
        crisisEligibleSparks.clear();
        effectsVisible = false;
        effectsCanvas.setVisible(false);
        hasRenderedFrame = false;

        double width = getGridVisualWidth();
        double height = getGridVisualHeight();
        buildingsCanvas.setWidth(width);
        buildingsCanvas.setHeight(height);
        effectsCanvas.setWidth(width);
        effectsCanvas.setHeight(height);
        dayNight.resize(width, height, CELL_SIZE + view.getHgap());
        canvasLayer.setMinSize(width, height);
        canvasLayer.setPrefSize(width, height);
        canvasLayer.setMaxSize(width, height);
        // Anche un effetto non gestito dal layout può allargare il Group dello zoom.
        // Limita i detriti dei veicoli alla griglia per non far scattare le barre di scorrimento.
        canvasLayer.setClip(new Rectangle(width, height));

        // Le celle vuote sono già visibili anche prima del primo aggiornamento del modello.
        for (int row = 0; row < rows; row++)
        {
            for (int column = 0; column < columns; column++)
            {
                drawCell(buildingsCanvas.getGraphicsContext2D(), cellX(column), cellY(row), null, false);
            }
        }
        drawEffects();
    }

    // Mantiene sincronizzate le dimensioni della GUI con quelle del modello.
    public void ensureGridSize()
    {
        if (renderedStates == null || renderedStates.length != controller.getNumberOfRows()
                || renderedStates[0].length != controller.getNumberOfColumns())
        {
            rebuildCells();
            if (expansionViewAction != null) expansionViewAction.run();
            expansionSound.run();
        }
    }

    // Converte le coordinate del mouse in una cella, ignorando lo spazio fra le celle.
    private CellPosition cellAt(MouseEvent event)
    {
        return cellAt(event.getSceneX(), event.getSceneY());
    }

    // Centro del primo focolaio visibile, in frazioni della griglia.
    Point2D fireLocation()
    {
        for (int r = 0; r < renderedStates.length; r++)
            for (int c = 0; c < renderedStates[r].length; c++)
                if (renderedStates[r][c] != null && renderedStates[r][c].onFire())
                    return new Point2D((c + 0.5) / renderedStates[r].length, (r + 0.5) / renderedStates.length);
        return null;
    }

    // La scorciatoia genera il lampo solo se il modello accetta il bersaglio, anche sotto la pioggia.
    Point2D igniteRandomVisibleBuilding(Bounds sceneBounds)
    {
        Bounds area = buildingsCanvas.sceneToLocal(sceneBounds);
        List<CellPosition> targets = new ArrayList<>();
        for (int row = 0; row < controller.getNumberOfRows(); row++)
        {
            double y = cellY(row) + CELL_SIZE / 2.0;
            if (y < area.getMinY() || y > area.getMaxY()) continue;
            for (int column = 0; column < controller.getNumberOfColumns(); column++)
            {
                double x = cellX(column) + CELL_SIZE / 2.0;
                if (area.contains(x, y) && controller.isLightningTarget(row, column))
                {
                    targets.add(new CellPosition(row, column));
                }
            }
        }
        if (targets.isEmpty()) return null;
        int index = java.util.concurrent.ThreadLocalRandom.current().nextInt(targets.size());
        CellPosition hit = targets.get(index);
        if (!controller.igniteFromLightning(hit.row(), hit.column())) return null;
        return getCellCenterInScene(hit.row(), hit.column());
    }

    void lightningAt(Point2D scenePoint, boolean canIgnite)
    {
        Point2D p = buildingsCanvas.sceneToLocal(scenePoint);
        dayNight.getCityLife().details.add(CityDetails.Kind.SCORCH, p.getX(), p.getY(), dayNight.seconds());
        CellPosition hit = cellAt(scenePoint.getX(), scenePoint.getY());
        if (canIgnite && hit != null) controller.igniteFromLightning(hit.row(), hit.column());
    }

    private void showDetail(CityDetails.Kind kind, int row, int column)
    {
        dayNight.getCityLife().details.add(kind, cellX(column) + CELL_SIZE / 2.0,
                cellY(row) + CELL_SIZE / 2.0, dayNight.seconds());
    }

    private CellPosition cellAt(double sceneX, double sceneY)
    {
        return cellAt(sceneX, sceneY, false);
    }

    private CellPosition cellAt(double sceneX, double sceneY, boolean hover)
    {
        Point2D point = buildingsCanvas.sceneToLocal(sceneX, sceneY);
        if (point.getX() < 0 || point.getY() < 0)
        {
            return null;
        }

        int column = (int) (point.getX() / (CELL_SIZE + view.getHgap()));
        int row = (int) (point.getY() / (CELL_SIZE + view.getVgap()));
        if (renderedStates == null || row >= renderedStates.length || column >= renderedStates[0].length)
            return null;
        // I nove settori dello stadio e le loro giunture hanno un solo centro per lo zoom.
        var state = renderedStates[row][column];
        if (hover && impactCenter != null && Math.abs(impactCenter.row()-row) <= 1
                && Math.abs(impactCenter.column()-column) <= 1) return impactCenter;
        if (hover && state != null && state.stadium() != null)
        {
            var section = state.stadium();
            return new CellPosition(row + 1 - section.row(), column + 1 - section.column());
        }
        if (point.getX() - cellX(column) > CELL_SIZE || point.getY() - cellY(row) > CELL_SIZE)
        {
            return null;
        }
        return new CellPosition(row, column);
    }

    // I due Canvas condividono un solo gruppo di gestori del mouse.
    private void configureMouse()
    {
        buildingsCanvas.setOnMouseClicked(event ->
        {
            // Tutta la griglia è un solo Canvas. Un trascinamento può generare un clic anche su un'altra cella.
            CellPosition start = pressedCell;
            pressedCell = null;
            CellPosition cell = cellAt(event);
            if (start != null && start.equals(cell) && event.isStillSincePress()
                    && (selectedType != ConstructionType.ROAD || demolitionActive))
            {
                handleCellClick(cell.row(), cell.column());
            }
        });

        buildingsCanvas.setOnMousePressed(event ->
        {
            pointerOnMap = null;
            hideTooltip();
            CellPosition cell = cellAt(event);
            pressedCell = cell;
            if (cell != null && selectedType == ConstructionType.ROAD
                    && !demolitionActive && event.getButton() == MouseButton.PRIMARY)
            {
                pressedCell = null;
                startRoadDrag(cell.row(), cell.column());
                event.consume();
            }
        });

        buildingsCanvas.setOnMouseDragged(event ->
        {
            if (roadDragActive)
            {
                updateRoadDrag(event);
                event.consume();
            }
        });

        buildingsCanvas.setOnMouseReleased(event ->
        {
            if (event.isStillSincePress()) pointerOnMap = new Point2D(event.getSceneX(), event.getSceneY());
            if (roadDragActive && event.getButton() == MouseButton.PRIMARY)
            {
                updateRoadDrag(event);
                finishRoadDrag();
                event.consume();
            }
        });

        buildingsCanvas.setOnMouseMoved(this::updateHoveredCell);
        buildingsCanvas.setOnMouseExited(event ->
        {
            pointerOnMap = null;
            hideTooltip();
        });
        tooltipDelay.setOnFinished(event ->
        {
            if (hoveredCell != null && !earthquakeActive && !cellTooltip.getText().isEmpty()
                    && buildingsCanvas.getScene() != null
                    && buildingsCanvas.getScene().getWindow() != null
                    && buildingsCanvas.getScene().getWindow().isShowing())
            {
                if (zoom.isVisible())
                {
                    Bounds bounds = zoom.localToScreen(zoom.getBoundsInLocal());
                    cellTooltip.show(buildingsCanvas, bounds.getMinX(), bounds.getMaxY() + 4);
                }
                else cellTooltip.show(buildingsCanvas, tooltipX + 10, tooltipY + 12);
            }
        });
    }

    // Calcola le coordinate locali di una cella sui Canvas.
    private double cellX(int column)
    {
        return column * (CELL_SIZE + view.getHgap());
    }

    private double cellY(int row)
    {
        return row * (CELL_SIZE + view.getVgap());
    }

    // Aggiorna il tooltip condiviso quando il puntatore cambia cella.
    private void updateHoveredCell(MouseEvent event)
    {
        CellPosition cell = cellAt(event.getSceneX(), event.getSceneY(), true);
        pointerOnMap = new Point2D(event.getSceneX(), event.getSceneY());
        tooltipX = event.getScreenX();
        tooltipY = event.getScreenY();
        if (Objects.equals(cell, hoveredCell))
        {
            return;
        }

        hideTooltip();
        hoveredCell = cell;
        if (selectedType == ConstructionType.STADIUM) drawEffects();
        refreshTooltip();
    }

    private void refreshVenue()
    {
        if (hoveredCell == null || earthquakeActive)
        {
            zoom.hide();
            return;
        }
        int row = hoveredCell.row(), column = hoveredCell.column();
        var state = renderedStates[row][column];
        if (state != null && state.stadium() != null && state.stadium().work() == model.Stadium.BUILD_TICKS
                && !controller.matchCalendar().status().equals(cellTooltip.getText()))
            refreshTooltip();
        else updateZoom(row, column, state);
    }

    // Il cursore può restare fermo durante l'inizio e la fine dello spettacolo.
    private void updateZoom(int row, int column, Controller.CellState state)
    {
        var life = dayNight.getCityLife();
        boolean show = hoveredCell.equals(impactCenter);
        if (!show && life.isVisible() && state != null)
        {
            if (state.stadium() != null)
                show = life.match.playingAt(row, column);
            else if (state.type() == ConstructionType.CASINO)
                show = life.vip.at(row, column) || life.shuttle.arrivingAt(row, column);
        }
        if (show) zoom.focus(cellX(column)+CELL_SIZE/2.0, cellY(row)+CELL_SIZE/2.0, this, stadiumImpact);
        else zoom.hide();
    }

    // Solo le celle nel riquadro, usando gli stessi disegni di strade, edifici e luci.
    void drawZoomMap(GraphicsContext base, SnowCover snow, GraphicsContext lights, double left, double top)
    {
        int lastRow = Math.min(renderedStates.length-1, (int) (top+VenueZoom.CROP)/31);
        int lastCol = Math.min(renderedStates[0].length-1, (int) (left+VenueZoom.CROP)/31);
        for (int r = (int) top/31; r <= lastRow; r++)
        {
            for (int c = (int) left/31; c <= lastCol; c++)
            {
                var cell = renderedStates[r][c];
                double x = cellX(c), y = cellY(r);
                drawCell(base, x, y, cell, crisisCells[r][c], snow);
                DayNightView.paintLights(lights, x, y, r, c, cell);
                if (!isRoad(r,c)) continue;
                if (roadsJoin(r,c,r,c+1))
                {
                    paintRoadSeam(base,r,c,r,c+1,x+30,y,1,true);
                    snow.roadSeam(x+30,y,1,30,true);
                }
                if (roadsJoin(r,c,r+1,c))
                {
                    paintRoadSeam(base,r,c,r+1,c,x,y+30,1,false);
                    snow.roadSeam(x,y+30,30,1,true);
                }
            }
        }
        int row = hoveredCell.row(), col = hoveredCell.column();
        var center = renderedStates[row][col];
        if (center != null && center.stadium() != null && center.stadium().work() == model.Stadium.BUILD_TICKS)
            StadiumArt.zoom(base, cellX(col-1), cellY(row-1));
    }

    // Mostra informazioni soltanto per le costruzioni che avevano un tooltip nella vista originale.
    private void refreshTooltip()
    {
        if (hoveredCell == null || earthquakeActive)
        {
            return;
        }

        int row = hoveredCell.row();
        int column = hoveredCell.column();
        Controller.CellState state = renderedStates[row][column];
        String message = "";
        updateZoom(row, column, state);

        if (state != null && !state.empty())
        {
            if (state.roadKind() != null && controller.trafficEnabled())
            {
                Road.Kind kind = state.roadKind();
                double percent = Math.round(1000.0 * state.traffic() / kind.capacity) / 10.0;
                message = kind.label + "  ·  " + state.traffic() + " / " + kind.capacity
                        + " veicoli/tick  ·  " + Double.toString(percent).replace('.', ',') + "%";
                var queues = state.queues();
                if (queues.peak() > 0)
                {
                    message += "\nCoda in avvicinamento";
                    if (queues.north() > 0) message += "  ↑ " + Math.round(100.0 * queues.north() / kind.capacity) + "%";
                    if (queues.east() > 0) message += "  → " + Math.round(100.0 * queues.east() / kind.capacity) + "%";
                    if (queues.south() > 0) message += "  ↓ " + Math.round(100.0 * queues.south() / kind.capacity) + "%";
                    if (queues.west() > 0) message += "  ← " + Math.round(100.0 * queues.west() / kind.capacity) + "%";
                }
                var level = Traffic.level(state.peakTraffic(), kind.capacity);
                message += "\n" + level.label;
                if (level.loss > 0) message += "  ·  ricavi sui viaggi coinvolti −" + level.loss + "%";
                if (level.pollution > 0) message += "  ·  inquinamento +" + level.pollution;
                if (canUpgrade(state)) message += "\nAmplia a " + selectedRoad.label + "  ·  "
                        + (selectedRoad.price - kind.price) + " €";
            }
            else if (state.type() == ConstructionType.MASONIC_LODGE)
            {
                message = "Masonic Lodge";
            }
            else if (state.stadium() != null)
            {
                if (state.stadium().work() == model.Stadium.BUILD_TICKS)
                    message = controller.matchCalendar().status();
            }
            else if (state.type() == ConstructionType.PORT)
            {
                StringBuilder goods = new StringBuilder("Magazzino della città · limite ").append(PortTrade.CAPACITY_PER_PRODUCT).append(" per tipo");
                var reachable = controller.freightProducts(row, column);
                for (Product product : Product.values())
                {
                    goods.append("\n").append(ShopTiles.name(product)).append("  ").append(controller.stockOf(product));
                    if (!reachable.contains(product)) goods.append("  ·  nessun negozio attivo collegato");
                }
                int delay = controller.trafficImpact(row, column).delay();
                if (delay > 0) goods.append("\nTraffico · consegne +").append(delay).append(" tick");
                message = goods.toString();
            }
            else if (state.product() != null)
            {
                long stock = controller.stockOf(state.product());
                String status = ShopTiles.PRODUCTION;
                if (state.strikeTicks() != 0) status = "Strike · riapertura quando migliora la felicità";
                else if (!state.powered()) status = "Produzione sospesa · manca corrente";
                else if (state.unstaffed()) status = "Produzione sospesa · manca personale";
                else if (stock >= PortTrade.CAPACITY_PER_PRODUCT) status = "Magazzino pieno";
                else if (state.workers() < state.jobs())
                    status = ShopTiles.productionRate(state);
                message = ShopTiles.name(state.product()) + "  ·  " + status
                        + "\nIn magazzino  " + stock + "  ·  limite " + PortTrade.CAPACITY_PER_PRODUCT;
            }
            else if (state.type() == ConstructionType.INDUSTRIAL)
            {
                message = "Fabbrica";
                if (!state.powered()) message += "  ·  manca corrente";
                else if (state.unstaffed()) message += "  ·  manca personale";
            }
            else if (state.type() == ConstructionType.RESIDENTIAL)
            {
                int penalty = controller.trafficImpact(row, column).unhappiness();
                message = "Abitanti " + state.residents() + "/" + model.Residential.MAX_POPULATION;
                if (penalty > 0) message += "\nTraffico · felicità −" + penalty;
            }
            else if (state.type() == ConstructionType.GRASS)
            {
                message = "Grass";
            }
            else if (state.displayType() == ConstructionType.CRIMINAL_ACTIVITY)
            {
                message = "Criminal Activity";
            }
            else if (state.displayType() == ConstructionType.TERRORISTIC_GROUP)
            {
                message = "Terrorist Group";
            }
            else if (state.displayType() == ConstructionType.WASTE_TREATMENT_PLANT)
            {
                message = "Waste Treatment Plant";
            }
            else if (state.type() == ConstructionType.POWER_PLANT)
            {
                message = "Energy: " + controller.getPowerPlantEnergyConsumed(row, column)
                        + " / " + controller.getPowerPlantEnergyCapacity(row, column);
            }
            if (state.roadKind() != null && !controller.junctionSides(row, column).isEmpty())
            {
                if (!message.isEmpty()) message += "\n";
                message += "Incrocio · clicca per gestire i semafori";
                var lights = state.lights();
                if (!lights.installed().isEmpty())
                    message += "  ·  " + lights.activeCount() + " attivi su " + lights.installed().size();
            }
            if (state.jobs() > 0)
            {
                boolean full = state.product() != null && controller.stockOf(state.product()) >= PortTrade.CAPACITY_PER_PRODUCT;
                int productivity = !full && state.powered() && state.strikeTicks() == 0 ? state.staffingPercent() : 0;
                String label = state.product() == null ? "Produttività " : "Produzione merci ";
                message += "\nLavoratori " + state.workers() + "/" + state.jobs()
                        + "  ·  " + label + productivity + "%";
            }
            if (state.workers() > 0 && state.powered() && state.strikeTicks() == 0)
            {
                int loss = controller.trafficImpact(row, column).loss();
                if (loss > 0) message += (message.isEmpty() ? "" : "\n") + "Traffico · ricavi −" + loss + "%";
            }
        }

        if (message.isEmpty())
        {
            tooltipDelay.stop();
            cellTooltip.hide();
            cellTooltip.setText("");
            return;
        }

        cellTooltip.setText(message);
        if (!cellTooltip.isShowing() && tooltipDelay.getStatus() != javafx.animation.Animation.Status.RUNNING)
        {
            tooltipDelay.playFromStart();
        }
    }

    // Nasconde il tooltip e annulla la sua eventuale apertura ritardata.
    private void hideTooltip()
    {
        zoom.hide();
        tooltipDelay.stop();
        cellTooltip.hide();
        cellTooltip.setText("");
        hoveredCell = null;
        if (selectedType == ConstructionType.STADIUM) drawEffects();
    }

    // Memorizza la cella iniziale del trascinamento delle strade.
    private void startRoadDrag(int row, int column)
    {
        roadDragActive = true;
        roadOrigin = new CellPosition(row, column);
        dragOffsetRow = dragOffsetColumn = 0;
        stroke = new RoadStroke(row, column, selectedRoad.width());
        showRoadPreview(true);
    }

    private void updateRoadDrag(MouseEvent event)
    {
        CellPosition cell = cellAt(event);
        if (cell == null) return;
        if (stroke.single() && selectedRoad.width() > 1 && !cell.equals(roadOrigin))
        {
            boolean horizontal = Math.abs(cell.column() - roadOrigin.column()) >= Math.abs(cell.row() - roadOrigin.row());
            int shift = alignStart(horizontal);
            dragOffsetRow = horizontal ? shift : 0;
            dragOffsetColumn = horizontal ? 0 : shift;
            stroke = new RoadStroke(roadOrigin.row() - dragOffsetRow,
                    roadOrigin.column() - dragOffsetColumn, selectedRoad.width());
        }
        int row = Math.max(0, cell.row() - dragOffsetRow);
        int column = Math.max(0, cell.column() - dragOffsetColumn);
        if (stroke.move(row, column)) showRoadPreview(true);
    }

    // Si può afferrare anche l'ultima corsia di un tratto già costruito.
    // Alla svolta, allinea il quadrato con la fine del rettilineo esistente.
    private int alignStart(boolean horizontal)
    {
        int row = roadOrigin.row(), column = roadOrigin.column();
        var state = renderedStates[row][column];
        if (state == null || state.empty())
        {
            var placement = controller.roadPlacement(selectedRoad, row, column);
            return horizontal ? row - placement.row() : column - placement.column();
        }
        if (state.roadKind() != selectedRoad || state.roadSection() == null) return 0;
        var section = state.roadSection();
        if (horizontal == (section.axis() == Road.Axis.HORIZONTAL)) return section.index();
        for (int i = 1; i < selectedRoad.width(); i++)
        {
            int r = row + (horizontal ? i : 0), c = column + (horizontal ? 0 : i);
            var next = isRoad(r, c) ? renderedStates[r][c] : null;
            if (next == null || next.roadKind() != selectedRoad || next.roadSection() == null
                    || next.roadSection().axis() != section.axis() || next.roadSection().index() != section.index())
                return Math.min(selectedRoad.width() - i, horizontal ? row : column);
        }
        return 0;
    }

    private String checkStroke()
    {
        if (stroke.error() != null) return stroke.error();
        if (stroke.single()) return null;
        for (var point : stroke.cells())
        {
            if (point.row() >= renderedStates.length || point.column() >= renderedStates[0].length)
                return "Non c'è spazio per tutta la larghezza della strada.";
            var state = renderedStates[point.row()][point.column()];
            if (state != null && !state.empty() && state.type() != ConstructionType.ROAD)
                return "Libera le caselle occupate lungo il tracciato.";
        }
        int cost = 0;
        for (var strip : stroke.strips())
        {
            var state = renderedStates[strip.row()][strip.column()];
            if (state == null || state.empty()) cost += selectedRoad.price;
            else if (canUpgrade(state)) cost += selectedRoad.price - state.roadKind().price;
        }
        if (cost > 0 && cost > controller.getBudget()) return "Budget insufficiente per il tracciato completo.";
        return null;
    }

    // Mostra o nasconde l'anteprima delle strade sul livello degli effetti.
    private void showRoadPreview(boolean visible)
    {
        if (visible && stroke.single())
        {
            var start = controller.roadPlacement(selectedRoad, roadOrigin.row(), roadOrigin.column());
            stroke.preview(new RoadStroke.Strip(start.row(), start.column(), start.axis()));
        }
        if (visible) roadError = checkStroke();
        roadPreviewVisible = visible;
        drawEffects();
    }

    // Conclude il trascinamento e prova a piazzare le strade del percorso.
    private void finishRoadDrag()
    {
        roadDragActive = false;
        showRoadPreview(false);

        if (stroke.single())
        {
            handleCellClick(roadOrigin.row(), roadOrigin.column());
            return;
        }
        if (roadError != null)
        {
            errorHandler.accept(roadError);
            return;
        }

        int previousRows = controller.getNumberOfRows();
        int previousColumns = controller.getNumberOfColumns();
        int placed = 0;
        for (var strip : stroke.strips())
        {
            int row = strip.row(), column = strip.column();
            Controller.CellState state = controller.getCellState(row, column);

            if (state.empty() || state.type() != ConstructionType.ROAD || canUpgrade(state))
            {
                try
                {
                    controller.placeRoad(selectedRoad, row, column, strip.axis());
                    showDetail(CityDetails.Kind.DUST, row, column);
                    placed++;
                }
                catch (IllegalStateException | IllegalArgumentException exception)
                {
                    errorHandler.accept(exception.getMessage());
                    break;
                }
            }
        }

        if (placed > 0)
        {
            if (controller.getNumberOfRows() != previousRows || controller.getNumberOfColumns() != previousColumns)
            {
                ensureGridSize();
            }
            else
            {
                placementSound.run();
            }
            infoLabel.setText(controller.trafficEnabled()
                    ? selectedRoad.label + " · Tratti costruiti o ampliati: " + placed
                    : "Strade costruite: " + placed);
        }
    }

    // Avvisa prima di costruire un impianto che renderebbe negativo il saldo ordinario.
    private boolean confirmWasteTreatmentDeficit()
    {
        long projectedBalance = controller.getProjectedWasteTreatmentBalance();
        if (projectedBalance >= 0)
        {
            return true;
        }

        // Lascia al normale controllo di piazzamento la gestione del budget insufficiente.
        long placementCost = -(long) controller.getPlacementCost(ConstructionType.WASTE_TREATMENT_PLANT);
        if (controller.getBudget() < placementCost)
        {
            return true;
        }

        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType build = new ButtonType("Build anyway", ButtonBar.ButtonData.YES);
        Alert alert = new Alert(Alert.AlertType.WARNING,
                "Projected operating deficit: " + (-projectedBalance) + " €/tick.\n"
                        + "The city will spend more than it earns. Do you want to build anyway?",
                cancel, build);
        alert.setTitle("Budget warning");
        alert.setHeaderText("Risk of deficit");
        if (view.getScene() != null && view.getScene().getWindow() != null)
        {
            alert.initOwner(view.getScene().getWindow());
        }

        return alert.showAndWait().orElse(cancel) == build;
    }

    // Gestisce il click su una cella provando a posizionare l'edificio selezionato o mostrando le informazioni di riga e colonna.
    private void handleCellClick(int row, int column)
    {
        Controller.CellState state = controller.getCellState(row, column);

        // Se è stata attivata la demolizione
        if (demolitionActive)
        {
            if (state.empty())
            {
                errorHandler.accept("There is no construction to demolish");
                return;
            }

            try
            {
                controller.removeConstructionByPlayer(row, column);
                demolitionSound.run();

                // La modalità resta attiva per permettere
                // demolizioni consecutive con un solo clic sul pulsante.
                if (state.type() == ConstructionType.TERRORISTIC_GROUP)
                {
                    errorHandler.accept("Terrorist group eliminated!");
                }
                else if (state.type() == ConstructionType.CRIMINAL_ACTIVITY)
                {
                    errorHandler.accept("Criminal activity eliminated!");
                }
                else
                {
                    infoLabel.setText("Construction demolished at row " + row + ", column " + column);
                }
            }
            catch (IllegalStateException | IllegalArgumentException exception)
            {
                errorHandler.accept(exception.getMessage());
            }

            return;
        }

        if (state.roadKind() != null && selectedType != ConstructionType.STADIUM)
        {
            var sides = controller.junctionSides(row, column);
            if (!sides.isEmpty())
            {
                hideTooltip();
                if (signalMenu != null) signalMenu.hide();
                String upgrade = canUpgrade(state) ? "Amplia a " + selectedRoad.label + " · "
                        + (selectedRoad.price - state.roadKind().price) + " €" : null;
                signalMenu = new SignalMenu(sides, state.lights(), side -> {
                    var lights = controller.toggleLight(row, column, side);
                    if (lights.installed().contains(side)) placementSound.run();
                    else demolitionSound.run();
                    infoLabel.setText("Semafori · " + lights.activeCount() + " attivi su " + lights.installed().size());
                    return lights;
                }, upgrade, () -> placeAt(row, column, state));
                signalMenu.show(buildingsCanvas, buildingsCanvas.localToScreen(cellX(column) + CELL_SIZE + 5, cellY(row)));
                return;
            }
        }
        placeAt(row, column, state);
    }

    private void placeAt(int row, int column, Controller.CellState state)
    {
        // Modalità normale: prova a piazzare una costruzione
        if (selectedType == null && state.empty())
        {
            infoLabel.setText("Seleziona una costruzione dalla barra.");
            return;
        }
        if (state.empty() || selectedType == ConstructionType.STADIUM || canUpgrade(state))
        {
            try
            {
                int previousRows = controller.getNumberOfRows();
                int previousColumns = controller.getNumberOfColumns();

                if (selectedType == ConstructionType.WASTE_TREATMENT_PLANT && !confirmWasteTreatmentDeficit())
                {
                    return;
                }

                var placed = selectedType == ConstructionType.ROAD
                        ? controller.placeRoad(selectedRoad, row, column)
                        : controller.placeConstruction(selectedType, row, column);
                if (placed.stadium() != null) selectedType = null;
                showDetail(CityDetails.Kind.DUST, row, column);

                boolean gridExpanded = controller.getNumberOfRows() != previousRows
                        || controller.getNumberOfColumns() != previousColumns;

                if (gridExpanded)
                {
                    ensureGridSize();
                    infoLabel.setText("Grid expanded to " + controller.getNumberOfRows()
                            + "x" + controller.getNumberOfColumns());
                }
                else
                {
                    placementSound.run();
                    if (placed.stadium() != null) infoLabel.setText("Cantiere dello stadio · apertura fra 5 tick");
                    else if (placed.roadKind() != null && controller.trafficEnabled())
                        infoLabel.setText(selectedRoad.label + " · " + selectedRoad.capacity + " veicoli/tick");
                    else if (placed.product() != null)
                        infoLabel.setText(ShopTiles.name(placed.product()) + "  ·  " + ShopTiles.PRODUCTION);
                    else
                        infoLabel.setText("Creato/a un/a " + selectedType + " (riga " + row + ", colonna " + column + ")");
                }
                if (placed.type() == ConstructionType.NUCLEAR_PLANT && !controller.shouldShowNuclearPlant())
                    selectedType = null;
            }
            catch (IllegalStateException | IllegalArgumentException exception)
            {
                errorHandler.accept(exception.getMessage());
            }
        }
        else
        {
            infoLabel.setText("Ultima casella cliccata: riga " + row + ", colonna " + column);
        }
    }



    // Aggiorna soltanto le celle il cui aspetto è cambiato dall'ultimo tick.
    public void refresh()
    {
        ensureGridSize();
        // if (earthquakeActive || invasion != null)
        if (earthquakeActive)
        {
            return;
        }

        long started = util.PerformanceMonitor.start();
        dayNight.getCityLife().setPopulation(controller.getPopulation());
        dayNight.dispatch(controller);
        boolean crisisNowActive = controller.getActiveEventType() == EventType.ENERGY_CRISIS;
        boolean crisisModeChanged = !hasRenderedFrame || crisisNowActive != lastRenderedCrisisState;
        crisisVisibleSparks.clear();
        crisisEligibleSparks.clear();

        for (int row = 0; row < renderedStates.length; row++)
        {
            for (int column = 0; column < renderedStates[0].length; column++)
            {
                Controller.CellState state = controller.getCellState(row, column);
                boolean crisisAffected = crisisNowActive && isCrisisAffected(row, column, state);
                if (crisisAffected)
                {
                    crisisEligibleSparks.add(new CellPosition(row, column));
                }

                if (crisisModeChanged || !Objects.equals(renderedStates[row][column], state)
                        || crisisCells[row][column] != crisisAffected)
                {
                    renderCell(row, column, state, crisisNowActive);
                }
            }
        }

        dayNight.getCityLife().site.sync(controller, renderedStates, dayNight.seconds());
        // survivors = controller.getActiveInvasion();
        lastRenderedCrisisState = crisisNowActive;
        hasRenderedFrame = true;
        if (crisisNowActive && !energyCrisisActive)
        {
            energyCrisisActive = true;
            startCrisisSparks();
        }
        else if (!crisisNowActive && energyCrisisActive)
        {
            stop();
        }

        refreshTooltip();
        drawEffects();
        util.PerformanceMonitor.end("Griglia: aggiornamento", started);
    }

    // Avvia la comparsa periodica delle scintille della crisi energetica.
    private void startCrisisSparks()
    {
        crisisSparkTimeline = new Timeline(new KeyFrame(Duration.seconds(1.6),
                event -> showCrisisSparks()), new KeyFrame(Duration.seconds(1.75), event -> clearCrisisSparks()));
        crisisSparkTimeline.setCycleCount(Timeline.INDEFINITE);
        crisisSparkTimeline.play();
    }

    // Estrae le celle sulle quali mostrare temporaneamente le scintille.
    private void showCrisisSparks()
    {
        crisisVisibleSparks.clear();
        int count = crisisEligibleSparks.size();
        if (count > 0)
        {
            int first = crisisRandom.nextInt(count);
            crisisVisibleSparks.add(crisisEligibleSparks.get(first));

            if (count > 6)
            {
                int second = (first + 1 + crisisRandom.nextInt(count - 1)) % count;
                crisisVisibleSparks.add(crisisEligibleSparks.get(second));
            }
        }
        drawEffects();
    }

    // Rimuove le scintille dal livello degli effetti.
    private void clearCrisisSparks()
    {
        crisisVisibleSparks.clear();
        drawEffects();
    }

    // Il tempo grafico continua anche quando il giocatore non avanza i turni.
    DayNightView getDayNight()
    {
        return dayNight;
    }

    // Interrompe gli effetti periodici e il tooltip.
    public void stop()
    {
        if (signalMenu != null) signalMenu.hide();
        energyCrisisActive = false;
        if (crisisSparkTimeline != null)
        {
            crisisSparkTimeline.stop();
            crisisSparkTimeline = null;
        }
        hideTooltip();
        clearCrisisSparks();
    }

    // Aggiorna lo stato grafico di una cella e la ridisegna sul Canvas degli edifici.
    private void renderCell(int row, int column, Controller.CellState state, boolean crisisActive)
    {
        // Se una scossa o l'onda marina ha innescato la centrale, attendi il fronte dell'esplosione.
        if (pendingStadium != null && Math.abs(row-pendingStadium.row()) <= 1
                && Math.abs(column-pendingStadium.column()) <= 1) return;
        zoom.invalidateMap();
        boolean affected = crisisActive && isCrisisAffected(row, column, state);
        boolean wasRoad = isRoad(row, column);
        var previous = renderedStates[row][column];
        if (previous != null && previous.onFire() && !state.onFire() && !state.empty() && state.type() == previous.type())
            showDetail(CityDetails.Kind.SMOKE, row, column);
        if (previous != null && previous.stadium() != null)
        {
            // Le parti interne dello stadio comprendono anche il pixel fra due celle.
            double width = previous.stadium().column() == 2 ? CELL_SIZE : CELL_SIZE + view.getHgap();
            double height = previous.stadium().row() == 2 ? CELL_SIZE : CELL_SIZE + view.getVgap();
            double x = cellX(column), y = cellY(row);
            buildingsCanvas.getGraphicsContext2D().clearRect(x, y, width, height);
            dayNight.getSnowCover().getGraphicsContext2D().clearRect(x, y, width, height);
            dayNight.getLights().getGraphicsContext2D().clearRect(x, y, width, height);
        }
        renderedStates[row][column] = state;
        crisisCells[row][column] = affected;
        drawCell(buildingsCanvas.getGraphicsContext2D(), cellX(column), cellY(row), state, affected);
        dayNight.renderCell(cellX(column), cellY(row), row, column, CELL_SIZE, state);
        if (trafficVisible && wasRoad && isRoad(row, column))
        {
            refreshRoadSeam(row, column, true);
            refreshRoadSeam(row, column, false);
        }
        if (wasRoad != isRoad(row, column) || (wasRoad && isRoad(row, column)
                && (!Objects.equals(previous.roadKind(), state.roadKind())
                || !Objects.equals(previous.roadSection(), state.roadSection()))))
        {
            redrawApproach(row - 1, column);
            redrawApproach(row + 1, column);
            redrawApproach(row, column - 1);
            redrawApproach(row, column + 1);
            // Aggiorna solo i quattro piccoli spazi tra questa cella e le adiacenti.
            refreshRoadSeam(row, column, true);
            refreshRoadSeam(row, column - 1, true);
            refreshRoadSeam(row, column, false);
            refreshRoadSeam(row - 1, column, false);
        }
    }

    private void refreshRoadSeam(int row, int column, boolean horizontal)
    {
        if (row < 0 || column < 0 || row >= renderedStates.length || column >= renderedStates[0].length)
        {
            return;
        }
        int nextRow = row;
        int nextColumn = column;
        if (horizontal) nextColumn++;
        else nextRow++;
        if (nextRow >= renderedStates.length || nextColumn >= renderedStates[0].length)
        {
            return;
        }

        GraphicsContext gc = buildingsCanvas.getGraphicsContext2D();
        double x = cellX(column);
        double y = cellY(row);
        double gap;
        if (horizontal)
        {
            x += CELL_SIZE;
            gap = view.getHgap();
            gc.clearRect(x, y, gap, CELL_SIZE);
        }
        else
        {
            y += CELL_SIZE;
            gap = view.getVgap();
            gc.clearRect(x, y, CELL_SIZE, gap);
        }
        boolean connected = roadsJoin(row, column, nextRow, nextColumn);
        dayNight.getSnowCover().roadSeam(x, y, horizontal ? gap : CELL_SIZE, horizontal ? CELL_SIZE : gap, connected);
        if (connected)
        {
            paintRoadSeam(gc, row, column, nextRow, nextColumn, x, y, gap, horizontal);
        }
    }

    private CityTiles.Coast coast(int row, int col)
    {
        int bottom = renderedStates.length - 1;
        int right = renderedStates[0].length - 1;
        if (row > 0 && row < bottom && col > 0 && col < right) return CityTiles.INLAND;
        return new CityTiles.Coast(row == 0, col == right, row == bottom, col == 0);
    }

    // Usa solo le celle già mostrate, senza modificare i collegamenti del modello.
    private boolean isRoad(int row, int column)
    {
        if (row < 0 || column < 0 || row >= renderedStates.length || column >= renderedStates[row].length)
        {
            return false;
        }
        Controller.CellState state = renderedStates[row][column];
        return state != null && !state.empty() && state.displayType() == ConstructionType.ROAD;
    }

    private boolean roadsJoin(int row, int col, int r, int c)
    {
        if (!isRoad(row, col) || !isRoad(r, c)) return false;
        var a = renderedStates[row][col];
        var b = renderedStates[r][c];
        if (a.roadKind() == null || b.roadKind() == null) return true;
        return Road.connects(a.roadKind(), a.roadSection(), b.roadKind(), b.roadSection(), r-row, c-col);
    }

    private void paintRoadSeam(GraphicsContext gc, int row, int col, int r, int c,
                               double x, double y, double gap, boolean horizontal)
    {
        var a = renderedStates[row][col];
        var b = renderedStates[r][c];
        if (Road.sameBend(a.roadSection(), b.roadSection()))
        {
            gc.save();
            gc.translate(x, y);
            CityTiles.bend(gc, a.roadKind(), a.roadSection(), trafficColor(a),
                    horizontal ? CELL_SIZE : 0, horizontal ? 0 : CELL_SIZE,
                    horizontal ? gap : CELL_SIZE, horizontal ? CELL_SIZE : gap);
            gc.restore();
        }
        else if (Road.sameStrip(a.roadSection(), b.roadSection()))
        {
            gc.save();
            gc.translate(x, y);
            drawWideRoad(gc, a, true);
            gc.restore();
        }
        else if (a.roadSection() != null && b.roadSection() != null)
        {
            Road.Kind kind = a.roadSection().width() <= b.roadSection().width() ? a.roadKind() : b.roadKind();
            CityTiles.wideSeam(gc, x, y, gap, horizontal, a.roadSection(), b.roadSection(), kind, trafficColor(a));
        }
        else CityTiles.roadSeam(gc, x, y, gap, horizontal, coast(row, col), trafficColor(a));
    }

    // Se cambia un innesto, il raccordo va ridisegnato su tutta la larghezza.
    private void redrawApproach(int row, int column)
    {
        if (!isRoad(row, column)) return;
        var section = renderedStates[row][column].roadSection();
        if (section == null)
        {
            redrawRoad(row, column);
            return;
        }
        boolean horizontal = section.axis() == Road.Axis.HORIZONTAL;
        for (int i = 0; i < section.width(); i++)
        {
            int r = section.row() + (horizontal ? i : 0);
            int c = section.column() + (horizontal ? 0 : i);
            redrawRoad(r, c);
            if (i + 1 < section.width()) refreshRoadSeam(r, c, !horizontal);
        }
    }

    private void drawWideRoad(GraphicsContext gc, Controller.CellState state, boolean seam)
    {
        var section = state.roadSection();
        if (section.bend() != null)
        {
            CityTiles.bend(gc, state.roadKind(), section, trafficColor(state), 0, 0, CELL_SIZE, CELL_SIZE);
            return;
        }
        CityTiles.wideRoad(gc, state.roadKind(), section, trafficColor(state),
                opening(state, -1), opening(state, 1), seam);
    }

    private CityTiles.Mouth opening(Controller.CellState state, int step)
    {
        var section = state.roadSection();
        boolean horizontal = section.axis() == Road.Axis.HORIZONTAL;
        int first = -1, last = -1;
        Road.Kind kind = state.roadKind();
        for (int i = 0; i < section.width(); i++)
        {
            int row = section.row() + (horizontal ? i : 0);
            int col = section.column() + (horizontal ? 0 : i);
            int r = row + (horizontal ? 0 : step);
            int c = col + (horizontal ? step : 0);
            if (r < 0 || c < 0 || r >= renderedStates.length || c >= renderedStates[0].length)
                return CityTiles.mouth(0, section.width() - 1, kind);
            if (!roadsJoin(row, col, r, c)) continue;
            if (first < 0) first = i;
            last = i;
            var neighbor = renderedStates[r][c];
            if (neighbor.roadSection() == null || neighbor.roadSection().width() < section.width())
                kind = neighbor.roadKind();
        }
        if (first < 0) return null;
        return CityTiles.mouth(first, last, last - first + 1 == section.width() ? state.roadKind() : kind);
    }

    private void redrawRoad(int row, int column)
    {
        if (isRoad(row, column))
        {
            drawCell(buildingsCanvas.getGraphicsContext2D(), cellX(column), cellY(row),
                    renderedStates[row][column], crisisCells[row][column]);
        }
    }

    // Verifica se la cella deve mostrare l'effetto della crisi energetica.
    private boolean isCrisisAffected(int row, int column, Controller.CellState state)
    {
        return !state.empty() && state.powered() && controller.cellConsumesPower(row, column);
    }

    // Disegna una singola cella riutilizzando gli stessi colori, simboli e texture della GUI originale.
    private void drawCell(GraphicsContext gc, double x, double y, Controller.CellState state, boolean crisis)
    {
        drawCell(gc, x, y, state, crisis, gc.getCanvas() == buildingsCanvas ? dayNight.getSnowCover() : null);
    }

    private void drawCell(GraphicsContext gc, double x, double y, Controller.CellState state, boolean crisis,
                          SnowCover snow)
    {
        gc.save();
        gc.translate(x, y);

        boolean empty = state == null || state.empty();
        boolean grass = !empty && state.type() == ConstructionType.GRASS;
        boolean burning = !empty && state.onFire();
        Paint fill = CityTiles.LAND;
        if (burning)
        {
            fill = CityTiles.FIRE_BACKGROUND;
        }
        else if (!empty)
        {
            fill = getConstructionColor(state.displayType());
        }

        gc.setFill(fill);
        gc.fillRect(0, 0, CELL_SIZE, CELL_SIZE);

        int row = (int) (y / (CELL_SIZE + view.getVgap()));
        int col = (int) (x / (CELL_SIZE + view.getHgap()));
        boolean road = !empty && state.displayType() == ConstructionType.ROAD;
        boolean north = road && roadsJoin(row, col, row - 1, col);
        boolean east = road && roadsJoin(row, col, row, col + 1);
        boolean south = road && roadsJoin(row, col, row + 1, col);
        boolean west = road && roadsJoin(row, col, row, col - 1);
        // Prolunga al bordo solo le strade che arrivano da dentro l'isola.
        if (row == 0 && south) north = true;
        if (row == renderedStates.length - 1 && north) south = true;
        if (col == 0 && east) west = true;
        if (col == renderedStates[0].length - 1 && west) east = true;
        CityTiles.Coast coast = road ? coast(row, col) : CityTiles.INLAND;
        // Le celle in movimento durante il terremoto appartengono al livello degli effetti.
        if (snow != null)
        {
            snow.paint(x, y, state, row, col, north || coast.north(),
                    east || coast.east(), south || coast.south(), west || coast.west());
        }
        if (!empty && state.stadium() != null && !burning)
        {
            StadiumArt.tile(gc, state.stadium());
            gc.restore();
            return;
        }
        if (!empty && !burning)
        {
            if (road)
            {
                if (state.roadSection() != null)
                    drawWideRoad(gc, state, false);
                else CityTiles.road(gc, row, col, north, east, south, west, coast, state.roadKind(), trafficColor(state));
            }
            else if (state.product() != null)
            {
                ShopTiles.draw(gc, state.product());
            }
            else if (state.displayType() == ConstructionType.PARK)
            {
                CityTiles.park(gc, dayNight.parkDryness.get());
            }
            else
            {
                CityTiles.draw(gc, state.displayType());
            }
        }

        Color border = CityTiles.EDGE;
        double strokeWidth = 1.0;
        if (crisis)
        {
            border = CRISIS_BORDER;
            strokeWidth = 2.2;
            gc.setGlobalAlpha(CRISIS_OVERLAY_OPACITY);
            gc.setFill(CRISIS_FILL);
            gc.fillRect(2, 2, CELL_SIZE - 4, CELL_SIZE - 4);
            gc.setGlobalAlpha(1.0);
        }
        else if (grass)
        {
            border = GRASS_BORDER;
            strokeWidth = 1.5;
        }

        gc.setStroke(border);
        gc.setLineWidth(strokeWidth);
        if (road && !crisis && !burning)
        {
            double edge = CELL_SIZE - 0.5;
            if (!north && !coast.north()) gc.strokeLine(0.5, 0.5, edge, 0.5);
            if (!south && !coast.south()) gc.strokeLine(0.5, edge, edge, edge);
            if (!west && !coast.west()) gc.strokeLine(0.5, 0.5, 0.5, edge);
            if (!east && !coast.east()) gc.strokeLine(edge, 0.5, edge, edge);
        }
        else
        {
            gc.strokeRect(strokeWidth / 2, strokeWidth / 2, CELL_SIZE - strokeWidth, CELL_SIZE - strokeWidth);
        }

        if (burning)
        {
            CityTiles.fire(gc);
        }
        else if (!empty)
        {
            // Il personale sta a sinistra, il fulmine o il bonus a destra.
            boolean cornerBadge = state.jobs() > 0 || state.type() == ConstructionType.MASONIC_LODGE;
            if (state.jobs() > 0) ShopTiles.drawStatus(gc, state);
            else if (cornerBadge && (!state.powered() || state.boosted()))
            {
                gc.setFill(Color.web("#14334e"));
                gc.fillOval(20, 0, 10, 10);
                drawSymbol(gc, state.powered() ? "⬆" : "⚡", Font.font("System", 9),
                        state.powered() ? Color.LIMEGREEN : Color.GOLD, 25, 5);
            }
            else if (!state.powered())
            {
                drawSymbol(gc, "⚡", POWER_FONT, Color.RED, CELL_SIZE / 2.0, CELL_SIZE / 2.0);
            }
            if (state.boosted() && !cornerBadge)
            {
                drawSymbol(gc, "⬆", BOOST_FONT, Color.LIMEGREEN, CELL_SIZE / 2.0, CELL_SIZE / 2.0);
            }
            if (grass)
            {
                drawSymbol(gc, "❧", GRASS_FONT, GRASS_ICON, CELL_SIZE / 2.0, CELL_SIZE / 2.0);
            }
        }
        gc.restore();
    }

    // Disegna un simbolo centrato senza creare una Label.
    private void drawSymbol(GraphicsContext gc, String symbol, Font font, Color color, double x, double y)
    {
        gc.setFont(font);
        gc.setFill(color);
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(symbol, x, y);
    }

    // Ridisegna soltanto gli effetti presenti, senza scorrere tutte le celle della griglia.
    private void drawEffects()
    {
        if (renderedStates == null)
        {
            return;
        }

        // boolean active = invasion != null || survivors != null || earthquakeActive || roadPreviewVisible
        //         || !crisisVisibleSparks.isEmpty()
        boolean preview = selectedType == ConstructionType.STADIUM && hoveredCell != null
                && !demolitionActive && !earthquakeActive;
        boolean active = preview || earthquakeActive || roadPreviewVisible || !crisisVisibleSparks.isEmpty();
        if (!active && !effectsVisible)
        {
            return;
        }

        long started = util.PerformanceMonitor.start();
        effectsVisible = active;
        effectsCanvas.setVisible(active);
        GraphicsContext gc = effectsCanvas.getGraphicsContext2D();
        gc.clearRect(0, 0, effectsCanvas.getWidth(), effectsCanvas.getHeight());

        for (CellPosition cell : crisisVisibleSparks)
        {
            if (!isEarthquakeCell(cell.row(), cell.column()))
            {
                drawSpark(gc, cellX(cell.column()), cellY(cell.row()));
            }
        }

        if (preview)
        {
            int row = hoveredCell.row(), col = hoveredCell.column();
            boolean valid = controller.canPlaceStadium(row, col);
            Color tint = valid ? Color.web("#1be591") : Color.web("#ff4350");
            gc.setFill(tint.deriveColor(0, 1, 1, 0.35));
            gc.setStroke(tint);
            gc.setLineWidth(2);
            gc.fillRect(cellX(col - 1), cellY(row - 1), 92, 92);
            gc.strokeRect(cellX(col - 1) + 1, cellY(row - 1) + 1, 90, 90);
        }
        if (roadPreviewVisible)
        {
            gc.setFill(roadError == null ? ROAD_PREVIEW : Color.rgb(225, 65, 60, 0.48));
            for (var cell : stroke.cells())
            {
                int r = cell.row(), c = cell.column();
                if (r < renderedStates.length && c < renderedStates[0].length && !isEarthquakeCell(r, c))
                    gc.fillRect(cellX(c), cellY(r), CELL_SIZE, CELL_SIZE);
            }
        }

        if (earthquakeActive)
        {
            drawEarthquake(gc);
        }
        /* Invasione nemica temporaneamente disattivata.
        if (invasion != null)
        {
            drawInvasion(gc);
        }
        else if (survivors != null)
        {
            InvasionAnimation.drawSurvivors(gc, survivors, cellX(1), cellY(1));
        }
        */
        util.PerformanceMonitor.end("Griglia: effetti", started);
    }

    // Disegna una scintilla della crisi energetica.
    private void drawSpark(GraphicsContext gc, double x, double y)
    {
        drawSymbol(gc, "✦", SPARK_FONT, SPARK_COLOR, x + CELL_SIZE - 8, y + 9);
    }

    // Disegna gli effetti che devono seguire lo spostamento della cella durante la scossa.
    private void drawCellEffects(GraphicsContext gc, int row, int column, double x, double y)
    {
        for (CellPosition spark : crisisVisibleSparks)
        {
            if (spark.row() == row && spark.column() == column)
            {
                drawSpark(gc, x, y);
            }
        }

        if (roadPreviewVisible && stroke.cells().contains(new RoadStroke.Point(row, column)))
        {
            gc.setFill(roadError == null ? ROAD_PREVIEW : Color.rgb(225, 65, 60, 0.48));
            gc.fillRect(x, y, CELL_SIZE, CELL_SIZE);
        }
    }

    private boolean canUpgrade(Controller.CellState state)
    {
        return !demolitionActive && selectedType == ConstructionType.ROAD && state.roadKind() != null
                && selectedRoad.capacity > state.roadKind().capacity;
    }

    void selectRoad(Road.Kind kind)
    {
        if (!controller.trafficEnabled()) return;
        setSelectedType(ConstructionType.ROAD);
        selectedRoad = kind;
        infoLabel.setText(kind.label + " · " + kind.capacity + " veicoli/tick · Trascina e cambia direzione per curvare");
    }

    private Color trafficColor(Controller.CellState state)
    {
        if (!trafficVisible || state.roadKind() == null) return null;
        return RoadTools.color(state.peakTraffic(), state.roadKind().capacity);
    }

    // Cambia solo la mappa, senza avanzare il turno né azzerare i flussi.
    void showTraffic(boolean visible)
    {
        trafficVisible = visible && controller.trafficEnabled();
        zoom.invalidateMap();
        for (int r = 0; r < renderedStates.length; r++)
            for (int c = 0; c < renderedStates[r].length; c++)
                if (isRoad(r, c))
                {
                    redrawRoad(r, c);
                    refreshRoadSeam(r, c, true);
                    refreshRoadSeam(r, c, false);
                }
    }

    // Imposta il tipo di costruzione corrente da piazzare al momento del click sulla griglia.
    public void setSelectedType(ConstructionType selectedType)
    {
        if (selectedType == null)
        {
            throw new IllegalArgumentException("Selected construction type cannot be null");
        }

        if (roadDragActive)
        {
            showRoadPreview(false);
            roadDragActive = false;
        }

        pressedCell = null;
        if (selectedType == ConstructionType.STADIUM)
            infoLabel.setText("Stadio · Scegli il centro di 3 × 3 caselle libere lungo una strada");
        else if (selectedType == ConstructionType.ROAD)
            infoLabel.setText(controller.trafficEnabled()
                    ? "Classica · " + Road.Kind.CLASSIC.capacity + " veicoli/tick · Trascina per costruire"
                    : "Strada · Trascina per costruire");
        else if (this.selectedType == ConstructionType.STADIUM
                || this.selectedType == ConstructionType.ROAD)
            infoLabel.setText("Clicca su una casella per costruire");
        if (selectedType == ConstructionType.ROAD) selectedRoad = Road.Kind.CLASSIC;
        this.selectedType = selectedType;

        // Se seleziono una costruzione esco dalla modalità demolizione
        demolitionActive = false;
    }

    /* Invasione nemica temporaneamente disattivata.
    // Mantiene lo stato del tick precedente per poter dissolvere i bersagli sopra le celle vuote.
    double prepareInvasion(EnemyInvasion.Plan plan, Runnable explosionSound)
    {
        pressedCell = null;
        roadDragActive = false;
        roadPreviewVisible = false;
        hideTooltip();
        mouseTransparentBeforeInvasion = view.isMouseTransparent();
        invasion = new InvasionAnimation(plan, cellX(1), cellY(1));
        invasionExplosionSound = explosionSound;
        view.setMouseTransparent(true);
        for (InvasionAnimation.Attack attack : invasion.attacks())
        {
            EnemyInvasion.Target target = attack.target();
            drawCell(buildingsCanvas.getGraphicsContext2D(), cellX(target.column()), cellY(target.row()), null, false);
        }
        renderInvasion(0);
        return invasion.duration();
    }

    void renderInvasion(double progress)
    {
        if (invasion != null)
        {
            invasionTime = progress * invasion.duration();
            invasion.advanceExplosions(invasionTime, this::revealInvasionRing, invasionExplosionSound);
            drawEffects();
        }
    }

    // Scopre i danni collaterali quando l'onda arriva sulla cella, senza interrompere gli altri gruppi.
    private void revealInvasionRing(ExplosionInfo info, int radius)
    {
        showExplosionRing(info.getRow(), info.getColumn(), radius, info.getRadius());
    }

    // Ridisegna solo gli edifici sotto attacco e i pallini sul livello degli effetti.
    private void drawInvasion(GraphicsContext gc)
    {
        gc.save();
        for (InvasionAnimation.Attack attack : invasion.attacks())
        {
            int row = attack.target().row();
            int column = attack.target().column();
            gc.setGlobalAlpha(attack.opacity(invasionTime));
            drawCell(gc, cellX(column), cellY(row), renderedStates[row][column], false);
        }
        gc.restore();
        invasion.draw(gc, invasionTime);
    }

    // Ripristina i comandi e riallinea le celle allo stato della simulazione anche in caso di interruzione.
    void clearInvasion()
    {
        if (invasion != null)
        {
            invasion = null;
            invasionExplosionSound = null;
            view.setMouseTransparent(mouseTransparentBeforeInvasion);
            hasRenderedFrame = false;
            refresh();
        }
    }
    */

    // Conserva l'aspetto delle costruzioni distrutte e prepara la linea che deve tremare.
    public void prepareEarthquake(String direction, int lineIndex)
    {
        clearEarthquake();
        boolean vertical = "vertical".equals(direction);
        int lineCount = vertical ? renderedStates[0].length : renderedStates.length;
        int length = vertical ? renderedStates.length : renderedStates[0].length;
        if (lineIndex < 0 || lineIndex >= lineCount)
        {
            return;
        }

        earthquakeActive = true;
        dayNight.getCityLife().setShaking(true);
        pressedCell = null;
        earthquakeProgress = 0;
        mouseTransparentBeforeEarthquake = view.isMouseTransparent();
        view.setMouseTransparent(true);
        hideTooltip();

        List<CellPosition> destroyedCells = new ArrayList<>();
        for (int i = 0; i < length; i++)
        {
            int row = vertical ? i : lineIndex;
            int column = vertical ? lineIndex : i;
            CellPosition cell = new CellPosition(row, column);
            Controller.CellState previous = renderedStates[row][column];
            if (previous != null && previous.stadium() != null)
                continue;
            earthquakeCells.add(cell);
            if (previous != null && !previous.empty() && previous.type() != ConstructionType.ROAD
                    && controller.getCellState(row, column).empty())
            {
                destroyedCells.add(cell);
            }
        }

        // Una sola fotografia dell'intera griglia sostituisce gli snapshot separati per cella.
        if (!destroyedCells.isEmpty())
        {
            SnapshotParameters parameters = new SnapshotParameters();
            parameters.setFill(Color.TRANSPARENT);
            earthquakeSnapshot = buildingsCanvas.snapshot(parameters, null);
        }

        Collections.shuffle(destroyedCells);
        Random random = new Random();
        for (int i = 0; i < destroyedCells.size(); i++)
        {
            CellPosition cell = destroyedCells.get(i);
            double delay = 0.12 + 0.36 * i / Math.max(1, destroyedCells.size() - 1);
            double duration = 0.40 + random.nextDouble() * 0.10;
            earthquakeGhosts.put(cell, new EarthquakeGhost(delay, duration));
        }

        // Durante la scossa le sole celle colpite sono disegnate sul livello mobile.
        GraphicsContext gc = buildingsCanvas.getGraphicsContext2D();
        for (CellPosition cell : earthquakeCells)
        {
            gc.clearRect(cellX(cell.column()), cellY(cell.row()), CELL_SIZE, CELL_SIZE);
            dayNight.getLights().getGraphicsContext2D().clearRect(
                    cellX(cell.column()), cellY(cell.row()), CELL_SIZE, CELL_SIZE);
            dayNight.getCityLife().moveBuildingToQuake(cell.row(), cell.column());
            dayNight.getMapRain().updateRoad(cellX(cell.column()), cellY(cell.row()), cell.row(), cell.column(), null);
            dayNight.getSnowCover().getGraphicsContext2D().clearRect(
                    cellX(cell.column()), cellY(cell.row()), CELL_SIZE, CELL_SIZE);
        }
        drawEffects();
    }

    // Aggiorna la frazione di animazione trascorsa.
    public void renderEarthquake(double progress)
    {
        earthquakeProgress = Math.max(0, Math.min(1, progress));
        drawEffects();
    }

    // Controlla se una cella è sulla linea interessata dal terremoto.
    private boolean isEarthquakeCell(int row, int column)
    {
        if (earthquakeCells.isEmpty())
        {
            return false;
        }
        CellPosition first = earthquakeCells.get(0);
        CellPosition last = earthquakeCells.get(earthquakeCells.size() - 1);
        return row >= first.row() && row <= last.row()
                && column >= first.column() && column <= last.column();
    }

    // Scuote la linea e dissolve gradualmente gli edifici distrutti, senza allargare la griglia.
    private void drawEarthquake(GraphicsContext gc)
    {
        // Il livello mobile sta sopra la tinta notturna. Riproduci la stessa sfumatura della mappa.
        var tint = (LinearGradient) dayNight.getShade().getFill();
        var shade = new LinearGradient(0, 0, tint.getEndX() * buildingsCanvas.getWidth(),
                tint.getEndY() * buildingsCanvas.getHeight(), false, tint.getCycleMethod(), tint.getStops());
        double progress = earthquakeProgress;
        double attack = Math.min(1.0, progress / 0.06);
        double release = Math.min(1.0, (1.0 - progress) / 0.25);
        double amplitude = 4.8 * attack * release;
        // Mantiene dieci oscillazioni al secondo anche se cambia la durata della scossa.
        double phase = progress * EARTHQUAKE_SECONDS * 10 * Math.PI * 2;
        double x = amplitude * (0.72 * Math.sin(phase) + 0.28 * Math.sin(phase * 1.73));
        double y = amplitude * 0.55 * Math.sin(phase * 1.29);

        for (CellPosition cell : earthquakeCells)
        {
            int row = cell.row();
            int column = cell.column();
            double cellX = cellX(column);
            double cellY = cellY(row);
            if (column != 0 && column != renderedStates[0].length - 1)
            {
                cellX += x;
            }
            if (row != 0 && row != renderedStates.length - 1)
            {
                cellY += y;
            }

            double opacity = 1;
            EarthquakeGhost ghost = earthquakeGhosts.get(cell);
            if (ghost == null)
            {
                // Calcola orientamento della strada e posizione del lampione sulla cella originale.
                gc.save();
                gc.translate(cellX - cellX(column), cellY - cellY(row));
                drawCell(gc, cellX(column), cellY(row), renderedStates[row][column], crisisCells[row][column]);
                gc.restore();
            }
            else
            {
                drawCell(gc, cellX, cellY, null, false);
                double fade = Math.max(0, Math.min(1, (progress - ghost.delay()) / ghost.duration()));
                double smoothFade = fade * fade * (3.0 - 2.0 * fade);
                opacity = 1.0 - smoothFade;
                gc.setGlobalAlpha(opacity);
                gc.drawImage(earthquakeSnapshot, cellX(column), cellY(row), CELL_SIZE, CELL_SIZE,
                        cellX, cellY, CELL_SIZE, CELL_SIZE);
                gc.setGlobalAlpha(1.0);
            }
            gc.setFill(shade);
            gc.fillRect(cellX, cellY, CELL_SIZE, CELL_SIZE);
            double light = opacity * dayNight.getLights().getOpacity();
            if (light > 0)
            {
                gc.save();
                gc.setGlobalAlpha(light);
                var state = renderedStates[row][column];
                DayNightView.paintLights(gc, cellX, cellY, row, column, state);
                dayNight.getCityLife().drawMovedLights(gc, row, column, cellX, cellY, dayNight.seconds(), light);
                gc.restore();
            }
            drawCellEffects(gc, row, column, cellX, cellY);
        }
    }

    // Ripristina la linea sulla superficie principale e riabilita il mouse.
    public void clearEarthquake()
    {
        for (CellPosition cell : earthquakeCells)
        {
            int row = cell.row();
            int column = cell.column();
            // Ripristina anche luci e riflessi delle strade rimaste identiche nel modello.
            var state = renderedStates[row][column];
            if (earthquakeGhosts.containsKey(cell)) state = controller.getCellState(row, column);
            renderCell(row, column, state, lastRenderedCrisisState);
        }
        earthquakeCells.clear();
        earthquakeGhosts.clear();
        earthquakeSnapshot = null;
        if (earthquakeActive)
        {
            view.setMouseTransparent(mouseTransparentBeforeEarthquake);
            earthquakeActive = false;
            refreshParks();
        }
        dayNight.getCityLife().setShaking(false);
        drawEffects();
    }

    private StadiumFlood stadiumFlood;
    private CellPosition floodedCorner;

    // Cerca il primo settore colpito anche se il centro supera le quattro file di costa.
    void prepareStadiumFlood(String direction, int depth)
    {
        var wave = dayNight.wave();
        int length = wave.horizontal() ? renderedStates[0].length : renderedStates.length;
        for (int step=0; step<depth; step++)
        {
            int line = wave.line(step);
            for (int i=0; i<length; i++)
            {
                int row = wave.horizontal() ? line : i;
                int col = wave.horizontal() ? i : line;
                var state = renderedStates[row][col];
                if (state == null || state.stadium() == null) continue;
                if (controller.getCellState(row,col).stadium() != null) return;
                var section = state.stadium();
                int top = row-section.row(), left = col-section.column();
                floodedCorner = new CellPosition(top, left);
                stadiumFlood = new StadiumFlood(cellX(left), cellY(top), section.work(), direction, step, depth);
                return;
            }
        }
    }

    boolean drawStadiumFlood(double phase)
    {
        // Se la causa è la centrale, lascia il crollo all'onda d'urto nucleare.
        if (stadiumFlood == null || pendingStadium != null || stadiumImpact != null) return false;
        boolean contact = stadiumFlood.start(phase);
        if (contact)
        {
            int top = floodedCorner.row(), left = floodedCorner.column();
            for (int row=top; row<top+3; row++)
                for (int col=left; col<left+3; col++)
                    renderCell(row, col, controller.getCellState(row,col), false);
            canvasLayer.getChildren().add(stadiumFlood);
        }
        stadiumFlood.draw(phase, dayNight.wave());
        return contact;
    }

    // Aggiorna solo la fila ormai sommersa. Il riflusso rivela la costa dopo i danni.
    void floodLine(boolean horizontal, int line)
    {
        int length = horizontal ? renderedStates[0].length : renderedStates.length;
        for (int i = 0; i < length; i++)
        {
            int row = horizontal ? line : i;
            int column = horizontal ? i : line;
            var state = controller.getCellState(row, column);
            if (!Objects.equals(renderedStates[row][column], state))
                renderCell(row, column, state, false);
        }
    }

    void clearTsunami()
    {
        dayNight.wave().clear();
        if (stadiumFlood != null) canvasLayer.getChildren().remove(stadiumFlood);
        stadiumFlood = null;
        floodedCorner = null;
    }

    private StadiumImpact stadiumImpact;
    private CellPosition impactCenter;
    private ExplosionInfo.StadiumHit pendingStadium;

    void waitForStadiumWave(ExplosionInfo.StadiumHit target) { pendingStadium = target; }

    StadiumImpact startNuclearCollapse(ExplosionInfo blast)
    {
        var target = blast.stadiumHit();
        pendingStadium = null;
        impactCenter = new CellPosition(target.row(), target.column());
        stadiumImpact = new StadiumImpact(1,1,cellX(target.column()-1),cellY(target.row()-1),blast);
        canvasLayer.getChildren().add(stadiumImpact);
        collapseStadium();
        return stadiumImpact;
    }

    // Il modello ha già applicato i danni. Per riconoscere il bersaglio si usa il disegno precedente.
    StadiumImpact prepareStadiumImpact(int row, int column)
    {
        var state = renderedStates[row][column];
        if (state == null || state.stadium() == null || state.stadium().work() < model.Stadium.BUILD_TICKS)
            return null;
        var section = state.stadium();
        impactCenter = new CellPosition(row+1-section.row(), column+1-section.column());
        stadiumImpact = new StadiumImpact(section.row(), section.column(),
                cellX(column-section.column()), cellY(row-section.row()));
        canvasLayer.getChildren().add(stadiumImpact);
        return stadiumImpact;
    }

    // Sotto la macchia il campo cede prima della dissolvenza finale.
    void collapseStadium()
    {
        for (int r = impactCenter.row()-1; r <= impactCenter.row()+1; r++)
            for (int c = impactCenter.column()-1; c <= impactCenter.column()+1; c++)
                renderCell(r, c, controller.getCellState(r,c), false);
    }

    void clearStadiumImpact()
    {
        if (stadiumImpact == null) return;
        canvasLayer.getChildren().remove(stadiumImpact);
        stadiumImpact = null;
        impactCenter = null;
    }

    // Mostra un anello dell'esplosione e aggiorna le costruzioni soltanto quando l'onda le raggiunge.
    public void showExplosionRing(int centerRow, int centerColumn, int radius, int maxRadius)
    {
        ensureGridSize();
        var traffic = dayNight.getCityLife().traffic;
        for (var vehicle : traffic.hitByRing(centerRow, centerColumn, radius, maxRadius))
        {
            VehicleImpact.play(canvasLayer, vehicle, dayNight.seconds());
        }
        boolean crisisActive = controller.getActiveEventType() == EventType.ENERGY_CRISIS;

        int startRow = Math.max(0, centerRow - radius);
        int endRow = Math.min(renderedStates.length - 1, centerRow + radius);
        int startColumn = Math.max(0, centerColumn - radius);
        int endColumn = Math.min(renderedStates[0].length - 1, centerColumn + radius);

        for (int row = startRow; row <= endRow; row++)
        {
            for (int column = startColumn; column <= endColumn; column++)
            {
                if (Math.max(Math.abs(row - centerRow), Math.abs(column - centerColumn)) == radius)
                {
                    var previous = renderedStates[row][column];
                    if (stadiumImpact != null && previous != null && previous.stadium() != null) continue;
                    var state = controller.getCellState(row, column);
                    if (Objects.equals(previous, state)) continue;
                    if (previous != null && previous.type() == ConstructionType.NUCLEAR_PLANT && state.empty())
                        showDetail(CityDetails.Kind.SCORCH, row, column);
                    renderCell(row, column, state, crisisActive);
                }
            }
        }
    }

    // Il traffico può ripartire quando è passata l'ultima onda d'urto.
    public void clearExplosion()
    {
        dayNight.getCityLife().traffic.endBlast();
    }

    // Ricalcola la cella al momento del comando perché la visuale può essere cambiata.
    boolean destroyRoadUnderPointer()
    {
        if (pointerOnMap == null || roadDragActive || earthquakeActive) return false;
        var cell = cellAt(pointerOnMap.getX(), pointerOnMap.getY());
        if (cell == null || !controller.destroyRoad(cell.row(), cell.column())) return false;
        hideTooltip();
        demolitionSound.run();
        showDetail(CityDetails.Kind.DUST, cell.row(), cell.column());
        infoLabel.setText("Road demolished at row " + cell.row() + ", column " + cell.column());
        return true;
    }

    // Attiva la demolizione e annulla un eventuale trascinamento stradale.
    public void activateDemolition()
    {
        pressedCell = null;
        if (roadDragActive)
        {
            showRoadPreview(false);
            roadDragActive = false;
        }
        demolitionActive = true;
    }

    // Disattiva la modalità demolizione.
    public void cancelDemolition()
    {
        pressedCell = null;
        demolitionActive = false;
    }

    // Mappa ed ottiene il riempimento grafico associato a ciascun tipo di edificio sulla griglia.
    public static Paint getConstructionColor(ConstructionType type)
    {
        if (type == null)
        {
            throw new IllegalArgumentException("model.Construction type cannot be null");
        }

        return switch (type)
        {
            case INDUSTRIAL -> Color.DARKGRAY;
            case RESIDENTIAL -> Color.LIGHTGREEN;
            case PARK -> Color.FORESTGREEN;
            case ROAD -> Color.DIMGRAY;
            case POWER_PLANT -> Color.ORANGE;
            case COMMERCIAL -> Color.CORNFLOWERBLUE;
            case BANK -> Color.GOLD;
            case CONSTRUCTION_COMPANY -> Color.web("#7B5E3B");
            case CRIMINAL_ACTIVITY -> Color.BLACK;
            case TERRORISTIC_GROUP -> Color.DARKRED;
            case POLICE_STATION -> Color.DARKBLUE;
            case FIRE_STATION -> Color.web("#c03838");
            case CASINO -> CasinoArt.VELVET;
            case STADIUM -> Color.web("#264263");
            case PORT -> Color.web("#147693");
            case GRASS -> Color.web("#9DBB7A");
            case NUCLEAR_PLANT -> Color.PURPLE;
            case WASTE_TREATMENT_PLANT -> Color.web("#A0522D");
            case MILITARY_BASE -> MILITARY_CAMOUFLAGE;
            case MASONIC_LODGE -> CityTiles.LODGE_BACKGROUND;
        };
    }

    // Genera una texture mimetica originale usando verdi, marroni e beige.
    // In questo modo la base militare ha l'aspetto camouflage senza usare immagini o scritte esterne.
    // Usa una piccola immagine camouflage incorporata direttamente nel gioco.
    // In questo modo non servono connessioni Internet e la texture resta nitida anche a 30x30.
    private static Paint createMilitaryCamouflagePattern()
    {
        byte[] imageBytes =
                Base64.getDecoder().decode(
                        "iVBORw0KGgoAAAANSUhEUgAAAB4AAAAeCAIAAAC0Ujn1AAABYklEQVR42rWWv0vDQBTHX54ZVLAUDiOB0nNUCAQiOhWCa3Fxdu7k3+Pf4d/gLAQKHVwDgZJCIQQXwcGh8Wjv57u0fdySI/ncl+/73iPBy+wR/ivnDAw1L2qwVsNCaQcpXABIsys7erj+NaI/yrXlyx6qd55VuqqFXuirhW4X+jpoKrVVB1Bt6jA6vyR6ogqnWiklxKQ050xkAYlatlnOjFPRQsWG6OQKW1AkQSwnnSgF1YTZ6UQuAKAW1I8uvRDSr4CzFsVyB92wUNVIzMDb+8KREOlS0O/I63PiDl/DQrG8rLDQTzA4XS2/xYrii+vhuZfFD7fR59fKfWWkVuyjHeFApdKD9O5mz3aZ0kJCA8CEX1qGtTaFmGRxksW9fZgXdVm1T/fjI3qt0oN8mnbRrn983egGTnSm3Q+1x/LRgPLvYeEax1NZtXw0sE+Ssmrtp3boydg9j5wsDVrL3Qj3xW3XH7eZjsFsvkrrAAAAAElFTkSuQmCC"
                );

        Image image = new Image(new ByteArrayInputStream(imageBytes));

        return new ImagePattern(image, 0, 0, CELL_SIZE, CELL_SIZE, false);
    }

    // Calcola le coordinate del centro della cella nel sistema della scena.
    public Point2D getCellCenterInScene(int row, int column)
    {
        if (row < 0 || row >= controller.getNumberOfRows() || column < 0 || column >= controller.getNumberOfColumns())
        {
            throw new IllegalArgumentException("Cell outside the grid");
        }

        return buildingsCanvas.localToScene(cellX(column) + CELL_SIZE / 2.0, cellY(row) + CELL_SIZE / 2.0);
    }

    // Calcola la posizione orizzontale del centro della colonna nella griglia.
    public double getCellCenterOffsetX(int column)
    {
        if (column < 0 || column >= controller.getNumberOfColumns())
        {
            throw new IllegalArgumentException("Column outside the grid");
        }

        double cellCenterFromLeft =
                view.getPadding().getLeft() + column * (CELL_SIZE + view.getHgap()) + CELL_SIZE / 2.0;

        return cellCenterFromLeft - getGridVisualWidth() / 2.0;
    }

    // Calcola la posizione verticale del centro della riga nella griglia.
    public double getCellCenterOffsetY(int row)
    {
        if (row < 0 || row >= controller.getNumberOfRows())
        {
            throw new IllegalArgumentException("Row outside the grid");
        }

        double cellCenterFromTop = view.getPadding().getTop() + row * (CELL_SIZE + view.getVgap()) + CELL_SIZE / 2.0;

        return cellCenterFromTop - getGridVisualHeight() / 2.0;
    }

    // Calcola la larghezza grafica complessiva della griglia.
    public double getGridVisualWidth()
    {
        return view.getPadding().getLeft() + view.getPadding().getRight()
                + controller.getNumberOfColumns() * CELL_SIZE + (controller.getNumberOfColumns() - 1) * view.getHgap();
    }

    // Calcola l'altezza grafica complessiva della griglia.
    public double getGridVisualHeight()
    {
        return view.getPadding().getTop() + view.getPadding().getBottom()
                + controller.getNumberOfRows() * CELL_SIZE + (controller.getNumberOfRows() - 1) * view.getVgap();
    }

    // Imposta l'azione grafica da eseguire dopo l'espansione della griglia.
    public void setExpansionViewAction(Runnable expansionViewAction)
    {
        this.expansionViewAction = expansionViewAction;
    }

    // Restituisce il contenitore GridPane che rappresenta la griglia visiva.
    public GridPane getView()
    {
        return view;
    }

    // Restituisce l'etichetta usata per mostrare le informazioni di stato o le notifiche sulle celle.
    public Label getInfoLabel()
    {
        return infoLabel;
    }
}
