package GUI;

import controller.Controller;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.ConstructionType;

// Manto legato alle caselle. Si ridisegna solo se cambia la costruzione o una strada vicina.
final class SnowCover extends Canvas
{
    private static final Color ICE = Color.web("#c8e3f4");
    private static final Color SNOW = Color.web("#f5fdff");
    private static final Color FROST = Color.rgb(222, 243, 255, 0.28);
    private final GraphicsContext g = getGraphicsContext2D();

    SnowCover()
    {
        setMouseTransparent(true);
        setOpacity(0);
    }

    void paint(double x, double y, Controller.CellState state, int row, int column,
               boolean north, boolean east, boolean south, boolean west)
    {
        g.clearRect(x, y, 30, 30);
        if (state != null && state.onFire())
        {
            return;
        }
        g.save();
        g.translate(x, y);
        int variation = (row * 17 + column * 7) % 5;
        if (state == null || state.empty())
        {
            g.setFill(ICE);
            g.fillRect(1, 1, 28, 28);
            g.setFill(SNOW);
            g.fillRoundRect(1, 1, 28, 25 + variation * 0.5, 5, 5);
            g.setFill(ICE);
            g.fillOval(4 + variation * 4, 17 - variation * 2, 4, 1.5);
            g.fillOval(8 + variation * 4, 19 - variation * 2, 2, 1);
        }
        else if (state.stadium() != null)
        {
            StadiumArt.snow(g, state.stadium());
        }
        else if (state.displayType() == ConstructionType.ROAD)
        {
            road(north, east, south, west, row, column);
        }
        else
        {
            g.setFill(FROST);
            g.fillRect(1, 1, 28, 28);
            cap(1, 26, 28, 3);
            g.fillOval(1, 23 + variation, 9, 5);
            g.fillOval(19, 26 - variation, 10, 4);
            roof(state.displayType());
        }
        g.restore();
    }

    private void roof(ConstructionType type)
    {
        switch (type)
        {
            case RESIDENTIAL, BANK -> {
                g.setFill(SNOW);
                g.fillPolygon(new double[]{2, 15, 28, 22, 16, 11, 7},
                        new double[]{13, 2, 13, 12, 9, 11, 11}, 7);
                g.fillOval(5, 10, 5, 4);
            }
            case COMMERCIAL -> cap(4, 0, 22, 3);
            case PARK -> {
                cap(3, 7, 11, 6);
                cap(14, 3, 11, 6);
                cap(12, 13, 11, 6);
            }
            case INDUSTRIAL -> {
                cap(18, 3, 6, 3);
                cap(5, 12, 9, 3);
                cap(14, 12, 11, 3);
            }
            case NUCLEAR_PLANT -> {
                cap(3, 6, 13, 2);
                cap(18, 15, 9, 2);
            }
            case POWER_PLANT, CONSTRUCTION_COMPANY -> cap(2, 4, 26, 3);
            case WASTE_TREATMENT_PLANT -> cap(3, 4, 24, 4);
            case POLICE_STATION, FIRE_STATION, MILITARY_BASE -> cap(5, 3, 20, 3);
            case PORT -> cap(4, 4, 11, 2);
            case GRASS -> {
                cap(2, 4, 17, 4);
                cap(17, 18, 11, 5);
            }
            default -> { } // I simboli di pericolo e della loggia restano scoperti.
        }
    }

    private void cap(int x, int y, int w, int h)
    {
        g.setFill(ICE);
        g.fillRoundRect(x, y + 1, w, h, h, h);
        g.setFill(SNOW);
        g.fillRoundRect(x, y, w, h, h, h);
        g.fillOval(x + w * 0.25, y - 1, w * 0.4, h);
    }

    // Gli spazzaneve lasciano libere le corsie e le aperture agli incroci.
    private void road(boolean north, boolean east, boolean south, boolean west, int row, int column)
    {
        g.setFill(FROST);
        g.fillRect(1, 1, 28, 28);
        if (!north) cap(0, 1, 30, 4);
        if (!south) cap(0, 25, 30, 4);
        g.setFill(SNOW);
        if (!west) g.fillRoundRect(0, 0, 4, 30, 4, 4);
        if (!east) g.fillRoundRect(25, 0, 5, 30, 4, 4);
        if (CityTiles.hasLamp(row, column))
        {
            cap(1, 1, 3, 2);
        }
    }
}
