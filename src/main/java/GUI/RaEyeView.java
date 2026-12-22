package GUI;

import java.util.Objects;
import javafx.geometry.Pos;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import model.FreemasonryChoice;

public final class RaEyeView
{
    private final StackPane view = new StackPane();

    // Carica l'immagine dell'occhio di Ra e prepara il suo contenitore.
    public RaEyeView()
    {
        Image eye = new Image(Objects.requireNonNull(
                RaEyeView.class.getResource("/images/eye-of-ra.png")).toExternalForm());

        ImageView symbol = new ImageView(eye);
        symbol.setFitWidth(25);
        symbol.setPreserveRatio(true);
        symbol.setSmooth(true);
        symbol.setEffect(new DropShadow(2, Color.rgb(57, 35, 15, 0.35)));

        view.getChildren().add(symbol);
        view.setAlignment(Pos.CENTER);
        view.setPrefSize(26, 20);
        view.setMaxSize(26, 20);
        view.setMouseTransparent(true);
        view.setVisible(false);
        view.managedProperty().bind(view.visibleProperty());
    }

    // Restituisce il contenitore dell'icona.
    public StackPane getView()
    {
        return view;
    }

    // Mostra l'icona soltanto se il giocatore ha accettato l'invito alla loggia.
    public void refresh(FreemasonryChoice choice)
    {
        view.setVisible(choice == FreemasonryChoice.ACCEPTED);
    }
}
