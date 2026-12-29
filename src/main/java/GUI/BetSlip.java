package GUI;

import controller.Controller;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import model.FootballBet;
import model.FootballMatch;
import model.FootballMatch.Market;
import java.util.Locale;

// La schedina è parte della lettera. Una vecchia mail non può piazzare una puntata sul turno nuovo.
final class BetSlip extends VBox
{
    private final Controller game;
    private final String id;
    private final int round;
    private final Label message = text("", "#ffe39b");
    private final Label countdown = text("", "#82f4db");
    private int lastSecond = -1;
    private final HBox choices = new HBox(5);
    private final TextField stake = new TextField();
    private final Button confirm = new Button("Punta");
    private Market market;
    private int pick;
    private boolean closed;

    BetSlip(Controller game, String id)
    {
        super(9);
        this.game = game;
        this.id = id;
        round = game.matchCalendar().openRound();
        setPadding(new Insets(12));
        setStyle("-fx-background-color: linear-gradient(to right, #221933, #392453); -fx-background-radius: 12;");
        Canvas emblem = new Canvas(30, 30);
        CasinoArt.mask(emblem.getGraphicsContext2D());
        var header = new HBox(9, emblem, text("VENEZIA   /   CALCIO", "#ffe39b"));
        header.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(header, message);
        refresh();
        if (closed) return;
        ComboBox<String> type = new ComboBox<>();
        type.getItems().addAll("1  X  2", "Risultato esatto", "Totale gol");
        type.getSelectionModel().selectFirst();
        type.getSelectionModel().selectedIndexProperty().addListener((o, old, selected) ->
        {
            if (selected.intValue() >= 0) select(Market.values()[selected.intValue()]);
        });
        header.getChildren().addAll(type, countdown);
        stake.setPromptText("Importo in €");
        stake.setPrefColumnCount(9);
        stake.setTextFormatter(new TextFormatter<>(c -> c.getControlNewText().matches("[0-9]{0,10}") ? c : null));
        stake.textProperty().addListener((o, a, b) -> quote());
        confirm.setStyle("-fx-background-color: #ffcf65; -fx-text-fill: #201733; -fx-font-weight: bold;");
        confirm.setOnAction(e ->
        {
            try
            {
                if (!id.equals(game.matchCalendar().invitation(round)))
                    throw new IllegalStateException("Scommesse chiuse per questa partita.");
                game.placeBet(round, market, pick, amount());
                refresh();
            }
            catch (IllegalArgumentException | IllegalStateException ex) { message.setText(ex.getMessage()); }
        });
        var row = new HBox(10, stake, confirm, text("Budget   " + game.getBudget() + " €", "#efe4ff"));
        row.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(1, java.util.List.of(choices, row));
        select(Market.RESULT);
    }

    private static Label text(String value, String color)
    {
        Label label = new Label(value);
        label.setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold; -fx-font-size: 12px;");
        label.setWrapText(true);
        return label;
    }

    private int amount()
    {
        try { return Integer.parseInt(stake.getText()); }
        catch (NumberFormatException ex) { return 0; }
    }

    private void select(Market selection)
    {
        market = selection;
        pick = 0;
        choices.getChildren().clear();
        int count = switch (market)
        {
            case RESULT -> 3;
            case SCORE -> FootballMatch.Score.values().length;
            case GOALS -> 4;
        };
        for (int i = 0; i < count; i++)
        {
            int index = i;
            double odds = FootballBet.odds(round, market, i) / 100.0;
            Button b = new Button(FootballBet.label(market, i) + "\n" + String.format(Locale.ITALY, "%.2f", odds));
            b.setMaxWidth(Double.MAX_VALUE);
            b.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
            b.setPrefWidth(450.0 / count);
            HBox.setHgrow(b, Priority.ALWAYS);
            b.setOnAction(e -> { pick = index; highlight(); });
            choices.getChildren().add(b);
        }
        highlight();
    }

    private void highlight()
    {
        for (int i = 0; i < choices.getChildren().size(); i++)
            choices.getChildren().get(i).setStyle("-fx-font-size: 12px; -fx-padding: 5 2; -fx-font-weight: bold;"
                    + (i == pick ? "-fx-background-color: #67edd7; -fx-text-fill: #132638;"
                                : "-fx-background-color: #513962; -fx-text-fill: white;"));
        quote();
    }

    private void quote()
    {
        int amount = amount();
        confirm.setDisable(amount <= 0 || amount > game.getBudget());
        if (confirm.isDisabled()) message.setText("Una puntata entro il calcio d’inizio. Importo da 1 € al budget disponibile.");
        else message.setText("Vincita inclusa la puntata   " + (long) amount * FootballBet.odds(round, market, pick) / 100 + " €");
    }

    void refresh()
    {
        if (closed) return;
        var calendar = game.matchCalendar();
        var ticket = calendar.ticket();
        if (ticket != null && id.equals(calendar.invitation(ticket.round())))
            message.setText("Puntata registrata   " + ticket.stake() + " €   ·   " + ticket.label()
                    + "\nVincita potenziale   " + ticket.payout() + " €");
        else if (round < 0 || calendar.openRound() != round || !id.equals(calendar.invitation(round)))
            message.setText("Scommesse chiuse per questa partita.");
        else if (calendar.refunded(round)) message.setText("Puntata già rimborsata per questa partita.");
        else
        {
            int remaining = (int) Math.ceil(calendar.kickoff(round) - calendar.seconds());
            if (remaining != lastSecond)
            {
                lastSecond = remaining;
                countdown.setText(String.format(Locale.ROOT, "Chiude tra %d:%02d", remaining/60, remaining%60));
            }
            return;
        }
        closed = true;
        getChildren().setAll(message);
    }
}
