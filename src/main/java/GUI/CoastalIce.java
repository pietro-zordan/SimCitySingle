package GUI;

import javafx.geometry.Bounds;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;

import java.util.Random;

// Quattro strisce sottili ancorate alla costa. Il disgelo riutilizza le stesse crepe.
final class CoastalIce extends Group
{
    private final Canvas[] banks = new Canvas[4];
    private final Scale[] growth = new Scale[4];
    private Bounds lastCoast;
    private double lastDepth;
    private int shade = -1;

    CoastalIce()
    {
        setMouseTransparent(true);
        setManaged(false);
        for (int i = 0; i < banks.length; i++)
        {
            banks[i] = new Canvas();
            banks[i].setManaged(false);
            growth[i] = new Scale();
            getChildren().add(banks[i]);
        }
    }

    // Il ghiaccio compare solo dopo che la neve ha iniziato ad accumularsi.
    static double amount(double cover)
    {
        double t = Math.max(0, Math.min(1, (cover - 0.1) / 0.9));
        return t * t * (3 - 2 * t);
    }

    static double depth(Bounds coast, double w, double h)
    {
        double side = Math.min(coast.getMinX(), w - coast.getMaxX());
        double bottom = h - coast.getMaxY();
        double limit = Math.min(side * 0.24, bottom * 0.25);
        return Math.max(0, Math.min(limit, Math.min(68, coast.getWidth() * 0.11)));
    }

    void update(Bounds coast, double w, double h, double ice, double lights)
    {
        double depth = depth(coast, w, h);
        setVisible(ice > 0 && depth > 1);
        if (!isVisible()) return;

        int level = (int) Math.round(lights * 12);
        if (!coast.equals(lastCoast) || depth != lastDepth || shade != level)
        {
            shade = level;
            lastDepth = depth;
            lastCoast = coast;
            bank(0, coast.getMinX(), coast.getMinY(), coast.getWidth(), depth);
            bank(1, coast.getMaxX(), coast.getMinY(), coast.getHeight(), depth);
            bank(2, coast.getMaxX(), coast.getMaxY(), coast.getWidth(), depth);
            bank(3, coast.getMinX(), coast.getMaxY(), coast.getHeight(), depth);
        }
        setOpacity(Math.min(1, ice * 3.5));
        for (Scale scale : growth) scale.setY(ice);
    }

    private void bank(int side, double x, double y, double length, double depth)
    {
        Canvas canvas = banks[side];
        canvas.setWidth(Math.ceil(length + 2 * depth));
        canvas.setHeight(Math.ceil(depth));
        canvas.getTransforms().setAll(new Translate(x, y), new Rotate(90 * side),
                growth[side], new Translate(-depth, -depth));
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
        g.save();
        g.translate(depth, depth);
        g.scale(1, -1);
        g.setLineJoin(StrokeLineJoin.ROUND);
        double night = shade / 12.0;
        Color snow = Color.web("#f5ffff").interpolate(Color.web("#b6d6ee"), night);
        Color blue = Color.web("#a6e3f7").interpolate(Color.web("#568fb9"), night);
        Color edge = Color.web("#469ec7").interpolate(Color.web("#244d78"), night);
        Random random = new Random(139 + side);
        int pieces = Math.max(4, (int) (length / 34));
        double spacing = length / pieces;
        double end = 0;
        double previous = depth * 0.43;
        for (int i = 0; i < pieces; i++)
        {
            double a = end;
            double b = i == pieces - 1 ? length : spacing * (i + random.nextDouble(0.70, 1.30));
            end = b;
            double step = b - a;
            double high = depth * random.nextDouble(0.32, 0.73);
            double tip = i == pieces - 1 ? depth * 0.43 : depth * random.nextDouble(0.12, 0.58);
            double left = i == 0 ? -0.43 * depth : a - 0.5;
            double right = i == pieces - 1 ? b + 0.43 * depth : b + 0.5;
            double[] px = {a - 0.5, left, a + step * 0.23, b - step * 0.19, right, b + 0.5};
            double[] py = {0, previous, high, high * random.nextDouble(0.68, 1.05), tip, 0};
            previous = tip;
            g.setFill(blue);
            g.setStroke(edge);
            g.setLineWidth(1.3);
            g.fillPolygon(px, py, 6);
            g.strokePolyline(new double[]{left, px[2], px[3], right},
                    new double[]{py[1], py[2], py[3], tip}, 4);
            g.setFill(snow.interpolate(blue, random.nextDouble(0.23)));
            for (int j = 1; j < 5; j++) py[j] *= 0.84;
            g.fillPolygon(px, py, 6);
            g.setStroke(Color.rgb(245, 255, 255, 0.70));
            g.strokeLine(px[2], py[2] - 1, px[3], py[3] - 1);
            if (step > 20 && random.nextDouble() < 0.4)
            {
                g.setStroke(blue);
                g.strokePolyline(new double[]{a, a + 8, a + 4, a + 15},
                        new double[]{py[1], high * 0.52, high * 0.34, high * 0.19}, 4);
                g.strokeLine(a + 8, high * 0.52, a + 16, high * 0.47);
            }
            if (random.nextDouble() < 0.63)
            {
                double d = depth * random.nextDouble(0.79, 0.90);
                double size = Math.min(step * 0.38, depth * 0.17);
                double[] fx = {a - size, a - size * 0.45, a + size, a + size * 0.67, a};
                double[] fy = {d, d + size * 0.5, d + size * 0.25, d - size * 0.36, d - size * 0.55};
                g.setFill(blue);
                g.fillPolygon(fx, fy, 5);
                g.setFill(snow);
                fy[3] += size * 0.22;
                fy[4] += size * 0.22;
                g.fillPolygon(fx, fy, 5);
            }
        }
        g.restore();
    }
}
