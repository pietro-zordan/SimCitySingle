package GUI;

import model.Road;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// Il mouse segue l'angolo in alto a sinistra della fascia. Anteprima e posa
// condividono la stessa sequenza, anche quando il mouse salta alcune celle.
final class RoadStroke
{
    record Point(int row, int column) { }
    record Strip(int row, int column, Road.Axis axis) { }

    private final List<Point> path = new ArrayList<>();
    private final List<Strip> strips = new ArrayList<>();
    private final Set<Point> cells = new LinkedHashSet<>();
    private final int width;
    private String error;

    RoadStroke(int row, int column, int width)
    {
        this.width = width;
        path.add(new Point(row, column));
        plan();
    }

    void preview(Strip strip)
    {
        strips.clear();
        cells.clear();
        add(new Point(strip.row(), strip.column()), strip.axis() == Road.Axis.HORIZONTAL);
    }

    boolean single() { return path.size() == 1; }
    List<Strip> strips() { return strips; }
    Set<Point> cells() { return cells; }
    String error() { return error; }

    boolean move(int row, int col)
    {
        Point last = path.get(path.size() - 1);
        int dr = row - last.row, dc = col - last.column;
        if (dr == 0 && dc == 0) return false;
        // Se un evento copre entrambi gli assi, prosegue prima nella direzione già presa.
        boolean horizontal = single() ? Math.abs(dc) >= Math.abs(dr) : last.row == path.get(path.size() - 2).row;
        if (horizontal) extend(0, dc);
        extend(dr, 0);
        if (!horizontal) extend(0, dc);
        plan();
        return true;
    }

    private void extend(int dr, int dc)
    {
        for (int i = 0; i < Math.abs(dr) + Math.abs(dc); i++)
        {
            int last = path.size() - 1;
            Point p = path.get(last);
            Point next = new Point(p.row + Integer.signum(dr), p.column + Integer.signum(dc));
            // Ripassare all'indietro sul tracciato annulla anche la svolta.
            if (last > 0 && next.equals(path.get(last - 1))) path.remove(last);
            else path.add(next);
        }
    }

    private void plan()
    {
        strips.clear();
        cells.clear();
        error = null;
        if (single())
        {
            add(path.get(0), true);
            return;
        }
        int start = 0;
        for (int end = 1; end < path.size(); end++)
        {
            boolean horizontal = path.get(end).row == path.get(start).row;
            boolean last = end == path.size() - 1;
            if (!last && horizontal == (path.get(end + 1).row == path.get(end).row)) continue;
            Point a = path.get(start), b = path.get(end);
            int dr = Integer.compare(b.row, a.row), dc = Integer.compare(b.column, a.column);
            int first = start == 0 ? start : start + (dr + dc > 0 ? width : 1);
            int limit = last ? end : end - (dr + dc > 0 ? 1 : width);
            if (width > 1 && first > limit)
                error = "Lascia almeno un tratto rettilineo prima e dopo ogni curva.";
            for (int i = first; i <= limit; i++) add(path.get(i), horizontal);
            // Il quadrato della svolta si paga e si costruisce una sola volta.
            if (!last)
            {
                for (int i = 0; i < width; i++)
                {
                    int offset = dr + dc > 0 ? i : width - 1 - i;
                    add(new Point(b.row + Math.abs(dr) * offset, b.column + Math.abs(dc) * offset), horizontal);
                }
            }
            start = end;
        }
    }

    private void add(Point point, boolean horizontal)
    {
        strips.add(new Strip(point.row, point.column, horizontal ? Road.Axis.HORIZONTAL : Road.Axis.VERTICAL));
        for (int i = 0; i < width; i++)
        {
            Point cell = new Point(point.row + (horizontal ? i : 0), point.column + (horizontal ? 0 : i));
            if (!cells.add(cell) && width > 1) error = "Le carreggiate si sovrappongono. Distanzia le curve.";
        }
    }
}
