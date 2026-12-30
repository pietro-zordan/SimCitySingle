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
    static final Color AMBER = Color.web("#efb535");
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
                    + "\nTrascina in orizzontale o verticale; innesti fra categorie consecutive."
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
        HBox legend = new HBox(4, dot(GREEN, "<80%"), dot(AMBER, "80–100%"), dot(RED, ">100%"));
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
        if (load > capacity) return RED;
        if (load * 5 >= capacity * 4) return AMBER;
        return GREEN;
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
            Label count = new Label(demand.toString());
            GridPane.setHalignment(count, javafx.geometry.HPos.RIGHT);
            table.addRow(row++, new Label(title), count);
        }
        for (Node node : table.getChildren())
        {
            Label label = (Label) node;
            label.setStyle(GridPane.getRowIndex(label) == 0
                    ? "-fx-text-fill: #80e7ce; -fx-font-weight: bold;" : "-fx-text-fill: white;");
        }
        return table;
    }
}
