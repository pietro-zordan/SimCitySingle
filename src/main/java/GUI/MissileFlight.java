package GUI;

import javafx.geometry.Bounds;
import javafx.geometry.Point2D;

import java.util.Random;

// Coordinate dell'overlay, indipendenti dalla risoluzione e dallo zoom della città.
final class MissileFlight
{
    static final double ROUNDNESS = 20;
    private static final double ENTRY_MARGIN = 85;

    private MissileFlight() { }

    // Parte dal lato più lontano della finestra visibile, anche se la città continua fuori campo.
    static Point2D entry(Bounds view, Point2D target, Random random)
    {
        double x = target.getX() >= view.getCenterX()
                ? view.getMinX() - ENTRY_MARGIN : view.getMaxX() + ENTRY_MARGIN;
        double y = target.getY() >= view.getCenterY()
                ? view.getMinY() - ENTRY_MARGIN : view.getMaxY() + ENTRY_MARGIN;
        return switch (random.nextInt(3))
        {
            case 0 -> new Point2D(x, target.getY());
            case 1 -> new Point2D(target.getX(), y);
            default -> new Point2D(x, y);
        };
    }

    // Cerca un punto dello scudo già in vista. Se nessun lato è visibile, sceglie il più vicino.
    static Point2D interception(Bounds view, Point2D center, double rx, double ry, Random random)
    {
        double left = center.getX() - rx;
        double top = center.getY() - ry;
        double[] gaps = {view.getMinX() - left, left + 2*rx - view.getMaxX(),
                view.getMinY() - top, top + 2*ry - view.getMaxY()};
        int side = random.nextInt(4);
        for (int i = 0; i < gaps.length; i++)
            if (Math.max(0, gaps[i]) < Math.max(0, gaps[side])) side = i;

        boolean vertical = side < 2;
        double along = vertical ? view.getCenterY() - center.getY() : view.getCenterX() - center.getX();
        double width = vertical ? view.getHeight() : view.getWidth();
        double radius = vertical ? ry : rx;
        along += (random.nextDouble() - 0.5) * 0.56 * width;
        along = Math.max(-0.88 * radius, Math.min(0.88 * radius, along));
        // Risolve la stessa superellisse disegnata dallo scudo, senza approssimare gli angoli.
        double edge = Math.pow(1 - Math.pow(Math.abs(along / radius), ROUNDNESS), 1 / ROUNDNESS);
        if (side == 0 || side == 2) edge = -edge;
        return vertical ? center.add(edge * rx, along) : center.add(along, edge * ry);
    }

    static Point2D shieldEntry(Point2D impact, Point2D target, Point2D center, double rx, double ry)
    {
        Point2D outward = impact.subtract(target).normalize();
        double x = (impact.getX() - center.getX()) / rx;
        double y = (impact.getY() - center.getY()) / ry;
        // Vicino agli angoli evita un ingresso radente o di lunghezza nulla.
        Point2D normal = Math.abs(x) > Math.abs(y)
                ? new Point2D(Math.signum(x), 0) : new Point2D(0, Math.signum(y));
        if (outward.dotProduct(normal) < 0.35) outward = normal;
        return impact.add(outward.multiply(106));
    }

    // Sposta solo gli assi sui quali l'impatto non è inquadrato, lasciando spazio ai detriti.
    static double scroll(double current, double overflow, double start, double size, double point)
    {
        if (overflow <= 0 || (point >= start && point <= start + size)) return current;
        double next = current + (point - start - size / 2) / overflow;
        return Math.max(0, Math.min(1, next));
    }
}
