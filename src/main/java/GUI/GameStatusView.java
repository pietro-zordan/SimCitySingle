package GUI;

import Events.EventType;
import controller.Controller;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

// La classe GameStatusView gestisce la visualizzazione dello stato generale della partita.
// Crea e aggiorna il pannello informativo laterale (budget, popolazione, felicità, tick) e il banner degli eventi attivi.
public final class GameStatusView
{
    private final Controller controller;
    private final Label budgetLabel = new Label();
    private final Label statsLabel = new Label();
    private final Label policyLabel = new Label();
    private final Label tickLabel = new Label();
    private final Label eventBanner = new Label();
    private final VBox infoPanel;

    // Costruisce la vista dello stato di gioco inizializzando i componenti grafici e il layout del pannello laterale.
    public GameStatusView(Controller controller, RaEyeView raEyeView)
    {
        if (controller == null || raEyeView == null)
        {
            throw new IllegalArgumentException("Status view dependencies cannot be null");
        }

        this.controller = controller;
        configureLabels();

        HBox tickRow = new HBox(5, tickLabel, raEyeView.getView());
        tickRow.setAlignment(Pos.CENTER_LEFT);

        // ---------- BARRA STATISTICHE (VERTICALE A SINISTRA) ----------
        infoPanel = new VBox(10, tickRow, budgetLabel, statsLabel, policyLabel);
        infoPanel.setPadding(new Insets(15));
        infoPanel.getStyleClass().add("city-status");
        tickRow.getStyleClass().add("city-tick");
        budgetLabel.getStyleClass().add("city-budget");
        infoPanel.setMinHeight(Region.USE_PREF_SIZE);
        VBox.setVgrow(statsLabel, Priority.NEVER); // non farla comprimere
    }

    // Configura lo stile grafico, i font e le proprieta di visibilita delle etichette di testo e del banner.
    private void configureLabels()
    {
        budgetLabel.setTooltip(new Tooltip());
        budgetLabel.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        statsLabel.setTooltip(new Tooltip());
        statsLabel.setStyle("-fx-font-size: 13px;");
        statsLabel.setMinHeight(Region.USE_PREF_SIZE);
        statsLabel.setWrapText(true);
        policyLabel.setStyle("-fx-font-size: 13px; -fx-font-style: italic;");
        tickLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        // ---------- BANNER EVENTI (STILE PULITO) ----------
        eventBanner.setStyle(
                "-fx-background-color: #f8d7da; -fx-text-fill: #721c24; "
                        + "-fx-font-size: 14px; -fx-font-weight: bold; "
                        + "-fx-padding: 10px 15px; -fx-border-color: #f5c6cb; "
                        + "-fx-border-width: 1px; -fx-border-radius: 5px; "
                        + "-fx-background-radius: 5px;"
        );
        eventBanner.setVisible(false);
        eventBanner.managedProperty().bind(eventBanner.visibleProperty()); // Collassa lo spazio se invisibile
        eventBanner.setWrapText(true);
        eventBanner.setAlignment(Pos.CENTER);
    }

