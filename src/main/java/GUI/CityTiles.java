package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.ConstructionType;

// Piccoli edifici sulle caselle da 30 px. I colori dei lotti restano quelli della barra.
final class CityTiles
{
    static final Color LAND = Color.web("#dae8dd");
    static final Color EDGE = Color.rgb(32, 60, 75, 0.24);
    private static final Color INK = Color.web("#24425a");
    private static final Color WALL = Color.web("#f5ead3");
    private static final Color SHADE = Color.web("#b6c8c8");
    private static final Color ROOF = Color.web("#378369");
    private static final Color PANE = Color.web("#365778");
    private static final Color GOLD = Color.web("#ffdb84");
    private static final Color LIGHT = Color.web("#fff5c3");
    private static final Color STREET = Color.web("#495b68");
    private static final Color TREE = Color.web("#0d624d");
    private static final Color LEAF = Color.web("#67be75");

    private CityTiles() { }

    static void draw(GraphicsContext g, ConstructionType type)
    {
        switch (type)
        {
            case RESIDENTIAL -> {
                box(g, EDGE, 6, 12, 21, 15);
                box(g, WALL, 6, 12, 18, 13);
                box(g, SHADE, 20, 12, 4, 13);
                g.setFill(ROOF);
                g.fillPolygon(new double[]{3, 15, 27}, new double[]{14, 4, 14}, 3);
                box(g, INK, 13, 19, 4, 6);
                windows(g, PANE, 8, 17, 10, 2, 1);
            }
            case COMMERCIAL -> {
                box(g, EDGE, 10, 7, 16, 20);
                box(g, PANE, 7, 6, 16, 19);
                box(g, INK, 20, 6, 3, 19);
                box(g, WALL, 6, 5, 18, 3);
                windows(g, SHADE, 9, 10, 6, 2, 3);
            }
            case INDUSTRIAL, POWER_PLANT, WASTE_TREATMENT_PLANT -> {
                box(g, INK, 19, 5, 4, 17);
                box(g, WALL, 19, 7, 4, 3);
                g.setFill(SHADE);
                g.fillPolygon(new double[]{5, 13, 13, 20, 20, 25, 25, 5},
                        new double[]{15, 10, 15, 11, 15, 15, 25, 25}, 8);
                box(g, INK, 5, 16, 20, 9);
                windows(g, SHADE, 7, 19, 6, 3, 1);
            }
            case PARK -> {
                tree(g, 9, 14);
                tree(g, 20, 10);
                tree(g, 18, 20);
            }
            case NUCLEAR_PLANT -> {
                for (int x : new int[]{5, 16})
                {
                    g.setFill(SHADE);
                    g.fillPolygon(new double[]{x, x + 2, x, x + 9, x + 7, x + 9},
                            new double[]{24, 16, 8, 8, 16, 24}, 6);
                    box(g, WALL, x, 7, 9, 3);
                    box(g, INK, x, 23, 9, 2);
                }
            }
            case BANK -> {
                g.setFill(INK);
                g.fillPolygon(new double[]{3, 15, 27}, new double[]{12, 5, 12}, 3);
                for (int x = 7; x <= 21; x += 7)
                {
                    box(g, WALL, x, 13, 3, 9);
                }
                box(g, INK, 5, 23, 21, 2);
            }
            case POLICE_STATION, CONSTRUCTION_COMPANY -> {
                box(g, SHADE, 5, 11, 20, 13);
                box(g, WALL, 4, 9, 22, 3);
                box(g, INK, 13, 18, 4, 6);
                windows(g, PANE, 8, 14, 10, 2, 1);
            }
            default -> { } // I simboli speciali e il mimetico sono già disegnati da GridView.
        }
    }

    private static void tree(GraphicsContext g, int x, int y)
    {
        box(g, INK, x - 1, y + 3, 2, 5);
        g.setFill(TREE);
        g.fillOval(x - 5, y - 5, 11, 11);
        g.setFill(LEAF);
        g.fillOval(x - 5, y - 6, 9, 9);
    }

    // Le corsie arrivano fino ai bordi solo dove continua la strada.
    static void road(GraphicsContext g, boolean north, boolean east, boolean south, boolean west)
    {
        box(g, SHADE, 0, 0, 30, 30);
        box(g, STREET, 4, 4, 22, 22);
        if (north) box(g, STREET, 4, 0, 22, 5);
        if (south) box(g, STREET, 4, 25, 22, 5);
        if (east) box(g, STREET, 25, 4, 5, 22);
        if (west) box(g, STREET, 0, 4, 5, 22);
        if (north && south && !east && !west)
        {
            box(g, WALL, 14, 3, 2, 8);
            box(g, WALL, 14, 18, 2, 8);
        }
        if (west && east && !north && !south)
        {
            box(g, WALL, 3, 14, 8, 2);
            box(g, WALL, 18, 14, 8, 2);
        }
    }

    static void lights(GraphicsContext g, ConstructionType type, int row, int column)
    {
        Color glow = (row + 2 * column) % 3 == 0 ? LIGHT : GOLD;
        switch (type)
        {
            case RESIDENTIAL -> windows(g, glow, 8, 17, 10, 2, 1);
            case POLICE_STATION, CONSTRUCTION_COMPANY -> windows(g, LIGHT, 8, 14, 10, 2, 1);
            case COMMERCIAL -> {
                for (int i = 0; i < 6; i++)
                {
                    if ((row * 3 + column + i) % 4 != 0)
                    {
                        box(g, glow, 9 + 6 * (i % 2), 10 + 5 * (i / 2), 4, 3);
                    }
                }
            }
            case INDUSTRIAL, POWER_PLANT, WASTE_TREATMENT_PLANT -> windows(g, glow, 7, 19, 6, 3, 1);
            case NUCLEAR_PLANT -> windows(g, LIGHT, 7, 7, 11, 2, 1);
            case BANK -> box(g, glow, 6, 22, 18, 2);
            case ROAD -> {
                if ((row + column) % 3 == 0)
                {
                    g.setFill(Color.rgb(255, 195, 86, 0.18));
                    g.fillOval(0, 0, 12, 12);
                    box(g, LIGHT, 4, 4, 3, 3);
                }
            }
            default -> { }
        }
    }

    private static void windows(GraphicsContext g, Color color, int x, int y, int spacing, int columns, int rows)
    {
        for (int i = 0; i < rows; i++)
        {
            for (int j = 0; j < columns; j++)
            {
                box(g, color, x + spacing * j, y + i * 5, 4, 3);
            }
        }
    }

    private static void box(GraphicsContext g, Color fill, int x, int y, int w, int h)
    {
        g.setFill(fill);
        g.fillRect(x, y, w, h);
    }
}
