package GUI;

import audio.SoundManager;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import model.MailMessage;
import model.Mailbox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Mostra la posta nel pannello laterale e apre le lettere in un riquadro centrale. */
public final class MailboxView
{
    private final Mailbox mailbox;
    private final SoundManager soundManager;
    private final Map<String, Preview> previews = new HashMap<>();
    private record Preview(VBox node, boolean read, boolean expanded) { }
    private enum Mode { CLOSED, PREVIEW, INBOX }
    private Mode mode = Mode.CLOSED;
    private Mode displayedMode;
    private int displayedCount;
    private int displayedUnreadCount;
    private final Label unreadBadge = new Label();
    private String displayedExpandedId;
    private String latestId;
    private final VBox view;
    private final VBox entries;
    private final Label heading;
    private final ScrollPane scroll;
    private final Button cornerButton;
    private final StackPane readerOverlay;
    private final Label readerSubject = new Label();
    private final Label readerSender = new Label();
    private final Label readerTick = new Label();
    private final VBox offer = new VBox();
    private controller.Controller game;
    private BetSlip slip;

    void setBetting(controller.Controller controller) { game = controller; }

    void refreshBet()
    {
        if (slip != null && readerOverlay.isVisible()) slip.refresh();
    }

    private final Label readerBody = new Label();
    private final Pane animationLayer = new Pane();
    private final PauseTransition dockingDelay = new PauseTransition(Duration.millis(120));
    private ParallelTransition arrivalAnimation;
    private ParallelTransition foldingAnimation;
    private ImageView foldingGhost;
    private String expandedId;
    private boolean attached;

    /** Prepara le anteprime, il lettore e l'icona della posta richiusa. */
    public MailboxView(Mailbox mailbox, SoundManager soundManager)
    {
        if (mailbox == null || soundManager == null)
        {
            throw new IllegalArgumentException("Mailbox and sound manager cannot be null");
        }

        this.mailbox = mailbox;
        this.soundManager = soundManager;

        heading = new Label();
        heading.setStyle("-fx-text-fill: #334155; -fx-font-size: 11px;" + "-fx-font-weight: bold;");

        entries = new VBox(6);

        scroll = new ScrollPane(entries);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMaxHeight(250);
        scroll.setStyle(
                "-fx-background: transparent;"
                        + "-fx-background-color: transparent;"
                        + "-fx-border-color: transparent;"
        );

        view = new VBox(8, heading, scroll);
        view.setPadding(new Insets(10));
        view.setPrefWidth(190);
        view.setMaxWidth(190);
        view.setStyle(
                "-fx-background-color: #f8fafc;"
                        + "-fx-background-radius: 9;"
                        + "-fx-border-color: #dce3eb;"
                        + "-fx-border-radius: 9;"
        );

        cornerButton = createCornerButton();
        readerOverlay = createReaderOverlay();
        // Lascia terminare la chiusura del lettore prima di ripiegare la posta.
        dockingDelay.setOnFinished(event -> foldIntoCorner());

        refresh();
    }

    /** Restituisce l’elenco delle lettere per il pannello laterale. */
    public VBox getView()
    {
        return view;
    }