    // Aggiorna il budget e segnala in rosso il deficit ordinario o una crisi energetica.
    public void updateBudget()
    {
        int admin = controller.getAdministrativeCost();
        int total = controller.getMaintenance();
        long balance = (long) controller.getEconomy() - total;
        String budgetText = "Budget: " + controller.getBudget() + " €";
        if (balance < 0)
        {
            budgetText += "\nDeficit: " + (-balance) + " €/tick";
        }
        budgetLabel.setText(budgetText);
        budgetLabel.getTooltip().setText("Bilancio ordinario per tick"
                + "\nEntrate  " + controller.getEconomy() + " €"
                + "\nManutenzione  " + (total - admin) + " €"
                + "\nAmministrazione  " + admin + " €"
                + "\nSaldo  " + balance + " €");

        budgetLabel.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("crisis"),
                balance < 0 || controller.getActiveEventType() == EventType.ENERGY_CRISIS);
    }

    // Aggiorna le statistiche della città (popolazione, inquinamento, economia, felicita, occupazione e politica attiva).
    public void updateStatistics()
    {
        int unemployed = controller.getUnemployed();
        String employmentLine = unemployed < 0 ? "Available jobs: " + Math.abs(unemployed)
                : "Unemployed: " + unemployed;

        statsLabel.setText(
                "Population: " + controller.getPopulation() + "\n"
                        + "Pollution: " + controller.getPollution() + "\n"
                        + "Economy: " + controller.getEconomy() + "\n"
                        + "Happiness: " + controller.getHappiness() + "\n"
                        + "Energy: " + controller.getTotalEnergyDemand()
                        + " / " + controller.getMaxEnergyServed() + "\n"
                        + employmentLine
        );
        var bonus = controller.getNeighborhoodHappiness();
        statsLabel.getTooltip().setText("Felicità dei quartieri  +" + bonus.total()
                + "\nLavoro entro 12 caselle di strada  +" + bonus.workAccess()
                + "\nTragitto entro 5 caselle  +" + bonus.shortCommute()
                + "\nPolizia entro 8 caselle  +" + bonus.police()
                + "\nPompieri entro 8 caselle  +" + bonus.fire()
                + "\nBoom economico  +" + bonus.boom()
                + "\nEdifici e altri eventi  " + (controller.getHappiness() - bonus.total()));
        policyLabel.setText("Policy: " + controller.getCurrentPolicyName());
    }

    // Aggiorna l'etichetta indicante il turno di gioco (tick) corrente.
    public void updateTick()
    {
        tickLabel.setText("Tick: " + controller.getCurrentTick());
    }

    // Controlla se c'è un evento in corso e aggiorna il banner mostrando il nome e l'eventuale direzione dello Tsunami.
    public void updateEventBanner()
    {
        EventType eventType = controller.getActiveEventType();

        /* Invasione nemica temporaneamente disattivata.
        if (controller.getInvasionTurn() != null)
        {
            int remaining = controller.getInvasionTurn().remaining();
            String title = "INVASIONE NEMICA";
            if (remaining == 0)
            {
                title = "INVASIONE RESPINTA";
            }
            eventBanner.setText(title + "\nInvasori rimasti: " + remaining);
            eventBanner.setVisible(true);
        }
        else if (eventType != null)
        */
        if (eventType != null)
        {
            String bannerText = "Evento in corso:\n" + eventType.getDisplayName().toUpperCase();

            if (eventType == EventType.FIRE && !controller.hasFlames())
            {
                bannerText = "Fiamme spente\nFocolai al prossimo tick";
            }
            if (eventType == EventType.TSUNAMI)
            {
                bannerText = bannerText + "\nProvenienza: "
                        + getTsunamiCardinalDirection(controller.getActiveTsunamiDirection());
            }

            eventBanner.setText(bannerText);
            eventBanner.setVisible(true);
        }
        else
        {
            eventBanner.setVisible(false);
        }
    }

    // Converte il codice di direzione dello Tsunami (UP, DOWN, LEFT, RIGHT) nei corrispondenti punti cardinali in italiano.
    private String getTsunamiCardinalDirection(String direction)
    {
        if ("UP".equals(direction)) return "Nord";
        if ("DOWN".equals(direction)) return "Sud";
        if ("LEFT".equals(direction)) return "Ovest";
        if ("RIGHT".equals(direction)) return "Est";
        return "Sconosciuta";
    }

    // Restituisce il pannello VBox contenente tutte le informazioni di stato della citta.
    public VBox getInfoPanel()
    {
        return infoPanel;
    }

    // Restituisce l'etichetta del banner eventi per la sua collocazione nell'interfaccia.
    public Label getEventBanner()
    {
        return eventBanner;
    }
}
