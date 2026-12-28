package GUI;

import javafx.geometry.Rectangle2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.effect.DropShadow;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

// Ingrandisce il disegno già composto della griglia, senza replicare animazioni o cambiare lo zoom.
final class VenueZoom extends Canvas
{
    private static final int CROP = 100;
    private static final int SIZE = CROP * 3;
    private static final int MARGIN = 12;
    private final Pane source;
    private final SnapshotParameters parameters = new SnapshotParameters();
    private final WritableImage image = new WritableImage(CROP, CROP);
    private boolean pending;
    private long revision;

    VenueZoom(Pane source)
    {
        super(SIZE, SIZE);
        this.source = source;
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        getGraphicsContext2D().setImageSmoothing(false);
        var clip = new Rectangle(SIZE, SIZE);
        clip.setArcWidth(18);
        clip.setArcHeight(18);
        setClip(clip);
        setEffect(new DropShadow(9, Color.web("#061328", 0.8)));
    }

    static double origin(double center, double extent, double size, double margin)
    {
        return Math.max(margin, Math.min(Math.round(center - size / 2), extent - size - margin));
    }

    void focus(double x, double y)
    {
        double w = source.getWidth(), h = source.getHeight();
        if (w < SIZE + 2 * MARGIN || h < SIZE + 2 * MARGIN) return;
        double left = source.getLayoutX(), top = source.getLayoutY();
        var crop = new Rectangle2D(left + origin(x, w, CROP, 0), top + origin(y, h, CROP, 0), CROP, CROP);
        if (crop.equals(parameters.getViewport())) return;
        revision++;
        parameters.setViewport(crop);
        relocate(left + origin(x, w, SIZE, MARGIN), top + origin(y, h, SIZE, MARGIN));
        refresh();
    }

    void hide()
    {
        revision++;
        parameters.setViewport(null);
        setVisible(false);
    }

    // Al massimo una lettura in volo. Al di fuori dell'edificio non si cattura nulla.
    void refresh()
    {
        if (pending || parameters.getViewport() == null || source.getScene() == null) return;
        pending = true;
        long request = revision;
        source.snapshot(result ->
        {
            pending = false;
            if (request == revision)
            {
                getGraphicsContext2D().drawImage(image, 0, 0, SIZE, SIZE);
                setVisible(true);
            }
            return null;
        }, parameters, image);
    }
}
