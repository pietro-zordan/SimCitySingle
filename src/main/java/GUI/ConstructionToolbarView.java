// La classe ConstructionToolbarView gestisce la barra degli strumenti per la selezione delle costruzioni.
// Organizza gli edifici per categorie, mostra colori e costi e aggiorna la disponibilita in tempo reale.

package GUI;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import controller.Controller;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import model.ConstructionType;
import model.Port;

public final class ConstructionToolbarView
{
    private static final List<ConstructionType> TYPES = List.of(ConstructionType.INDUSTRIAL,
            ConstructionType.RESIDENTIAL, ConstructionType.PARK,
            ConstructionType.ROAD, ConstructionType.POWER_PLANT, ConstructionType.COMMERCIAL,
            ConstructionType.BANK, ConstructionType.CONSTRUCTION_COMPANY, ConstructionType.POLICE_STATION,
            ConstructionType.NUCLEAR_PLANT, ConstructionType.WASTE_TREATMENT_PLANT, ConstructionType.MILITARY_BASE,
            ConstructionType.FIRE_STATION, ConstructionType.PORT, ConstructionType.STADIUM, ConstructionType.CASINO);

    private static final List<ConstructionType> ZONES = List.of(ConstructionType.RESIDENTIAL,
            ConstructionType.COMMERCIAL, ConstructionType.INDUSTRIAL);

    private static final List<ConstructionType> INFRASTRUCTURE = List.of(ConstructionType.ROAD,
            ConstructionType.POWER_PLANT, ConstructionType.NUCLEAR_PLANT, ConstructionType.WASTE_TREATMENT_PLANT,
            ConstructionType.PORT, ConstructionType.STADIUM, ConstructionType.CASINO);

    private static final List<ConstructionType> SERVICES = List.of(ConstructionType.PARK, ConstructionType.BANK,
            ConstructionType.CONSTRUCTION_COMPANY, ConstructionType.POLICE_STATION, ConstructionType.FIRE_STATION,
            ConstructionType.MILITARY_BASE);

    private final Controller controller;
    private final Consumer<ConstructionType> selectionHandler;

    private final Map<ConstructionType, Label> costLabels = new EnumMap<>(ConstructionType.class);

    private final Map<ConstructionType, Button> buttons = new EnumMap<>(ConstructionType.class);

    private final Map<ConstructionType, VBox> constructionBoxes = new EnumMap<>(ConstructionType.class);

    private final VBox view;
    private final HBox categoryButtons;
    private final HBox constructionButtons;

    private final Button zonesButton = new Button("Zones");

    private final Button infrastructureButton = new Button("Infrastructure");

    private final Button servicesButton = new Button("Services");

    private VBox nuclearPlantBox;
    private RoadTools roadTools;
    private final Consumer<model.Road.Kind> selectRoad;

    // Inizializza la barra delle costruzioni e collega le selezioni al gestore fornito.
    public ConstructionToolbarView(Controller controller, Consumer<ConstructionType> selectionHandler,
            Consumer<model.Road.Kind> selectRoad)
    {
        if (controller == null || selectionHandler == null)
        {
            throw new IllegalArgumentException("controller.Controller and selection handler cannot be null");
        }

        this.controller = controller;
        this.selectionHandler = selectionHandler;
        this.selectRoad = selectRoad;

        categoryButtons = new HBox(10, zonesButton, infrastructureButton, servicesButton);

        categoryButtons.setAlignment(Pos.CENTER);

        constructionButtons = new HBox(10);
        constructionButtons.setAlignment(Pos.CENTER);

        view = new VBox(8, categoryButtons, constructionButtons);

        view.setAlignment(Pos.CENTER);
        view.setPadding(new Insets(0, 24, 4, 24));

        createConstructionButtons();
        configureCategoryButtons();

        refreshCosts();
        refreshRoadTools();
        showCategory(ZONES, zonesButton);
    }

    // Crea i pulsanti associati ai tipi di costruzione disponibili.
    private void createConstructionButtons()
    {
        for (ConstructionType type : TYPES)
        {
            VBox constructionBox = createConstructionBox(type);

            constructionBoxes.put(type, constructionBox);

            if (type == ConstructionType.NUCLEAR_PLANT)
            {
                nuclearPlantBox = constructionBox;
            }
        }
    }

