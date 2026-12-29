package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;

// La lente usa le coordinate della mappa, ma traccia le forme alla risoluzione di destinazione.
// Mantiene separati i livelli fissi, così per ogni fotogramma basta aggiornare le animazioni.
final class VenueZoom extends Pane
{
    static final int CROP = 100;
    private static final int SIZE = CROP * 3;
    private static final int MARGIN = 12;
    private static final int SCALE = 6;
    private static final int PIXELS = CROP * SCALE;
    private final Pane source;
    private final Canvas map = new Canvas();
    private final SnowCover snow = new SnowCover();
    private final Rectangle tint = new Rectangle(SIZE, SIZE);
    private LinearGradient lastTint;
    private final Canvas lights = new Canvas();
    private final Canvas motion = new Canvas();
    private final Canvas[] layers = {map, snow, lights, motion};
    private double left, top;
    private boolean dirty = true;

    VenueZoom(Pane source)
    {
        this.source = source;
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        resize(SIZE, SIZE);
        for (Canvas layer : layers)
        {
            layer.setManaged(false);
            layer.getTransforms().add(new Scale(0.5, 0.5));
        }
        tint.setManaged(false);
        getChildren().addAll(map, snow, tint, lights, motion);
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

    void invalidateMap() { dirty = true; }
    void hide() { setVisible(false); }

    void focus(double x, double y, GridView grid, StadiumImpact impact)
    {
        double w = source.getWidth(), h = source.getHeight();
        if (w < SIZE + 2 * MARGIN || h < SIZE + 2 * MARGIN)
        {
            hide();
            return;
        }
        double x0 = origin(x, w, CROP, 0), y0 = origin(y, h, CROP, 0);
        relocate(source.getLayoutX() + origin(x, w, SIZE, MARGIN),
                source.getLayoutY() + origin(y, h, SIZE, MARGIN));
        if (dirty || x0 != left || y0 != top)
        {
            left = x0;
            top = y0;
            for (Canvas layer : layers)
            {
                layer.setWidth(PIXELS);
                layer.setHeight(PIXELS);
                var g = layer.getGraphicsContext2D();
                g.setTransform(SCALE,0,0,SCALE,-left*SCALE,-top*SCALE);
                g.clearRect(left,top,CROP,CROP);
            }
            var base = map.getGraphicsContext2D();
            base.setFill(Color.web("#95a8af"));
            base.fillRect(left,top,CROP,CROP);
            grid.drawZoomMap(base, snow, lights.getGraphicsContext2D(), left, top);
            lastTint = null;
            dirty = false;
        }
        var day = grid.getDayNight();
        var shade = (LinearGradient) day.getShade().getFill();
        if (lastTint != shade)
        {
            lastTint = shade;
            tint.setFill(new LinearGradient(-3*left, -3*top, 3*(w*shade.getEndX()-left),
                    3*(h*shade.getEndY()-top), false, shade.getCycleMethod(), shade.getStops()));
        }
        snow.setOpacity(day.getSnowCover().getOpacity());
        lights.setOpacity(day.getLights().getOpacity());
        GraphicsContext g = motion.getGraphicsContext2D();
        g.clearRect(left, top, CROP, CROP);
        g.save();
        day.drawZoom(g, left, top);
        if (impact != null) impact.drawZoom(g);
        g.restore();
        setVisible(true);
    }
}
