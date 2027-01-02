package GUI;

import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import model.TrafficLights;
import model.TrafficLights.Side;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Function;

// I pulsanti occupano gli stessi lati delle strade. Si può completare una
// coppia senza riaprire il pannello e senza spostare la griglia.
final class SignalMenu
{
    private final Popup popup = new Popup();
    private final EnumMap<Side, Button> buttons = new EnumMap<>(Side.class);
    private final Label status = new Label();
    private final Label count = new Label();

    SignalMenu(List<Side> sides, TrafficLights lights, Function<Side, TrafficLights> toggle,
               String upgrade, Runnable widen)
    {
        popup.setAutoHide(true);
        popup.setHideOnEscape(true);
        Label title = new Label("Semafori");
        title.setStyle("-fx-text-fill: white; -fx-font-size: 16px; -fx-font-weight: bold;");
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        Button close = new Button("×");
        close.setAccessibleText("Chiudi");
        close.setStyle("-fx-background-color: transparent; -fx-text-fill: #bdd9ed; -fx-font-size: 17px; -fx-padding: 0 4;");
        close.setOnAction(e -> hide());
        HBox header = new HBox(title, space, close);
        header.setAlignment(Pos.CENTER_LEFT);
        GridPane plan = new GridPane();
        plan.setHgap(5);
        plan.setVgap(5);
        plan.setAlignment(Pos.CENTER);
        count.setAlignment(Pos.CENTER);
        count.setMinSize(74, 30);
        count.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 15px;");
        plan.add(count, 1, 1);
        for (Side side : sides)
        {
            Button button = new Button();
            button.setMinSize(74, 30);
            button.setOnAction(e -> update(toggle.apply(side)));
            buttons.put(side, button);
            plan.add(button, 1 + side.dc, 1 + side.dr);
        }
        status.setStyle("-fx-text-fill: #b6d5e8; -fx-font-size: 12px;");
        VBox body = new VBox(9, header, plan, status);
        body.setAlignment(Pos.CENTER);
        body.setStyle("-fx-background-color: #132e46; -fx-padding: 12 14; -fx-background-radius: 12;"
                + "-fx-border-color: #41617a; -fx-border-radius: 12;");
        if (upgrade != null)
        {
            Button expand = new Button(upgrade);
            expand.setOnAction(e -> {
                hide();
                widen.run();
            });
            body.getChildren().add(expand);
        }
        popup.getContent().add(body);
        update(lights);
    }

    private void update(TrafficLights lights)
    {
        count.setText(lights.installed().size() + " / " + buttons.size());
        buttons.forEach((side, button) -> {
            String name = switch (side)
            {
                case NORTH -> "Nord";
                case SOUTH -> "Sud";
                case EAST -> "Est";
                case WEST -> "Ovest";
            };
            boolean installed = lights.installed().contains(side);
            String color = lights.active(side) ? "#197769" : installed ? "#935b1f" : "#294962";
            button.setStyle("-fx-background-color: " + color + "; -fx-text-fill: white;"
                    + "-fx-background-radius: 7; -fx-font-size: 12px; -fx-font-weight: bold; -fx-cursor: hand;");
            button.setText((installed ? "− " : "+ ") + name);
            button.setAccessibleText((installed ? "Rimuovi semaforo a " : "Aggiungi semaforo a ") + name);
        });
        status.setText(switch (lights.installed().size())
        {
            case 0 -> "Scegli due ingressi per attivarli";
            case 1 -> "Spento · aggiungi il secondo";
            case 2 -> "2 attivi · una coppia";
            case 3 -> buttons.size() == 3 ? "2 attivi · il terzo resta spento" : "2 attivi · il terzo attende il quarto";
            default -> "4 attivi · due coppie";
        });
    }

    void show(Node owner, Point2D point)
    {
        popup.show(owner, point.getX(), point.getY());
    }

    void hide() { popup.hide(); }
}