    // Collega i pulsanti delle categorie alle rispettive liste di costruzioni.
    private void configureCategoryButtons()
    {
        zonesButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Mostra le costruzioni della categoria zone.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        showCategory(ZONES, zonesButton);
                    }
                }
        );

        infrastructureButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Mostra le costruzioni della categoria infrastrutture.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        showCategory(INFRASTRUCTURE, infrastructureButton);
                    }
                }
        );

        servicesButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Mostra le costruzioni della categoria servizi.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        showCategory(SERVICES, servicesButton);
                    }
                }
        );
    }

    // Visualizza le costruzioni della categoria selezionata e aggiorna il relativo pulsante.
    private void showCategory(List<ConstructionType> category, Button selectedCategoryButton)
    {
        constructionButtons.getChildren().clear();

        for (ConstructionType type : category)
        {
            constructionButtons.getChildren().add(constructionBoxes.get(type));
        }

        zonesButton.setStyle("");
        infrastructureButton.setStyle("");
        servicesButton.setStyle("");
        if (roadTools != null) roadTools.roads.setStyle("");

        selectedCategoryButton.setStyle("-fx-font-weight: bold; -fx-background-color: -city-accent; -fx-text-fill: #10233b;");
    }

    // Crea il riquadro di una costruzione con pulsante e indicazione del costo.
    private VBox createConstructionBox(final ConstructionType type)
    {
        Button button = new Button(getButtonText(type));

        if (type == ConstructionType.CASINO)
        {
            button.setTooltip(new javafx.scene.control.Tooltip("Dal tick 850 · Serve una strada e 300 di energia.\n"
                    + model.Casino.MIN + "–" + model.Casino.MAX + " €/tick con corrente · " + model.Casino.MAINTENANCE
                    + " €/tick di manutenzione · Rischio criminalità legato all’economia"));
        }
        if (type == ConstructionType.STADIUM)
        {
            button.setTooltip(new javafx.scene.control.Tooltip("Dal tick 650 · Scegli il centro di 3 × 3 caselle libere vicino a una strada.\n"
                    + "5 tick di lavori · +150 €/tick di base · +3000 felicità · +2400 inquinamento\n"
                    + "Massimo uno per città · Ignifugo e antisismico"));
        }
        if (type == ConstructionType.PORT)
        {
            button.setTooltip(new javafx.scene.control.Tooltip("Sul bordo della mappa, accanto a una strada.\n"
                    + "Manutenzione " + Port.MAINTENANCE_COST + " €/tick"));
        }
        if (type == ConstructionType.COMMERCIAL)
        {
            button.setTooltip(new javafx.scene.control.Tooltip(
                    "Negozio casuale di vestiti, alimentari o arredamento.\n" + ShopTiles.PRODUCTION));
        }
        buttons.put(type, button);

        Canvas icon = new Canvas(20, 20);
        var g = icon.getGraphicsContext2D();
        g.scale(20.0 / 30, 20.0 / 30);
        g.setFill(GridView.getConstructionColor(type));
        g.fillRoundRect(0, 0, 30, 30, 6, 6);
        if (type == ConstructionType.ROAD)
        {
            CityTiles.road(g, 0, 0, true, false, true, false);
        }
        else
        {
            CityTiles.draw(g, type);
        }
        button.setGraphic(icon);
        button.setContentDisplay(ContentDisplay.LEFT);

        button.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Comunica al gestore la costruzione selezionata.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        selectionHandler.accept(type);
                    }
                }
        );

        Label costLabel = new Label();
        costLabels.put(type, costLabel);

        Canvas lock = createLockIcon();
        lock.visibleProperty().bind(button.disableProperty());
        StackPane.setAlignment(lock, Pos.TOP_RIGHT);
        StackPane buttonContainer = new StackPane(button, lock);

        VBox box = new VBox(2, buttonContainer, costLabel);

        box.setAlignment(Pos.CENTER);

        return box;
    }

    void refreshPark(double dry)
    {
        Canvas icon = (Canvas) buttons.get(ConstructionType.PARK).getGraphic();
        var g = icon.getGraphicsContext2D();
        g.clearRect(0, 0, 30, 30);
        g.setFill(GridView.getConstructionColor(ConstructionType.PARK));
        g.fillRoundRect(0, 0, 30, 30, 6, 6);
        CityTiles.park(g, dry);
    }

    // Il lucchetto sporge nell'intervallo tra i pulsanti e lascia leggibile il nome.
    private Canvas createLockIcon()
    {
        Canvas lock = new Canvas(20, 20);
        lock.setMouseTransparent(true);
        lock.setTranslateX(7);
        lock.setTranslateY(-5);

        var g = lock.getGraphicsContext2D();
        Color navy = Color.web("#10233b");
        Color gold = Color.web("#ffcf55");
        g.setFill(gold);
        g.fillOval(0, 0, 20, 20);
        g.setFill(navy);
        g.fillOval(1, 1, 18, 18);

        g.setStroke(gold);
        g.setLineWidth(2);
        g.strokeArc(7, 4.5, 6, 7, 0, 180, ArcType.OPEN);
        g.strokeLine(7, 8, 7, 10);
        g.strokeLine(13, 8, 13, 10);
        g.setFill(gold);
        g.fillRoundRect(5, 9, 10, 7, 3, 3);
        g.setFill(navy);
        g.fillOval(8.75, 10.5, 2.5, 2.5);
        g.fillRect(9.25, 12, 1.5, 2.5);
        return lock;
    }

    // Restituisce il testo da mostrare sul pulsante della costruzione.
    private String getButtonText(ConstructionType type)
    {
        return switch (type)
        {
            case INDUSTRIAL -> "Industrial area";
            case RESIDENTIAL -> "Residential area";
            case PARK -> "Park";
            case ROAD -> "Road";
            case POWER_PLANT -> "Power Plant";
            case COMMERCIAL -> "Commercial";
            case BANK -> "Bank";
            case CONSTRUCTION_COMPANY -> "Construction Company";
            case CRIMINAL_ACTIVITY -> "Criminal Activity";
            case POLICE_STATION -> "Police station";
            case FIRE_STATION -> "Fire station";
            case PORT -> "Porto";
            case CASINO -> "Casinò";
            case STADIUM -> "Stadio";
            case GRASS -> "Grass";
            case TERRORISTIC_GROUP -> "Terroristic Group";
            case NUCLEAR_PLANT -> "Nuclear Plant";
            case WASTE_TREATMENT_PLANT -> "Waste Treatment Plant";
            case MILITARY_BASE -> "Military Base";
            case MASONIC_LODGE -> "Masonic Lodge";
        };
    }

    private void refreshRoadTools()
    {
        if (roadTools != null || !controller.trafficEnabled()) return;
        roadTools = new RoadTools(selectRoad, this::getButtonText);
        roadTools.roads.setOnAction(event -> {
            showCategory(List.of(), roadTools.roads);
            constructionButtons.getChildren().setAll(roadTools.options);
        });
        categoryButtons.getChildren().add(roadTools.roads);
        buttons.get(ConstructionType.ROAD).setTooltip(new javafx.scene.control.Tooltip(
                "Strada classica · Per gli ampliamenti apri Strade"));
    }

    // Aggiorna la disponibilità dei pulsanti in base agli sblocchi del gioco.
    public void refreshAvailability()
    {
        refreshRoadTools();
        boolean nuclearPlantVisible = controller.shouldShowNuclearPlant();

        nuclearPlantBox.setVisible(nuclearPlantVisible);
        nuclearPlantBox.setManaged(nuclearPlantVisible);

        for (ConstructionType type : TYPES)
        {
            boolean built = type == ConstructionType.STADIUM && controller.hasStadiumSite();
            if (type == ConstructionType.STADIUM)
            {
                VBox stadiumBox = constructionBoxes.get(type);
                stadiumBox.setVisible(!built);
                stadiumBox.setManaged(!built);
            }
            buttons.get(type).setDisable(built || !controller.isConstructionUnlocked(type));
        }
    }

    // Aggiorna i costi mostrati nella barra delle costruzioni.
    public void refreshCosts()
    {
        for (ConstructionType type : TYPES)
        {
            costLabels.get(type).setText(Math.abs(controller.getPlacementCost(type)) + " €");
        }
    }

    // Restituisce il contenitore grafico della barra.
    public VBox getView()
    {
        return view;
    }
}
