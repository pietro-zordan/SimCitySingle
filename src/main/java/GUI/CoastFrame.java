package GUI;

import javafx.geometry.Bounds;
import javafx.scene.paint.Color;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.StrokeLineCap;

// La cornice si interrompe davanti all'asfalto e segue il ritaglio durante lo zoom.
final class CoastFrame extends Path
{
    private boolean[] top, bottom, left, right;
    private double width, height, step;
    private Bounds lastGrid, lastView;
    private boolean dirty;

    CoastFrame()
    {
        setManaged(false);
        setFill(null);
        setStroke(Color.web("#0b223c"));
        setStrokeLineCap(StrokeLineCap.BUTT);
    }

    void reset(double width, double height, double step)
    {
        this.width = width;
        this.height = height;
        this.step = step;
        top = new boolean[(int) Math.round(width / step)];
        bottom = new boolean[top.length];
        left = new boolean[(int) Math.round(height / step)];
        right = new boolean[left.length];
        dirty = true;
    }

    void setRoad(int row, int col, boolean road)
    {
        if (row == 0) mark(top, col, road);
        if (row == left.length - 1) mark(bottom, col, road);
        if (col == 0) mark(left, row, road);
        if (col == top.length - 1) mark(right, row, road);
    }

    private void mark(boolean[] side, int index, boolean road)
    {
        dirty |= side[index] != road;
        side[index] = road;
    }

    void update(Bounds grid, Bounds view)
    {
        if (!dirty && grid.equals(lastGrid) && view.equals(lastView)) return;
        dirty = false;
        lastGrid = grid;
        lastView = view;
        getElements().clear();
        double border = Math.min(4, Math.min(view.getWidth(), view.getHeight()) * 0.17 / 24);
        setStrokeWidth(2 * border);
        side(top, true, view.getMinY(), grid.getMinY());
        side(bottom, true, view.getMaxY(), grid.getMaxY());
        side(left, false, view.getMinX(), grid.getMinX());
        side(right, false, view.getMaxX(), grid.getMaxX());
    }

    private void side(boolean[] roads, boolean horizontal, double edge, double actual)
    {
        double start = horizontal ? lastView.getMinX() : lastView.getMinY();
        double end = horizontal ? lastView.getMaxX() : lastView.getMaxY();
        double origin = horizontal ? lastGrid.getMinX() : lastGrid.getMinY();
        double scale = horizontal ? lastGrid.getWidth() / width : lastGrid.getHeight() / height;
        // Un margine tagliato dallo zoom non è una costa.
        if (Math.abs(edge - actual) < 0.1)
        {
            for (int i = 0; i < roads.length; i++)
            {
                if (!roads[i]) continue;
                double from = origin + i * step * scale;
                double to = origin + (i + 1) * step * scale;
                segment(horizontal, edge, start, Math.min(from, end));
                start = Math.max(start, to);
            }
        }
        segment(horizontal, edge, start, end);
    }

    private void segment(boolean horizontal, double edge, double from, double to)
    {
        if (from >= to) return;
        if (horizontal) getElements().addAll(new MoveTo(from, edge), new LineTo(to, edge));
        else getElements().addAll(new MoveTo(edge, from), new LineTo(edge, to));
    }
}
