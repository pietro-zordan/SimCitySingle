package GUI;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import model.ConstructionType;
import model.Road;
import model.Traffic;

// Comandi delle strade e visualizzazione del traffico.
final class RoadTools
{
    static final Color GREEN = Color.web("#28ad68");
    static final Color YELLOW = Color.web("#d6b62b");
    static final Color AMBER = Color.web("#df8227");
    static final Color BLOCKED = Color.web("#91294e");
    static final Color RED = Color.web("#e44c47");

    final Button roads = new Button("Strade");
    final List<Node> options = new ArrayList<>();

    RoadTools(Consumer<Road.Kind> select, Function<ConstructionType, String> name)
    {
        for (Road.Kind kind : Road.Kind.values())
        {
            Canvas icon = new Canvas(23, 23);
            var g = icon.getGraphicsContext2D();
            g.scale(23.0 / 30, 23.0 / 30);
            CityTiles.road(g, 0, 1, true, false, true, false, CityTiles.INLAND, kind, null);
            Button button = new Button(kind.label, icon);
            button.setOnAction(event -> select.accept(kind));
            button.setTooltip(new Tooltip(kind.capacity + " veicoli/tick · " + kind.maintenance
                    + " €/tick di manutenzione · larghezza " + kind.width()
                    + "\nTrascina e cambia direzione per curvare. Torna indietro per correggere."
                    + "\nCurve fra tratti dello stesso tipo. Innesti in linea fra categorie consecutive."
                    + "\nPer ampliare paghi la differenza; servono caselle libere."));
            VBox box = new VBox(2, button, new Label(kind.price + " €  ·  " + kind.capacity + "/tick"));
            box.setAlignment(Pos.CENTER);
            options.add(box);
        }
        Button guide = new Button("Flussi");
        ContextMenu menu = new ContextMenu(new CustomMenuItem(demandTable(name), false));
        guide.setOnAction(event -> {
            if (menu.isShowing()) menu.hide();
            else menu.show(guide, Side.TOP, 0, -6);
        });
        options.add(guide);
    }

    // La legenda compatta del pannello laterale usa le stesse soglie delle strade.
    static Button trafficButton(Consumer<Boolean> showTraffic)
    {
        Button button = new Button("Traffico OFF");
        button.setContentDisplay(ContentDisplay.BOTTOM);
        button.setGraphicTextGap(4);
        button.setTooltip(new Tooltip("Mostra o nascondi la congestione sulla rete stradale"));
        VBox legend = new VBox(3,
                new HBox(7, dot(GREEN, "0–60"), dot(YELLOW, "60–85"), dot(AMBER, "85–100%")),
                new HBox(8, dot(RED, "100–150%"), dot(BLOCKED, ">150%")));
        for (Node line : legend.getChildren()) ((HBox) line).setAlignment(Pos.CENTER);
        legend.setAlignment(Pos.CENTER);
        button.setOnAction(event -> {
            boolean visible = button.getGraphic() == null;
            button.setText(visible ? "Traffico ON" : "Traffico OFF");
            button.setGraphic(visible ? legend : null);
            showTraffic.accept(visible);
        });
        return button;
    }

    private static Label dot(Color color, String label)
    {
        Label item = new Label(label, new Circle(5, color));
        item.setStyle("-fx-text-fill: #10233b; -fx-font-size: 10px;");
        return item;
    }

    static Color color(int load, int capacity)
    {
        return switch (Traffic.level(load, capacity))
        {
            case FREE -> GREEN;
            case MODERATE -> YELLOW;
            case HEAVY -> AMBER;
            case JAM -> RED;
            case BLOCKED -> BLOCKED;
        };
    }

    private static GridPane demandTable(Function<ConstructionType, String> name)
    {
        GridPane table = new GridPane();
        table.setHgap(24);
        table.setVgap(4);
        table.setPadding(new Insets(10, 14, 10, 14));
        table.setStyle("-fx-background-color: #132e46; -fx-background-radius: 6;");
        table.addRow(0, new Label("EDIFICIO"), new Label("VEICOLI / TICK"));
        int row = 1;
        for (ConstructionType type : ConstructionType.values())
        {
            Integer demand = Traffic.DEMAND.get(type);
            if (demand == null) continue;
            String title = type == ConstructionType.STADIUM ? "Stadio aperto" : name.apply(type);
            String value = switch (type)
            {
                case RESIDENTIAL -> "0–" + demand + " secondo gli abitanti";
                case STADIUM -> demand + " · partita " + Traffic.MATCH_TRIPS;
                case COMMERCIAL -> demand + " · sciopero 0";
                default -> demand.toString();
            };
            Label count = new Label(value);
            GridPane.setHalignment(count, javafx.geometry.HPos.RIGHT);
            table.addRow(row++, new Label(title), count);
        }
        table.add(new Label("Senza corrente · 25% dei viaggi"), 0, row++, 2, 1);
        table.add(new Label("Ricavi locali · oltre 85% −10% · oltre 100% −25% · oltre 150% −50%"), 0, row++, 2, 1);
        table.add(new Label("Oltre 100% · inquinamento, disagi e ritardi per merci e soccorsi"), 0, row++, 2, 1);
        table.add(new Label("Code · fino a 1, 2, 4, 6 o 8 tratti oltre il 60, 85, 100, 150 o 200%"), 0, row++, 2, 1);
        table.add(new Label("Il colore indica il senso più lento. Agli incroci l’effetto si dimezza."), 0, row, 2, 1);
        for (Node node : table.getChildren())
        {
            Label label = (Label) node;
            label.setStyle(GridPane.getRowIndex(label) == 0
                    ? "-fx-text-fill: #80e7ce; -fx-font-weight: bold;" : "-fx-text-fill: white;");
        }
        return table;
    }
}