    /** Aggiunge lettore e icona sopra il gioco senza alterare il pannello. */
    public void attachTo(StackPane gameOverlay)
    {
        animationLayer.setMouseTransparent(true);
        gameOverlay.getChildren().addAll(animationLayer, cornerButton, readerOverlay);
        StackPane.setAlignment(cornerButton, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(cornerButton, new Insets(0, 16, 16, 0));

        attached = true;
    }

    // Solo il pulsante in basso a destra apre l'intera casella.
    public void refresh()
    {
        int count = mailbox.getMessageCount();
        int unreadCount = mailbox.getUnreadCount();
        if (count == displayedCount && unreadCount == displayedUnreadCount
                && mode == displayedMode && Objects.equals(expandedId, displayedExpandedId))
        {
            return;
        }

        List<MailMessage> messages = mailbox.getMessages();
        MailMessage latest = messages.isEmpty() ? null : messages.get(count - 1);
        latestId = latest == null ? null : latest.getId();
        boolean newMail = count > displayedCount && latest != null && !latest.isRead();
        boolean wasClosed = mode == Mode.CLOSED;
        if (newMail)
        {
            stopFoldingAnimation();
            if (mode != Mode.INBOX)
            {
                mode = Mode.PREVIEW;
            }
            if (attached)
            {
                soundManager.playMailNotificationSound();
            }
        }

        displayedCount = count;
        displayedUnreadCount = unreadCount;
        displayedExpandedId = expandedId;
        displayedMode = mode;

        cornerButton.setVisible(count > 0);
        unreadBadge.setVisible(unreadCount > 0);
        unreadBadge.setText(Integer.toString(unreadCount));
        String action = mode == Mode.INBOX ? "Close mail" : "Open mail";
        cornerButton.setAccessibleText(action);
        cornerButton.getTooltip().setText(action);
        view.setVisible(mode != Mode.CLOSED);
        view.setManaged(view.isVisible());
        if (mode == Mode.CLOSED)
        {
            return;
        }

        boolean previewOnly = mode == Mode.PREVIEW;
        String inboxTitle = unreadCount > 0 ? "MAIL  ·  " + unreadCount + " new" : "MAIL";
        heading.setText(previewOnly ? "NEW MAIL" : inboxTitle);
        int first = previewOnly ? count - 1 : 0;
        List<VBox> visibleEntries = new ArrayList<>();
        for (int i = count - 1; i >= first; i--)
        {
            visibleEntries.add(getPreview(messages.get(i)));
        }
        entries.getChildren().setAll(visibleEntries);
        scroll.setPrefViewportHeight(Math.min(230, 8 + visibleEntries.size() * 68));

        if (newMail && attached)
        {
            scroll.setVvalue(0);
            if (wasClosed)
            {
                playArrival();
            }
            else
            {
                playNewEntryArrival(visibleEntries.get(0));
            }
        }
    }

    // Riutilizza l'anteprima finché non cambia lo stato della lettera.
    private VBox getPreview(MailMessage message)
    {
        String id = message.getId();
        boolean expanded = id.equals(expandedId);
        Preview previous = previews.get(id);
        if (previous != null && previous.read() == message.isRead() && previous.expanded() == expanded)
        {
            return previous.node();
        }

        VBox entry = createEntry(message);
        previews.put(id, new Preview(entry, message.isRead(), expanded));
        return entry;
    }

    // Mostra l'anteprima o la casella aperta dal giocatore.
    private void playArrival()
    {
        if (arrivalAnimation != null)
        {
            arrivalAnimation.stop();
        }

        view.setOpacity(0);
        view.setTranslateY(-16);

        FadeTransition fade = new FadeTransition(Duration.millis(320), view);
        fade.setToValue(1);

        TranslateTransition slide = new TranslateTransition(Duration.millis(320), view);
        slide.setToY(0);
        slide.setInterpolator(Interpolator.EASE_OUT);

        arrivalAnimation = new ParallelTransition(fade, slide);
        arrivalAnimation.setOnFinished(new EventHandler<ActionEvent>()
        {
            // Ripristina lo stato grafico della casella al termine dell'animazione di arrivo.
            @Override
            public void handle(ActionEvent event)
            {
                view.setOpacity(1);
                view.setTranslateY(0);
                arrivalAnimation = null;
            }
        });
        arrivalAnimation.play();
    }

    /** Anima solo la nuova anteprima se la casella era già aperta. */
    private void playNewEntryArrival(VBox entry)
    {
        entry.setOpacity(0);
        entry.setTranslateY(-10);

        FadeTransition fade = new FadeTransition(Duration.millis(300), entry);
        fade.setToValue(1);

        TranslateTransition slide = new TranslateTransition(Duration.millis(300), entry);
        slide.setToY(0);
        slide.setInterpolator(Interpolator.EASE_OUT);

        new ParallelTransition(fade, slide).play();
    }

    /** Crea un'anteprima cliccabile senza mostrare il testo nella colonna stretta. */
    private VBox createEntry(final MailMessage message)
    {
        final String id = message.getId();
        boolean expanded = id.equals(expandedId);

        String unreadMarker = message.isRead() ? "" : "●  ";
        String previewText = unreadMarker + message.getSender() + "\n" + message.getSubject();
        Button preview = new Button(previewText);
        preview.setWrapText(true);
        preview.setMaxWidth(Double.MAX_VALUE);
        preview.setStyle(
                "-fx-background-color: transparent;"
                        + "-fx-text-fill: #263446;"
                        + "-fx-font-size: 11px;"
                        + "-fx-alignment: CENTER-LEFT;"
                        + "-fx-padding: 2;"
                        + "-fx-cursor: hand;"
                        + "-fx-focus-color: transparent;"
                        + "-fx-faint-focus-color: transparent;"
        );

        VBox entry = new VBox(6, preview);
        entry.setPadding(new Insets(7));
        entry.setStyle(
                "-fx-background-color: white;"
                        + "-fx-background-radius: 7;"
                        + "-fx-border-color: "
                        + (expanded ? "#c99748;" : "#e4e8ee;")
                        + "-fx-border-radius: 7;"
        );

        // Il clic segna la lettera come letta e la apre nel riquadro centrale.
        preview.setOnAction(new EventHandler<ActionEvent>()
        {
            // Apre il messaggio selezionato e lo contrassegna come letto.
            @Override
            public void handle(ActionEvent event)
            {
                openMessage(message);
            }
        });

        return entry;
    }

    // Consente anche alla scorciatoia della partita di aprire la lettera corretta.
    boolean openMessage(String id)
    {
        for (MailMessage message : mailbox.getMessages())
        {
            if (id.equals(message.getId()))
            {
                openMessage(message);
                return true;
            }
        }
        return false;
    }

    private void openMessage(MailMessage message)
    {
        String id = message.getId();
        dockingDelay.stop();
        expandedId = id;
        mailbox.markAsRead(id);
        readerSubject.setText(message.getSubject());
        readerSender.setText("From " + message.getSender());
        readerTick.setText("Tick " + message.getReceivedTick());
        readerBody.setText(message.getBody());
        offer.getChildren().clear();
        slip = null;
        if (game != null && id.startsWith("casino_match_"))
        {
            slip = new BetSlip(game, id);
            offer.getChildren().add(slip);
        }
        offer.setManaged(slip != null);
        refresh();
        readerOverlay.setVisible(true);
        readerOverlay.toFront();
    }

    /** Costruisce il lettore centrale con contenuto scorrevole e pulsante Close. */
    private StackPane createReaderOverlay()
    {
        Label eyebrow = new Label("INBOX");
        eyebrow.setStyle("-fx-text-fill: #a46c29; -fx-font-size: 11px;" + "-fx-font-weight: bold;");

        Button close = new Button("Close");
        close.setStyle(
                "-fx-background-color: #f1f5f9; -fx-text-fill: #334155;"
                        + "-fx-background-radius: 8; -fx-padding: 7 13;"
                        + "-fx-cursor: hand;"
        );
        close.setOnAction(new EventHandler<ActionEvent>()
        {
            // Chiude il lettore del messaggio e aggiorna la casella di posta.
            @Override
            public void handle(ActionEvent event)
            {
                // Dopo la singola anteprima le lettere precedenti restano nella busta.
                boolean closePreview = mode == Mode.PREVIEW && Objects.equals(expandedId, latestId);
                readerOverlay.setVisible(false);
                expandedId = null;
                refresh();

                if (closePreview || mailbox.getUnreadCount() == 0)
                {
                    dockingDelay.playFromStart();
                }
            }
        });

        HBox top = new HBox(10, eyebrow, close);
        top.setAlignment(Pos.CENTER_LEFT);
        eyebrow.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(eyebrow, javafx.scene.layout.Priority.ALWAYS);

        readerSubject.setWrapText(true);
        readerSubject.setStyle("-fx-text-fill: #1e293b; -fx-font-size: 19px;" + "-fx-font-weight: bold;");
        readerSender.setStyle("-fx-text-fill: #475569; -fx-font-size: 12px;");
        readerTick.setStyle("-fx-text-fill: #94a3b8; -fx-font-size: 11px;");

        HBox metadata = new HBox(14, readerSender, readerTick);
        metadata.setAlignment(Pos.CENTER_LEFT);

        readerBody.setWrapText(true);
        readerBody.setMaxWidth(Double.MAX_VALUE);
        readerBody.setStyle("-fx-text-fill: #334155; -fx-font-size: 13px;" + "-fx-line-spacing: 3px;");

        VBox letter = new VBox(8, readerBody, offer);
        letter.setPadding(new Insets(8, 0, 8, 0));
        ScrollPane bodyScroll = new ScrollPane(letter);
        bodyScroll.setFitToWidth(true);
        bodyScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        bodyScroll.setStyle(
                "-fx-background: white; -fx-background-color: white;"
                        + "-fx-border-color: #e4e8ee;"
                        + "-fx-border-width: 1 0 0 0;"
        );
        VBox.setVgrow(bodyScroll, javafx.scene.layout.Priority.ALWAYS);

        VBox card = new VBox(12, top, readerSubject, metadata, bodyScroll);
        card.setPadding(new Insets(22, 26, 20, 26));
        card.setMinWidth(320);
        card.setPrefWidth(560);
        card.setMaxWidth(560);
        card.setPrefHeight(400);
        card.setMaxHeight(400);
        card.setStyle(
                "-fx-background-color: white; -fx-background-radius: 12;"
                        + "-fx-border-color: #dce3eb; -fx-border-radius: 12;"
                        + "-fx-effect: dropshadow(gaussian,"
                        + " rgba(15,23,42,0.20), 22, 0, 0, 8);"
        );

        StackPane overlay = new StackPane(card);
        overlay.setStyle("-fx-background-color: rgba(15,23,42,0.23);");
        overlay.setVisible(false);
        return overlay;
    }

    /** Disegna un piccolo foglio piegato con il simbolo della posta. */
    private Button createCornerButton()
    {
        Rectangle paper = new Rectangle(36, 40);
        paper.setArcWidth(5);
        paper.setArcHeight(5);
        paper.setFill(Color.web("#f8fafc"));
        paper.setStroke(Color.web("#aebdce"));

        Label envelope = new Label("✉");
        envelope.setStyle("-fx-text-fill: #334155; -fx-font-size: 23px;");

        // L'angolo piegato richiama la linguetta di una pagina.
        Polygon fold = new Polygon(0, 0, 11, 0, 11, 11);
        fold.setFill(Color.web("#d9e4f0"));

        unreadBadge.setStyle("-fx-background-color: #b83241; -fx-background-radius: 12;"
                + "-fx-text-fill: white; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 1 5;");
        StackPane.setAlignment(unreadBadge, Pos.TOP_RIGHT);
        StackPane graphic = new StackPane(paper, envelope, fold, unreadBadge);
        graphic.setMinSize(42, 44);
        StackPane.setAlignment(fold, Pos.TOP_RIGHT);
        StackPane.setMargin(fold, new Insets(4, 4, 0, 0));

        Button button = new Button();
        button.setGraphic(graphic);
        button.setTooltip(new Tooltip("Open mail"));
        button.setAccessibleText("Open mail");
        button.setStyle(
                "-fx-background-color: transparent; -fx-padding: 0;"
                        + "-fx-cursor: hand; -fx-focus-color: transparent;"
                        + "-fx-faint-focus-color: transparent;"
        );
        button.setVisible(false);
        button.setOnAction(event ->
        {
            stopFoldingAnimation();
            if (mode == Mode.INBOX)
            {
                foldIntoCorner();
                return;
            }

            mode = Mode.INBOX;
            refresh();
            scroll.setVvalue(0);
            playArrival();
        });
        return button;
    }

    /** Sposta una copia visiva della casella fino all'icona nell'angolo. */
    private void foldIntoCorner()
    {
        if (view.getScene() == null)
        {
            mode = Mode.CLOSED;
            refresh();
            return;
        }

        // Ripiega la casella verso la busta anche se restano altre lettere da leggere.
        soundManager.playMailDockSound();

        Bounds from = animationLayer.sceneToLocal(view.localToScene(view.getBoundsInLocal()));
        Bounds to = animationLayer.sceneToLocal(cornerButton.localToScene(cornerButton.getBoundsInLocal()));

        foldingGhost = new ImageView(view.snapshot(new SnapshotParameters(), null));
        foldingGhost.setManaged(false);
        foldingGhost.relocate(from.getMinX(), from.getMinY());
        animationLayer.getChildren().add(foldingGhost);

        mode = Mode.CLOSED;
        refresh();

        Duration duration = Duration.millis(540);
        TranslateTransition slide = new TranslateTransition(duration, foldingGhost);
        slide.setToX(to.getMinX() + to.getWidth() / 2 - from.getMinX() - from.getWidth() / 2);
        slide.setToY(to.getMinY() + to.getHeight() / 2 - from.getMinY() - from.getHeight() / 2);
        slide.setInterpolator(Interpolator.EASE_IN);

        ScaleTransition shrink = new ScaleTransition(duration, foldingGhost);
        shrink.setToX(0.22);
        shrink.setToY(0.22);

        FadeTransition fade = new FadeTransition(duration, foldingGhost);
        fade.setToValue(0.35);

        foldingAnimation = new ParallelTransition(slide, shrink, fade);
        foldingAnimation.setOnFinished(new EventHandler<ActionEvent>()
        {
            // Rimuove gli elementi temporanei al termine dell'animazione di chiusura.
            @Override
            public void handle(ActionEvent event)
            {
                animationLayer.getChildren().remove(foldingGhost);
                foldingGhost = null;
                foldingAnimation = null;
            }
        });
        foldingAnimation.play();
    }

    /** Ferma il movimento e rimuove la copia visiva eventualmente rimasta. */
    private void stopFoldingAnimation()
    {
        dockingDelay.stop();
        if (foldingAnimation != null)
        {
            foldingAnimation.stop();
            foldingAnimation = null;
        }
        animationLayer.getChildren().remove(foldingGhost);
        foldingGhost = null;
    }

    /** Rilascia le animazioni quando si lascia la schermata di gioco. */
    public void stop()
    {
        if (arrivalAnimation != null)
        {
            arrivalAnimation.stop();
            arrivalAnimation = null;
        }
        stopFoldingAnimation();
        readerOverlay.setVisible(false);
    }
}
