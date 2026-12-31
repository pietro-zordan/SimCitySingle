package GUI;

import controller.Controller;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import model.Port;
import model.PortTrade;
import model.Product;

import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

// Il mare è trasparente al mouse. Il riquadro segue lo scafo senza intercettare clic sulla città.
final class CargoView
{
    private final Controller controller;
    private final StreetTraffic traffic;
    private final BooleanSupplier canTrade;
    private final Runnable onDelivery;
    private final StackPane root;
    private final VBox card = new VBox(4);
    private final Label title = new Label();
    private final Label result = new Label();
    private final Label reward = new Label();
    private final EnumMap<Product, Label> lines = new EnumMap<>(Product.class);
    private Point2D cursor;
    private HarborView.Ship selected;
    private StreetTraffic.Vehicle highlighted;
    private int shownTick = -1;
    private String phase;

    CargoView(Scene scene, Controller controller, BooleanSupplier canTrade, Runnable onDelivery, StreetTraffic traffic)
    {
        this.traffic = traffic;
        this.controller = controller;
        this.canTrade = canTrade;
        this.onDelivery = onDelivery;
        root = (StackPane) scene.getRoot();
        card.setManaged(false);
        card.setMouseTransparent(true);
        card.setPadding(new Insets(10, 14, 10, 14));
        card.setStyle("-fx-background-color: #10233bf7; -fx-background-radius: 12;"
                + "-fx-border-color: #76dded; -fx-border-radius: 12; -fx-font-size: 13px;");
        title.setStyle("-fx-text-fill: #90e7fa; -fx-font-weight: bold;");
        card.getChildren().add(title);
        for (Product product : Product.values())
        {
            Canvas icon = new Canvas(24, 24);
            var g = icon.getGraphicsContext2D();
            g.scale(0.8, 0.8);
            ShopTiles.draw(g, product);
            Label line = new Label("", icon);
            line.setGraphicTextGap(7);
            line.managedProperty().bind(line.visibleProperty());
            lines.put(product, line);
            card.getChildren().add(line);
        }
        card.getChildren().add(result);
        reward.setManaged(false);
        reward.setMouseTransparent(true);
        reward.setStyle("-fx-background-color: #103c3b; -fx-background-radius: 10;"
                + "-fx-font-weight: bold; -fx-text-fill: #b8ffbc; -fx-padding: 3 8;");
        root.getChildren().addAll(reward, card);
        hide();
        scene.addEventFilter(MouseEvent.MOUSE_MOVED, event ->
                cursor = new Point2D(event.getSceneX(), event.getSceneY()));
        scene.addEventFilter(MouseEvent.MOUSE_EXITED, event ->
        {
            if (event.getTarget() == scene)
            {
                cursor = null;
                hide();
            }
        });
    }

    boolean ready() { return canTrade.getAsBoolean(); }
    void invalidateRoutes() { shownTick = -1; }
    Set<Product> freightProducts(int row, int column) { return controller.freightProducts(row, column); }
    int tick() { return controller.getCurrentTick(); }
    Port.Cargo cargoAt(int row, int column) { return controller.cargoAt(row, column); }
    PortTrade.Order approach(int row, int column) { return controller.approachPort(row, column); }

    // Gli ordini in viaggio impegnano le scorte senza prelevarle fino allo scarico.
    StreetTraffic.Vehicle dispatch(int row, int column, PortTrade.Order order, java.util.Map<Product, Integer> reserved)
    {
        for (var item : order.items().entrySet())
            if (controller.stockOf(item.getKey()) < item.getValue() + reserved.getOrDefault(item.getKey(), 0)) return null;
        var truck = traffic.dispatchFreight(new StreetTraffic.Cell(row, column), order.items().keySet());
        if (truck != null) controller.startCargoTrip(row, column, order);
        return truck;
    }

    boolean driving(StreetTraffic.Vehicle truck) { return traffic.driving(truck); }
    void cancelFreight(StreetTraffic.Vehicle truck) { traffic.cancelFreight(truck); }

    boolean deliver(int row, int column, PortTrade.Order order)
    {
        if (!controller.deliverCargo(row, column, order)) return false;
        onDelivery.run();
        // La vendita modifica anche le scorte mostrate sulla nave in attesa.
        shownTick = -1;
        return true;
    }

    boolean cancel(int row, int column, PortTrade.Order order)
    {
        return ready() && controller.cancelCargo(row, column, order);
    }

