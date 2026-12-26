package GUI;

import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

import java.util.concurrent.ThreadLocalRandom;

// Un solo punto di ebollizione per incontro, nel mare libero fra i pannelli.
final class SeaWarning extends Canvas
{
    static final double DURATION = 1.8;
    private static final Color DEEP = Color.web("#073e67");
    private static final Color WATER = Color.web("#4ce8ee");
    private static final Color FOAM = Color.web("#f5ffff");
    private final Pane left;
    private final Pane right;
    private static final double CENTER_X = 100;
    private static final double WATERLINE = 66;
    private double position;
    private double depth;
    private Bounds lastViewport;
    private Point2D lastOrigin;

    SeaWarning(Pane left, Pane right)
    {
        super(200, 104);
        this.left = left;
        this.right = right;
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
    }

    void begin()
    {
        var random = ThreadLocalRandom.current();
        lastViewport = null;
        position = random.nextDouble();
        depth = random.nextDouble();
        getGraphicsContext2D().clearRect(0, 0, getWidth(), getHeight());
        setVisible(true);
    }

    // Mantiene le stesse coordinate relative anche quando si ridimensiona la finestra.
    static Rectangle2D area(Bounds coast, double leftEdge, double rightEdge, double position, double depth)
    {
        double x = leftEdge;
        double y = 0;
        double width = rightEdge - leftEdge;
        double height = coast.getMinY();
        // Sui lati stretti usa la fascia libera sopra l'isola.
        boolean west = position < 0.5;
        double gap = west ? coast.getMinX() - leftEdge : rightEdge - coast.getMaxX();
        if (depth > 0.5 && gap >= 120)
        {
            x = west ? leftEdge : coast.getMaxX();
            y = coast.getMinY();
            depth = 2 * depth - 1;
            width = gap;
            height = coast.getHeight();
        }
        else
        {
            // Lascia spazio al salto sopra il punto di emersione.
            depth = 0.65 + 0.35 * depth;
        }
        double scale = Math.max(0, Math.min(1, Math.min(width / 220, height / 116)));
        double w = 200 * scale;
        double h = 104 * scale;
        return new Rectangle2D(x + (width - w) * position, y + (height - h) * depth, w, h);
    }

    private void place(Bounds coast)
    {
        var parent = getParent();
        double min = parent.sceneToLocal(left.localToScene(left.getLayoutBounds())).getMaxX();
        double max = parent.sceneToLocal(right.localToScene(right.getLayoutBounds())).getMinX();
        var area = area(coast, min, max, position, depth);
        double scale = area.getWidth() / getWidth();
        setScaleX(scale);
        setScaleY(scale);
        relocate(area.getMinX() + (area.getWidth() - getWidth()) / 2,
                area.getMinY() + (area.getHeight() - getHeight()) / 2);
        lastViewport = parent.getLayoutBounds();
        lastOrigin = localToScene(CENTER_X, WATERLINE);
    }

    // Le bolle e il mostro appartengono a due livelli diversi della scena.
    Point2D origin(Bounds coast)
    {
        // Nascondere i pannelli non deve cambiare il punto già mostrato al giocatore.
        if (!getParent().getLayoutBounds().equals(lastViewport)) place(coast);
        return lastOrigin;
    }

    void draw(double time, Bounds coast)
    {
        place(coast);
        var g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        g.save();
        g.translate(CENTER_X, WATERLINE);
        double progress = time / DURATION;
        double opacity = Math.min(1, Math.min(time * 6, (DURATION - time) * 6));
        double radius = 24 + 46 * progress;
        g.setGlobalAlpha(opacity * (0.18 + 0.36 * progress));
        g.setFill(DEEP);
        g.fillOval(-radius, -radius * 0.24, radius * 2, radius * 0.48);

        // Le increspature si allargano e si dissolvono una dopo l'altra.
        for (int i = 0; i < 5; i++)
        {
            double t = (time - 0.31 * i) / 1.12;
            if (t < 0 || t > 1) continue;
            double r = 9 + 86 * t;
            g.setGlobalAlpha(opacity * (1 - t * t));
            g.setLineWidth(4 - 2 * t);
            g.setStroke(DEEP);
            g.strokeOval(-r, -0.29 * r + 2, 2 * r, 0.58 * r);
            g.setStroke(FOAM);
            g.strokeOval(-r, -0.29 * r, 2 * r, 0.58 * r);
        }

        // Le bolle risalgono a velocità diverse e scoppiano in superficie.
        for (int i = 0; i < 29; i++)
        {
            double t = (time - i * 0.052) / (0.48 + 0.13 * Math.cos(5 * i));
            if (t < 0 || t > 1) continue;
            double x = 33 * Math.sin(i * 4) + 6 * Math.sin(t * 5 + i);
            double y = 5 * Math.cos(i * 8) - t * (26 + 19 * Math.sin(i * 2));
            double r = (3 + 4 * t) * (0.8 + 0.3 * Math.cos(i));
            g.setGlobalAlpha(opacity * Math.min(1, (1 - t) * 5));
            g.setFill(WATER);
            g.fillOval(x - r, y - r, 2 * r, 2 * r);
            g.setLineWidth(1.7);
            g.setStroke(DEEP);
            g.strokeOval(x - r, y - r, 2 * r, 2 * r);
            g.setFill(FOAM);
            g.fillOval(x - 0.62 * r, y - 0.67 * r, 0.82 * r, 0.82 * r);
        }
        g.restore();
    }
}
