package GUI;

import java.io.IOException;

import audio.SoundManager;
import controller.Controller;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundPosition;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.BackgroundSize;
import javafx.scene.image.Image;
import javafx.scene.layout.VBox;
import javafx.scene.layout.GridPane;
import javafx.scene.control.ButtonType;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import model.AchievementManager;
import progress.AchievementProgressManager;
import progress.ProgressManager;

/* Avvia l'applicazione e gestisce il passaggio
   tra la schermata iniziale e quella di gioco. */
public class Main
        extends Application
        implements GameNavigation
{
    private static final String SAVE_FILE_PATH = "progress.json";
    private static final String DEMO_FILE_PATH = "city-demo.json";
    private static final String TSUNAMI_DEMO = "city-tsunami.json";
    private String activeSavePath = SAVE_FILE_PATH;

    private static final String ACHIEVEMENTS_FILE_PATH = "achievements.json";

    private final ProgressManager progressManager = new ProgressManager();

    private final AchievementProgressManager
            achievementProgressManager = new AchievementProgressManager();

    private final SoundManager soundManager = new SoundManager();

    private AchievementManager achievementManager;

    private Image homeBackground;
    private Stage stage;
    private Controller controller;
    private static final String TRAFFIC_SETTING = "roadCongestionEnabled";
    private boolean congestionEnabled = readTrafficPreference();

    private boolean readTrafficPreference()
    {
        try { return java.util.prefs.Preferences.userNodeForPackage(Main.class).getBoolean(TRAFFIC_SETTING, true); }
        catch (RuntimeException error) { return true; }
    }

    private GameView gameView;

    // Avvia l'applicazione JavaFX.
    public static void main(String[] args)
    {
        launch(args);
    }

    // Inizializza la finestra e mostra la schermata iniziale.
    @Override
    public void start(Stage stage)
    {
        this.stage = stage;
        stage.setTitle("SimCity");

        loadAchievements();

        showHomeScreen();
        stage.show();
    }

    /* Carica gli achievement globali. Se il file non esiste,
       AchievementProgressManager restituisce un manager vuoto. */
    private void loadAchievements()
    {
        try
        {
            achievementManager = achievementProgressManager.load(ACHIEVEMENTS_FILE_PATH);
        }
        catch (IOException exception)
        {
            achievementManager = new AchievementManager();

            System.err.println("Unable to load achievements: " + exception.getMessage());
        }
    }

    /* Mostra la schermata iniziale con i comandi per iniziare,
       caricare o riprendere una partita. */
    private void showHomeScreen()
    {
        closeGameView();

        Button startButton = new Button(controller == null ? "Inizia simulazione" : "Nuova partita");

        Button loadButton = new Button("Carica simulazione");
        Button demoButton = new Button("Città avanzata (demo)");
        Button tsunamiButton = new Button("Tsunami allo stadio (demo)");

        Button achievementsButton = new Button("Achievements");
        Button shortcutsButton = new Button("Scorciatoie");
        Button settingsButton = new Button("Impostazioni");

        Label labelInfo = new Label(
                "Created by: Borsetto Daniele, "
                        + "Jiang Jiaxin Luisa, "
                        + "Rahman Fahmid, "
                        + "Zordan Pietro"
        );

        startButton.setPrefWidth(200);
        loadButton.setPrefWidth(200);
        demoButton.setPrefWidth(200);
        tsunamiButton.setPrefWidth(200);
        achievementsButton.setPrefWidth(200);
        shortcutsButton.setPrefWidth(200);
        settingsButton.setPrefWidth(200);
        String menuButtonStyle = "-fx-background-color: #fff7e8; -fx-text-fill: #7d561f;"
                        + "-fx-border-color: #e5c995; -fx-border-radius: 7;"
                        + "-fx-background-radius: 7; -fx-cursor: hand;"
                        + "-fx-focus-color: #e5c995;"
                        + "-fx-faint-focus-color: transparent;";
        startButton.setStyle(menuButtonStyle);
        loadButton.setStyle(menuButtonStyle);
        demoButton.setStyle(menuButtonStyle);
        tsunamiButton.setStyle(menuButtonStyle);
        achievementsButton.setStyle(menuButtonStyle);
        shortcutsButton.setStyle(menuButtonStyle);
        settingsButton.setStyle(menuButtonStyle);

        // Avvia una nuova partita.
        startButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Crea una nuova simulazione e apre la schermata di gioco.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        soundManager.playNewGameSound();
                        controller = new Controller(achievementManager);
                        activeSavePath = SAVE_FILE_PATH;
                        showGameScreen();
                    }
                }
        );

        // Carica una partita salvata.
        loadButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Carica una partita salvata.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        soundManager.playLoadGameSound();
                        loadGame(SAVE_FILE_PATH);
                    }
                }
        );

        // La demo ha un salvataggio separato e non modifica gli achievement globali.
        demoButton.setOnAction(event ->
        {
            soundManager.playLoadGameSound();
            loadGame(DEMO_FILE_PATH);
        });

        tsunamiButton.setOnAction(event ->
        {
            soundManager.playLoadGameSound();
            loadGame(TSUNAMI_DEMO);
        });

        achievementsButton.setOnAction(
                new EventHandler<ActionEvent>()
                {
                    // Apre la schermata degli obiettivi.
                    @Override
                    public void handle(ActionEvent event)
                    {
                        soundManager.playAchievementsMenuSound();
                        showAchievementsScreen();
                    }
                }
        );

        shortcutsButton.setOnAction(event -> showShortcuts());
        settingsButton.setOnAction(event -> showSettings());

        VBox layout = new VBox(12, startButton, loadButton, demoButton, tsunamiButton, achievementsButton, shortcutsButton, settingsButton);

        // Aggiunge il pulsante per riprendere una partita già iniziata.
        if (controller != null)
        {
            Button resumeButton = new Button("Riprendi partita");

            resumeButton.setPrefWidth(200);
            resumeButton.setStyle(menuButtonStyle);
            resumeButton.setOnAction(
                    new EventHandler<ActionEvent>()
                    {
                        // Torna alla simulazione in corso.
                        @Override
                        public void handle(ActionEvent event)
                        {
                            soundManager.playResumeGameSound();
                            showGameScreen();
                        }
                    }
            );

            layout.getChildren().add(0, resumeButton);
        }

        // Titolo ispirato alle locandine turistiche italiane, sopra tutti i pulsanti.
        Label gameTitle = new Label("SimCity");
        gameTitle.setTextFill(Color.web("#fff3d9"));
        gameTitle.setMouseTransparent(true);
        DropShadow titleShadow = new DropShadow(7, Color.rgb(88, 42, 65, 0.65));
        titleShadow.setOffsetY(3);
        gameTitle.setEffect(titleShadow);
        VBox.setMargin(gameTitle, new Insets(0, 0, 18, 0));
        layout.getChildren().add(0, gameTitle);

        layout.setAlignment(Pos.CENTER);
        layout.setPadding(new Insets(20));

        BorderPane root = new BorderPane();
        // Il titolo si adatta alla finestra senza coprire i comandi.
        gameTitle.fontProperty().bind(Bindings.createObjectBinding(() ->
                Font.font("Georgia", FontWeight.NORMAL, FontPosture.ITALIC,
                        Math.max(42, Math.min(110, Math.min(root.getWidth() * 0.115, root.getHeight() * 0.15)))),
                root.widthProperty(), root.heightProperty()));
        // L'immagine mantiene le proporzioni e copre la finestra anche ridimensionandola.
        if (homeBackground == null)
        {
            homeBackground = new Image(Main.class.getResource("/images/menu-background.jpg").toExternalForm());
        }
        root.setBackground(new Background(new BackgroundImage(homeBackground, BackgroundRepeat.NO_REPEAT,
                BackgroundRepeat.NO_REPEAT, BackgroundPosition.CENTER,
                new BackgroundSize(BackgroundSize.AUTO, BackgroundSize.AUTO, false, false, false, true))));
        root.setCenter(layout);

        labelInfo.setStyle("-fx-background-color: rgba(15, 34, 48, 0.78); -fx-text-fill: white;"
                + "-fx-background-radius: 6; -fx-padding: 7 11 7 11;");

        BorderPane.setAlignment(labelInfo, Pos.BOTTOM_RIGHT);

        BorderPane.setMargin(labelInfo, new Insets(10));

        root.setBottom(labelInfo);

        Scene scene = new Scene(root, 800, 600);

        // Il ripristino degli obiettivi è disponibile solo nella schermata iniziale.
        scene.setOnKeyPressed(
                new EventHandler<KeyEvent>()
                {
                    // Gestisce la scorciatoia da tastiera per azzerare gli obiettivi.
                    @Override
                    public void handle(KeyEvent event)
                    {
                        if (event.isMetaDown() && event.isShiftDown() && event.getCode() == KeyCode.A)
                        {
                            resetAchievements();
                            event.consume();
                        }
                    }
                }
        );

        stage.setScene(scene);
    }

    private void showSettings()
    {
        Alert dialog = new Alert(Alert.AlertType.NONE, "", ButtonType.OK, ButtonType.CANCEL);
        dialog.initOwner(stage);
        dialog.setTitle("Impostazioni");
        dialog.setHeaderText("Impostazioni di gioco");
        var traffic = new javafx.scene.control.CheckBox("Congestione stradale e strade avanzate");
        traffic.setSelected(congestionEnabled);
        Label description = new Label("Disattivando l'opzione rimane solo la strada classica. "
                + "Non ci saranno code da congestione, penalità economiche, inquinamento da traffico "
                + "o ritardi dovuti alla congestione. Le auto decorative restano visibili.");
        description.setWrapText(true);
        Label warning = new Label("Vale per nuove partite, partite caricate e riprese. Le strade avanzate "
                + "già costruite verranno convertite gratuitamente, una strada classica per casella. "
                + "La riattivazione non ripristina automaticamente le vecchie carreggiate.");
        warning.setWrapText(true);
        VBox content = new VBox(12, traffic, description, warning);
        content.setPrefWidth(425);
        dialog.getDialogPane().setContent(content);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Applica");
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Annulla");
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        congestionEnabled = traffic.isSelected();
        try
        {
            var prefs = java.util.prefs.Preferences.userNodeForPackage(Main.class);
            prefs.putBoolean(TRAFFIC_SETTING, congestionEnabled);
            prefs.flush();
        }
        catch (java.util.prefs.BackingStoreException | RuntimeException error)
        {
            Alert message = new Alert(Alert.AlertType.WARNING, "Impostazione applicata per questa sessione, ma non salvata.");
            message.initOwner(stage);
            message.showAndWait();
        }
    }

    // Mostra le combinazioni Mac già disponibili, senza eseguire alcuna azione.
    private void showShortcuts()
    {
        Alert dialog = new Alert(Alert.AlertType.NONE, "", ButtonType.CLOSE);
        dialog.initOwner(stage);
        dialog.setTitle("Scorciatoie");
        dialog.setHeaderText("Scorciatoie da tastiera — Mac");

        GridPane shortcuts = new GridPane();
        shortcuts.setHgap(20);
        shortcuts.setVgap(4);
        shortcuts.setPadding(new Insets(4, 12, 4, 12));

        addSection(shortcuts, 0, "In partita · ripremi per disattivare il mostro o il meteo");
        addShortcut(shortcuts, 1, "Mostro marino", "⌘ + ⇧ + M");
        addShortcut(shortcuts, 2, "Nevicata", "⌘ + ⇧ + N");
        addShortcut(shortcuts, 3, "Pioggia", "⌘ + ⇧ + P");
        addShortcut(shortcuts, 4, "Temporale con fulmini e tuoni", "⌘ + ⇧ + T");
        addShortcut(shortcuts, 5, "Nebbia", "⌘ + ⇧ + F");
        addShortcut(shortcuts, 6, "Incendia un edificio a caso con un fulmine", "⌘ + ⇧ + L");
        addShortcut(shortcuts, 7, "Riavvia l'audio senza uscire dalla partita", "⌘ + ⇧ + R");

        addShortcut(shortcuts, 8, "Tsunami dal molo (provoca danni)", "⌘ + ⇧ + U");
        addShortcut(shortcuts, 9, "Avvia un’amichevole allo stadio", "⌘ + ⇧ + G");
        addShortcut(shortcuts, 10, "Missile in partita (distrugge lo stadio e ignora lo scudo)", "⌘ + ⇧ + X");
        addShortcut(shortcuts, 11, "Lancia i fuochi d’artificio", "⌘ + ⇧ + B");

        addShortcut(shortcuts, 12, "Inseguimento su strade libere", "⌘ + ⇧ + I");
        addShortcut(shortcuts, 13, "Serata VIP al casinò", "⌘ + ⇧ + V");
        addShortcut(shortcuts, 14, "Crociera con porto e casinò", "⌘ + ⇧ + C");
        addShortcut(shortcuts, 15, "Gattini che giocano in strada", "⌘ + ⇧ + J");
        addShortcut(shortcuts, 16, "Distruggi la strada sotto il cursore", "⌘ + ⇧ + D");
        addShortcut(shortcuts, 17, "Vai alla partita ufficiale e apri le scommesse", "⌘ + ⇧ + O / F8");
        addShortcut(shortcuts, 18, "Diminuisci la felicità di 10.000 punti", "⌘ + ⇧ + H");
        addShortcut(shortcuts, 19, "Sviluppatore: aggiungi 10.000 € al budget", "⌘ + ⇧ + E");
        addSection(shortcuts, 20, "Mappa espansa");
        addShortcut(shortcuts, 21, "Zoom avanti e indietro", "+ / − o rotellina");
        addShortcut(shortcuts, 22, "Sposta la visuale", "←  ↑  ↓  →");

        addSection(shortcuts, 23, "Menu iniziale");
        addShortcut(shortcuts, 24, "Azzera subito tutti gli obiettivi", "⌘ + ⇧ + A");

        var list = new javafx.scene.control.ScrollPane(shortcuts);
        list.setFitToWidth(true);
        list.setPrefViewportHeight(Math.min(630, javafx.stage.Screen.getPrimary().getVisualBounds().getHeight() * 0.72));
        dialog.getDialogPane().setContent(list);
        dialog.getDialogPane().setMinWidth(420);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.CLOSE)).setText("Chiudi");
        dialog.showAndWait();
    }

    // Raggruppa i comandi in base alla schermata in cui funzionano.
    private void addSection(GridPane grid, int row, String name)
    {
        Label section = new Label(name);
        section.setStyle("-fx-text-fill: #475569; -fx-font-size: 13px; -fx-padding: 7 0 0 0;");
        grid.add(section, 0, row, 2, 1);
    }

    private void addShortcut(GridPane grid, int row, String name, String keys)
    {
        Label title = new Label(name);
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        Label combination = new Label(keys);
        combination.setStyle("-fx-background-color: #fff7e8; -fx-text-fill: #7d561f;"
                + "-fx-border-color: #e5c995; -fx-background-radius: 6;"
                + "-fx-border-radius: 6; -fx-padding: 3 12; -fx-font-size: 15px;");

        combination.setMaxWidth(Double.MAX_VALUE);
        combination.setAlignment(Pos.CENTER);
        grid.add(title, 0, row);
        grid.add(combination, 1, row);
    }

    // Crea e mostra la schermata degli obiettivi.
    private void showAchievementsScreen()
    {
        AchievementsView achievementsView = new AchievementsView(achievementManager,
                new Runnable()
                {
                    // Torna al menu principale dalla schermata degli obiettivi.
                    @Override
                    public void run()
                    {
                        returnToHome();
                    }
                }
        );
        stage.setScene(achievementsView.getScene());
    }

    /* Carica la partita dal file e mostra un messaggio
       di errore se il caricamento non riesce. */
    private void loadGame(String filePath)
    {
        try
        {
            AchievementManager manager = achievementManager;
            boolean tsunamiDemo = TSUNAMI_DEMO.equals(filePath);
            if (tsunamiDemo || DEMO_FILE_PATH.equals(filePath))
            {
                manager = new AchievementManager();
            }
            controller = progressManager.loadGame(filePath, manager);
            // Il modello iniziale della costa resta sempre rigiocabile.
            activeSavePath = tsunamiDemo ? "city-tsunami-save.json" : filePath;
            showGameScreen();
            if (tsunamiDemo) gameView.startCoastalDemo();
        }
        catch (IOException | IllegalArgumentException | IllegalStateException exception)
        {
            Alert alert = new Alert(Alert.AlertType.ERROR);

            alert.setTitle("Loading error");
            alert.setHeaderText("Impossible to load the game");
            alert.setContentText(exception.getMessage());
            alert.showAndWait();
        }
    }

    /* Reset nascosto degli achievement sia in memoria
       sia nel relativo file JSON. */
    private void resetAchievements()
    {
        try
        {
            achievementProgressManager.reset(achievementManager, ACHIEVEMENTS_FILE_PATH);

            System.out.println("Achievements reset successfully.");
        }
        catch (IOException exception)
        {
            System.err.println("Unable to reset achievements: " + exception.getMessage());
        }
    }

    // Crea e mostra la schermata principale del gioco.
    private void showGameScreen()
    {
        closeGameView();
        controller.setTrafficEnabled(congestionEnabled);

        gameView = new GameView(controller, this, progressManager, activeSavePath, soundManager,
                new Runnable()
                {
                    // Salva lo stato degli obiettivi.
                    @Override
                    public void run()
                    {
                        saveAchievements();
                    }
                }
        );

        stage.setScene(gameView.getScene());
    }

    // Chiude la schermata di gioco e torna alla schermata iniziale.
    @Override
    public void returnToHome()
    {
        soundManager.playHomeSound();
        showHomeScreen();
    }

    // Inizia una nuova partita con un nuovo controller.
    @Override
    public void restartGame()
    {
        soundManager.playRestartSound();
        controller = new Controller(achievementManager);
        activeSavePath = SAVE_FILE_PATH;
        showGameScreen();
    }

    // Un errore nel modello non deve permettere di continuare o salvare una partita a metà tick.
    @Override
    public void recoverFailedTick(Controller.TickCheckpoint checkpoint)
    {
        String message;
        try
        {
            controller = controller.restoreTickCheckpoint(checkpoint);
            showGameScreen();
            message = "Turno annullato. È stato ripristinato lo stato precedente.";
        }
        catch (RuntimeException error)
        {
            error.printStackTrace();
            controller = null;
            showHomeScreen();
            message = "Ripristino non riuscito. Carica l’ultimo salvataggio per continuare.";
        }
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(stage);
        alert.setTitle("Errore di simulazione");
        alert.setHeaderText("Impossibile completare Next Tick");
        alert.setContentText(message);
        alert.show();
    }

    // Chiude la schermata di gioco attualmente aperta.
    private void closeGameView()
    {
        if (gameView != null)
        {
            gameView.close();
            gameView = null;
        }
    }

    // Salva subito gli achievement globali quando cambia il loro stato.
    private void saveAchievements()
    {
        if (achievementManager == null)
        {
            return;
        }

        try
        {
            achievementProgressManager.save(achievementManager, ACHIEVEMENTS_FILE_PATH);
        }
        catch (IOException exception)
        {
            System.err.println("Unable to save achievements: " + exception.getMessage());
        }
    }

    // Chiude correttamente la schermata di gioco insieme all'applicazione.
    @Override
    public void stop()
    {
        saveAchievements();
        closeGameView();
        soundManager.disposeAmbience();
    }
}