    // L'animazione blocca gli scambi. Una nave già pagata lascia il posto senza stornare l'incasso.
    void destroy(int row, int column, PortTrade.Order order)
    {
        if (!controller.cancelCargo(row, column, order)) controller.leavePort(row, column, order);
    }

    void depart(int row, int column, PortTrade.Order order)
    {
        controller.leavePort(row, column, order);
    }

    private void highlight(StreetTraffic.Vehicle truck)
    {
        if (truck == highlighted) return;
        if (highlighted != null) highlighted.highlighted = false;
        highlighted = truck;
        if (truck != null) truck.highlighted = true;
    }

    void hide()
    {
        highlight(null);
        selected = null;
        card.setVisible(false);
        reward.setVisible(false);
    }

    void refresh(List<HarborView.Ship> ships, double time, boolean ready)
    {
        if (!ready)
        {
            hide();
            return;
        }
        HarborView.Ship hovered = null;
        HarborView.Ship sold = null;
        for (var ship : ships)
        {
            if (!ship.isVisible() || ship.order == null) continue;
            if (time - ship.paidAt < 2.4) sold = ship;
            if (cursor != null && ship.overHull(cursor)) hovered = ship;
        }
        if (hovered != null)
        {
            reward.setVisible(false);
            showOrder(hovered);
            return;
        }

        hide();
        if (sold == null) return;
        double age = time - sold.paidAt;
        reward.setText("+" + sold.order.reward() + " €");
        reward.setVisible(true);
        reward.autosize();
        reward.setOpacity(Math.min(1, (2.4 - age) * 2));
        Point2D p = sold.localToScene(sold.getWidth() / 2, sold.getHeight() / 2);
        double y = p.getY() < 60 ? p.getY() + 16 : p.getY() - 42 - age * 5;
        reward.relocate(Math.max(0, Math.min(p.getX() - reward.getWidth() / 2, root.getWidth() - reward.getWidth())), y);
    }

    private void showOrder(HarborView.Ship ship)
    {
        highlight(ship.inTransit() ? ship.truck : null);
        String status = ship.status();
        if (selected != ship || shownTick != controller.getCurrentTick() || !status.equals(phase))
        {
            selected = ship;
            phase = status;
            shownTick = controller.getCurrentTick();
            title.setText("Portacontainer  ·  " + phase);
            Set<Product> reachable = ship.paid ? Set.of() : ship.freightProducts(this);
            boolean connected = ship.paid || reachable.containsAll(ship.order.items().keySet());
            boolean complete = true;
            for (Product product : Product.values())
            {
                Label line = lines.get(product);
                Integer count = ship.order.items().get(product);
                line.setVisible(count != null);
                if (count == null) continue;
                long stock = controller.stockOf(product);
                boolean enough = ship.paid || reachable.contains(product) && stock >= count;
                if (!enough) complete = false;
                line.setStyle(enough ? "-fx-text-fill: #f3fbff;" : "-fx-text-fill: #ffd18b;");
                String details = ship.paid ? "  ✓" : "   ·   disponibili " + stock;
                if (!ship.paid && !reachable.contains(product)) details = "   ·   nessun negozio attivo collegato";
                line.setText(ShopTiles.name(product) + "  × " + count + details);
            }
            String price = ship.order.reward() + " €";
            if (ship.paid) result.setText("Consegnato   +" + price);
            else if (ship.departed) result.setText("Ordine non completato");
            else if (!connected) result.setText("Consegna bloccata   ·   " + price);
            else if (ship.inTransit()) result.setText("Camion evidenziato sulla mappa");
            else if (ship.delay(this) > 0) result.setText("Traffico · attesa " + ship.delay(this) + " tick");
            else result.setText((complete ? "Carico disponibile" : "Scorte insufficienti") + "   ·   " + price);
            result.setText(ship.order.total() + " pezzi   ·   " + result.getText());
            result.setStyle("-fx-font-weight: bold; -fx-text-fill: " + (complete ? "#97f7bd" : "#ffd18b") + ";");
            card.setVisible(true);
            card.applyCss();
            card.autosize();
        }
        double x = cursor.getX() + 16;
        double y = cursor.getY() + 30;
        if (x + card.getWidth() > root.getWidth() - 6) x = cursor.getX() - card.getWidth() - 16;
        if (y + card.getHeight() > root.getHeight() - 6) y = cursor.getY() - card.getHeight() - 30;
        card.relocate(Math.max(6, x), Math.max(6, y));
    }
}
